package com.xunji.note.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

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

    fun file(context: Context, name: String): File = File(dir(context), name)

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
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: return null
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

    /** 人类可读的大小（列表里显示用）。 */
    fun sizeText(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
        bytes >= 1024 -> "%.0f KB".format(bytes / 1024f)
        else -> "$bytes B"
    }
}
