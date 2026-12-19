package com.xunji.note.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

import com.xunji.note.data.AppLog

/**
 * 导入进来的 PDF 存哪儿 —— 应用私有目录 `files/pdf/`。
 *
 * 为什么复制一份而不是记住外部 Uri：外部 Uri 会失效（文件被删、权限被回收、
 * SD 卡拔了），阅读器下次打开就是空白。复制进来虽然占点空间，但不会再坏。
 */
object PdfStore {

    /** 单个 PDF 上限：太大既占空间、PdfRenderer 也可能吃不消。 */
    const val MAX_BYTES = 200L * 1024 * 1024

    fun dir(context: Context): File =
        File(context.filesDir, "pdf").apply { if (!exists()) mkdirs() }

    /**
     * 取某个 PDF 的文件对象。
     *
     * ⚠️ 只接受**纯文件名**：路由里的 name 可能来自被恢复的保存状态，
     * 万一带 `../` 就能跑到应用私有目录之外（读/删别的文件）。
     */
    fun file(context: Context, name: String): File {
        val safe = name.substringAfterLast('/').substringAfterLast('\\')
        return File(dir(context), safe.ifBlank { "未命名.pdf" })
    }

    fun list(context: Context): List<File> =
        dir(context).listFiles()?.filter { it.isFile && it.name.endsWith(".pdf", true) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()

    /** 外部 Uri 的显示名（拿不到就退回时间戳名）。 */
    private fun displayName(context: Context, uri: Uri): String {
        val fallback = "文档-${System.currentTimeMillis()}.pdf"
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    /**
     * 把选中的文件复制进私有目录。
     * 返回落地的文件；失败或超限返回 null（调用方给提示）。
     */
    fun import(context: Context, uri: Uri): File? {
        val name = displayName(context, uri).let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
        val target = uniqueFile(context, name)
        return runCatching {
            val size = context.contentResolver.openFileDescriptor(uri, "r")?.statSize ?: 0L
            if (size > MAX_BYTES) return null
            var ok = false
            context.contentResolver.openInputStream(uri)?.use { input ->
                val head = ByteArray(5)
                val n = input.read(head)
                // 有的文件管理器不看 MIME，会把任意文件递过来 —— 认一下魔数，
                // 免得导进来一个「打不开的 PDF」（PdfRenderer 会直接抛）
                if (n >= 4 && head[0] == '%'.code.toByte() && head[1] == 'P'.code.toByte() &&
                    head[2] == 'D'.code.toByte() && head[3] == 'F'.code.toByte()
                ) {
                    target.outputStream().use { out ->
                        out.write(head, 0, n)
                        input.copyTo(out)
                    }
                    ok = true
                }
            }
            if (!ok) {
                target.delete()
                return null
            }
            target
        }.getOrNull()
    }

    /** 同名就加 (2)(3)…，不覆盖已经导入过的那份。 */
    private fun uniqueFile(context: Context, name: String): File {
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "pdf")
        var f = File(dir(context), name)
        var i = 2
        while (f.exists()) {
            f = File(dir(context), "$base($i).$ext")
            i++
        }
        return f
    }

    fun delete(context: Context, name: String): Boolean =
        runCatching { file(context, name).delete() }.getOrDefault(false)

    /**
     * 一键清空：把导入的 PDF **全部**删掉，返回删掉的个数。
     *
     * 只删应用里这些副本，用户原来的文件（在文件管理器/下载里那份）不受影响 ——
     * 所以确认弹窗里要写清楚这一点，免得用户以为「把原文件也删了」。
     */
    fun clearAll(context: Context): Int {
        val files = list(context)
        var n = 0
        files.forEach { f -> if (runCatching { f.delete() }.getOrDefault(false)) n++ }
        AppLog.info("PDF", "一键清空：删除 $n 个导入的 PDF")
        return n
    }

    /** 人类可读的大小（列表里显示用）。 */
    fun sizeText(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
        bytes >= 1024 -> "%.0f KB".format(bytes / 1024f)
        else -> "$bytes B"
    }
}
