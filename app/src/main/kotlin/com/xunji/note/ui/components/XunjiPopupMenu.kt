package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 贴按钮弹出的浮层菜单（编辑器右上角那颗「更多」用它）。
 *
 * ## 位置怎么算（这一段别删，2026-12-20 踩过一次）
 * 由调用方把**锚点按钮的窗口矩形**量好传进来（`onGloballyPositioned { it.boundsInWindow() }`），
 * 这里用 [PopupPositionProvider] 自己算：右端与锚点右端对齐、纵向从锚点下方 [gap] 处开始。
 *
 * **为什么不能用 `Popup(alignment = TopEnd)`**：实测过（2026-12-20 截图量像素 + 反编译核对），
 * androidx 的 [androidx.compose.ui.window.AlignmentOffsetPositionProvider] 算的是
 * `锚点左上 + align(0, 锚点尺寸) − align(0, 弹层尺寸) + offset`，
 * 而实机喂给它的锚点矩形是「位置在按钮左上、尺寸为 0」——
 * 于是 `align(0, 锚点尺寸)` 恒为 0，向右对齐退化成**贴在锚点左边缘**，
 * 菜单整整偏左一个按钮宽（量出来卡片右边界正好落在 ⋮ 按钮左边界上）。
 * 用自己量出来的矩形就不依赖这套内部语义了，位置可预期、可复算。
 *
 * **为什么不用 miuix 的 OverlayListPopup**：它按「占位 Spacer 的父布局 + 宿主窗口原点」换算，
 * 同样偏左；而且渲染在根 Scaffold 的独立层、入场还跑一遍 squircle 裁切动画，在编辑器上会顿。
 *
 * ## 用法
 * ```kotlin
 * var anchor by remember { mutableStateOf<IntRect?>(null) }
 * Box(Modifier.onGloballyPositioned { anchor = it.boundsInWindow() }) {
 *     IconButton(onClick = { menu = true }) { ... }
 *     XunjiPopupMenu(show = menu, anchorRect = anchor, onDismissRequest = { menu = false }) { ... }
 * }
 * ```
 * ⚠️ 菜单必须和按钮同处一个 Box —— 那个 Box 就是被量的锚点。
 */
@Composable
fun XunjiPopupMenu(
    show: Boolean,
    /** 锚点（把按钮包住的那层 Box）在窗口里的矩形；还没量到就传 null（菜单不显示）。 */
    anchorRect: IntRect?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 卡片宽度（固定，不再按内容自适应）。
     *
     * 168dp 是照实测量的：菜单里最长的标签（6 个汉字，如「移动到文件夹」）
     * 正文只到 150.8dp（含图标与内距），原来 200dp 右边空着 49dp，用户反馈「太宽了」。
     */
    width: Dp = 168.dp,
    /** 最大高度：超了内部可拖（**不画滚动条**）。 */
    maxHeight: Dp = 460.dp,
    /** 离锚点按钮底部的间距。 */
    gap: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show || anchorRect == null) return
    val density = LocalDensity.current

    val provider = remember(anchorRect, gap, density) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // 锚点矩形自己量（不用形参 anchorBounds：实机给到的那个矩形尺寸为 0，见类注释）
                val gapPx = with(density) { gap.roundToPx() }
                val x = anchorRect.right - popupContentSize.width
                val y = anchorRect.bottom + gapPx
                // 夹进窗口：别让菜单出屏（右边不下就往左收，下边不下就往上收）
                val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                return IntOffset(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
            }
        }
    }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        // focusable：点卡片外面收起、按返回键收起，都靠它
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = modifier
                // 先裁形 + 铺底 + 描边（这属于「固定的卡片」，不跟着内容滚）
                .clip(RoundedCornerShape(20.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                // 和主页菜单、主底栏同一套「不投影、只描边」：卡片与笔记卡片同为纯白，
                // 没有这圈边会跟下面的白卡连成一片
                .border(1.dp, solidBarStroke(), RoundedCornerShape(20.dp))
                .width(width)
                .heightIn(max = maxHeight)
                // ⚠️ 最朴素的 verticalScroll，**不挂 verticalScrollBar** ——
                // 用户明确要求「下滑条去掉」。内容超高时仍然能拖，只是不画那条灰条。
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            content = content,
        )
    }
}

/**
 * 浮层菜单里的一行：图标 + 文字（+ 小字）。
 *
 * 与主页那颗「视图与排序」菜单的行同一套口径（图标 22dp、行内距 16/12dp、
 * 小字受「隐藏小字提示」开关管）。
 *
 * @param danger 危险操作（删除类）→ 图标与文字标红。
 */
@Composable
fun XunjiMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
    danger: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    val ink = if (danger) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = ink,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = ink,
            )
            // 小字（副标题，如「已有 2 段录音」）受「隐藏小字提示」开关管
            if (!summary.isNullOrBlank() && !LocalSmallTextPolicy.current.hides(SMALL_TEXT_MENU)) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (danger) {
                        ink.copy(alpha = 0.8f)
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
            }
        }
    }
}
