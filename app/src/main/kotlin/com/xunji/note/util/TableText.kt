package com.xunji.note.util

import kotlin.math.roundToInt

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
 * **整张表都要藏起来**的字符偏移：表格行上的**每一个字符**（不只是 `|`、`---`）。
 *
 * 为什么整行都要藏（2026-12-22 定案）：正文表格的视觉改由代码**画**出来
 * （表头底色、等分格线、单元格文字，见 `drawTableBody`），
 * 原始文字再显示出来就会和画的重叠。
 * 把它们**等长替换成空格**：屏幕上不显示，而文本长度不变 ⇒ `OffsetMapping.Identity`
 * 依旧成立，光标、选区、查找高亮、点表格进编辑器全都不需要偏移映射。
 */
fun tableBlankOffsets(text: String): Set<Int> {
    if (!text.contains('|')) return emptySet()
    val out = mutableSetOf<Int>()
    var p = 0
    while (true) {
        val nl = text.indexOf('\n', p)
        val le = if (nl < 0) text.length else nl
        val line = if (le > p) text.substring(p, le) else ""
        val trimmed = line.trim()
        if (trimmed.length >= 2 && trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2) {
            for (i in p until le) out += i
        }
        if (nl < 0) break
        p = nl + 1
    }
    return out
}

/** 取某一列的 Markdown 对齐（`.left`）—— 给正文那张画出来的表用。 */
fun dividerAligns(line: String): List<TableAlign> =
    if (isDividerLine(line)) alignsOf(line) else emptyList()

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

// ============================================================================
// 像素口径的排表（2026-12-22 定案）——「里面外面一样大」「各列一样宽」的正解
//
// 老办法（按「单位」补空格）为什么不成立：
//   正文是**比例字体**，一个汉字 ≈1em、一个空格 ≈0.26em、一个竖线 ≈0.26em，
//   而 `unitsOf` 把汉字算 2、空格算 1 —— 于是「同样 12 个单位」的两种格子
//   （`列1` + 空格 vs 全空格）在屏幕上差出 20dp 以上：表头那行铺满、下面几行缩成一团。
//   参考实现（cndichengyu/memo-notes 的 TableAttachmentSpan）根本不靠空格：
//   它的表格是**按内容宽度等分列宽真画出来的**。寻记正文是纯文本、表格必须是文字，
//   做不到那一步 —— 但可以换成**按像素**排：先把「一个空格多宽」「这段字多宽」量出来
//   （用同一份 TextStyle），再逐格算该补几个空格，让**每一行的竖线都落在同一组列边界上**。
//
// 要点：
//  · 列边界取**等分**（整表宽 ÷ 列数），竖线落点与目标列边界最多差半个空格宽，
//    而且是「对绝对边界取整」——误差不会一格一格累加；
//  · 整表宽 = 正文可用宽 ⇒ 左右两条边正好压在正文左右边距上（「左右没对齐」一起解决）；
//  · 内容比它那一列还宽的格（塞不下）→ 返回 null，调用方保留原样，不硬排。
// ============================================================================

/** 排表用的**像素口径**，由调用方用正文那份 TextStyle 量出来后传进来。 */
class TablePxMetrics(
    /** 一个空格渲染出来多宽（px）。 */
    val spacePx: Float,
    /** 竖线 `|` 渲染出来多宽（px）。渲染时竖线会被换成空格的话，这里传 [spacePx] 即可。 */
    val pipePx: Float,
    /** 量一段「渲染后」的文本有多宽（px）；全空格的串可以不量（内部直接按空格宽乘）。 */
    val measure: (String) -> Float,
) {
    /** 全空格串的宽度：直接乘，不走 [measure]（文本布局会把行尾空格裁掉，量不准）。 */
    fun widthOfRendered(s: String): Float {
        if (s.isEmpty()) return 0f
        var allSpace = true
        s.forEach { if (it != ' ' && it != '\t') { allSpace = false; return@forEach } }
        return if (allSpace) s.length * spacePx else measure(s)
    }
}

