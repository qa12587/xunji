package com.xunji.note.ui.components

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
}

/**
 * 给任意一条浮起的栏铺「和主底栏一模一样」的表面：
 * 材质档 → [XunjiMaterial.barFill] / [XunjiMaterial.barTone]，再补一圈发丝描边
 * （主底栏悬浮态就是这么做的）。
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
    return this
        .xunjiGlass(
            level = LocalXunjiMaterialLevel.current,
            shape = shape,
            cornerRadius = corner,
            fallbackColor = solidContainerColor(dark),
            backdrop = backdrop,
            fill = XunjiMaterial.barFill,
            tone = XunjiMaterial.barTone,
        )
        .edgeStroke(shape = shape, stroke = barEdgeStroke(dark))
}

/** 无材质档下的兜底底色（跟主底栏同一份）。 */
@Composable
fun xunjiBarFallbackColor(): Color {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return solidContainerColor(dark)
}
