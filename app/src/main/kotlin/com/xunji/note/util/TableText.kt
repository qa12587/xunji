package com.xunji.note.util

/**
 * 正文里的 Markdown 表格：解析与渲染。
 *
 * 为什么表格**仍然以 Markdown 纯文本存在正文里**（而不是像 memo-notes 那样存成二进制文档）：
 * 寻记正文是纯文本，导出 HTML / PDF / Markdown、查找替换、备份、搜索全都建立在它上面；
 * 一旦把表格变成「外部数据」，这些能力全要跟着改一遍，还会出现「正文与表格对不上」的脏状态。
 * 所以这里只做三件事：**从正文里认出表格**、**把编辑结果写回正文**、**支持列对齐**。
 *
 * 对照 memo-notes（cndichengyu/memo-notes）的 `TableEditor`：它的交互（全屏编辑、
 * 每格单独编辑、增删行列、首行当表头加粗）值得学；但它的表格是 `List<List<String>>`
 * 走 DocCodec 二进制序列化，那套寻记用不了 —— 只借交互，不借存储。
 */
/** 列对齐：左（默认）/ 中 / 右。对应 Markdown 分隔行里的 `:---` / `:---:` / `---:`。 */
enum class TableAlign { Left, Center, Right }

data class TableData(
    /** 每行的单元格；行数 ≥ 1。 */
    val cells: List<List<String>>,
    /** 在正文里的起始下标（含，整行起）。 */
    val start: Int,
    /** 在正文里的结束下标（不含）= 最后一行末尾。 */
    val end: Int,
    /** 原文里有没有 `| --- |` 那行分隔线（没写的话写回时补上，否则不成表）。 */
    val hasDivider: Boolean,
    /** 各列对齐（长度 = 列数；原文没写就全是左）。 */
    val aligns: List<TableAlign> = emptyList(),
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

/** 从分隔行解析每列对齐。 */
private fun alignsOf(dividerLine: String): List<TableAlign> =
    splitCells(dividerLine).map { c ->
        val t = c.trim()
        when {
            t.startsWith(":") && t.endsWith(":") -> TableAlign.Center
            t.endsWith(":") -> TableAlign.Right
            else -> TableAlign.Left
        }
    }

/** 把一行切成单元格（吃掉首尾竖线、还原 `\|`）。 */
private fun splitCells(line: String): List<String> {
    var s = line.trim().replace("\\|", ESCAPED_PIPE.toString())
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|")) s = s.dropLast(1)
    return s.split('|').map { it.trim().replace(ESCAPED_PIPE, '|') }
}


/** 表格的一行（渲染用）：起止、是否分隔行、该行所有 `|` 的全局偏移。 */
class TableRowSpan(
    val start: Int,
    val end: Int,
    /** 是不是 `| --- |` 那条分隔行（它不参与数据，只承载对齐信息）。 */
    val isDivider: Boolean,
    /** 这一行里每个 `|` 的全局偏移（升序）。 */
    val pipes: List<Int>,
)

/**
 * 表格里那些「只是标记、不该让人看见」的字符位置：`|` 本身，以及分隔行里的 `-` 和 `:`。
 *
 * 渲染时把它们**等长替换成空格**（一个字符换一个空格）—— 于是
 * ① 屏幕上不再出现 `|` 和 `---`；② 文本长度不变，`OffsetMapping.Identity` 仍然成立，
 * 光标 / 选区 / 查找高亮 / 点表格定位全都不需要任何偏移映射。
 *
 * ⚠️ 只处理「表格行里的」竖线：普通段落里手打的 `|` 不动（不然会被莫名其妙吃掉）。
 */
fun tableMarkOffsets(text: String): Set<Int> {
    if (!text.contains('|')) return emptySet()
    val out = mutableSetOf<Int>()
    var p = 0
    while (true) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0) text.length else nl
        val line = if (le > p) text.substring(p, le) else ""
        val trimmed = line.trim()
        val isTable = trimmed.length >= 2 && trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2
        if (isTable) {
            val divider = isDividerLine(line)
            line.forEachIndexed { i, c ->
                if (c == '|' || (divider && (c == '-' || c == ':'))) out += p + i
            }
        }
        if (nl < 0) break
        p = nl + 1
    }
    return out
}

/**
 * 全文的表格行，**按表分组**：外层每项是一张表，内层是它的各行。
 *
 * 给正文里画网格线用 —— 相邻的 `|` 行算一张表，遇到空行/普通段就断开。
 */
