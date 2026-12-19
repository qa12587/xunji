package com.xunji.note.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val lightColors = listOf(
    Color(0xFFFDF3D3), // 暖黄
    Color(0xFFE2EEFD), // 淡蓝
    Color(0xFFE3F3E5), // 浅绿
    Color(0xFFFCE6EA), // 樱粉
    Color(0xFFEDE7FB), // 藕紫
    Color(0xFFFDEBDA), // 杏橙
)

private val darkColors = listOf(
    Color(0xFF3A3527),
    Color(0xFF24313F),
    Color(0xFF25352B),
    Color(0xFF3A2A2D),
    Color(0xFF2F2A3E),
    Color(0xFF3A2E25),
)

/** 笔记卡片配色：0 表示默认（跟随主题）。 */
@Composable
fun noteColor(index: Int): Color {
    // 跟随 App 主题，而不是系统：选了深色模式但系统是浅色时，卡片也得是深色
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val palette = if (dark) darkColors else lightColors
    return if (index <= 0) MiuixTheme.colorScheme.surfaceVariant
    else palette[(index - 1).coerceAtLeast(0) % palette.size]
}

val noteColorNames = listOf("默认", "暖黄", "淡蓝", "浅绿", "樱粉", "藕紫", "杏橙")
