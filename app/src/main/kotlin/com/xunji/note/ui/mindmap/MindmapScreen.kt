package com.xunji.note.ui.mindmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.nav.Navigator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 思维导图：把一条笔记的**结构**画成一张图。
 *
 * 结构从哪来：标题 → 一级；`# / ## / ###` → 逐级；`- `「1. 」「- [ ] 」列表 → 再往下一层
 * （按行首缩进数决定嵌套深度）；普通段落行作为叶子。
 *
 * 布局：**横向树**。每片叶子占一行，父节点纵向居中于它的子节点之间（经典 tidy-tree 简化版），
 * 深度决定横坐标。连线用一条三次贝塞尔，看着比折线柔和。
 *
 * 对照小米笔记：它的「思维导图」是 AI 生成的（`chip_instruction_mindmap`
 * 「把这篇笔记整理成思维导图」）。我们**不依赖云端** —— 直接按你写好的标题/列表层级来画，
 * 所以你写笔记时用 `#` 和 `-` 就已经在养这棵树了。
 */
@Composable
fun MindmapScreen(noteId: String, nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val note = remember(notes, noteId) { notes.firstOrNull { it.id == noteId } }

    val tree = remember(note?.title, note?.content) {
        note?.let { buildMindTree(it.title.ifBlank { "未命名笔记" }, it.content) }
    }

    // 画布尺寸（先量字，再算整张图要多宽多高）
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val metrics = remember(tree, measurer) {
        tree?.let { layoutMindmap(it, measurer) }
    }

    XunjiPage(
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(enabled = true, progress = { 0f }) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "思维导图",
                    subtitle = note?.title?.ifBlank { "未命名笔记" } ?: "未命名笔记",
                    navigationIcon = {
                        IconButton(
                            onClick = { nav.pop() },
                            backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                        ) {
                            Icon(MiuixIcons.Symbol.Back.toImageVector(), contentDescription = "返回")
                        }
                    },
                )
            }
        },
    ) { padding ->
        val m = metrics
        if (note == null || m == null || m.nodes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                EmptyHint("这条笔记还没有可成图的结构", emoji = "\uD83E\uDDE0")
            }
            return@XunjiPage
        }

        AppLog.debug("导图", "渲染 ${m.nodes.size} 个节点")
        Column(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .verticalScroll(rememberScrollState()),
            ) {
                val accent = MiuixTheme.colorScheme.primary
                val rootColor = MiuixTheme.colorScheme.surfaceContainerHigh
                val nodeColor = MiuixTheme.colorScheme.surfaceContainer
                val onColor = MiuixTheme.colorScheme.onSurface
                val lineColor = accent.copy(alpha = 0.45f)
                val boxPad = MIND_PAD_PX

                // ⚠️ 必须给**明确的尺寸**：滚动容器给子项的约束是「无限」，
                //    此时 fillMaxSize() 量出来是 0×0 —— 整张导图会一片空白（已踩）。
                val mapW = with(density) { m.width.toDp() }
                val mapH = with(density) { m.height.toDp() }
                Canvas(modifier = Modifier.size(mapW, mapH)) {
                    // 坐标由 metrics 决定，画布尺寸就是整张图的大小
                    drawMindmap(
                        metrics = m,
                        measurer = measurer,
                        padPx = boxPad,
                        rootColor = rootColor,
                        nodeColor = nodeColor,
                        lineColor = lineColor,
                        onColor = onColor,
                        accent = accent,
                    )
                }
            }
            Text(
                text = "按标题（# / ## / ###）与列表层级生成 · ${m.nodes.size} 个节点",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** 树的一个节点（带算好的位置）。 */
internal class MindNode(
    val text: String,
    val depth: Int,
    val isRoot: Boolean,
    val children: MutableList<MindNode> = mutableListOf(),
) {
    var y: Float = 0f
    var boxW: Float = 0f
    var boxH: Float = 0f
}

/** 排版结果：所有节点 + 整张图的宽高。 */
internal class MindMetrics(
    val nodes: List<MindNode>,
    val width: Float,
    val height: Float,
)

/**
 * 量字 + 定位。
 *
 *  · 每个节点先按文字量出方框尺寸（最长一行算宽，行数算高）；
 *  · 深度 × [colPx] 决定横坐标；
 *  · 纵向：叶子依次占一行，父节点取子节点的中位。
 */
/** 相邻两层的横向间距（画与量共用一处，免得对不上）。 */
internal const val MIND_COL_PX = 190f

/** 相邻两层的纵向间距。 */
internal const val MIND_ROW_PX = 46f

/** 图的四周留白（画与量共用，必须与 drawMindmap 的 padPx 一致）。 */
internal const val MIND_PAD_PX = 34f

internal fun layoutMindmap(
    root: MindNode,
    measurer: TextMeasurer,
    rowPx: Float = MIND_ROW_PX,
    colPx: Float = MIND_COL_PX,
    padPx: Float = MIND_PAD_PX,
): MindMetrics {
    val all = mutableListOf<MindNode>()
    val style = TextStyle(fontSize = 13.sp, color = Color.Black)
    val maxTextWidthPx = 240f

    fun measure(n: MindNode) {
        val layout = measurer.measure(n.text, style, maxLines = 3)
        n.boxW = (layout.size.width.coerceAtMost(maxTextWidthPx.toInt()) + 28).toFloat()
        n.boxH = layout.size.height + 18f
        all += n
    }

    var leafRow = 0
    fun place(n: MindNode): Float {
        measure(n)
        if (n.children.isEmpty()) {
            n.y = leafRow * rowPx
            leafRow++
            return n.y
        }
        val ys = n.children.map { place(it) }
        n.y = (ys.min() + ys.max()) / 2f
        return n.y
    }
    place(root)

    val maxDepth = all.maxOf { it.depth }
    // 宽度 = 两侧留白 + 最深层的最左 + 最宽的节点（宁可多留，别把右边裁掉）
    val widest = all.maxOf { it.boxW }
    val width = padPx * 2f + maxDepth * colPx + widest
    val height = (leafRow.coerceAtLeast(1)) * rowPx + 60f
    return MindMetrics(all, width, height)
}

/** 真正画：先连线（在下面），再画方框与文字。 */
internal fun DrawScope.drawMindmap(
    metrics: MindMetrics,
    measurer: TextMeasurer,
    padPx: Float,
    rootColor: Color,
    nodeColor: Color,
    lineColor: Color,
    onColor: Color,
    accent: Color,
) {
    fun left(n: MindNode) = padPx + n.depth * MIND_COL_PX
    fun centerY(n: MindNode) = padPx + n.y + n.boxH / 2f

    // 连线：父右中 → 子左中，三次贝塞尔
    metrics.nodes.forEach { n ->
        n.children.forEach { c ->
            val x1 = left(n) + n.boxW
            val y1 = centerY(n)
            val x2 = left(c)
            val y2 = centerY(c)
            val dx = (x2 - x1).coerceAtLeast(30f) * 0.55f
            val path = Path().apply {
                moveTo(x1, y1)
                cubicTo(x1 + dx, y1, x2 - dx, y2, x2, y2)
            }
            drawPath(path, color = lineColor, style = Stroke(width = 2.4f))
        }
    }
    // 方框 + 文字
    metrics.nodes.forEach { n ->
        val x = left(n)
        val y = padPx + n.y
        drawRoundRect(
            color = if (n.isRoot) rootColor else nodeColor,
            topLeft = Offset(x, y),
            size = Size(n.boxW, n.boxH),
            cornerRadius = CornerRadius(14f, 14f),
        )
        if (n.isRoot) {
            drawRoundRect(
                color = accent,
                topLeft = Offset(x, y),
                size = Size(n.boxW, n.boxH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 2.4f),
            )
        }
        val layout = measurer.measure(
            text = n.text,
            style = TextStyle(
                fontSize = 13.sp,
                color = onColor,
                fontWeight = if (n.isRoot) FontWeight.Bold else FontWeight.Normal,
            ),
            maxLines = 3,
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(x + 14f, y + 9f),
        )
    }
}

/**
 * 把一条笔记解析成树。
 *
 * 规则（尽量贴合「写笔记时顺手就成树」）：
 *  · 笔记标题 = 根；
 *  · `# ~ ######` 标题按级别挂到最近的更高级别标题下（没有更高级就挂根）；
 *  · `- `「* 」「+ 」「1. 」「- [ ] 」列表按**行首缩进**（每 2 空格一层）嵌套；
 *  · 其它非空行作为叶子（长段落截前 60 字，免得方框里塞一整段）。
 */
internal fun buildMindTree(title: String, content: String): MindNode {
    val root = MindNode(title, depth = 0, isRoot = true)
    // 各级标题最近一次出现的节点：level -> node
    val headingAt = mutableMapOf<Int, MindNode>()
    // 列表：缩进深度 -> 节点
    val listAt = mutableMapOf<Int, MindNode>()

    var currentParent: MindNode = root

    content.lineSequence().forEach { raw ->
        if (raw.isBlank()) return@forEach
        val hashes = raw.takeWhile { it == '#' }.length
        when {
            hashes in 1..6 && raw.length > hashes && raw[hashes] == ' ' -> {
                val text = raw.substring(hashes + 1).trim()
                if (text.isEmpty()) return@forEach
                val parent = (hashes - 1 downTo 1).firstNotNullOfOrNull { headingAt[it] } ?: root
                val node = MindNode(text, depth = parent.depth + 1, isRoot = false)
                parent.children += node
                headingAt[hashes] = node
                // 更深的旧标题失效
                headingAt.keys.filter { it > hashes }.forEach { headingAt.remove(it) }
                listAt.clear()
                currentParent = node
            }

            else -> {
                val indent = raw.takeWhile { it == ' ' || it == '\t' }
                    .sumOf { if (it == '\t') 2 else 1 }
                val body = raw.trim()
                val isList = body.startsWith("- ") || body.startsWith("* ") ||
                    body.startsWith("+ ") || Regex("^\\d+[.、] ").containsMatchIn(body)
                if (isList) {
                    val text = body
                        .removePrefix("- ").removePrefix("* ").removePrefix("+ ")
                        .replace(Regex("^\\d+[.、] "), "")
                        .removePrefix("[ ] ").removePrefix("[x] ").removePrefix("[X] ")
                        .trim()
                    if (text.isEmpty()) return@forEach
                    val level = indent / 2
                    // 上一层的列表项当父；没有就挂当前标题
                    val parent = (level - 1 downTo 0).firstNotNullOfOrNull { listAt[it] }
                        ?: currentParent
                    val node = MindNode(text, depth = parent.depth + 1, isRoot = false)
                    parent.children += node
                    listAt[level] = node
                    listAt.keys.filter { it > level }.forEach { listAt.remove(it) }
                } else {
                    val text = body.take(60)
                    val node = MindNode(text, depth = currentParent.depth + 1, isRoot = false)
                    currentParent.children += node
                }
            }
        }
    }
    return root
}
