package com.xunji.note.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.BackupManager
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.SettingsTileRow
import com.xunji.note.ui.components.TileColors
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.xunji.note.data.AppLog
import com.xunji.note.data.NoteKind
import com.xunji.note.util.MarkdownImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.symbol.Import
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.XunjiDialog
import top.yukonga.miuix.kmp.icon.symbol.Delete

/**
 * 综合功能：私密空间密码、列表与排序、导入 / 导出。
 *
 * 以前是从设置页弹一个底部弹层，现在做成独立页面 —— 和「外观与主题」「列表与排序」等其他
 * 设置项一致：顶栏返回、整页可滚动、顶栏带渐进式模糊。
 */
@Composable
fun MiscScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup = remember { BackupManager(context, repo) }

    // —— 导入 Markdown / TXT ——
    // 与「导出为 Markdown」对称：导出的文件能再导回来，也能接别的 App 导出的 md/txt。
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        // 加个上限，避免误选一个巨型文件把内存吃掉；
                        // 二进制（PDF/图片/压缩包）也挡掉，不然会生成一堆空笔记
                        val bytes = input.readBytes()
                        when {
                            bytes.size > 4 * 1024 * 1024 -> null
                            !MarkdownImporter.looksLikeText(bytes) -> ""
                            else -> String(bytes, Charsets.UTF_8)
                        }
                    }
                }.getOrNull()
            }
            if (text != null && text.isEmpty()) {
                showSnackbar("这不是文本文件，导不进来")
                return@launch
            }
            if (text == null) {
                showSnackbar("读取失败（或文件太大）")
                return@launch
            }
            val parsed = MarkdownImporter.parse(text)
            if (parsed.isEmpty()) {
                showSnackbar("这个文件里没有可导入的内容")
                return@launch
            }
            var imported = 0
            parsed.forEach { item ->
                val note = repo.createNote(
                    kind = NoteKind.Text,
                    title = item.title,
                    content = item.content,
                )
                if (item.tags.isNotEmpty()) repo.setTags(note.id, item.tags)
                imported++
            }
            AppLog.info("导入", "从 Markdown 导入 $imported 条笔记")
            showSnackbar("已导入 $imported 条笔记")
            nav.push(Route.Notes)
        }
    }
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
                    title = "综合功能",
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
            Spacer(Modifier.height(12.dp))

            SettingsCard {
                SettingsTileRow(
                    title = "列表与排序",
                    icon = MiuixIcons.Symbol.Sort1.toImageVector(),
                    tileColor = TileColors.Green,
                    // 这行是「说明性的第二行」（跟设置页里那些同类），走小字开关。
                    // 排序方式本身在页面里选，不靠这行字才能知道 —— 藏了不影响操作。
                    subtitle = smallHint(
                        settings,
                        when (settings.sortMode) {
                            0 -> "按创建时间"
                            2 -> "自定义顺序"
                            else -> "按修改时间"
                        },
                    ),
                    onClick = { nav.push(Route.ListSettings) },
                )
                SettingsTileRow(
                    title = "私密空间密码",
                    icon = MiuixIcons.Symbol.Lock.toImageVector(),
                    tileColor = TileColors.Blue,
                    // 同上一行：这属于说明性小字，走小字开关。
                    // 有没有设密码，点进去看那一页就知道，这行字藏了不误导。
                    subtitle = smallHint(
                        settings,
                        if (settings.privateLockSalt.isNotBlank()) {
                            if (settings.privateLockEnabled) "已开启进入验证" else "已设置（未启用验证）"
                        } else {
                            "未设置"
                        },
                    ),
                    onClick = { nav.push(Route.PrivateLock) },
                )
            }

            SmallTitle("界面")
            SettingsCard {
                // 帧率记录：排查卡顿时才需要，平时关着省电（它会一直挂帧回调）
                SwitchPreference(
                    checked = settings.fpsLogEnabled,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(fpsLogEnabled = on) }
                        AppLog.info("性能", if (on) "帧率记录：已开启" else "帧率记录：已关闭")
                    },
                    title = "记录帧率",
                    summary = smallHint(
                        settings,
                        "排查卡顿时打开；低于 45fps 才记一条（平时关着更省电）",
                    ),
                )
            }

            SettingsCard {
                // 导入放上面：先补数据（迁移）再做导出，顺序上更自然
                SettingsTileRow(
                    title = "导入 Markdown / TXT",
                    icon = MiuixIcons.Symbol.Import.toImageVector(),
                    tileColor = TileColors.Teal,
                    onClick = {
                        importLauncher.launch(
                            arrayOf(
                                "text/markdown",
                                "text/plain",
                                "application/octet-stream",
                            ),
                        )
                    },
                )
                SettingsTileRow(
                    title = "导出为 Markdown",
                    icon = MiuixIcons.Symbol.Download.toImageVector(),
                    tileColor = TileColors.Teal,
                    onClick = {
                        scope.launch { showSnackbar(backup.exportMarkdownToDownloads()) }
                    },
                )
            }

            Spacer(Modifier.height(120.dp))
        }

    }
}

