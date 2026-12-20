package com.xunji.note.util

/**
 * 正文里的 Markdown 表格：解析与渲染。
 *
 * 为什么表格**仍然以 Markdown 纯文本存在正文里**（而不是像 memo-notes 那样存成二进制文档）：
 * 寻记正文是纯文本，导出 HTML / PDF / Markdown、查找替换、备份、搜索全都建立在它上面；
 * 一旦把表格变成「外部数据」，这些能力全都要跟着改一遍，还会出现「正文与表格对不上」的脏状态。
 * 所以这里只做两件事：**从正文里认出表格**、**把编辑结果写回正文**。
 *
 * 对照 memo-notes（cndichengyu/memo-notes）的 `TableEditor`：它的交互（全屏编辑、
 * 每格单独编辑、增删行列、首行当表头加粗）值得学；但它的表格是 `List<List<String>>`
 * 走 DocCodec 二进制序列化，那套寻记用不了 —— 只借交互，不借存储。
 */
data class TableData(
    /** 每行的单元格；行数 ≥ 1。 */
    val cells: List<List<String>>,
    /** 在正文里的起始下标（含，整行起）。 */
    val start: Int,
    /** 在正文里的结束下标（不含）。 = 最后一行末尾（可能含换行） */
    val end: Int,
    /** 原文里有没有 `| --- |` 那行分隔线（没写的话写回时补上，否则不成表）。 */
    val hasDivider: Boolean,
) {
    val cols: Int get() = cells.maxOfOrNull { it.size } ?: 1
}

/** 单元格里转义过的竖线用的占位符（正文里不会出现的控制字符）。 */
private const val ESCAPED_PIPE = '\u0001'

/** 判断某行（已 trim）像不像 Markdown 表格行。 */
private fun isTableLine(line: String): Boolean {
    val t = line.trim()
    return t.length >= 2 && t.startsWith("|") && t.count { it == '|' } >= 2
}

/** 判断是不是 `| --- | :--: |` 那种分隔行（单元格里只有 -、:、空格）。 */
private fun isDividerLine(line: String): Boolean {
    val t = line.trim()
    if (!t.startsWith("|")) return false
    val cells = splitCells(t)
    return cells.isNotEmpty() && cells.all { c ->
        c.isNotEmpty() && c.all { it == '-' || it == ':' || it == ' ' }
    }
}

/** 把一行切成单元格（吃掉首尾竖线、还原 `\|`）。 */
private fun splitCells(line: String): List<String> {
    var s = line.trim().replace("\\|", ESCAPED_PIPE.toString())
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|")) s = s.dropLast(1)
    return s.split('|').map { it.trim().replace(ESCAPED_PIPE, '|') }
}

/**
 * 找出 [offset] 所在的那张表。
 *
 * 认表规则：**上下相邻的 `|` 行算同一张表**（Markdown 表格本来就要求行行相邻）。
 * 光标不在表上就返回 null。
 */
fun findTableAt(text: String, offset: Int): TableData? {
    val at = offset.coerceIn(0, text.length)
    // 光标所在行的起止
    val lineStart = text.lastIndexOf('\n', (at - 1).coerceAtLeast(0)).let {
        if (at == 0) 0 else it + 1
    }
    val lineEnd = text.indexOf('\n', at).let { if (it < 0) text.length else it }
    if (!isTableLine(text.substring(lineStart, lineEnd))) return null

    // 往上、往下扩到相邻的表行
    var start = lineStart
    while (start > 0) {
        val prevEnd = start - 1                       // 上一行末尾的 \n
        val prevStart = text.lastIndexOf('\n', (prevEnd - 1).coerceAtLeast(0)).let {
            if (prevEnd == 0) 0 else it + 1
        }
        if (!isTableLine(text.substring(prevStart, prevEnd))) break
        start = prevStart
    }
    var end = lineEnd
    while (end < text.length) {
        val nextStart = end + 1
        if (nextStart >= text.length) break
        val nextEnd = text.indexOf('\n', nextStart).let { if (it < 0) text.length else it }
        if (!isTableLine(text.substring(nextStart, nextEnd))) break
        end = nextEnd
    }

    // 逐行解析（分隔行不代表数据，但要记住它存在）
    var divider = false
    val cells = mutableListOf<List<String>>()
    var p = start
    while (p <= end) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0 || nl > end) end else nl
        val line = text.substring(p, le)
        if (isDividerLine(line)) {
            divider = true
        } else {
            cells += splitCells(line)
        }
        p = le + 1
    }
    if (cells.isEmpty()) return null
    return TableData(cells = cells, start = start, end = end, hasDivider = divider)
}

/**
 * 把单元格渲染回 Markdown 表格文本（**末尾带一个换行**，方便接下一段）。
 *
 * 第一行是表头，紧跟一行 `| --- |` —— 没有它 Markdown 不成表（导出 HTML 也认不出）。
 */
fun renderTable(cells: List<List<String>>): String {
    val cols = (cells.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    fun esc(s: String) = s.replace("\\", "\\\\").replace("|", "\\|").replace("\n", " ").trim()
    val rows = cells.map { r -> (0 until cols).map { c -> esc(r.getOrElse(c) { "" }) } }
    val sb = StringBuilder()
    val empty = List(cols) { "" }
    val body = if (rows.isEmpty()) listOf(empty) else rows
    body.forEachIndexed { i, row ->
        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
        if (i == 0) sb.append("| ").append(List(cols) { "---" }.joinToString(" | ")).append(" |\n")
    }
    return sb.toString()
}

/**
 * 新建一张表的初始内容：首行是「列1 列2 …」，其余留空。
 *
 * @param cols 列数（1..12）
 * @param rows 总行数（含表头，1..50）
 */
fun defaultTable(cols: Int = 3, rows: Int = 3): List<List<String>> {
    val c = cols.coerceIn(1, 12)
    val r = rows.coerceIn(1, 50)
    val header = (1..c).map { "列$it" }
    val body = List((r - 1).coerceAtLeast(0)) { List(c) { "" } }
    return listOf(header) + body
}
