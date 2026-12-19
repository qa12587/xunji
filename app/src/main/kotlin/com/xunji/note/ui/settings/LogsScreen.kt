package com.xunji.note.ui.settings

import top.yukonga.miuix.kmp.basic.Switch
import androidx.compose.ui.unit.DpSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.BackupManager
import com.xunji.note.data.LogEntry
import com.xunji.note.data.LogLevel
import com.xunji.note.data.LogType
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.util.shareLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/**
 * 运行日志。
 *
 * 顶栏：分享 / 导出 / 清空（删除最外），左上返回。
 * 页内：级别与分类筛选 + 关键词搜索 + 崩溃报告区。
 * 每条可点开看详情（含堆栈，可复制）。
 */
@Composable
fun LogsScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    val settings by AppGraph.repo.settings.collectAsState()
    val entries by AppLog.entries.collectAsState()
    val mask by AppLog.enabledMask.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup = remember { BackupManager(context, AppGraph.repo) }
    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    var query by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
    var typeFilter by remember { mutableStateOf<LogType?>(null) }
    var showLevelSheet by remember { mutableStateOf(false) }
    var showTypeSheet by remember { mutableStateOf(false) }
    var showControlSheet by remember { mutableStateOf(false) }
    var detailEntry by remember { mutableStateOf<LogEntry?>(null) }
    var crashFiles by remember { mutableStateOf(emptyList<File>()) }
    var crashContent by remember { mutableStateOf<Pair<String, String>?>(null) }
    var crashFile by remember { mutableStateOf<File?>(null) }
    var crashLoading by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        crashFiles = withContext(Dispatchers.IO) { AppLog.crashFiles(context) }
    }

    val filteredSource = remember(entries, query, levelFilter, typeFilter, mask) {
        val q = query.trim()
        entries.reversed()
            // 关掉的分类不再显示（开关一旦关闭，已有条目也立即隐藏）
            .filter { entry -> entry.type == LogType.CRASH || (mask and (1 shl entry.type.ordinal)) != 0 }
            .filter { entry ->
            (levelFilter == null || entry.level == levelFilter) &&
                (typeFilter == null || entry.type == typeFilter) &&
                (q.isBlank() ||
                    entry.message.contains(q, ignoreCase = true) ||
                    entry.tag.contains(q, ignoreCase = true) ||
                    entry.type.label.contains(q))
        }
    }

    // 由收集到的掩码派生的开启数量（放在这里才能在开关变化时立刻刷新）
    val enabledTypeCount = remember(mask) {
        // 崩溃类恒开（不受开关影响），计数时也算进去
        LogType.entries.count { it == LogType.CRASH || (mask and (1 shl it.ordinal)) != 0 }
    }

    // 预先编号：既给了稳定唯一的 key，也免得在 lazy builder 里做 O(n) 查找
    val filtered = remember(filteredSource) { filteredSource.mapIndexed { i, e -> i to e } }

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "运行日志",
                    subtitle = "",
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
                    actions = {
                        // 垃圾桶放最左
                        if (entries.isNotEmpty()) {
                            IconButton(onClick = { confirmClear = true }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "清空日志",
                                )
                            }
                        }
                        if (entries.isNotEmpty()) {
                            IconButton(onClick = {
                                if (!shareLog(context)) showSnackbar("日志是空的")
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Share.toImageVector(),
                                    contentDescription = "分享日志",
                                )
                            }
                            IconButton(onClick = {
                                scope.launch { showSnackbar(backup.exportLogToDownloads()) }
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                    contentDescription = "导出日志",
                                )
                            }
                        }
                        IconButton(onClick = { showControlSheet = true }) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Settings.toImageVector(),
                                contentDescription = "日志控制",
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
        ) {
            item(key = "filters") {
                LogFilterBar(
                    query = query,
                    onQueryChange = { query = it },
                    levelText = levelFilter?.label ?: "全部级别",
                    typeText = typeFilter?.label ?: "全部分类",
                    onLevelClick = { showLevelSheet = true },
                    onTypeClick = { showTypeSheet = true },
                )
            }

            if (crashFiles.isNotEmpty()) {
                item(key = "crash_title") { SmallTitle("崩溃报告（${crashFiles.size}）") }
                // 每份崩溃报告一张卡片（与下面的日志条目一致）
                items(items = crashFiles, key = { it.name }) { file ->
                    SettingsCard {
                        BasicComponent(
                            title = LogEntry.FMT.format(java.util.Date(file.lastModified())),
                            summary = "${file.length() / 1024} KB · ${file.name}",
                            startAction = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Activity.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp).size(20.dp),
                                    tint = MiuixTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                // 先立刻反馈（按钮不会"点了没反应"），文件内容放后台读
                                crashFile = file
                                crashLoading = true
                                crashContent = file.name to ""
                                scope.launch {
                                    val text = withContext(Dispatchers.IO) { AppLog.readCrash(file) }
                                    crashContent = file.name to text
                                    crashLoading = false
                                }
                            },
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item(key = "empty") {
                    // 这是引导语，归小字提示管
                    val emptyText = smallHint(
                        settings,
                        "还没有日志。操作一下（新建/删除/备份/设提醒）就会产生记录。",
                    )
                    if (emptyText != null) {
                        Text(
                            text = emptyText,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        )
                    }
                }
            } else if (filteredSource.isEmpty()) {
                item(key = "no_match") {
                    Text(
                        text = "没有符合条件的日志",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
            } else {
                items(
                    items = filtered,
                    key = { (index, entry) -> "$index-${entry.time}-${entry.tag}" },
                ) { (_, entry) ->
                    LogRow(entry = entry, onClick = { detailEntry = entry })
                }
            }

            item { Spacer(Modifier.height(150.dp)) }
        }

        // 级别筛选
        XunjiBottomSheet(
            show = showLevelSheet,
            onDismissRequest = { showLevelSheet = false },
            title = "级别",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                SettingsCard {
                    BasicComponent(
                        title = "全部级别",
                        onClick = { levelFilter = null; showLevelSheet = false },
                    )
                    LogLevel.entries.forEach { level ->
                        BasicComponent(
                            title = level.label,
                            onClick = { levelFilter = level; showLevelSheet = false },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // 分类：点行 = 只看这一类；右侧开关 = 这类是否记录日志
        XunjiBottomSheet(
            show = showTypeSheet,
            onDismissRequest = { showTypeSheet = false },
            title = "分类启用",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                SettingsCard {
                    BasicComponent(
                        title = "全部分类",
                        // 计数是「数据」，不跟小字开关走
                        summary = "当前 $enabledTypeCount / ${LogType.entries.size} 类记录中",
                        onClick = { typeFilter = null; showTypeSheet = false },
                    )
                    LogType.entries.forEach { type ->
                        // 必须读收集到的 mask（State）才会重组；直接调 AppLog.isTypeEnabled 不会触发刷新
                        val enabled = (mask and (1 shl type.ordinal)) != 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = type.label,
                                style = MiuixTheme.textStyles.main,
                                color = if (enabled || type == LogType.CRASH) {
                                    MiuixTheme.colorScheme.onSurface
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        typeFilter = type
                                        showTypeSheet = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            )
                            val alwaysOn = type == LogType.CRASH
                            Switch(
                                // 崩溃类不受开关影响（始终记录），这里固定为开且不可点，免得误导
                                checked = if (alwaysOn) true else enabled,
                                onCheckedChange = if (alwaysOn) {
                                    null
                                } else {
                                    { AppLog.setTypeEnabled(type, it) }
                                },
                                enabled = !alwaysOn,
                                modifier = Modifier.padding(end = 16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // 日志控制：每类开关 + 全开全关
        XunjiBottomSheet(
            show = showControlSheet,
            onDismissRequest = { showControlSheet = false },
            title = "日志控制",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                SettingsCard {
                    BasicComponent(
                        title = "全部开启",
                        summary = "当前 $enabledTypeCount / ${LogType.entries.size} 类记录中 · 单类开关在「分类」里",
                        onClick = { AppLog.setAllEnabled(true) },
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // 单条详情
        val detail = detailEntry
        XunjiDialog(
            show = detail != null,
            title = "日志详情",
            onDismissRequest = { detailEntry = null },
        ) {
            Column {
                // 详情可能带很长的堆栈，这里限制显示长度（避免点开时排版卡顿）
                val detailText = remember(detail) {
                    buildString {
                        append("时间：").append(LogEntry.FMT.format(java.util.Date(detail?.time ?: 0L))).append('\n')
                        append("级别：").append(detail?.level?.label ?: "").append('\n')
                        append("分类：").append(detail?.type?.label ?: "").append('\n')
                        append("标签：").append(detail?.tag ?: "").append("\n\n")
                        append(detail?.message ?: "")
                        detail?.detail?.let { append("\n\n").append(it) }
                    }.take(4000)
                }
                Column(
                    modifier = Modifier
                        .height(340.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = detailText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        // 崩溃报告内容
        val crash = crashContent
        XunjiDialog(
            show = crash != null,
            title = crash?.first ?: "崩溃报告",
            onDismissRequest = { crashContent = null; crashFile = null; crashLoading = false },
        ) {
            Column {
                val fullText = crash?.second.orEmpty()
                // 显示只取前 6000 字：大段堆栈一次性排版很慢（点开像卡住），完整内容走"导出"
                val shown = remember(fullText) { fullText.take(6000) }
                val truncated = fullText.length > shown.length
                Column(
                    modifier = Modifier
                        .height(380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (crashLoading) {
                        Text(
                            text = "正在读取…",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        Text(
                            text = shown,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        if (truncated) {
                            Spacer(Modifier.height(10.dp))
                            // 这条是说明，归小字提示管（按钮本身还在，不影响操作）
                            val truncText = smallHint(
                                settings,
                                "（内容较长，这里只显示前 6000 字；完整报告点下面「导出到 Download」）",
                            )
                            if (truncText != null) {
                                Text(
                                    text = truncText,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CrashAction(
                        text = "导出到 Download",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val target = crashFile
                            scope.launch {
                                if (target != null) {
                                    AppLog.info("日志", "导出崩溃报告 ${target.name}")
                                    showSnackbar(backup.exportCrashToDownloads(target))
                                }
                            }
                        },
                    )
                }
            }
        }

        XunjiDialog(
            show = confirmClear,
            title = "清空日志？",
            summary = "日志记录与崩溃报告会一起删掉",
            onDismissRequest = { confirmClear = false },
        ) {
            ConfirmButtons(
                confirmText = "清空",
                onConfirm = {
                    val removed = AppLog.clear()
                    crashFiles = emptyList()
                    crashFile = null
                    crashContent = null
                    confirmClear = false
                    showSnackbar(
                        if (removed > 0) "日志已清空（含 $removed 份崩溃报告）" else "日志已清空",
                    )
                },
                onCancel = { confirmClear = false },
            )
        }
    }
}

@Composable
private fun LogFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    levelText: String,
    typeText: String,
    onLevelClick: () -> Unit,
    onTypeClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(text = levelText, onClick = onLevelClick, modifier = Modifier.weight(1f))
            FilterChip(text = typeText, onClick = onTypeClick, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MiuixTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索日志内容或标签",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MiuixTheme.textStyles.body2.copy(color = MiuixTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FilterChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(MiuixTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LogRow(entry: LogEntry, onClick: () -> Unit) {
    val dotColor = when (entry.level) {
        LogLevel.ERROR -> Color(0xFFE94634)
        LogLevel.WARN -> Color(0xFFE8A33D)
        LogLevel.DEBUG -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        LogLevel.INFO -> MiuixTheme.colorScheme.primary
    }
    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, end = 10.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.message,
                    style = MiuixTheme.textStyles.main,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${LogEntry.FMT.format(java.util.Date(entry.time))} · ${entry.type.label} · ${entry.tag} · ${entry.level.label}",
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** 崩溃报告弹层里的动作按钮。 */
@Composable
private fun CrashAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.main,
            color = MiuixTheme.colorScheme.primary,
        )
    }
}
