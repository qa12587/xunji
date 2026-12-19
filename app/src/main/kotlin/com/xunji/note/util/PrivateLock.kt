package com.xunji.note.util

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 私密空间密码。
 *
 * 只存「盐 + 派生结果」（PBKDF2-HMAC-SHA256，10000 轮），**不存明文**，
 * 也没法从存下来的值反推密码。校验就是把输入重新派生一次做比对。
 */
object PrivateLock {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    /** 生成随机盐（十六进制字符串）。 */
    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { String.format("%02x", it) }
    }

    /** 把密码派生成十六进制串。 */
    fun derive(password: String, salt: String): String {
        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(), ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return key.joinToString("") { String.format("%02x", it) }
    }

    /** 校验：常量时间比较，避免时序泄漏（虽然本地场景影响很小，但顺手做对）。 */
    fun verify(password: String, salt: String, expected: String): Boolean {
        if (salt.isBlank() || expected.isBlank()) return false
        val actual = derive(password, salt)
        if (actual.length != expected.length) return false
        var diff = 0
        for (i in actual.indices) {
            diff = diff or (actual[i].code xor expected[i].code)
        }
        return diff == 0
    }
}
