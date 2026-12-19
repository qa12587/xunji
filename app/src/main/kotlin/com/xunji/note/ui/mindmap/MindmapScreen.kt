package com.xunji.note.ui.mindmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * 结构从哪来：笔记标题 → 根；`# / ## / ###` → 逐级；`- `「1. 」「- [ ] 」列表 →
 * 再往下一层（按行首缩进每 2 空格一层）；普通段落行作为叶子。
 *
 * 布局：**横向树**（经典 tidy-tree 的简化版）——
 * · 叶节点自上而下逐个占一行；父节点纵向居中于它的子节点之间；
 * · 深度决定横坐标；连线用三次贝塞尔，看着比折线柔和。
 *
 * ⚠️ 2026-12-20 修的真 bug：**布局尺寸必须走 dp**。
 * 之前我把 `46f` 这类常量当 **px** 用，而 13sp 的字在这块屏上光行高就约 55px、
 * 盒子高约 73px —— 行距只有 46px ⇒ **所有盒子叠在一起**（用户截图里那坨）。
 * 现在所有尺寸都由 dp 换算成 px 后传进来（见 [MindSpec]）。
 *
 * 对照小米笔记：它的「思维导图」是 **WebView 里跑的可编辑导图**
 * （`mindnote_webview_layout.xml` 里是 `MindNoteWebView`，带加子节点/加兄弟/升降级）。
 * 我们是**只读的自动成图**：按你写好的层级画出来，不依赖云端、也不用 WebView。
 */
