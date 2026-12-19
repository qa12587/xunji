package com.xunji.note.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.xunji.note.data.NoteKind
import com.xunji.note.data.TodoItem
import java.io.File
import java.io.FileOutputStream

/**
 * 分享笔记：对齐小米笔记那套「分享笔记 → 请选择分享方式」的三种做法
 * （分享文本 / 分享为图片 / 以 Markdown 格式分享）。
 */
object NoteShare {

    /** 笔记内容转 Markdown。 */
    fun toMarkdown(
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
    ): String = buildString {
        append("# ").append(title.ifBlank { "未命名笔记" }).append("\n\n")
        if (isTodo) {
            todos.forEach { append(if (it.done) "- [x] " else "- [ ] ").append(it.text).append('\n') }
        } else {
            append(content)
            append('\n')
        }
        if (tags.isNotEmpty()) {
            append('\n')
            tags.forEach { append('#').append(it).append('\n') }
        }
    }.trimEnd()

    /** 纯文本内容：正文 / 清单 + 标签。 */
    fun toPlainText(
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
        images: Int,
    ): String = buildString {
        if (title.isNotBlank()) append(title).append("\n\n")
        if (isTodo && todos.isNotEmpty()) {
            todos.forEach { append(if (it.done) "☑ " else "☐ ").append(it.text).append('\n') }
        } else {
            append(content)
        }
        if (images > 0) append("\n（含 ").append(images).append(" 张图片）")
        if (tags.isNotEmpty()) append("\n\n").append(tags.joinToString(" ") { "#$it" })
    }.trim()

