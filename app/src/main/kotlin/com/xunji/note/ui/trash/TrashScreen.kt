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
    var showTrashChoice by remember { mutableStateOf(false) }
    // —— 自动清理：保留天数（从「综合功能」搬过来的，这里离回收站更近） ——
    var showCustomDays by remember { mutableStateOf(false) }
    var customDaysInput by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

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
                    title = "回收站",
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
                SettingsCard {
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
                        endActions = {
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
                            summary = smallHint(settings, "进回收站超过保留天数的笔记会被彻底删掉"),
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
            summary = "填 1 - 3650 之间的天数；进回收站超过这些天的笔记会被彻底删掉",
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
