package com.xunji.note.ui.folders

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Folder
import com.xunji.note.data.Note
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.noteListItems
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddFolder
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

@Composable
fun FoldersScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val foldersState by repo.folders.collectAsState()
    val folders = foldersState.sortedBy { it.order }
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()

    var showCreate by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Folder?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Folder?>(null) }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        // 新建/改名/隐藏文件夹都会改这个列表，不一定会滚动
        extraRecordSignal = {
            folders.size * 4096f + (folders.firstOrNull()?.id?.hashCode() ?: 0)
        },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "文件夹",
                    // 数量是「数据」，不跟小字开关走
                    subtitle = if (folders.isEmpty()) "还没有文件夹" else "${folders.size} 个文件夹",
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
                        IconButton(onClick = {
                            inputName = ""
                            showCreate = true
                        }) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.AddFolder.toImageVector(),
                                contentDescription = "新建文件夹",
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
            if (folders.isEmpty()) {
                item { EmptyHint("用文件夹给笔记分组，比如「工作」「读书」", emoji = "📁") }
            }
            item(key = "chip_all") {
                SettingsCard {
                BasicComponent(
                        title = "全部",
                        startAction = {
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Folder.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.primary,
                                )
                            }
                        },
                        endActions = {
                            IconButton(onClick = {
                                if (settings.showAllChip) {
                                    if (folders.count { !it.hidden } == 0) {
                                        showSnackbar("先建一个分类，才能隐藏「全部」")
                                    } else {
                                        repo.updateSettings { it.copy(showAllChip = false) }
                                        showSnackbar("已隐藏「全部」")
                                    }
                                } else {
                                    repo.updateSettings { it.copy(showAllChip = true) }
                                    showSnackbar("已显示「全部」")
                                }
                            }) {
                                Icon(
                                    imageVector = (
                                        if (settings.showAllChip) MiuixIcons.Symbol.Show else MiuixIcons.Symbol.Hide
                                        ).toImageVector(),
                                    contentDescription = if (settings.showAllChip) "隐藏" else "显示",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            }

            items(items = folders, key = { it.id }) { folder ->
                SettingsCard {
                BasicComponent(
                        modifier = Modifier.folderDragHandle(folder.id) { id, delta ->
                            repo.moveFolder(id, delta)
                        },
                        title = folder.name,
                        startAction = {
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Folder.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.primary,
                                )
                            }
                        },
                        endActions = {
                            IconButton(onClick = { deleteTarget = folder }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = {
                                repo.setFolderHidden(folder.id, !folder.hidden)
                                showSnackbar(
                                    if (folder.hidden) "已显示「${folder.name}」" else "已隐藏「${folder.name}」",
                                )
                            }) {
                                Icon(
                                    imageVector = (
                                        if (folder.hidden) MiuixIcons.Symbol.Hide else MiuixIcons.Symbol.Show
                                        ).toImageVector(),
                                    contentDescription = if (folder.hidden) "显示" else "隐藏",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = {
                                renameTarget = folder
                                renameText = folder.name
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Rename.toImageVector(),
                                    contentDescription = "重命名",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        onClick = { nav.push(Route.FolderNotes(folder.id)) },
                    )
                }
            }
            item { Spacer(Modifier.height(170.dp)) }
        }

        XunjiDialog(
            show = showCreate,
            title = "新建文件夹",
            onDismissRequest = { showCreate = false },
        ) {
            Column {
                TextField(
                    value = inputName,
                    onValueChange = { inputName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "文件夹名称",
                )
                ConfirmButtons(
                    confirmText = "创建",
                    onConfirm = {
                        val name = inputName.trim()
                        if (name.isNotEmpty()) {
                            repo.createFolder(name)
                            showSnackbar("已创建文件夹「$name」")
                        }
                        showCreate = false
                    },
                    onCancel = { showCreate = false },
                )
            }
        }

        val renaming = renameTarget
        XunjiDialog(
            show = renaming != null,
            title = "重命名文件夹",
            onDismissRequest = { renameTarget = null },
        ) {
            Column {
                TextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "文件夹名称",
                )
                ConfirmButtons(
                    confirmText = "保存",
                    onConfirm = {
                        val name = renameText.trim()
                        val target = renaming
                        if (target != null && name.isNotEmpty()) {
                            repo.renameFolder(target.id, name)
                            showSnackbar("已重命名为「$name」")
                        }
                        renameTarget = null
                    },
                    onCancel = { renameTarget = null },
                )
            }
        }

        val deleting = deleteTarget
        XunjiDialog(
            show = deleting != null,
            title = "删除文件夹？",
            summary = deleting?.let { "「${it.name}」里的笔记不会被删除，只取消分组" },
            onDismissRequest = { deleteTarget = null },
        ) {
            ConfirmButtons(
                confirmText = "删除",
                onConfirm = {
                    deleting?.let { repo.deleteFolder(it.id) }
                    deleteTarget = null
                    showSnackbar("文件夹已删除")
                },
                onCancel = { deleteTarget = null },
            )
        }
    }
}

@Composable
fun FolderNotesScreen(folderId: String, nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val folders by repo.folders.collectAsState()
    val settings by repo.settings.collectAsState()
    val folder = folders.firstOrNull { it.id == folderId }
    val matched = remember(notes, folderId) {
        // 排除私密空间（archived）：私密笔记不该从文件夹里露出来
        notes.filter { it.folderId == folderId && !it.isDeleted && !it.archived }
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
                    title = folder?.name ?: "文件夹",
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
                emptyHint = "这个文件夹还是空的，可以在笔记里「移动到文件夹」",
            )
        }
    }
}

/** 文件夹拖动排序：长按后上下拖，拖过一格就与相邻的分类换位。 */
@Composable
private fun Modifier.folderDragHandle(folderId: String, onMove: (String, Int) -> Unit): Modifier {
    val moveState = rememberUpdatedState(onMove)
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    var accum by remember { mutableFloatStateOf(0f) }
    return this.pointerInput(folderId) {
        detectDragGesturesAfterLongPress(
            onDragStart = { accum = 0f },
            onDragEnd = { accum = 0f },
            onDragCancel = { accum = 0f },
            onDrag = { change, amount ->
                change.consume()
                accum += amount.y
                if (accum > threshold) {
                    moveState.value(folderId, 1)
                    accum = 0f
                } else if (accum < -threshold) {
                    moveState.value(folderId, -1)
                    accum = 0f
                }
            },
        )
    }
}