fun tableRowSpans(text: String): List<List<TableRowSpan>> {
    if (!text.contains('|')) return emptyList()
    val out = mutableListOf<MutableList<TableRowSpan>>()
    var cur: MutableList<TableRowSpan>? = null
    var p = 0
    while (true) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0) text.length else nl
        val line = if (le > p) text.substring(p, le) else ""
        val trimmed = line.trim()
        val isTable = trimmed.length >= 2 && trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2
        if (isTable) {
            val list = cur ?: mutableListOf<TableRowSpan>().also {
                cur = it
                out += it
            }
            val pipes = line.indices.filter { line[it] == '|' }.map { p + it }
            list.add(TableRowSpan(p, le, isDividerLine(line), pipes))
        } else {
            cur = null
        }
        if (nl < 0) break
        p = nl + 1
    }
    return out.map { it.toList() }
}

/**
 * 找出 [offset] 所在的那张表。
 *
 * 认表规则：**上下相邻的 `|` 行算同一张表**（Markdown 表格本来就要求行行相邻）。
 * 光标不在表上就返回 null。
 */
fun findTableAt(text: String, offset: Int): TableData? {
    val at = offset.coerceIn(0, text.length)
    val lineStart = if (at == 0) 0 else text.lastIndexOf('\n', at - 1).let { it + 1 }
    val lineEnd = text.indexOf('\n', at).let { if (it < 0) text.length else it }
    if (!isTableLine(text.substring(lineStart, lineEnd))) return null

    var start = lineStart
    while (start > 0) {
        val prevEnd = start - 1
        val prevStart = if (prevEnd == 0) 0 else text.lastIndexOf('\n', prevEnd - 1) + 1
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

    var divider = false
    var aligns: List<TableAlign> = emptyList()
    val cells = mutableListOf<List<String>>()
    var p = start
    while (p <= end) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0 || nl > end) end else nl
        val line = text.substring(p, le)
        if (isDividerLine(line)) {
            divider = true
            aligns = alignsOf(line)
        } else {
            cells += splitCells(line)
        }
        p = le + 1
    }
    if (cells.isEmpty()) return null
    return TableData(cells = cells, start = start, end = end, hasDivider = divider, aligns = aligns)
}

/**
 * 全文里所有表格的字符区间（**闭区间**，可直接拿来判断 `offset in range`）。
 *
 * 给「点正文里的表格就进编辑器」用 —— 和 memo-notes 的「点按表格卡片进全屏编辑器」同一个诉求。
 */
fun allTableRanges(text: String): List<IntRange> {
    val out = mutableListOf<IntRange>()
    var p = 0
    var runStart = -1
    var runEnd = -1
    while (true) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0) text.length else nl
        val line = if (le > p) text.substring(p, le) else ""
        if (isTableLine(line)) {
            if (runStart < 0) runStart = p
            runEnd = le
        } else if (runStart >= 0) {
            out += runStart..(runEnd - 1).coerceAtLeast(runStart)
            runStart = -1
        }
        if (nl < 0) break
        p = nl + 1
    }
    if (runStart >= 0) out += runStart..(runEnd - 1).coerceAtLeast(runStart)
    return out
}

/**
 * 把全文里的表格按 [targetUnits] **重排一遍**（只动空白，单元格内容与对齐信息都不变）。
 *
 * 为什么需要它：表格的补宽空格是**写进正文文本**的（插入/编辑那一刻按当时的目标宽度算一次）。
 * 于是「改了宽度公式」对已经存在的表格完全无效 —— 用户看到的还是当初那串空格
 * （他截图里那张只有约 60% 宽，正是因为它是补宽功能之前建的）。
 * 打开笔记时调用一次，观感立刻与表格编辑器里那张一致。
 *
 * 语义安全：只增删空格，`splitCells` / GFM / 导出 HTML 都会 trim ⇒ 内容与语义完全不变。
 */
fun reflowTables(text: String, targetUnits: Int): String {
    if (targetUnits <= 0 || !text.contains('|')) return text
    // 从后往前替换：前面的区间偏移不受影响
    val blocks = allTableRanges(text)
        .mapNotNull { r -> findTableAt(text, r.first) }
        .sortedByDescending { it.start }
    var out = text
    for (b in blocks) {
        val rendered = renderTable(b.cells, b.aligns, targetUnits).trimEnd('\n')
        out = out.substring(0, b.start) + rendered + out.substring(b.end)
    }
    return out
}

/**
 * 把单元格渲染回 Markdown 表格文本（**末尾带一个换行**，方便接下一段）。
 *
 * 第一行是表头，紧跟一行 `| --- |` —— 没有它 Markdown 不成表（导出 HTML 也认不出）。
 * [aligns] 逐列给出对齐（`|:--:|` 居中、`|--:|` 右对齐），缺省全左。
 */
