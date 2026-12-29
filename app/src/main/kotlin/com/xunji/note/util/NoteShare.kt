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

    /** 导出 HTML 的页面外壳（占位符 {{TITLE}} / {{BODY}} / {{TAGS}} / {{IMAGES}} / {{STAMP}}）。 */
    private val HTML_HEAD = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{{TITLE}}</title>
<style>
/* 富文本：高亮 / 下划线 / 行内代码 / 复选框 */
mark { background: #FFE9A8; color: inherit; padding: 0 2px; border-radius: 3px; }
code { background: rgba(127,127,127,.16); padding: 1px 5px; border-radius: 5px;
       font-size: .92em; font-family: ui-monospace, Menlo, Consolas, monospace; }
p.todo { display: flex; gap: 8px; align-items: flex-start; margin: 6px 0; }
p.todo input { margin: 5px 0 0; width: 15px; height: 15px; accent-color: #3482FF; }
:root { color-scheme: light dark; }
body { margin:0; padding:40px 20px; background:#F2F2F5; color:#1A1A1E;
  font:16px/1.75 -apple-system, "PingFang SC", "Microsoft YaHei", sans-serif; }
main { max-width:720px; margin:0 auto; background:#fff; border-radius:18px;
  padding:36px 32px 44px; box-shadow:0 1px 3px rgba(0,0,0,.06); }
h1 { font-size:26px; line-height:1.4; margin:0 0 20px; font-weight:600; }
h2 { font-size:21px; margin:30px 0 12px; font-weight:600;
  border-bottom:1px solid #ECECF0; padding-bottom:6px; }
h3 { font-size:18px; margin:24px 0 10px; font-weight:600; }
p { margin:0 0 14px; }
ul, ol { margin:0 0 14px; padding-left:22px; }
li { margin:4px 0; }
pre { background:#F6F8FA; border-radius:10px; padding:12px 14px; overflow:auto; }
pre code { background:none; padding:0; }
/* 代码高亮：配色照椒盐那套 highlight.js「Google Light」（紫关键字 / 绿字符串 / 橙数字 / 灰注释） */
.hl-k { color:#A36AC7; }
.hl-s { color:#198844; }
.hl-n { color:#F96A38; }
.hl-c { color:#969896; font-style:italic; }
code { background:#F5F5F8; border-radius:5px; padding:1px 5px;
  font-family:ui-monospace, Menlo, monospace; font-size:.93em; }
blockquote { margin:0 0 14px; padding:6px 0 6px 14px;
  border-left:3px solid #B9B9C4; color:#5A5A66; }
a { color:#2F6FE0; text-decoration:none; border-bottom:1px solid rgba(47,111,224,.35); }
hr { border:none; border-top:1px solid #ECECF0; margin:26px 0; }
.tags { margin-top:28px; color:#7A7A85; font-size:14px; }
.tags span { display:inline-block; margin-right:10px; }
.note { color:#8A8A93; font-size:14px; }
.todos { list-style:none; padding-left:0; }
.todos li { padding:6px 0; border-bottom:1px solid #F2F2F5; }
table { border-collapse:collapse; width:100%; margin:0 0 16px; font-size:.96em; }
th, td { border:1px solid #E2E2E8; padding:8px 10px; text-align:left; vertical-align:top; }
th { background:#F7F7FA; font-weight:600; }
tbody tr:nth-child(even) { background:#FBFBFC; }
@media (prefers-color-scheme: dark) {
  body { background:#121216; color:#E8E8EC; }
  main { background:#1E1E24; box-shadow:none; }
  h2 { border-color:#2C2C34; }
  pre, code { background:#26262E; }
  /* 暗色下的高亮配色（Google Dark） */
  .hl-k { color:#C39AC9; }
  .hl-s { color:#7EC699; }
  .hl-n { color:#F0883E; }
  .hl-c { color:#7D8590; }
  blockquote { border-color:#3A3A44; color:#A8A8B4; }
  .todos li { border-color:#26262E; }
  th, td { border-color:#33333D; }
  th { background:#26262E; }
  tbody tr:nth-child(even) { background:#22222A; }
}
</style>
</head>
<body>
<main>
<h1>{{TITLE}}</h1>
{{BODY}}
{{TAGS}}
{{IMAGES}}
<p class="note">由「寻记」导出 · {{STAMP}}</p>
</main>
</body>
</html>
"""

    /**
     * 把一条笔记导出成 HTML，存到 Download/xunji-html/。
     *
     * 为什么要有 HTML 而不只是 Markdown：
     *  · Markdown 是「源码」，打开是一堆符号；HTML 打开就是排版好的样子；
     *  · 浏览器里能直接看，也能整段复制进任何富文本编辑器（Markdown 做不到）。
     *
     * 做的是「轻量 Markdown → HTML」：认行首 # 标题、- 列表、> 引用、数字列表、
     * 分隔线，以及行内 **粗**、*斜*、~~删~~、`等宽`、链接自动点亮。
     * 不做完整解析器 —— 够把人写的笔记排好就行。图片不内嵌（会撑爆文件），只报张数。
     */
    /**
     * **拼出这条笔记的完整 HTML 字符串**（不落盘）。
     *
     * 抽出来的原因（2026-12-22）：导出 HTML 与「导出长图」「独立预览页」都要这一份 HTML ——
     * 后者交给 WebView 渲染，前者直接写文件。三处共用同一个模板，样子才不会各走各的。
     */
    fun buildNoteHtml(
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
        imageCount: Int,
    ): String {
        val safeTitle = title.ifBlank { "未命名笔记" }
        val body = if (isTodo) {
            "<ul class=\"todos\">" + todos.joinToString("") { item ->
                val mark = if (item.done) "☑" else "☐"
                "<li>" + mark + " " + escapeHtml(item.text) + "</li>"
            } + "</ul>"
        } else {
            markdownToHtml(content)
        }
        val tagsHtml = if (tags.isEmpty()) {
            ""
        } else {
            "<div class=\"tags\">" + tags.joinToString("") { "#" + escapeHtml(it) } + "</div>"
        }
        val imagesHtml = if (imageCount > 0) {
            "<p class=\"note\">（这条笔记另含 $imageCount 张图片，未包含在本文件里）</p>"
        } else {
            ""
        }
        return HTML_HEAD
            .replace("{{TITLE}}", escapeHtml(safeTitle))
            .replace("{{BODY}}", body)
            .replace("{{TAGS}}", tagsHtml)
            .replace("{{IMAGES}}", imagesHtml)
            .replace("{{STAMP}}", formatFileStamp())
    }

    fun exportHtml(
        context: Context,
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
        imageCount: Int,
    ): String? = runCatching {
        val safeTitle = title.ifBlank { "未命名笔记" }
        val html = buildNoteHtml(title, content, todos, tags, isTodo, imageCount)

        val name = safeName(safeTitle) + "-" + System.currentTimeMillis() % 100000 + ".html"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/html")
            put(
                android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS + "/xunji-html",
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        resolver.openOutputStream(uri)?.use { out -> out.write(html.toByteArray(Charsets.UTF_8)) }
        name
    }.getOrNull()

    /**
     * 导出为**纯文本**（.txt）。
     *
     * 为什么要有（2026-12-24）：导出侧原本只有 PDF / HTML / 长图，而**导入**侧
     * （`MarkdownImporter`）反倒支持 txt / md —— 进出不对称。想拿笔记去别处用、
     * 或丢进任意编辑器里改，纯文本是最通用的一档。
     *
     * 落盘口径与导出 HTML / PDF 完全一致：`Download/xunji-txt/`，用 MediaStore 写，
     * 免存储权限。
     *
     * @return 成功时返回文件名，失败返回 null
     */
    fun exportTxt(
        context: Context,
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
        images: Int,
    ): String? = runCatching {
        val safeTitle = title.ifBlank { "未命名笔记" }
        // 正文交给 toPlainText：它已经处理好了「清单 / 标签 / 图片计数」那套口径，
        // 这里不再另写一份（免得两处文案慢慢走偏）。
        val body = toPlainText(safeTitle, content, todos, tags, isTodo, images)
        val name = safeName(safeTitle) + "-" + System.currentTimeMillis() % 100000 + ".txt"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(
                android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS + "/xunji-txt",
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return null
        resolver.openOutputStream(uri)?.use { out -> out.write(body.toByteArray(Charsets.UTF_8)) }
        name
    }.getOrNull()

    /**
     * **代码高亮**（2026-12-22 抄椒盐的 highlight.js「Google Light/Dark」配色）。
     *
     * 只在 Kotlin 侧做**轻量分词**：注释 / 字符串 / 数字 / 关键字，
     * 输出带 class 的静态 HTML，配色交给 CSS。
     * 为什么不用 Prism / highlight.js：那要在 WebView 里开 JS 并等它跑完 ——
     * 预览会闪、长图导出还得等；静态 HTML 则三处（预览 / 导出 HTML / 长图）长得一模一样。
     */
    private fun highlightCode(code: String, lang: String): String {
        if (code.isEmpty()) return ""
        val hashComments = lang.lowercase() in setOf(
            "py", "python", "sh", "shell", "bash", "zsh", "yaml", "yml",
            "toml", "conf", "ini", "dockerfile", "makefile", "r", "rb", "ruby", "pl", "perl",
        )
        val out = StringBuilder(code.length + 64)
        var i = 0
        val n = code.length
        fun span(cls: String, text: String) {
            out.append("<span class=\"").append(cls).append("\">")
                .append(escapeHtml(text)).append("</span>")
        }
        while (i < n) {
            val c = code[i]
            when {
                // 行注释：`//` 或（脚本类语言）`#`
                (c == '/' && i + 1 < n && code[i + 1] == '/') ||
                    (c == '#' && hashComments) -> {
                    val e = code.indexOf('\n', i).let { if (it < 0) n else it }
                    span("hl-c", code.substring(i, e))
                    i = e
                }
                // 块注释 /* ... */
                c == '/' && i + 1 < n && code[i + 1] == '*' -> {
                    val e = code.indexOf("*/", i + 2).let { if (it < 0) n else it + 2 }
                    span("hl-c", code.substring(i, e.coerceAtMost(n)))
                    i = e.coerceAtMost(n)
                }
                // 字符串（带转义；单引号/双引号不跨行，反引号可以）
                c == '"' || c == '\'' || c == '`' -> {
                    val q = c
                    var j = i + 1
                    while (j < n) {
                        if (code[j] == '\\') { j += 2; continue }
                        if (code[j] == q) { j++; break }
                        if (code[j] == '\n' && q != '`') break
                        j++
                    }
                    span("hl-s", code.substring(i, j.coerceAtMost(n)))
                    i = j.coerceAtMost(n)
                }
                // 数字（含小数、下划线分隔、进制前缀）
                c.isDigit() -> {
                    var j = i
                    while (j < n && (code[j].isLetterOrDigit() || code[j] == '.' || code[j] == '_')) j++
                    span("hl-n", code.substring(i, j))
                    i = j
                }
                // 标识符：命中关键字表就上色
                c.isLetter() || c == '_' -> {
                    var j = i
                    while (j < n && (code[j].isLetterOrDigit() || code[j] == '_')) j++
                    val w = code.substring(i, j)
                    if (w in codeKeywords) span("hl-k", w) else out.append(escapeHtml(w))
                    i = j
                }
                else -> {
                    out.append(escapeHtml(c.toString()))
                    i++
                }
            }
        }
        return out.toString()
    }

    /**
     * 轻量 Markdown → HTML。
     *
     * 先按行扫（标题 / 列表 / 引用 / 分隔线 / 段落），再对每行做行内替换。
     */
    private fun markdownToHtml(markdown: String): String {
        val lines = markdown.replace("\r\n", "\n").split('\n')
        val out = StringBuilder()
        val list = StringBuilder()      // 正在攒的 <li>
        var listKind = ""               // "ul" / "ol" / ""
        var inQuote = false

        fun closeList() {
            if (listKind.isNotEmpty()) {
                out.append("<").append(listKind).append(">").append(list).append("</").append(listKind).append(">\n")
                list.setLength(0)
                listKind = ""
            }
        }
        fun closeQuote() {
            if (inQuote) {
                out.append("</blockquote>\n")
                inQuote = false
            }
        }

        // 用下标循环（不是 forEach）：表格要一次吃掉连续的好几行
        var index = 0
        while (index < lines.size) {
            val raw = lines[index]
            val line = raw.trimEnd()
            // —— 围栏代码块（``` 或 ~~~）：合成 <pre><code class="language-xxx"> 并**做语法上色** ——
            // 上色在 Kotlin 侧完成（见 highlightCode），所以预览、导出 HTML、导出长图三处
            // 完全一致，也不必在 WebView 里开 JS。
            val fence = line.trimStart().let {
                when {
                    it.startsWith("```") -> "```"
                    it.startsWith("~~~") -> "~~~"
                    else -> null
                }
            }
            if (fence != null) {
                val lang = line.trimStart().removePrefix(fence).trim()
                val start = index + 1
                var end = start
                while (end < lines.size && !lines[end].trimStart().startsWith(fence)) end++
                closeList(); closeQuote()
                val body = lines.subList(start, end.coerceAtMost(lines.size)).joinToString("\n")
                val cls = if (lang.isBlank()) "" else " class=\"language-" + escapeHtml(lang) + "\""
                out.append("<pre><code").append(cls).append(">")
                    .append(highlightCode(body, lang))
                    .append("</code></pre>\n")
                // 跳过围栏内部 + 收尾那条围栏
                index = if (end < lines.size) end + 1 else lines.size
                continue
            }
            // —— Markdown 表格：连续的 `| ... |` 行合成一个真 <table> ——
            if (line.trimStart().startsWith("|")) {
                val start = index
                while (index < lines.size && lines[index].trimEnd().trimStart().startsWith("|")) {
                    index++
                }
                closeList(); closeQuote()
                out.append(renderTable(lines.subList(start, index).map { it.trimEnd() }))
                continue
            }
            val hashCount = line.takeWhile { it == '#' }.length
            val digits = line.takeWhile { it.isDigit() }.length
            when {
                line.isBlank() -> {
                    closeList(); closeQuote()
                }
                line.length >= 3 && line.all { it == '-' || it == '*' || it == '_' } -> {
                    closeList(); closeQuote()
                    out.append("<hr>\n")
                }
                hashCount in 1..6 && line.length > hashCount && line[hashCount] == ' ' -> {
                    closeList(); closeQuote()
                    // 笔记标题已经占 <h1>，正文里的 # 从 <h2> 起
                    val level = (hashCount + 1).coerceAtMost(6)
                    out.append("<h").append(level).append(">")
                        .append(inline(line.substring(hashCount + 1).trim()))
                        .append("</h").append(level).append(">\n")
                }
                line.startsWith("> ") -> {
                    closeList()
                    if (!inQuote) {
                        out.append("<blockquote>\n")
                        inQuote = true
                    }
                    out.append("<p>").append(inline(line.substring(2).trim())).append("</p>\n")
                }
                // 复选框（小米的「选择框」）：- [ ] / - [x] → 真的勾选方块
                Regex("^[-*+] \\[([ xX])\\] ?(.*)$").matches(line) -> {
                    closeList(); closeQuote()
                    val m = Regex("^[-*+] \\[([ xX])\\] ?(.*)$").find(line)!!
                    val checked = m.groupValues[1].equals("x", true)
                    out.append("<p class=\"todo\"><input type=\"checkbox\" disabled")
                        .append(if (checked) " checked" else "")
                        .append("> ").append(inline(m.groupValues[2])).append("</p>\n")
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") -> {
                    closeQuote()
                    if (listKind != "ul") { closeList(); listKind = "ul" }
                    list.append("<li>").append(inline(line.substring(2).trim())).append("</li>\n")
                }
                digits in 1..9 && line.length > digits + 1 &&
                    (line[digits] == '.' || line[digits] == '、') && line[digits + 1] == ' ' -> {
                    closeQuote()
                    if (listKind != "ol") { closeList(); listKind = "ol" }
                    list.append("<li>").append(inline(line.substring(digits + 2).trim())).append("</li>\n")
                }
                else -> {
                    closeList(); closeQuote()
                    out.append("<p>").append(inline(line)).append("</p>\n")
                }
            }
            index++
        }
        closeList(); closeQuote()
        return out.toString()
    }

    /**
     * 把一段 Markdown 表格行渲染成 `<table>`。
     *
     * 认的是最常见的写法：
     * ```
     * | 列1 | 列2 |
     * | --- | --- |
     * | a   | b   |
     * ```
     * 第二行是分隔行（只含 - : 空格与竖线）时算表头分隔，第一行就是表头；
     * 没有分隔行的话整块当普通行处理（第一行也不加粗）。
     * 单元格按用户写的顺序原样输出，不补齐列数（补了反而看不清哪格是空的）。
     */
    private fun renderTable(tableLines: List<String>): String {
        if (tableLines.isEmpty()) return ""
        val rows = tableLines.map { line ->
            line.trim().trim('|').split('|').map { it.trim() }
        }
        val hasSeparator = rows.size >= 2 && rows[1].all { cell ->
            cell.isNotEmpty() && cell.all { it == '-' || it == ':' }
        }
        val header = if (hasSeparator) rows.first() else null
        val bodyRows = when {
            hasSeparator -> rows.drop(2)
            else -> rows
        }
        val out = StringBuilder("<table>\n")
        if (header != null) {
            out.append("<thead><tr>")
            header.forEach { cell -> out.append("<th>").append(inline(cell)).append("</th>") }
            out.append("</tr></thead>\n")
        }
        out.append("<tbody>\n")
        bodyRows.forEach { row ->
            out.append("<tr>")
            row.forEach { cell -> out.append("<td>").append(inline(cell)).append("</td>") }
            out.append("</tr>\n")
        }
        out.append("</tbody>\n</table>\n")
        return out.toString()
    }

    /**
     * 行内样式。
     *
     * 顺序很讲究：**粗** 必须排在 *斜* 前面，否则单个 `*` 会把 `**` 吃掉一半。
     * 链接先做（那时文本还没被替换成标签，正则不会被已生成的 <a> 干扰）。
     */
    private fun inline(text: String): String {
        // ⚠️ 顺序很关键：网址要**先抽出来占位**再转义。
        // 如果先 escapeHtml 再匹配，URL 里的 & 已经变成 &amp;，
        // 生成的 <a href> 就会带上 &amp; —— 带查询参数的链接一点就坏。
        // 尖括号也排掉：笔记里常见 `<https://…>` 这种写法，不排的话尾部的 `>` 会被吞进 URL
        val links = Regex("https?://[^\\s，。；：！？、（）【】「」《》|<>]+")
            .findAll(text)
            .map { it.value }
            .toList()
        var t = escapeHtml(text)
        links.forEachIndexed { index, url ->
            t = t.replace(escapeHtml(url), "@@LINK$index@@")
        }
        // 行内样式：**粗** 必须排在 *斜* 前面，否则单个 * 会把 ** 吃掉一半
        t = Regex("\\*\\*(.+?)\\*\\*").replace(t) { m -> "<strong>${m.groupValues[1]}</strong>" }
        t = Regex("__([^_]+?)__").replace(t) { m -> "<strong>${m.groupValues[1]}</strong>" }
        t = Regex("~~(.+?)~~").replace(t) { m -> "<del>${m.groupValues[1]}</del>" }
        t = Regex("`([^`]+?)`").replace(t) { m -> "<code>${m.groupValues[1]}</code>" }
        // 下划线（小米口径：单 ~）与高亮（==）——都排在 `~~` 删除线之后，免得被吃掉
        t = Regex("==([^=\n]+?)==").replace(t) { m -> "<mark>${m.groupValues[1]}</mark>" }
        t = Regex("~([^~\n]+?)~").replace(t) { m -> "<u>${m.groupValues[1]}</u>" }
        t = Regex("\\*([^*\\n]+?)\\*").replace(t) { m -> "<em>${m.groupValues[1]}</em>" }
        // 占位符换回真正的链接：href 用原始 URL（浏览器的地址栏要的是真地址），
        // 显示文本用转义后的（免得用户写的 < & 在页面上被当成标签）
        links.forEachIndexed { index, url ->
            // href 也用转义后的地址：& → &amp; 是合法 HTML，浏览器会解析回 &；
            // 直接写原始 url 则可能因引号而破坏属性
            val safeUrl = escapeHtml(url)
            t = t.replace("@@LINK$index@@", "<a href=\"$safeUrl\">$safeUrl</a>")
        }
        return t
    }

    /** HTML 转义（角括号与 & 必须先转，免得把用户写的标签当结构）。 */
    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        // 引号也要转：URL 会被放进 <a href="..."> 的属性里，
        // 不转的话用户写的 URL 只要带一个双引号就能「逃出属性」往页面里塞标签。
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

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

    /**
     * 代码高亮用的关键字表（常见语言的保留字合集 + 常用类型/字面量）。
     *
     * 不分语言给表：笔记里的代码片段通常很短，「多认几个词」的代价只是偶尔把
     * 某个变量名当成关键字上了色，而分开维护十几套表反而更容易漏。
     */
    private val codeKeywords = setOf(
        // 通用 / C 系 / Java / Kotlin / Swift
        "abstract", "actual", "annotation", "as", "assert", "async", "await", "become",
        "break", "by", "catch", "class", "companion", "const", "constructor", "continue",
        "crossinline", "data", "default", "delegate", "delete", "do", "dynamic", "elif",
        "else", "enum", "except", "explicit", "export", "extends", "external", "factory",
        "false", "final", "finally", "for", "from", "fun", "function", "get", "global",
        "goto", "if", "implements", "import", "in", "inline", "inner", "instanceof",
        "interface", "internal", "is", "lambda", "lateinit", "let", "module", "native",
        "new", "noinline", "nonlocal", "not", "null", "object", "open", "operator",
        "or", "out", "override", "package", "pass", "private", "protected", "public",
        "raise", "reified", "repeat", "require", "return", "sealed", "set", "static",
        "super", "suspend", "switch", "synchronized", "this", "throw", "throws", "transient",
        "true", "try", "typealias", "typeof", "until", "val", "var", "vararg", "void",
        "volatile", "when", "where", "while", "with", "yield",
        // 常用类型 / 字面量（让代码看起来更像高亮）
        "String", "Int", "Long", "Double", "Float", "Boolean", "Byte", "Short", "Char",
        "List", "Map", "Set", "Array", "Any", "Unit", "Nothing", "Pair", "Triple",
        "int", "long", "double", "float", "bool", "boolean", "char", "byte", "short",
        "str", "dict", "tuple", "None", "True", "False", "self", "printf", "println",
        "print", "len", "range", "struct", "typedef", "union", "unsigned", "signed",
        "sizeof", "NULL", "std", "using", "namespace", "template", "auto", "constexpr",
    )
}
