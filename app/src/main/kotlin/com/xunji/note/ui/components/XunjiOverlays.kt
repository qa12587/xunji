package com.xunji.note.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import com.xunji.note.ui.material.xunjiGlassDialogSurface
import com.xunji.note.ui.material.xunjiGlassSheetSurface
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog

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
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                content()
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
