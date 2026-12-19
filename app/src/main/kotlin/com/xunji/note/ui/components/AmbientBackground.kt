package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面底色：直接取当前主题的 background。
 *
 * 不能用 isSystemInDarkTheme()——App 里选了「深色模式」而系统还是浅色时，
 * 那样会画出浅色底 + 深色卡片这种四不像（之前就踩了这个坑）。
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(MiuixTheme.colorScheme.background))
}