/**
 * 按像素排一张表：每一行的竖线都落在同一组**等分列边界**上，整表宽 = [totalPx]。
 *
 * @param marksHidden 渲染时表格标记（`|`、分隔行的 `-`/`:`）是否被换成了空格
 *   （＝正文开了 Markdown 渲染 / 有链接高亮时那套 [VisualTransformation] 生效）。
 *   它决定「分隔行那一格渲染出来是 `---` 还是三个空格」，量宽度时口径不同。
 * @return 排好的 Markdown 文本；**返回 null ＝ 有格子塞不下它那一列**（调用方别硬排）。
 */
fun renderTablePx(
    cells: List<List<String>>,
    aligns: List<TableAlign>,
    totalPx: Float,
    metrics: TablePxMetrics,
    marksHidden: Boolean,
): String? {
    val cols = (cells.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
    if (totalPx <= 0f || metrics.spacePx <= 0f) return null
    fun esc(s: String) = s.replace("\\", "\\\\").replace("|", "\\|").replace("\n", " ").trim()
    val rows = cells.map { r -> (0 until cols).map { c -> esc(r.getOrElse(c) { "" }) } }
    val body = if (rows.isEmpty()) listOf(List(cols) { "" }) else rows

    /**
     * 固定占位（不算任何单元格内容）：行首 `| `、列间 ` | `、行尾 `|`。
     *
     * ⚠️ 必须扣掉它（2026-12-22 用户指出「列不等宽」后定案）：
     *   以前写成 `(totalPx − 一条竖线) / cols` —— 把列间那组分隔符的宽度漏算了，
     *   于是每列按偏大的列距补白、最后一列被挤成窄列：三列宽窄不一。
     * 本机实数量化（空格 = 竖线 = 33px、目标 1135px、3 列）：
     *   错：colPitch = (1135−33)/3 = 367px ⇒ 各列补白 9/10/10 格 ⇒ **不等宽**
     *   对：cellPitch = (1135−9×33)/3 = 279px ⇒ 各列 8/8/8 格 ⇒ 等宽、整行 1089px
     */
    val fixedPx = (cols + 1).toFloat() * metrics.pipePx +
        (2 * cols - 1).toFloat() * metrics.spacePx
    /** 每列的**单元格宽**（内容 + 补白），不含分隔符。 */
    val cellPitch = (totalPx - fixedPx) / cols
    if (cellPitch <= 0f) return null

    /** 分隔行那一格渲染出来的宽度（`marksHidden` 时是三个空格，否则是 `---` 的字宽）。 */
    fun dividerWidth(c: Int): Float {
        val d = when (aligns.getOrElse(c) { TableAlign.Left }) {
            TableAlign.Left -> "---"
            TableAlign.Center -> ":---:"
            TableAlign.Right -> "---:"
        }
        return if (marksHidden) d.length * metrics.spacePx else metrics.widthOfRendered(d)
    }

    /**
     * 给一行补宽：`content` 返回「第 c 格渲染后的文本」与该格的**实测宽度**。
     *
     * 每列都补到同一个 [cellPitch] ⇒ **各列等宽**（差不超过一个空格的取整量）；
     * 最后一列补到「整表恰好不超出 [totalPx]」，把余量留在行尾 —— 保证不折行。
     */
    fun padRow(content: (Int) -> Pair<String, Float>): List<String>? {
        var cursor = metrics.pipePx + metrics.spacePx      // 第一格内容的起点
        val out = ArrayList<String>(cols)
        for (c in 0 until cols) {
            val (text, w) = content(c)
            if (w > cellPitch) return null                  // 塞不下，别硬排
            // ⚠️ **向下取整**（不是四舍五入）：取整往上就会让整行右端越出目标宽，
            //    而「越出」在正文里等于**折行** —— 折行后网格线按设计不再绘制，
            //    用户看到的就是「列3 掉到第二行、表格像散了」（2026-12-22 定案）。
            // 所有列（**含最后一列**）都补到同一个 cellPitch：
            //   · 各列严格等宽（用户 2026-12-22：「你哪里看出一样宽的？」——之前末列
            //     单独「填满到 total」会多出一格，看着就是最后一列更宽）；
            //   · 整行上限 = 固定占位 + ΣcellPitch = totalPx ⇒ **恒不折行**。
            val n = kotlin.math.floor((cellPitch - w) / metrics.spacePx).toInt().coerceAtLeast(0)
            out += text + " ".repeat(n)
            cursor += w + n * metrics.spacePx + 2f * metrics.spacePx + metrics.pipePx
        }
        return out
    }

    val paddedBody = ArrayList<List<String>>(body.size + 1)
    body.forEach { row ->
        val padded = padRow { c -> row[c].let { it to metrics.widthOfRendered(it) } } ?: return null
        paddedBody += padded
    }
    val divider = padRow { c ->
        val d = when (aligns.getOrElse(c) { TableAlign.Left }) {
            TableAlign.Left -> "---"
            TableAlign.Center -> ":---:"
            TableAlign.Right -> "---:"
        }
        d to dividerWidth(c)
    } ?: return null

    val sb = StringBuilder()
    paddedBody.forEachIndexed { i, row ->
        // ⚠️ 行尾是 `…c2|`（竖线前**不留空格**）：那个空格也要占宽度预算，
        //    去掉它等于把表格右边界再往右推一个空格（33px ≈ 0.8% 屏宽）。
        //    GFM 不要求竖线两侧有空格，我们自己的 splitCells 也会 trim ⇒ 语义不变。
        sb.append("| ").append(row.joinToString(" | ")).append("|\n")
        if (i == 0) sb.append("| ").append(divider.joinToString(" | ")).append("|\n")
    }
    return sb.toString()
}

/**
 * 按像素把全文里的表格重排一遍（只动空格，单元格内容与对齐信息都不变）。
 *
 * 与 [reflowTables] 的区别：宽度用**像素**算，而不是「单位」——
 * 这样每一行的竖线才会落在同一组列边界上（老口径做不到，见文件末尾那段说明）。
 * 某张表塞不下（有格子比它那一列还宽）时**保留原样**，绝不清掉内容。
 */
fun reflowTablesPx(
    text: String,
    totalPx: Float,
    metrics: TablePxMetrics,
    marksHidden: Boolean,
): String {
    if (totalPx <= 0f || metrics.spacePx <= 0f || !text.contains('|')) return text
    // 从后往前替换：前面的区间偏移不受影响
    val blocks = allTableRanges(text)
        .mapNotNull { r -> findTableAt(text, r.first) }
        .sortedByDescending { it.start }
    var out = text
    for (b in blocks) {
        val rendered = renderTablePx(b.cells, b.aligns, totalPx, metrics, marksHidden) ?: continue
        out = out.substring(0, b.start) + rendered.trimEnd('\n') + out.substring(b.end)
    }
    return out
}

/**
 * 把全文表格**清成紧凑 Markdown**（只去掉补白空格，单元格内容与对齐都不动）。
 *
 * 为什么需要它：补宽空格是「表格宽度靠空格凑」那套方案的产物 —— 一个空格 33px，
 * 列宽、列边界、折行全被它牵着走，怎么调都会在某个字体上走偏（2026-12-22 反复验证）。
 * 现在表格改由**等分自绘**呈现（见 EditorScreen.drawTable），文本只需要是合法 Markdown，
 * 于是把历史遗留的补白空格清掉即可 —— 文件更干净，也不再有任何「宽度估算」。
 */
fun compactTables(text: String): String {
    if (!text.contains('|')) return text
    val blocks = allTableRanges(text)
        .mapNotNull { r -> findTableAt(text, r.first) }
        .sortedByDescending { it.start }
    var out = text
    for (b in blocks) {
        // targetUnits = 0：不补宽，只输出紧凑表格
        val rendered = renderTable(b.cells, b.aligns).trimEnd('\n')
        out = out.substring(0, b.start) + rendered + out.substring(b.end)
    }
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
