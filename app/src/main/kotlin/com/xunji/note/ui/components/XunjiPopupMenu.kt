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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 贴按钮弹出的浮层菜单（编辑器右上角那颗「更多」用它）。
 *
 * **为什么不用 miuix 的 OverlayListPopup**（2026-12-20 实测后定的）：
 * 它的定位器读的是「自己那个占位 Spacer 的父布局」，再换算到它自己那个宿主窗口的原点，
 * 实机跑出来整体偏左约 30dp（用户反馈「出现的位置不对」）；
 * 而且它渲染在根 Scaffold 的独立层上，入场还得跑一遍「squircle 裁切 + 弹性」动画，
 * 在编辑器这种已经挂满模糊/玻璃的页面上就会顿（用户反馈「有卡顿感」）。
 *
 * [Popup] 是 Compose 原生的：`alignment` 相对**紧邻的父布局**（就是把按钮包住的那个 Box）
 * 算位置 —— 右上角对齐、再往下推一个按钮高度；没有额外动画层，轻。
 *
 * ⚠️ 用法：**Popup 必须和那颗按钮放进同一个 Box**，那个 Box 才是锚点。
 */
@Composable
fun XunjiPopupMenu(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    /** 卡片最小宽度。 */
    minWidth: Dp = 200.dp,
    /** 卡片最大宽度（本机屏幕约 375~394dp，留出两侧空隙，别顶到边）。 */
    maxWidth: Dp = 300.dp,
    /** 卡片最大高度：超了就内部可拖（**不画滚动条**，见下）。 */
    maxHeight: Dp = 460.dp,
    /** 离锚点按钮底部的间距。 */
    gap: Dp = 6.dp,
    /** 锚点（按钮）的高度，用来把菜单放到它下面。 */
    anchorHeight: Dp = 40.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show) return
    val density = LocalDensity.current

    Popup(
        // TopEnd：菜单的右上角与锚点 Box 的右上角对齐 —— 于是它贴在按钮正下方、右端对齐
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(density) { (anchorHeight + gap).roundToPx() }),
        onDismissRequest = onDismissRequest,
        // focusable：点卡片外面收起、按返回键收起，都靠它
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = modifier
                // 先裁形 + 铺底 + 描边（这三样属于「固定的卡片」，不跟着内容滚）
                .clip(RoundedCornerShape(20.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                // 和主页菜单、主底栏同一套「不投影、只描边」：卡片与笔记卡片同为纯白，
                // 没有这圈边会跟下面的白卡连成一片（用户反馈过「设置下面怎么这么空」）
                .border(1.dp, solidBarStroke(), RoundedCornerShape(20.dp))
                .widthIn(min = minWidth, max = maxWidth)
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
