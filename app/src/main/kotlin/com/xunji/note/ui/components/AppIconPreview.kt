package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector

/** 一条矢量路径（填充或描边）。 */
private class PathSpec(
    val data: String,
    val color: Color,
    val evenOdd: Boolean = false,
    val strokeWidth: Float? = null,
)

/**
 * 图标前景矢量（代码里画，不读资源）。
 *
 * 为什么不读资源：`painterResource(id = R.drawable.xxx)` 在 release 构建里曾把 id 变成 0，
 * 直接抛 `Resources$NotFoundException: Resource ID #0x0`（踩过这个坑）。代码内置矢量
 * 既没有这个风险，也永远是矢量清晰度。
 *
 * 琥珀橙那套是照小米笔记原版矢量转写的（坐标已缩放到自适应图标安全区），
 * 生成脚本见 tools/icon/gen_amber_icon.py。
 */
object XunjiIconVectors {

    /** 经典蓝：四条淡线 + 白笔（旧版设计）。 */
    val Blue: ImageVector by lazy {
        build("XunjiIconBlue") {
            listOf(35f to 56.6f, 47f to 56.6f, 59f to 56.6f, 71f to 40.3f).forEach { (y, len) ->
                addSpec(
                    PathSpec(
                        data = "M25.7,$y L${25.7f + len},$y",
                        color = Color.White.copy(alpha = 0x29 / 255f),
                        strokeWidth = 3.6f,
                    ),
                )
            }
            addSpecs(BLUE_PEN)
        }
    }

    /**
     * 琥珀橙：与 [Blue] 同一套几何（4 条淡线 + 42° 斜放的细笔，笔身 / 笔尖分界 / 三角笔尖），
     * 只换配色。别再把笔画粗 —— 桌面上图标只有 50~60px，粗了就成一条斜杠。
     */
    val Amber: ImageVector by lazy {
        build("XunjiIconAmber") {
            listOf(35f to 72f, 47f to 72f, 59f to 72f, 71f to 58f).forEach { (y, x2) ->
                addSpec(
                    PathSpec(
                        data = "M25.7,$y L$x2,$y",
                        color = Color(0x29FFFFFF),
                        strokeWidth = 3.6f,
                    ),
                )
            }
            addSpecs(AMBER_PEN)
        }
    }


    private val BLUE_PEN: List<PathSpec> by lazy {
        fun quad(l: Float, t: Float, r: Float, b: Float) =
            "M${rot(l, t)} L${rot(r, t)} L${rot(r, b)} L${rot(l, b)} Z"

        fun tri(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
            "M${rot(a, b)} L${rot(c, d)} L${rot(e, f)} Z"

        listOf(
            PathSpec(quad(49.5f, 28f, 58.5f, 67f), Color.White),
            PathSpec(quad(49.5f, 67f, 58.5f, 70.5f), Color(0xFFDDE8FA)),
            PathSpec(tri(49.5f, 70.5f, 58.5f, 70.5f, 54f, 83f), Color.White),
        )
    }

    /** 琥珀版的笔：几何与 [BLUE_PEN] 完全一致，只是笔身换成奶油色、笔尖保持白色。 */
    private val AMBER_PEN: List<PathSpec> by lazy {
        fun quad(l: Float, t: Float, r: Float, b: Float) =
            "M${rot(l, t)} L${rot(r, t)} L${rot(r, b)} L${rot(l, b)} Z"

        fun tri(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
            "M${rot(a, b)} L${rot(c, d)} L${rot(e, f)} Z"

        listOf(
            PathSpec(quad(49.5f, 28f, 58.5f, 67f), Color(0xFFFFF7EC)),
            PathSpec(quad(49.5f, 67f, 58.5f, 70.5f), Color(0xFFFFE8CE)),
            PathSpec(tri(49.5f, 70.5f, 58.5f, 70.5f, 54f, 83f), Color.White),
        )
    }



    private fun ImageVector.Builder.addSpecs(specs: List<PathSpec>) {
        specs.forEach { spec -> addSpec(spec) }
    }

    private fun ImageVector.Builder.addSpec(spec: PathSpec) {
        val nodes = PathParser().parsePathString(spec.data).toNodes()
        addPath(
            pathData = nodes,
            pathFillType = if (spec.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (spec.strokeWidth == null) SolidColor(spec.color) else null,
            stroke = spec.strokeWidth?.let { SolidColor(spec.color) },
            strokeLineWidth = spec.strokeWidth ?: 0f,
            strokeLineCap = StrokeCap.Round,
        )
    }

    private fun build(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 108.dp,
        defaultHeight = 108.dp,
        viewportWidth = 108f,
        viewportHeight = 108f,
    ).apply(block).build()

    /** 绕图标中心 (54, 54) 旋转 42°，返回 "x,y" 文本。 */
    private fun rot(x: Float, y: Float): String {
        val a = Math.toRadians(42.0)
        val dx = (x - 54f).toDouble()
        val dy = (y - 54f).toDouble()
        return "%.2f,%.2f".format(
            dx * Math.cos(a) - dy * Math.sin(a) + 54.0,
            dx * Math.sin(a) + dy * Math.cos(a) + 54.0,
        )
    }
}

/** 两套图标的底色（与 launcher 那两份 drawable 一致）。 */
object AppIconBrushes {
    val Blue = Brush.linearGradient(listOf(Color(0xFF7AB2FF), Color(0xFF2C63DE)))

    /** 参考图实测底色：纯 #FFB349，右下角一团径向暗影（预览里用线性近似）。 */
    val Amber = Brush.linearGradient(listOf(Color(0xFFFFC55C), Color(0xFFFFA132)))
}

/** 图标预览：圆角方块（底色）+ 居中叠一层前景矢量；选中描主题色边。 */
@Composable
fun AppIconPreview(
    label: String,
    background: Brush,
    foreground: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val accent = MiuixTheme.colorScheme.primary
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(background)
                .then(if (selected) Modifier.border(2.5.dp, accent, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = foreground,
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
                tint = Color.Unspecified,
            )
        }
        if (showLabel) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MiuixTheme.textStyles.main,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceSecondary,
            )
        }
    }
}

/**
 * 图标样式的**横排**条目：左边一颗小图标，中间名称，右边选中打勾。
 *
 * 为什么是横的：竖排大卡片一行只能放两个，以后图标变多就放不下了；
 * 横排一行一个，加多少都只是往下长，也和多选操作栏那些列表长得一致。
 */
@Composable
fun AppIconListRow(
    label: String,
    background: Brush,
    foreground: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MiuixTheme.colorScheme.primary
    // 图标圆角约 24%（和桌面上的实际观感一致）
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(shape)
                .background(background)
                .then(if (selected) Modifier.border(2.dp, accent, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = foreground,
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
                tint = Color.Unspecified,
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.main,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = "当前使用",
                modifier = Modifier.size(20.dp),
                tint = accent,
            )
        }
    }
}
