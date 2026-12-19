package com.xunji.note.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.xunji.note.ui.material.xunjiGlassDialogSurface
import com.xunji.note.ui.material.xunjiGlassSheetSurface
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/**
 * 弹层内容最多占屏幕高度的多少。
 *
 * 取值理由：屏幕高 100% − 拖拽条+标题（约 90dp）− 底部导航条（约 50dp），还要留些余量，
 * 所以取 0.66；小屏（640dp）下内容区约 422dp，仍能显示 8 行左右（其余可滚）。
 */
private const val SHEET_CONTENT_SCREEN_FRACTION = 0.66f

/**
 * 底部弹层 / 对话框的材质版封装。
 *
 * Miuix 的 OverlayBottomSheet 与 OverlayDialog 都有一个 `surface` 槽位（默认是实色卡片），
 * 这里把「应用材质效果」那一档换算成 SoftGlass 玻璃面板塞进去 ——
 * 于是弹层与全应用的材质口径一致（柔光 / 液态 / 清透磨砂 / 无材质），
 * 而无材质档退回 Miuix 原本的实色卡片。
 *
 * 为什么不用 NexioUI 的 BlurBottomSheet：它依赖库内部的 Scaffold/popupHost 状态（internal，外部给不了），
 * 没有宿主时会退化成「就地绘制」，被悬浮底栏盖住 —— 正是我们之前修过的那个 bug。
 * Miuix 这套会渲染到应用根 Scaffold 的弹层宿主里，层级天然正确。
 */
@Composable
fun XunjiBottomSheet(
    show: Boolean,
    title: String? = null,
    onDismissRequest: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = BottomSheetDefaults.insideMargin,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    OverlayBottomSheet(
        show = show,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        onDismissRequest = onDismissRequest,
        insideMargin = insideMargin,
        surface = { xunjiGlassSheetSurface(cornerRadius = cornerRadius, isOverscroll = isOverscroll) },
        // ⚠️ miuix 的底部弹层**自己不会滚动**：它按「屏幕高 - 顶部内边距」为上限去量 body，
        //    内容一超出就被**裁掉**（用户录屏反馈：面板最下面几行卡在屏幕边缘、划也划不动）。
        //    官方预期就是让调用方在 content 里放可滚动容器 —— 在这里统一加一层，
        //    20 处弹层一次性都修好，不用逐个改（也就不会有人漏掉）。
        content = {
            // ⚠️ 只加 verticalScroll **不够**（2026-12-20 用户实测「还是够不着」）：
            //    miuix 给内容的 height 上限是 `windowHeight - topInset` —— **没有减底部导航条**；
            //    而且它把「整份上限」给了内容，于是滚动容器的底边会落在**屏幕之外**：
            //    滚到底的最后几行仍在屏幕外，照样点不到。
            //    所以这里把滚动区高度**显式压到屏幕内**（给拖拽条、标题、底部导航条留出余量），
            //    这样「容器底边一定在屏幕里」，滚到底就真能看到最后一行。
            val screenH = LocalConfiguration.current.screenHeightDp
            Column(
                modifier = Modifier
                    .heightIn(max = (screenH * SHEET_CONTENT_SCREEN_FRACTION).dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
                // 末尾留一点：最后一行不贴着屏幕边
                Spacer(Modifier.height(8.dp))
            }
        },
    )
}

/** 对话框的材质版封装；参数只留寻记实际用到的那些。 */
@Composable
fun XunjiDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    onDismissRequest: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = DialogDefaults.insideMargin,
    content: @Composable () -> Unit,
) {
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        insideMargin = insideMargin,
        surface = { xunjiGlassDialogSurface(cornerRadius = cornerRadius) },
        content = content,
    )
}
