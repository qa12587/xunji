package com.xunji.note.ui.tags

import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Note
import com.xunji.note.ui.components.TagChip
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.noteListItems
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.smallHint
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiDialog
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle

/**
 * 底栏那个「标签」页（主页式：大标题、无搜索框，与「收藏」同构）。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TagsScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    TagsPage(nav, showSnackbar, homeStyle = true)
}

/**
 * 设置里的「标签管理」：常规的**返回式**页面（顶栏是「返回 + 标题 + 数量」那种），
 * 与底栏那个主页式标签页是两个不同的页面 —— 用户明确要求分开。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TagsManageScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    TagsPage(nav, showSnackbar, homeStyle = false)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagsPage(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
    homeStyle: Boolean,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val tags = remember(notes) {
        // 排除私密空间（archived）：私密笔记的标签不该在标签页聚合出来，
        // 点进去更不该能看到它的正文 —— 这跟"私密空间与全局搜索隔离"是同一件事。
        notes.filter { !it.isDeleted && !it.archived }
            .flatMap { it.tags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    // —— 标签管理（长按标签弹「重命名 / 删除」）——
    var manageTag by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    val haptics = LocalXunjiHaptics.current

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        // 标签数量与排序会随笔记变化
        extraRecordSignal = {
            tags.size * 4096f + (tags.firstOrNull()?.hashCode() ?: 0)
        },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                if (!homeStyle) {
                    // —— 设置进来的「标签管理」：原来的常规页头（返回 + 标题 + 数量）——
                    SmallTopAppBar(
                        color = Color.Transparent,
                        title = "标签",
                        // 条数是「数据」，不跟小字开关走
                        subtitle = if (tags.isEmpty()) "还没有标签" else "共 ${tags.size} 个标签",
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
                    return@XunjiTopBarBandHost
                }
                // —— 底栏那个「标签」页：与主页其它页（笔记 / 待办 / 收藏）同一套大标题；
                // 它**没有搜索框**（搜索交给主页那个）。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 从设置里点进来的（返回栈不止一页）才给返回键；
                        // 作为底栏页时它和「笔记」平级，不该有返回。
                        if (nav.backStack.size > 1) {
                            IconButton(
                                onClick = { nav.pop() },
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                                minWidth = 36.dp,
                                minHeight = 36.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                    contentDescription = "返回",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = "标签",
                            style = MiuixTheme.textStyles.title1.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.weight(1f),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        val hint = if (tags.isEmpty()) {
                            subtitleOf(settings, "还没有标签")
                        } else {
                            subtitleOf(settings, "共 ${tags.size} 个标签")
                        }
                        if (hint.isNotBlank()) {
                            Text(
                                text = hint,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // 用 contentPadding 留出顶栏高度，这样列表能滚到顶栏后面，模糊带才有东西可糊
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
        ) {
            if (tags.isEmpty()) {
                item { EmptyHint("在笔记里添加标签后，这里会按标签聚合", emoji = "🏷️") }
            } else {
                item { SmallTitle("全部标签") }
                // 小米那种：一排排胶囊，点一下进对应标签
                item(key = "tag_chips") {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tags.forEach { (tag, count) ->
                            TagChip(
                                text = "#$tag",
                                count = count,
                                onClick = { nav.push(Route.TagNotes(tag)) },
                                onLongClick = {
                                    haptics.longPress()
                                    manageTag = tag
                                },
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(170.dp)) }
        }

        // —— 标签管理：长按标签后弹出的操作 ——
        val managing = manageTag
        XunjiBottomSheet(
            show = managing != null,
            onDismissRequest = { manageTag = null },
            title = if (managing != null) "#$managing" else "标签",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                SettingsCard {
                    // 删除放最左/最上（全项目统一：删除类操作永远排第一）
                    BasicComponent(
                        title = "删除标签",
                        summary = smallHint(settings, "标签会从所有笔记上摘掉，笔记本身不动"),
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            deleteTarget = managing
                            manageTag = null
                        },
                    )
                    BasicComponent(
                        title = "重命名标签",
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            renameInput = managing.orEmpty()
                            renameTarget = managing
                            manageTag = null
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        // 重命名
        val renaming = renameTarget
        XunjiDialog(
            show = renaming != null,
            title = "重命名标签",
            onDismissRequest = { renameTarget = null },
        ) {
            Column {
                TextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "标签名",
                )
                ConfirmButtons(
                    confirmText = "保存",
                    onConfirm = {
                        val target = renaming
                        val name = renameInput.trim().removePrefix("#").trim()
                        if (target != null && name.isNotEmpty()) {
                            val count = repo.renameTag(target, name)
                            showSnackbar("已重命名为 #$name（改了 $count 条笔记）")
                        }
                        renameTarget = null
                    },
                    onCancel = { renameTarget = null },
                )
            }
        }

        // 删除确认
        val deleting = deleteTarget
        XunjiDialog(
            show = deleting != null,
            title = "删除这个标签？",
            summary = deleting?.let { "#$it 会从所有用到它的笔记上摘掉，笔记本身不会被删" },
            onDismissRequest = { deleteTarget = null },
        ) {
            ConfirmButtons(
                confirmText = "删除",
                onConfirm = {
                    val target = deleting
                    if (target != null) {
                        val count = repo.deleteTag(target)
                        showSnackbar("已删除 #$target（改了 $count 条笔记）")
                    }
                    deleteTarget = null
                },
                onCancel = { deleteTarget = null },
            )
        }
    }
}

@Composable
fun TagNotesScreen(tag: String, nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val matched = remember(notes, tag) {
        notes.filter { !it.isDeleted && !it.archived && it.tags.contains(tag) }
            .sortedByDescending { it.updatedAt }
    }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "#$tag",
                    // 条数是「数据」，不跟小字开关走
                    subtitle = "${matched.size} 条笔记",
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            noteListItems(
                notes = matched,
                settings = settings,
                selection = emptySet(),
                onClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                onLongClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                emptyHint = "这个标签下还没有笔记",
            )
        }
    }
}
