package com.xunji.note.ui.settings

import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.nav.Navigator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

@Composable
fun ListSettingsScreen(nav: Navigator) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "列表与排序",
                    navigationIcon = {
                        IconButton(
                            onClick = { nav.pop() },
                            backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = "返回",
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = padding.calculateTopPadding()),
        ) {
            SmallTitle("列表")
            SettingsCard {
                OverlayDropdownPreference(
                    items = listOf("按创建时间", "按修改时间", "自定义顺序", "按标题"),
                    selectedIndex = settings.sortMode.coerceIn(0, 3),
                    title = "笔记排序",
                    onSelectedIndexChange = { repo.updateSettings { s -> s.copy(sortMode = it) } },
                )
                OverlayDropdownPreference(
                    items = listOf("文本笔记", "待办清单"),
                    selectedIndex = settings.defaultNewKind.coerceIn(0, 1),
                    title = "默认新建类型",
                    onSelectedIndexChange = { repo.updateSettings { s -> s.copy(defaultNewKind = it) } },
                )
            }

            Spacer(Modifier.height(120.dp))
        }
    }
}
