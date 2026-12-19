package com.xunji.note.util

/**
 * 把 Markdown / 纯文本导入成笔记。
 *
 * 解析规则（与「导出为 Markdown」的输出对称，来回不丢东西）：
 *  - `# 标题`（一级标题）作为分隔：一个标题下的一条 = 一条笔记；
 *  - 标题行下面的内容作为正文；
 *  - 正文末尾如果有一行「只有 #标签 #标签」，那行拆成标签，不留在正文里；
 *  - 文件里没有任何一级标题时，整篇作为**一条**笔记（标题留空）。
 *
 * 只做这些事，不试图当完整的 Markdown 解析器 —— 导入的是「结构」，
 * 正文里的其它 Markdown 记号（**粗体**、列表等）原样保留在正文里。
 */
object MarkdownImporter {

    data class Parsed(
        val title: String,
        val content: String,
        val tags: List<String>,
    )

    /**
     * 读到的字节看起来是不是「能当文本用的内容」。
     *
     * 为什么需要：文件管理器的「打开方式」未必按 MIME 挑应用，用户很可能拿一个
     * PDF / 压缩包点「寻记」。如果直接把二进制按 UTF-8 解码再当 Markdown 解析，
     * 结果就是生成几条空笔记（真机踩过）。这里在解析前先挡一道：
     *  - 含 NUL 字节 → 判定二进制（文本文件不该有 NUL）；
     *  - 控制字符占比过高 → 判定二进制。
     *
     * @return 看起来像文本才返回 true
     */
    fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        val n = minOf(bytes.size, 8192)
        var control = 0
        for (i in 0 until n) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            // 制表/换行/回车之外的控制字符都算「不像文本」
            if (b < 0x09 || b in 0x0E..0x1F) control++
        }
        return control * 100 / n < 5
    }

    /** 一级标题行。 */
    private val heading = Regex("""^#\s+(.+?)\s*$""")

    /** 「只有标签」的行：整行由 #chip 组成，至少一个。 */
    private val tagLine = Regex("""^\s*(#\S+(?:\s+#\S+)*)\s*$""")

    fun parse(text: String): List<Parsed> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')

        data class Chunk(val title: String, val body: MutableList<String> = mutableListOf())

        val chunks = mutableListOf<Chunk>()
        var current: Chunk? = null
        val preamble = mutableListOf<String>()

        lines.forEach { line ->
            val match = heading.matchEntire(line)
            if (match != null) {
                current = Chunk(match.groupValues[1]).also { chunks += it }
            } else {
                // 还没遇到任何标题的行 → 属于「开头的前言」（整篇无标题时它就是全部内容）
                (current?.body ?: preamble).add(line)
            }
        }

        // 没有标题：整篇一条
        if (chunks.isEmpty()) {
            val body = preamble.joinToString("\n").trim()
            return if (body.isEmpty()) emptyList() else {
                val (content, tags) = splitTags(body)
                listOf(Parsed(title = "", content = content, tags = tags))
            }
        }

        // 前言里如果有实质内容，也作为一条（标题用首行）
        val out = mutableListOf<Parsed>()
        val preambleText = preamble.joinToString("\n").trim()
        if (preambleText.isNotEmpty()) {
            val (content, tags) = splitTags(preambleText)
            // 前言没标题，就用正文首行当标题，别让它变成一堆无标题笔记
            val title = content.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            out += Parsed(title = title.take(60), content = content, tags = tags)
        }

        chunks.forEach { chunk ->
            val body = chunk.body.joinToString("\n").trim()
            val (content, tags) = splitTags(body)
            out += Parsed(title = chunk.title.trim(), content = content, tags = tags)
        }
        return out.filter { it.title.isNotBlank() || it.content.isNotBlank() }
    }

    /** 把正文末尾那行「只有标签」摘出来。 */
    private fun splitTags(body: String): Pair<String, List<String>> {
        if (body.isEmpty()) return body to emptyList()
        val lines = body.split('\n').toMutableList()
        // 从末尾往前找，允许有空行夹在中间
        var index = lines.size - 1
        while (index >= 0 && lines[index].isBlank()) index--
        if (index < 0) return body to emptyList()
        val match = tagLine.matchEntire(lines[index]) ?: return body to emptyList()
        val tags = match.groupValues[1]
            .split(' ')
            .map { it.trim() }
            .filter { it.startsWith("#") && it.length > 1 }
            .map { it.substring(1) }
        // 只认「看起来是标签」的：长度 1..24，不含 # 与空白
        if (tags.isEmpty() || tags.any { it.length > 24 || it.contains('#') }) {
            return body to emptyList()
        }
        val rest = lines.subList(0, index).joinToString("\n").trimEnd()
        return rest to tags
    }
}