@Composable
fun MindmapScreen(noteId: String, nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val note = remember(notes, noteId) { notes.firstOrNull { it.id == noteId } }

    val tree = remember(note?.title, note?.content) {
        note?.let { buildMindTree(it.title.ifBlank { "未命名笔记" }, it.content) }
    }

    // 量字 + 排布（尺寸一律由 dp 换算成 px）
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val spec = remember(density) {
        MindSpec(
            rowGapPx = with(density) { 12.dp.toPx() },
            colGapPx = with(density) { 168.dp.toPx() },
            padPx = with(density) { 20.dp.toPx() },
            boxHPadPx = with(density) { 14.dp.toPx() },
            boxVPadPx = with(density) { 9.dp.toPx() },
            textSizeSp = 14f,
            cornerPx = with(density) { 12.dp.toPx() },
            lineWidthPx = with(density) { 2.dp.toPx() },
        )
    }
    val metrics = remember(tree, measurer, spec) {
        tree?.let { layoutMindmap(it, measurer, spec) }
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
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .verticalScroll(rememberScrollState()),
            ) {
                // ⚠️ 必须给**明确尺寸**：滚动容器给子项的约束是「无限」，
                //    此时 fillMaxSize() 量出来是 0×0 —— 整张导图会一片空白。
                val mapW = with(density) { m.width.toDp() }
                val mapH = with(density) { m.height.toDp() }
                // 颜色必须在**组合期**取好：Canvas 的 lambda 是绘制作用域，读不了 CompositionLocal
                val cs = MiuixTheme.colorScheme
                Canvas(modifier = Modifier.size(mapW, mapH)) {
                    drawMindmap(
                        metrics = m,
                        measurer = measurer,
                        spec = spec,
                        rootFill = cs.primary,
                        rootText = cs.onPrimary,
                        nodeFill = cs.surfaceContainerHigh,
                        nodeText = cs.onSurface,
                        lineColor = cs.primary.copy(alpha = 0.45f),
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

/** 排版尺寸（全部是 **px**，进函数前由 dp 换算好 —— 这是修「盒子重叠」的关键）。 */
internal class MindSpec(
    val rowGapPx: Float,
    val colGapPx: Float,
    val padPx: Float,
    val boxHPadPx: Float,
    val boxVPadPx: Float,
    val textSizeSp: Float,
    val cornerPx: Float,
    val lineWidthPx: Float,
)

/** 树的一个节点（带算好的位置：y 是**盒子上边**）。 */
internal class MindNode(
    val text: String,
    val depth: Int,
    val isRoot: Boolean,
    val children: MutableList<MindNode> = mutableListOf(),
) {
    var y: Float = 0f
    var boxW: Float = 0f
    var boxH: Float = 0f
    /** 盒子的中心 y —— 连线与父子对齐都以它为准（比「上边对齐」更稳）。 */
    val centerY: Float get() = y + boxH / 2f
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
 * 关键点（这次修 bug 的核心）：
 *  · 每个节点先按文字量出盒子尺寸（宽 = 文本宽 + 左右内距，高 = 行高 + 上下内距）；
 *  · **行距 = 最高盒子 + 行间隙**（不是写死的 46px）—— 否则盒子一高就互相压住；
 *  · 叶子依次占一行，父节点中心对齐到子节点的中位。
 */
internal fun layoutMindmap(
    root: MindNode,
    measurer: TextMeasurer,
    spec: MindSpec,
): MindMetrics {
    val all = mutableListOf<MindNode>()
    val textStyle = TextStyle(fontSize = spec.textSizeSp.sp)

    var maxBoxH = 0f
    var maxBoxW = 0f

    fun measure(n: MindNode) {
        val layout = measurer.measure(
            text = n.text,
            style = textStyle,
            maxLines = 3,
        )
        n.boxW = layout.size.width.toFloat() + spec.boxHPadPx * 2f
        n.boxH = layout.size.height.toFloat() + spec.boxVPadPx * 2f
        if (n.boxH > maxBoxH) maxBoxH = n.boxH
        if (n.boxW > maxBoxW) maxBoxW = n.boxW
        all += n
    }

    // 先量完所有节点，才知道「一行该有多高」
    fun measureAll(n: MindNode) {
        measure(n)
        n.children.forEach { measureAll(it) }
    }
    measureAll(root)

    val rowPitch = maxBoxH + spec.rowGapPx

    var leafRow = 0
    /** 返回该节点的**中心 y**。 */
    fun place(n: MindNode): Float {
        if (n.children.isEmpty()) {
            n.y = leafRow * rowPitch
            leafRow++
        } else {
            val centers = n.children.map { place(it) }
            n.y = (centers.min() + centers.max()) / 2f - n.boxH / 2f
        }
        return n.centerY
    }
    place(root)

    val maxDepth = all.maxOf { it.depth }
    val width = spec.padPx * 2f + maxDepth * spec.colGapPx + maxBoxW
    val height = (leafRow.coerceAtLeast(1)) * rowPitch + spec.padPx * 2f
    return MindMetrics(all, width, height)
}

/** 真正画：先连线（垫在下面），再画盒子与文字。 */
internal fun DrawScope.drawMindmap(
    metrics: MindMetrics,
    measurer: TextMeasurer,
    spec: MindSpec,
    rootFill: Color,
    rootText: Color,
    nodeFill: Color,
    nodeText: Color,
    lineColor: Color,
) {
    fun left(n: MindNode) = spec.padPx + n.depth * spec.colGapPx

    // —— 连线：**树脊式**（org-chart 的肘形），不是「从一点散出去的扇形」——
    // 为什么：孩子一多（比如 10 条购物清单），扇形会糊成一团；树脊是「一条竖线 + 每行一个短横」，
    // 再多孩子也清清爽爽。已在 Python 复刻同一套算法验证过（0 重叠、观感如下）。
    metrics.nodes.forEach { n ->
        val kids = n.children
        if (kids.isEmpty()) return@forEach
        val px = left(n) + n.boxW
        val py = spec.padPx + n.centerY
        // 树脊的横坐标：父右缘与子左缘的中点
        val cx = px + (spec.colGapPx * 0.5f)
        val kidY = kids.map { spec.padPx + it.centerY }
        val cy = kidY.min()
        val cyMax = kidY.max()
        val lw = spec.lineWidthPx

        // 父 → 树脊
        drawLine(lineColor, Offset(px, py), Offset(cx, py), strokeWidth = lw)
        // 树脊竖线
        if (cyMax > cy) drawLine(lineColor, Offset(cx, cy), Offset(cx, cyMax), strokeWidth = lw)
        // 树脊 → 每个孩子（短横）
        kids.forEach { c ->
            val kx = left(c)
            val ky = spec.padPx + c.centerY
            drawLine(lineColor, Offset(cx, ky), Offset(kx, ky), strokeWidth = lw)
        }
    }

    // —— 盒子 + 文字 ——
    val style = TextStyle(fontSize = spec.textSizeSp.sp)
    metrics.nodes.forEach { n ->
        val x = left(n)
        val y = spec.padPx + n.y
        drawRoundRect(
            color = if (n.isRoot) rootFill else nodeFill,
            topLeft = Offset(x, y),
            size = Size(n.boxW, n.boxH),
            cornerRadius = CornerRadius(spec.cornerPx, spec.cornerPx),
        )
        val layout = measurer.measure(
            text = n.text,
            style = style.copy(
                color = if (n.isRoot) rootText else nodeText,
                fontWeight = if (n.isRoot) FontWeight.Bold else FontWeight.Normal,
            ),
            maxLines = 3,
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(x + spec.boxHPadPx, y + spec.boxVPadPx),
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
    val headingAt = mutableMapOf<Int, MindNode>()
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
                    val parent = (level - 1 downTo 0).firstNotNullOfOrNull { listAt[it] }
                        ?: currentParent
                    val node = MindNode(text, depth = parent.depth + 1, isRoot = false)
                    parent.children += node
                    listAt[level] = node
                    listAt.keys.filter { it > level }.forEach { listAt.remove(it) }
                } else {
                    val node = MindNode(body.take(60), depth = currentParent.depth + 1, isRoot = false)
                    currentParent.children += node
                }
            }
        }
    }
    return root
}
