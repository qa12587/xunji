package com.xunji.note.util

import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 备份包的**加密外壳**。
 *
 * 为什么做（2026-12-24）：备份 zip 里装的是 `notes.json` / `settings.json` 这些**纯文本**，
 * 传到坚果云之后谁拿到都能直接读 —— 笔记是很私人的东西，不该这样躺在别人服务器上。
 *
 * 口径：
 *  · 整包加密，不做逐条目加密 —— 拿到 `.enc` 的人看到的是一串随机字节，看不出结构、
 *    也看不出条目名（逐条目加密会泄露文件名与目录结构）。
 *  · 口令派生用 **PBKDF2-HMAC-SHA256**（迭代 12 万次 + 16 字节随机盐）。
 *  · 正文用 **AES-256-GCM**（12 字节随机 IV，自带完整性校验）。GCM 的好处是
 *    口令错或文件被动过，解密**一定失败**，绝不会返回半截垃圾数据。
 *  · 文件头 = 魔数 `XUNJIENC`(8) + 版本(1) + 盐(16) + IV(12)，共 37 字节。
 *
 * ⚠️ **口令忘了就真的解不回来** —— 没有任何后门，界面上必须把这句话说清楚。
 */
object BackupCrypto {

    /** 魔数 8 字节 + 版本 1 字节。 */
    private val MAGIC = "XUNJIENC".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1

    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    /** 头部总长：魔数 + 版本 + 盐 + IV。 */
    private const val HEADER_LEN = 8 + 1 + SALT_LEN + IV_LEN

    /** 分块大小：流式加解密用，别把整包（可能上百 MB）读进内存。 */
    private const val CHUNK = 64 * 1024

    /** GCM 的 IV 对同一把密钥**绝不能重用**，所以每次加密都新取一份随机数。 */
    private val secureRandom = SecureRandom()

    /** 口令不对、文件被改、格式不认识 —— 都归到这一个异常上，界面统一提示。 */
    class WrongPassphraseException(message: String) : Exception(message)

    /** 这份字节流是不是「加密备份」？只看头部魔数，不解密。 */
    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > HEADER_LEN && bytes.copyOfRange(0, 8).contentEquals(MAGIC)

    /** 同上，按文件读头判断（只读 9 字节，别把整个文件读进内存）。 */
    fun isEncrypted(file: File): Boolean = runCatching {
        if (file.length() < HEADER_LEN) return false
        val head = ByteArray(9)
        file.inputStream().use { input ->
            if (input.read(head) != head.size) return false
        }
        head.copyOfRange(0, 8).contentEquals(MAGIC)
    }.getOrDefault(false)

    /** 加密一段字节（小数据用；备份包走 [encryptFile] 的流式版本）。 */
    fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(SALT_LEN).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val body = cipher.doFinal(plain)
        return headerOf(salt, iv) + body
    }

    /** 解密一段字节。口令不对抛 [WrongPassphraseException]。 */
    fun decrypt(bytes: ByteArray, passphrase: String): ByteArray {
        val parts = parseHeader(bytes) ?: throw WrongPassphraseException("这不是寻记的加密备份包")
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(passphrase, parts.salt),
                GCMParameterSpec(TAG_BITS, parts.iv),
            )
            cipher.doFinal(bytes.copyOfRange(HEADER_LEN, bytes.size))
        } catch (e: Throwable) {
            throw WrongPassphraseException("密码不对或备份包已损坏")
        }
    }

    /**
     * 流式加密一个文件。
     *
     * ⚠️ **不能先 readBytes 再加密**：一份带图片附件的备份动辄几十上百 MB，
     *    读进内存再复制一份密文，等于峰值三倍体量 —— 手机上就是 OOM。
     *    这里按 64KB 分块 update，内存占用与包大小无关。
     */
    fun encryptFile(src: File, dst: File, passphrase: String): File {
        val salt = ByteArray(SALT_LEN).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(passphrase, salt),
            GCMParameterSpec(TAG_BITS, iv),
        )
        runCatching {
            dst.outputStream().buffered().use { out ->
                out.write(MAGIC)
                out.write(VERSION.toInt())
                out.write(salt)
                out.write(iv)
                src.inputStream().buffered().use { input ->
                    val buf = ByteArray(CHUNK)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        val chunk = cipher.update(buf, 0, n)
                        if (chunk != null && chunk.isNotEmpty()) out.write(chunk)
                    }
                }
                val tail = cipher.doFinal()
                if (tail != null && tail.isNotEmpty()) out.write(tail)
            }
        }.onFailure {
            // 别把半截加密文件留在 cache 里骗自己
            runCatching { dst.delete() }
            throw it
        }
        return dst
    }

    /**
     * 流式解密一个文件到 [dst]。
     *
     * GCM 的校验和是在 `doFinal` 那一步才验的：**口令错时前面已经写出一段垃圾**，
     * 所以失败时必须把 [dst] 删掉再抛 —— 否则调用方可能拿到一个「看起来能打开的坏 zip」。
     */
    fun decryptFile(src: File, dst: File, passphrase: String): File {
        val header = ByteArray(HEADER_LEN)
        src.inputStream().buffered().use { input ->
            if (input.read(header) != HEADER_LEN) {
                throw WrongPassphraseException("备份包不完整")
            }
            if (!header.copyOfRange(0, 8).contentEquals(MAGIC)) {
                throw WrongPassphraseException("这不是寻记的加密备份包")
            }
            if (header[8] != VERSION) {
                throw WrongPassphraseException("备份包版本不认识（v${header[8]}）")
            }
            val salt = header.copyOfRange(9, 9 + SALT_LEN)
            val iv = header.copyOfRange(9 + SALT_LEN, HEADER_LEN)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(passphrase, salt),
                GCMParameterSpec(TAG_BITS, iv),
            )
            runCatching {
                dst.outputStream().buffered().use { out ->
                    val buf = ByteArray(CHUNK)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        val chunk = cipher.update(buf, 0, n)
                        if (chunk != null && chunk.isNotEmpty()) out.write(chunk)
                    }
                    val tail = cipher.doFinal()
                    if (tail != null && tail.isNotEmpty()) out.write(tail)
                }
            }.onFailure {
                runCatching { dst.delete() }
                throw WrongPassphraseException("密码不对或备份包已损坏")
            }
        }
        return dst
    }

    private fun headerOf(salt: ByteArray, iv: ByteArray): ByteArray {
        val out = ByteArray(HEADER_LEN)
        System.arraycopy(MAGIC, 0, out, 0, 8)
        out[8] = VERSION
        System.arraycopy(salt, 0, out, 9, SALT_LEN)
        System.arraycopy(iv, 0, out, 9 + SALT_LEN, IV_LEN)
        return out
    }

    private class HeaderParts(val salt: ByteArray, val iv: ByteArray)

    private fun parseHeader(bytes: ByteArray): HeaderParts? {
        if (!isEncrypted(bytes)) return null
        if (bytes[8] != VERSION) return null
        return HeaderParts(
            salt = bytes.copyOfRange(9, 9 + SALT_LEN),
            iv = bytes.copyOfRange(9 + SALT_LEN, HEADER_LEN),
        )
    }

    private fun deriveKey(passphrase: String, salt: ByteArray) =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, 120_000, 256))
            .let { SecretKeySpec(it.encoded, "AES") }
}
