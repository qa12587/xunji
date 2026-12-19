package com.xunji.note.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState

/**
 * 全局提示条宿主。
 *
 * 必须自己撑满整屏：Miuix 的 SnackbarHost 内部靠 Box 的 BottomCenter 对齐来定位，
 * 尺寸没撑开的话会被放到父布局的左上角（就是之前「提示弹到状态栏上」的原因）。
 * 再按当前底栏高度抬高一点，免得被悬浮底栏压住。
 */
@Composable
fun XunjiSnackbarHost(state: SnackbarHostState) {
    SnackbarHost(
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = LocalBottomBarHeight.current + 14.dp),
    )
}
