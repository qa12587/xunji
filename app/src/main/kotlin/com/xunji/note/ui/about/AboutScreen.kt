package com.xunji.note.ui.about

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.R
import com.xunji.note.ui.components.AuroraBackground
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.components.SettingsValueRow
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.components.XunjiIconVectors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

private const val MIUIX_URL = "https://github.com/compose-miuix-ui/miuix"
private const val LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

private val appIconGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF7FB2FF), Color(0xFF2E6DE8)),
)

private val titleGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF9B6BFF), Color(0xFF6D8CFF), Color(0xFFB96BFF)),
)

@Composable
fun AboutScreen(nav: Navigator) {
    val context = LocalContext.current
    var showLibraries by remember { mutableStateOf(false) }
    // 卡片玻璃材质的背景采样源
    val backdrop = rememberLayerBackdrop()
    val settings by AppGraph.repo.settings.collectAsState()
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)

    val openUrl: (String) -> Unit = remember(context) {
        { url ->
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
                // 关于页整页是流光渐变，关掉模糊时顶栏不能铺实色（会切出一条硬边）
                disabledBackground = Color.Transparent,
            ) {
                SmallTopAppBar(
                    title = "",
                    color = Color.Transparent,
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
        containerColor = Color.Transparent,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 背景层：只画流光，不画内容，作为卡片的采样源
            Box(
                modifier = Modifier
                    .matchParentSize()
                    // 流光一直在动：每帧重录，卡片玻璃才不会定格
                    .layerBackdrop(backdrop, alwaysRecord = true),
            ) {
                AuroraBackground(modifier = Modifier.fillMaxSize()) { }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = padding.calculateTopPadding()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(appIconGradient),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        // 用代码内置矢量（不读资源）：release 构建里 painterResource 曾炸
                        // Resources$NotFoundException: Resource ID #0x0
                        painter = rememberVectorPainter(image = XunjiIconVectors.Blue),
                        contentDescription = null,
                        modifier = Modifier.size(100.dp),
                        tint = Color.Unspecified,
                    )
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = "寻记",
                    style = MiuixTheme.textStyles.title1.copy(
                        brush = titleGradient,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "v1.0",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )

                Spacer(Modifier.height(40.dp))

                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCard(glassBackdrop = backdrop, alwaysGlass = true) {
                        SettingsValueRow(
                            title = "基于 Miuix 框架",
                            value = "GitHub",
                            onClick = { openUrl(MIUIX_URL) },
                        )
                    }
                    SettingsCard(glassBackdrop = backdrop, alwaysGlass = true) {
                        SettingsValueRow(
                            title = "开源协议",
                            value = "Apache-2.0",
                            onClick = { openUrl(LICENSE_URL) },
                        )
                    }
                    SettingsCard(glassBackdrop = backdrop, alwaysGlass = true) {
                        SettingsValueRow(
                            title = "第三方开源库",
                            onClick = { showLibraries = true },
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    SettingsCard(glassBackdrop = backdrop, alwaysGlass = true) {
                        // 这段是「说明」，归小字提示管（开关打开且勾了「设置里的说明」时不显示）
                        val privacyText = smallHint(
                            settings,
                            "笔记只存在本机，不会上传第三方；" +
                                "仅在你自己配置坚果云备份时上传到你的账号。",
                        )
                        if (privacyText != null) {
                            Text(
                                text = privacyText,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(60.dp))
            }

            XunjiDialog(
                show = showLibraries,
                title = "第三方开源库",
                onDismissRequest = { showLibraries = false },
            ) {
                Column {
                    listOf(
                        "Miuix 0.9.5-rc06" to "HyperOS 风格 UI 组件库（ui / preference / nav / icons / blur / glass）· Apache-2.0",
                        "Jetpack Compose · Compose Multiplatform 1.13.0" to "声明式 UI 与基础库 · Apache-2.0",
                        "Kotlin 2.5.0 · kotlinx.coroutines" to "语言与协程运行库 · Apache-2.0",
                        "kotlinx.serialization 1.13.0" to "本地 JSON 序列化 · Apache-2.0",
                        "OkHttp 4.12.0" to "坚果云 WebDAV 网络请求 · Apache-2.0",
                        "寻音 Megurine（misaka10902）" to "外观与主题页的交互参考 · AGPL-3.0 · github.com/misaka10902/Megurine",
                    ).forEach { (name, desc) ->
                        Text(text = name, style = MiuixTheme.textStyles.main)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = desc,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        }
    }
}