fun renderTable(
    cells: List<List<String>>,
    aligns: List<TableAlign> = emptyList(),
    /**
     * 期望的整表宽度（单位：「一个半角字符」= 1；中文按 2）。
     * 传 0 = 不补。见下面 [padToTarget] 的说明。
     */
    targetUnits: Int = 0,
): String {
    val cols = (cells.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    fun esc(s: String) = s.replace("\\", "\\\\").replace("|", "\\|").replace("\n", " ").trim()
    val rows = cells.map { r -> (0 until cols).map { c -> esc(r.getOrElse(c) { "" }) } }
    val body = if (rows.isEmpty()) listOf(List(cols) { "" }) else rows

    // 每列的内容宽度（单位）：取该列所有单元格里最宽的那个
    val colUnits = IntArray(cols)
    for (c in 0 until cols) {
        var w = 1
        body.forEach { r -> w = maxOf(w, unitsOf(r.getOrElse(c) { "" })) }
        colUnits[c] = w
    }
    /**
     * 把表格**补宽到接近正文宽度**。
     *
     * 为什么这么做：列宽本来完全由文字长度决定（"列1" 才两个字 ⇒ 表就一小块，
     * 右边空一大片）。而几何上有个硬约束 —— **多出来的宽度只能给最后一列**：
     * 中间的分隔线一旦右移就会越过右边那格的开头，文字就跑到别的格子里去了。
     * 所以正解是**给单元格补空格**（每列补到同一宽度）：
     *   · 各列变宽 ⇒ 表铺满正文；各列同宽 ⇒ 每行的 `|` 位置**比原来更齐**；
     *   · 格内多余空格是**无意义空白**：GFM 渲染时会被裁掉（`| 列1   |` 与 `| 列1 |` 等价），
     *     我们自己的 [splitCells] 也会 trim ⇒ 语义完全不变；
     *   · 这也是 Markdown 里「对齐表格」的标准长相（很多编辑器/格式化工具都这么输出）。
     */
    if (targetUnits > 0) {
        val separators = cols + 1          // 每行 cols+1 个 `|`
        val cellBox = 2 * cols             // 每格左右各一个空格
        val natural = colUnits.sum() + separators + cellBox
        val deficit = targetUnits - natural
        if (deficit > 0) {
            // ⚠️ 所有列取**同一宽度**：余数不能摊给某几列。
            // 原来写的是 `each + (if (c < rem) 1 else 0)` —— 前 rem 列各多 1 个单位
            // （1 个单位 ≈ 10.5dp，肉眼可见），用户报的「第一列比第二三列大」就是这个。
            // 代价：取整后剩下的不足 1 个单位的余量用不上，表格会离右边界差最多 (cols-1) 个单位
            // —— 宁可右边留一点余量，也不能让某一列明显比别的宽。
            val each = deficit / cols
            if (each > 0) for (c in 0 until cols) colUnits[c] += each
        }
    }

    /** 按单位宽度补空格（不是 `padEnd`：中文占 2 个单位，得按单位算）。 */
    fun pad(text: String, target: Int) = text + " ".repeat((target - unitsOf(text)).coerceAtLeast(0))
    val padded = body.map { r -> (0 until cols).map { c -> pad(r.getOrElse(c) { "" }, colUnits[c]) } }

    val sb = StringBuilder()
    val divider = (0 until cols).map { c ->
        val d = when (aligns.getOrElse(c) { TableAlign.Left }) {
            TableAlign.Left -> "---"
            TableAlign.Center -> ":---:"
            TableAlign.Right -> "---:"
        }
        pad(d, colUnits[c])
    }
    padded.forEachIndexed { i, row ->
        sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
        if (i == 0) sb.append("| ").append(divider.joinToString(" | ")).append(" |\n")
    }
    return sb.toString()
}

/**
 * 字符串的「单位宽度」：一个半角字符 = 1，中日韩全角 = 2。
 *
 * 用来算表格列宽（等宽字体下这是唯一稳妥的口径）。判据取常见的宽字符区段
 * （CJK 汉字、假名、谚文、全角标点），够用；算得略偏也只影响补几个空格，
 * 不会破坏「各列同宽」这个性质（因为同一列的所有行补的是同一个目标宽度）。
 */
fun unitsOf(s: String): Int {
    var w = 0
    s.forEach { c ->
        val code = c.code
        val wide = code in 0x1100..0x115F || code in 0x2E80..0xA4CF ||
            code in 0xAC00..0xD7A3 || code in 0xF900..0xFAFF ||
            code in 0xFE30..0xFE6F || code in 0xFF00..0xFF60 ||
            code in 0xFFE0..0xFFE6 || code >= 0x20000
        w += if (wide) 2 else 1
    }
    return w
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