    /** 走系统分享面板发纯文本。 */
    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "分享笔记")) }
    }

    /** 写成 .md 文件再分享（对面收到的是真正的 Markdown 文件）。 */
    fun shareMarkdownFile(context: Context, name: String, markdown: String): Boolean {
        val file = shareFile(context, "${safeName(name)}.md") ?: return false
        return runCatching {
            FileOutputStream(file).use { it.write(markdown.toByteArray()) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/markdown"
                putExtra(Intent.EXTRA_SUBJECT, name)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, markdown)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享笔记"))
        }.isSuccess
    }

    /** 把笔记画成一张长图再分享（小米的「分享为图片」）。 */
    /**
     * 把这条笔记导出成 PDF，存到系统的 Download/xunji-pdf/。
     *
     * 做法（不引第三方库、也不走打印框架）：
     *  - 先把标题与正文各自 layout 一份（StaticLayout），拿到总高度；
     *  - 再按可用高度一页页画：每页裁剪出可视区、把整块内容上移「已经画过的部分」，
     *    这样长文能自然跨页，不用自己算断行；
     *  - 画到系统 Download 走 MediaStore，不需要存储权限。
     *
     * @return 成功时返回文件名，失败返回 null
     */
    fun exportPdf(
        context: Context,
        title: String,
        content: String,
        todos: List<TodoItem>,
        isTodo: Boolean,
    ): String? = runCatching {
        val body = if (isTodo) {
            todos.joinToString("\n") { "${if (it.done) "☑" else "☐"} ${it.text}" }
        } else {
            content
        }
        val doc = android.graphics.pdf.PdfDocument()

        // A4：595 x 842 pt（72dpi 下的标准尺寸）
        val pageWidth = 595
        val pageHeight = 842
        val marginLeft = 56f
        val marginTop = 64f
        val marginRight = 56f
        val marginBottom = 64f
        val usableWidth = (pageWidth - marginLeft - marginRight).toInt()
        val usableHeight = pageHeight - marginTop - marginBottom

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            textSize = 22f * 1.6f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(32, 32, 36)
            textSize = 13f * 1.6f
        }

        val titleLayout = StaticLayout.Builder
            .obtain(title.ifBlank { "未命名笔记" }, 0, title.ifBlank { "未命名笔记" }.length, titlePaint, usableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.2f)
            .build()
        val bodyLayout = StaticLayout.Builder
            .obtain(body, 0, body.length, bodyPaint, usableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.45f)
            .build()

        // 先把「标题 + 正文」拼成一整块内容，再按页切
        val titleBlockHeight = titleLayout.height + 24f
        val totalHeight = titleBlockHeight + bodyLayout.height

        var drawn = 0f
        var pageNumber = 1
        while (drawn < totalHeight || pageNumber == 1) {
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo
                .Builder(pageWidth, pageHeight, pageNumber)
                .create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.save()
            canvas.clipRect(
                marginLeft,
                marginTop,
                pageWidth - marginRight,
                pageHeight - marginBottom,
            )
            canvas.translate(marginLeft, marginTop - drawn)
            // 标题（只在第一页那段位置会被画到）
            titleLayout.draw(canvas)
            canvas.translate(0f, titleBlockHeight)
            bodyLayout.draw(canvas)
            canvas.restore()
            doc.finishPage(page)
            drawn += usableHeight
            pageNumber++
            if (pageNumber > 200) break   // 保险丝：异常数据别把循环卡死
        }

        val name = safeName(title) + "-" + System.currentTimeMillis() % 100000 + ".pdf"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(
                android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS + "/xunji-pdf",
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        resolver.openOutputStream(uri)?.use { out -> doc.writeTo(out) }
        doc.close()
        name
    }.getOrNull()

    fun shareImage(
        context: Context,
        title: String,
        bodyText: String,
        bgColor: Int,
        headerColor: Int,
        textColor: Int,
    ): Boolean {
        val bitmap = renderBitmap(title, bodyText, bgColor, headerColor, textColor) ?: return false
        val file = shareFile(context, "note-${System.currentTimeMillis()}.png") ?: return false
        return runCatching {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "分享笔记"))
        }.isSuccess
    }

    private fun shareFile(context: Context, fileName: String): File? = runCatching {
        val dir = File(context.cacheDir, "logs").apply { if (!exists()) mkdirs() }
        File(dir, fileName)
    }.getOrNull()

    private fun safeName(name: String): String =
        name.ifBlank { "未命名笔记" }.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(30)

    /** 用 StaticLayout 把标题 + 正文画进一张长图（不依赖 Compose 的截图能力）。 */
    private fun renderBitmap(
        title: String,
        body: String,
        bgColor: Int,
        headerColor: Int,
        textColor: Int,
    ): Bitmap? = runCatching {
        val width = 1080
        val pad = 72
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerColor
            textSize = 68f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 46f
        }
        val titleLayout = StaticLayout.Builder
            .obtain(title.ifBlank { "未命名笔记" }, 0, title.ifBlank { "未命名笔记" }.length, titlePaint, width - pad * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(12f, 1.2f)
            .build()
        val bodyText = body.ifBlank { " " }
        val bodyLayout = StaticLayout.Builder
            .obtain(bodyText, 0, bodyText.length, bodyPaint, width - pad * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.25f)
            .build()

        val footer = 96
        val height = pad + titleLayout.height + 48 + bodyLayout.height + pad + footer
        val bitmap = Bitmap.createBitmap(width, height.coerceAtMost(12000), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint().apply { color = bgColor }
        canvas.drawRect(0f, 0f, width.toFloat(), bitmap.height.toFloat(), bg)
        canvas.save()
        canvas.translate(pad.toFloat(), pad.toFloat())
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height.toFloat() + 48f)
        bodyLayout.draw(canvas)
        canvas.restore()

        val mark = Paint().apply {
            color = headerColor
            alpha = 90
            textSize = 34f
        }
        canvas.drawText("寻记", pad.toFloat(), (bitmap.height - 48).toFloat(), mark)
        bitmap
    }.getOrNull()

    /** 供调用方判断「笔记内无文字」。 */
    fun hasText(title: String, content: String, todos: List<TodoItem>, kind: Any?): Boolean =
        title.isNotBlank() || content.isNotBlank() || (kind == NoteKind.Todo && todos.any { it.text.isNotBlank() })

    val transparent = AndroidColor.TRANSPARENT
}
