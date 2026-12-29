package com.xunji.note.ui.trash

import androidx.compose.ui.unit.DpSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Note
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.util.formatFull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Brush
import com.xunji.note.ui.components.LocalScreenBackdrop
import com.xunji.note.ui.components.LocalPageBackdrop
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.xunji.note.ui.components.XunjiBar
import com.xunji.note.ui.components.xunjiBarSurface
import top.yukonga.miuix.kmp.icon.symbol.Close2
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.data.AppLog
import com.xunji.note.ui.components.smallHint
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val trashed = remember(notes) { notes.filter { it.isDeleted }.sortedByDescending { it.deletedAt } }
    var confirmPurge by remember { mutableStateOf<Note?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    // —— 多选（2026-12-24）——
    // 回收站恰恰是最需要批量的地方（一次删十几条之后得一条条点「还原」）。
    // 长按进入、点行切换；选中后底部浮出一条「还原 / 彻底删除」。
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBatchPurge by remember { mutableStateOf(false) }
    var showTrashChoice by remember { mutableStateOf(false) }
    // —— 自动清理：保留天数（从「综合功能」搬过来的，这里离回收站更近） ——
    var showCustomDays by remember { mutableStateOf(false) }
    var customDaysInput by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        containerColor = Color.Transparent,
        // —— 多选时的底部操作栏（照主页那条悬浮胶囊的尺寸与材质口径）——
        bottomBar = {
            if (selection.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .height(XunjiBar.height)
                            .xunjiBarSurface(
                                backdrop = LocalScreenBackdrop.current ?: LocalPageBackdrop.current,
                                corner = XunjiBar.corner,
                            )
                            .padding(horizontal = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrashBarAction(
                                icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                                label = "还原",
                            ) {
                                val count = selection.size
                                selection.forEach { repo.restore(it) }
                                selection = emptySet()
                                showSnackbar("已还原 $count 条")
                            }
                            TrashBarAction(
                                icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                label = "彻底删除",
                            ) { confirmBatchPurge = true }
                        }
                    }
                }
            }
        },
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = if (selection.isEmpty()) "回收站" else "已选中 ${selection.size} 项",
                    navigationIcon = {
                        // 多选时左键变成「取消多选」（返回键留给 BackHandler，见下）
                        if (selection.isNotEmpty()) {
                            IconButton(
                                onClick = { selection = emptySet() },
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Close2.toImageVector(),
                                    contentDescription = "取消多选",
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { nav.pop() },
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                    contentDescription = "返回",
                                )
                            }
                        }
                    },
                    actions = {
                        if (selection.isNotEmpty()) {
                            // 全选（再点一次取消全选）——回收站里「都还原」是最常见的一步
                            IconButton(onClick = {
                                selection = if (selection.size == trashed.size) {
                                    emptySet()
                                } else {
                                    trashed.map { it.id }.toSet()
                                }
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(),
                                    contentDescription = "全选",
                                )
                            }
                        } else {
                            // 垃圾桶放最左，选项（齿轮）在其右
                            if (trashed.isNotEmpty()) {
                                IconButton(onClick = { confirmClearAll = true }) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                        contentDescription = "清空回收站",
                                    )
                                }
                            }
                            IconButton(onClick = { showTrashChoice = true }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Settings.toImageVector(),
                                    contentDescription = "回收站选项",
                                )
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // 用 contentPadding 留出顶栏高度，这样列表能滚到顶栏后面，模糊带才有东西可糊
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
        ) {
            if (trashed.isEmpty()) {
                item { EmptyHint("删除的笔记会先来到这里，可以随时还原", emoji = "🗑️") }
            }
            items(items = trashed, key = { it.id }) { note ->
                val picked = note.id in selection
                SettingsCard(
                    modifier = Modifier.combinedClickable(
                        // 没在多选时点一下不做任何事（原来也没有）——
                        // 进多选靠长按，避免「点一下就选中」误触
                        onClick = {
                            if (selection.isNotEmpty()) {
                                selection = if (note.id in selection) {
                                    selection - note.id
                                } else {
                                    selection + note.id
                                }
                            }
                        },
                        onLongClick = { selection = selection + note.id },
                    ),
                ) {
                    BasicComponent(
                        // 私密笔记的标题在回收站里也不露出：
                        // 不然「删掉它」反倒等于把内容念了一遍（私密空间的意义就没了）
                        title = if (note.archived) "🔒 私密笔记" else note.displayTitle,
                        // 删除时间 + 还剩几天被自动清理（自动清理关掉时只显示时间）
                        summary = buildString {
                            append("删除于 ").append(formatFull(note.deletedAt ?: 0L))
                            if (settings.useTrash && settings.trashAutoPurge) {
                                append(" ｜ ")
                                append(trashCountdownText(note.deletedAt ?: 0L, settings.trashKeepDays))
                            }
                        },
                        // 右侧内边距调小，让卡片里的两个按钮和顶栏的图标上下对齐
                        // （顶栏图标贴右 16dp，卡片外边距 12dp，所以这里取 4dp）
                        insideMargin = PaddingValues(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 16.dp),
                        // 多选时收起右侧那两颗：它们只作用于「这一条」，
                        // 摆在多选状态里容易和被选中的那批混淆（要单条操作就退出多选）
                        endActions = if (selection.isNotEmpty()) {
                            {
                                Icon(
                                    imageVector = if (picked) {
                                        MiuixIcons.Symbol.Ok.toImageVector()
                                    } else {
                                        MiuixIcons.Symbol.Refresh.toImageVector()
                                    },
                                    contentDescription = if (picked) "已选中" else "未选中",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (picked) {
                                        MiuixTheme.colorScheme.primary
                                    } else {
                                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                )
                            }
                        } else {
                            {
                            // 垃圾桶放最左、还原在其右（与顶栏一一对齐）
                            IconButton(onClick = { confirmPurge = note }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "彻底删除",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = {
                                repo.restore(note.id)
                                showSnackbar("已还原「${note.displayTitle}」")
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                    contentDescription = "还原",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            }
                        },
                    )
                }
            }
            item(key = "footer_space") { Spacer(Modifier.height(170.dp)) }
        }

        XunjiBottomSheet(
            show = showTrashChoice,
            onDismissRequest = { showTrashChoice = false },
            title = "回收站",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                // 做成两颗按钮，当前生效的那颗是主题色实心
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChoiceButton(
                        text = "使用回收站",
                        active = settings.useTrash,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repo.updateSettings { s -> s.copy(useTrash = true) }
                            showTrashChoice = false
                            showSnackbar("已开启回收站")
                        },
                    )
                    ChoiceButton(
                        text = "不使用回收站",
                        active = !settings.useTrash,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repo.updateSettings { s -> s.copy(useTrash = false) }
                            showTrashChoice = false
                            showSnackbar("已关闭回收站，删除将直接清除")
                        },
                    )
                }

                // —— 自动清理 —— 只在用回收站时才有意义
                if (settings.useTrash) {
                    Spacer(Modifier.height(10.dp))
                    SettingsCard {
                        SwitchPreference(
                            checked = settings.trashAutoPurge,
                            onCheckedChange = { on ->
                                repo.updateSettings { s -> s.copy(trashAutoPurge = on) }
                                AppLog.info("回收站", if (on) "自动清理：已开启" else "自动清理：已关闭")
                            },
                            title = "自动清理",
                            summary = smallHint(settings, "超过保留天数就彻底删除"),
                        )
                        if (settings.trashAutoPurge) {
                            OverlayDropdownPreference(
                                items = trashDayLabels,
                                selectedIndex = trashDayIndex(settings.trashKeepDays),
                                title = "保留天数",
                                summary = smallHint(
                                    settings,
                                    if (settings.trashKeepDays in trashDayValues) {
                                        ""
                                    } else {
                                        "自定义：${settings.trashKeepDays} 天"
                                    },
                                ),
                                onSelectedIndexChange = { index ->
                                    if (index == trashDayLabels.lastIndex) {
                                        customDaysInput = settings.trashKeepDays.toString()
                                        showCustomDays = true
                                    } else {
                                        val days = trashDayValues.getOrNull(index)
                                            ?: return@OverlayDropdownPreference
                                        repo.updateSettings { s -> s.copy(trashKeepDays = days) }
                                        AppLog.info("回收站", "保留天数改为 $days 天")
                                    }
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // —— 自定义保留天数 ——
        XunjiDialog(
            show = showCustomDays,
            title = "保留天数",
            summary = "1–3650 天；超过就彻底删除",
            onDismissRequest = { showCustomDays = false },
        ) {
            TextField(
                value = customDaysInput,
                onValueChange = { v -> customDaysInput = v.filter { it.isDigit() }.take(4) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = "天数",
            )
            Spacer(Modifier.height(12.dp))
            ConfirmButtons(
                confirmText = "保存",
                onConfirm = {
                    val days = customDaysInput.toIntOrNull()?.coerceIn(1, 3650)
                    if (days != null) {
                        repo.updateSettings { s -> s.copy(trashKeepDays = days) }
                        AppLog.info("回收站", "保留天数改为 $days 天（自定义）")
                    }
                    showCustomDays = false
                },
                onCancel = { showCustomDays = false },
            )
        }

        // 返回键：多选时先退出多选，别一按就退回上一页
        androidx.activity.compose.BackHandler(enabled = selection.isNotEmpty()) {
            selection = emptySet()
        }

        XunjiDialog(
            show = confirmBatchPurge,
            title = "彻底删除这 ${selection.size} 条？",
            summary = "从回收站里彻底删除，无法恢复",
            onDismissRequest = { confirmBatchPurge = false },
        ) {
            ConfirmButtons(
                confirmText = "彻底删除",
                onConfirm = {
                    val count = selection.size
                    selection.forEach { repo.purge(it) }
                    selection = emptySet()
                    confirmBatchPurge = false
                    showSnackbar("已彻底删除 $count 条")
                },
                onCancel = { confirmBatchPurge = false },
            )
        }

        val purgeTarget = confirmPurge
        XunjiDialog(
            show = purgeTarget != null,
            title = "彻底删除这条笔记？",
            summary = purgeTarget?.displayTitle,
            onDismissRequest = { confirmPurge = null },
        ) {
            ConfirmButtons(
                confirmText = "彻底删除",
                onConfirm = {
                    purgeTarget?.let { repo.purge(it.id) }
                    confirmPurge = null
                    showSnackbar("已彻底删除")
                },
                onCancel = { confirmPurge = null },
            )
        }

        XunjiDialog(
            show = confirmClearAll,
            title = "清空回收站？",
            summary = "共 ${trashed.size} 条笔记将被永久删除，无法恢复",
            onDismissRequest = { confirmClearAll = false },
        ) {
            ConfirmButtons(
                confirmText = "清空",
                onConfirm = {
                    repo.purgeAllTrashed()
                    confirmClearAll = false
                    showSnackbar("回收站已清空")
                },
                onCancel = { confirmClearAll = false },
            )
        }
    }
}

/** 选择按钮：生效的那颗用主题色实心，另一颗浅底。 */
@Composable
private fun ChoiceButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.main,
            color = if (active) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
        )
    }
}

// —— 回收站「保留天数」下拉的档位 ——
// 最后一档是「自定义…」：选中它不直接改设置，而是弹输入框填任意天数。
private val trashDayValues = listOf(1, 3, 7, 15, 30, 60, 90, 180, 365, 730, 3650)
private val trashDayLabels =
    trashDayValues.map { if (it % 365 == 0 && it >= 365) "${it / 365} 年" else "$it 天" } + "自定义…"

/** 当前天数命中哪一档；没命中就用「自定义…」那一档。 */
private fun trashDayIndex(days: Int): Int {
    val hit = trashDayValues.indexOf(days)
    return if (hit >= 0) hit else trashDayLabels.lastIndex
}

/**
 * 回收站里那条「还剩多久被自动清理」。
 *
 * 自动清理是启动时按天算的，所以这里也只报天数 —— 报「还有 3 天」比报精确到分钟更实在，
 * 免得用户盯着一个和实际清理时机不完全一致的倒计时。
 */
private fun trashCountdownText(deletedAt: Long, keepDays: Int): String {
    if (deletedAt <= 0L) return "保留天数未知"
    val keep = keepDays.coerceIn(1, 3650)
    val elapsedMs = (System.currentTimeMillis() - deletedAt).coerceAtLeast(0L)
    val elapsedDays = (elapsedMs / (24L * 60L * 60L * 1000L)).toInt()
    val left = keep - elapsedDays
    return when {
        left <= 0 -> "到期，下次启动清理"
        left == 1 -> "还有 1 天"
        left < 365 -> "还有 $left 天"
        else -> "还有 ${left / 365} 年多"
    }
}


/**
 * 回收站操作栏里的一颗（还原 / 彻底删除）。
 *
 * 尺寸与观感照抄主页多选栏那颗（`MultiSelectBar` 的 BarAction）：
 * 宽 60dp、图标 20dp、小字 11sp —— 两条栏在同一套视觉口径里。
 */
@Composable
private fun TrashBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    Column(
        modifier = Modifier
            .width(60.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
