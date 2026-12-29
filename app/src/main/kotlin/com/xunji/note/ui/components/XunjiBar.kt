package com.xunji.note.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.xunjiGlass
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底栏尺寸 / 材质的**唯一出处**。
 *
 * 之前每条栏各写各的：主底栏 60dp、多选栏 60dp/圆角 30、编辑器工具栏 56dp、
 * 划词浮层 56dp、查找条圆角 18 —— 同一处上下交替出现的两条栏尺寸不一样，
 * 看着就是"一跳一跳"的。现在全部读这里：
 *  · [height]   条形高度（跟主底栏一致）
 *  · [corner]   悬浮态圆角（主底栏悬浮态用的就是它）
 *  · [sliderHeight] 液态档滑块的高度
 *
 * 以后改底栏尺寸只改这一处，所有栏跟着走。
 */
object XunjiBar {
    val height = 60.dp
    val corner = 28.dp
    val sliderHeight = 52.dp

    /**
     * 划词浮层（选中文字后浮出来那排）**单独小一号**。
     *
     * 为什么破例：它飘在正文上方，几颗按钮横着排开 —— 按主底栏口径（60dp 高、每颗 40dp）做出来
     * 宽到占屏 94%（实测 370dp / 屏 393.8dp），压在正文上太笨重（用户反馈「这个框有点大」）。
     * 按钮也一并收窄（见 [selectionButtonWidth]），字缩小半档。
     *
     * 高度不再和主底栏一致 → 贴底档与编辑器工具栏交替时会有 12dp 的高度差，
     * 这是**有意**的：浮层是「临时浮出」的，比常驻工具栏小一号更符合层级。
     */
    val selectionHeight = 46.dp
    val selectionCorner = 22.dp
    val selectionButtonWidth = 32.dp
}

/**
 * 给任意一条浮起的栏铺「和主底栏一模一样」的表面：
 * 材质档 → [XunjiMaterial.barFill] / [XunjiMaterial.barTone]，再补一圈发丝描边
 * （主底栏悬浮态就是这么做的）。
 *
 * ⚠️ 描边必须**跟着材质档走**（2026-12-21 用户指出「圈中的地方材质都随底栏」）：
 *   主底栏在有材质时用玻璃渐变边（[barEdgeStroke]），无材质 / 降级时用实心细描边
 *   （[solidBarStroke]）。这里以前**无条件**用玻璃渐变边，于是无材质档下
 *   编辑器底栏 / 弹层菜单跟主底栏并排一放就看得出两套观感。
 *   现在两边完全同一个口径：同一个 fill / tone / backdrop 修，同一套描边。
 *
 * 各条栏只管调用它，不要自己传 fill / tone / fallbackColor —— 那样迟早又跑偏。
 */
@Composable
fun Modifier.xunjiBarSurface(
    backdrop: LayerBackdrop?,
    corner: Dp = XunjiBar.corner,
): Modifier {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(corner)
    val level = LocalXunjiMaterialLevel.current
    // 绘制期 lambda 里不能读 CompositionLocal，这里先算好
    val glassOn = XunjiMaterial.enabled(level) && backdrop != null
    var m = this
        .xunjiGlass(
            level = level,
            shape = shape,
            cornerRadius = corner,
            fallbackColor = solidContainerColor(dark),
            backdrop = backdrop,
            fill = XunjiMaterial.barFill,
            tone = XunjiMaterial.barTone,
        )
    m = if (glassOn) {
        m.edgeStroke(shape = shape, stroke = barEdgeStroke(dark))
    } else {
        m.border(1.dp, solidBarStroke(), shape)
    }
    return m
}

/** 无材质档下的兜底底色（跟主底栏同一份）。 */
