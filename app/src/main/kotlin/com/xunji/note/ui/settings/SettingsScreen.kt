package com.xunji.note.ui.settings

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.BackupManager
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import androidx.compose.runtime.LaunchedEffect
import com.xunji.note.ui.components.SettingsTileRow
import com.xunji.note.ui.components.TileColors
import com.xunji.note.ui.components.matchesSettingQuery
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.MoreSettings
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.PhoneIcon
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.WorldClock
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick
import com.xunji.note.ui.components.visibleBarItems

/** 自绘搜索框：图标与文字间距可控，避免宿主组件的图标贴边。 */
@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 搜索框做得更「饱满」一点：之前上下只留 9dp，整条只有 36dp 高，偏小
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            // 底色原来是 #EDEDF1，跟页面底色 #F2F2F5 几乎一样，框根本看不出来；
            // 改纯白 + 一圈淡描边
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .padding(start = 16.dp, end = 8.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Search.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索设置项",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MiuixTheme.textStyles.body1.copy(
                    color = MiuixTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                minWidth = 26.dp,
                minHeight = 26.dp,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "清除",
                    modifier = Modifier.size(15.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    nav: Navigator,
    snackbar: SnackbarHostState,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup = remember { BackupManager(context, repo) }
    var query by remember { mutableStateOf("") }
    // 设置页也挂顶栏模糊带：滚动一点点就淡入（静止时完全看不见）
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)
    val q = query.trim()
    // 分组顺序按功能固定：0 同步 / 1 内容与外观 / 2 综合功能 / 3 数据 / 4 其他
    val order = listOf(0, 1, 2, 3, 4)

    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    title = "设置",
                    color = Color.Transparent,
                    // 让标题不从中间开始：顶栏本身是「居中标题」布局，
                    // 给一个远大于屏宽的阻挡位，标题就会稳定贴左。
                    centerObstructionStart = 2000.dp,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            // 用 spacer 留出顶栏高度：内容于是能滚到顶栏后面，模糊带才有东西可糊
            Spacer(Modifier.height(padding.calculateTopPadding() + 14.dp))
            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
            )

            val showAppearance = matchesSettingQuery(
                q, "外观", "主题", "深色", "动态取色", "配色", "颜色", "字体", "底栏", "小字", "隐藏",
                "笔记操作", "操作项", "按钮", "排序",
            )
            val showNotePrefs = matchesSettingQuery(q, "笔记", "提醒", "横滑", "版本", "通知")
            // 底栏已经有「标签」入口时，设置里这条「标签管理」就**藏起来**：
            // 两边内容是一样的，只是外壳不同，摆两个入口只会让人分不清该点哪个。
            // 把底栏的「标签」关掉，它就会回来。
            val tagsOnBar = visibleBarItems(settings.navBarOrder, settings.navBarHidden)
                .any { it.route::class == Route.Tags::class }
            val showTags = matchesSettingQuery(q, "标签") && !tagsOnBar
            val showFolders = matchesSettingQuery(q, "文件夹", "分组", "目录")
            val showPrivateLock = matchesSettingQuery(q, "私密", "密码", "验证", "锁")
            val showCloud = matchesSettingQuery(q, "云备份", "备份", "坚果云", "同步", "webdav", "云端")
            val showTrash = matchesSettingQuery(q, "回收站", "删除", "恢复")
            val showStats = matchesSettingQuery(q, "统计", "数据统计", "字数", "时间")
            val showLogs = matchesSettingQuery(q, "日志", "记录", "log")
            val showExport = matchesSettingQuery(q, "导出", "markdown", "数据", "文件")
            val showMisc = matchesSettingQuery(
                q, "综合", "功能", "私密", "密码", "验证", "锁", "导出", "markdown",
                "pdf", "阅读", "文档", "列表", "排序",
            )
            val showAbout = matchesSettingQuery(q, "关于", "版本", "信息", "寻记")

            order.forEach { groupIndex ->
                when (groupIndex) {
                    // 0 同步 —— 云备份放最上面
                    0 -> if (showCloud) {
                        SettingsCard {
                            SettingsTileRow(
                                title = "云备份",
                                icon = MiuixIcons.Symbol.Backup.toImageVector(),
                                tileColor = TileColors.Blue,
                                onClick = { nav.push(Route.CloudBackup) },
                            )
                        }
                    }

                    // 1 内容与外观
                    1 -> if (showAppearance || showNotePrefs || showTags || showFolders) {
                        SettingsCard {
                            if (showAppearance) {
                                SettingsTileRow(
                                    title = "外观与主题",
                                    icon = MiuixIcons.Symbol.Theme.toImageVector(),
                                    tileColor = TileColors.Purple,
                                    onClick = { nav.push(Route.Appearance) },
                                )
                            }
                            if (showNotePrefs) {
                                SettingsTileRow(
                                    title = "笔记与提醒",
                                    icon = MiuixIcons.Symbol.Notes.toImageVector(),
                                    tileColor = TileColors.Green,
                                    onClick = { nav.push(Route.NotePrefs) },
                                )
                            }
                            if (showTags) {
                                SettingsTileRow(
                                    title = "标签管理",
                                    icon = MiuixIcons.Symbol.Tags.toImageVector(),
                                    tileColor = TileColors.Yellow,
                                    onClick = { nav.push(Route.TagsManage) },
                                )
                            }
                            if (showFolders) {
                                SettingsTileRow(
                                    title = "文件夹分组",
                                    icon = MiuixIcons.Symbol.Folder.toImageVector(),
                                    tileColor = TileColors.Indigo,
                                    onClick = { nav.push(Route.Folders) },
                                )
                            }
                        }
                    }

                    // 2 综合功能 —— 一行入口，点开才是「私密空间密码」与「导出为 Markdown」
                    2 -> if (showMisc) {
                        SettingsCard {
                            SettingsTileRow(
                                title = "综合功能",
                                icon = MiuixIcons.Symbol.MoreSettings.toImageVector(),
                                tileColor = TileColors.Indigo,
                                onClick = { nav.push(Route.Misc) },
                            )
                        }
                    }

                    // 3 数据 —— 回收站与统计，放在偏下的位置
                    3 -> if (showTrash || showStats) {
                        SettingsCard {
                            // 回收站放最前
                            if (showTrash) {
                                SettingsTileRow(
                                    title = "回收站",
                                    icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                    tileColor = TileColors.Orange,
                                    onClick = { nav.push(Route.Trash) },
                                )
                            }
                            if (showStats) {
                                SettingsTileRow(
                                    title = "数据统计",
                                    icon = MiuixIcons.Symbol.WorldClock.toImageVector(),
                                    tileColor = TileColors.Red,
                                    onClick = { nav.push(Route.Stats) },
                                )
                            }
                        }
                    }

                    // 3 其他：运行日志 → 关于
                    else -> if (showAbout || showLogs) {
                        SettingsCard {
                            if (showLogs) {
                                SettingsTileRow(
                                    title = "运行日志",
                                    icon = MiuixIcons.Symbol.Activity.toImageVector(),
                                    tileColor = TileColors.Teal,
                                    onClick = { nav.push(Route.Logs) },
                                )
                            }
                            SettingsTileRow(
                                title = "关于寻记",
                                icon = MiuixIcons.Symbol.PhoneIcon.toImageVector(),
                                tileColor = TileColors.Gray,
                                onClick = { nav.push(Route.About) },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(130.dp))
        }

    }
}
