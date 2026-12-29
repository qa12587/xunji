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
import androidx.compose.ui.unit.DpSize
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
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiBottomSheet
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

    // —— 多层级（2026-12-24）——
    // 正在给哪个文件夹新建**子**文件夹（null 且 showCreate 为真 = 建顶层）
    var createUnder by remember { mutableStateOf<Folder?>(null) }
    // 每行的「更多」面板：先由 RowScope 里的那颗 ⋯ 打开
    var moreTarget by remember { mutableStateOf<Folder?>(null) }
    // 「移动到…」的目标选择面板
    var moveTarget by remember { mutableStateOf<Folder?>(null) }

    // 树形展示：父在前、子紧跟其后（顺序与 repo.allFoldersOrdered 一致）
    val tree = remember(foldersState) {
        val out = ArrayList<Folder>()
        fun walk(parentId: String?) {
            foldersState.filter { it.parentId == parentId }.sortedBy { it.order }.forEach {
                out += it
                walk(it.id)
            }
        }
        walk(null)
        // 孤儿（父已被删）也要显示，不能凭空消失
        foldersState.filterNot { it in out }.forEach { out += it }
        out
    }
    /** 层级缩进：每深一层缩 18dp，最多缩 5 层（再深就靠路径小字辨认）。 */
    fun indentOf(folder: Folder): androidx.compose.ui.unit.Dp {
        val all = foldersState
        var cursor: Folder? = folder
        var depth = 0
        var guard = 0
        while (cursor?.parentId != null && guard < 64) {
            cursor = all.firstOrNull { it.id == cursor?.parentId }
            depth++
            guard++
        }
        return (minOf(depth, 5) * 18).dp
    }
    /** 某文件夹及其子文件夹里的笔记总数（界面显示这个更有意义）。 */
    fun countDeep(folderId: String): Int {
        val all = foldersState
        fun desc(id: String): List<String> {
            val ids = ArrayList<String>()
            fun walk(p: String) {
                all.filter { it.parentId == p }.forEach { ids += it.id; walk(it.id) }
            }
            walk(id)
            return ids
        }
        val ids = desc(folderId) + folderId
        return notes.count { it.folderId in ids && !it.isDeleted }
    }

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

            items(items = tree, key = { it.id }) { folder ->
                SettingsCard(modifier = Modifier.padding(start = indentOf(folder))) {
                BasicComponent(
                        modifier = Modifier.folderDragHandle(folder.id) { id, delta ->
                            repo.moveFolder(id, delta)
                        },
                        title = folder.name,
                        // 第二行小字：层级越深越有用 —— 能一眼看出它在谁下面、装了多少条
                        summary = buildString {
                            append("${countDeep(folder.id)} 条笔记")
                            val all = foldersState
                            val parent = folder.parentId?.let { pid -> all.firstOrNull { it.id == pid } }
                            if (parent != null) append(" · 在「${parent.name}」里")
                        },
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
                            // 「新建子文件夹 / 移动到」这类**层级操作**收进这颗 ⋯ 里：
                            // 直接摆成图标的话一行要挤 5 颗，太窄了（删除仍然在最左，位置没动）。
                            IconButton(onClick = { moreTarget = folder }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                    contentDescription = "更多",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        // 顺手把主页的选中文件夹记成它：这样从这边进去、再返回主页时，
                        // 主页停在这个文件夹上（而不是被兜底规则顶成第一个）。
                        // （2026-12-26 用户：「我是从密码那个标签进去的，返回怎么回到生活那个标签了」）
                        onClick = {
                            repo.updateSettings { it.copy(homeFolderId = folder.id) }
                            nav.push(Route.FolderNotes(folder.id))
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(170.dp)) }
        }

        XunjiDialog(
            show = showCreate,
            title = if (createUnder == null) "新建文件夹" else "新建子文件夹",
            summary = createUnder?.let { "建在「${repo.folderPath(it.id) ?: it.name}」里面" },
            onDismissRequest = { showCreate = false; createUnder = null },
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
                        // ⚠️ 必须先落成局部变量再判空：`createUnder` 是 remember 委派属性，
                        //    Kotlin 的智能转换对委派属性不生效（编译器明确拒绝）。
                        val under = createUnder
                        if (name.isNotEmpty()) {
                            // 建在 under 下面；它是 null 时就是顶层（与从前一致）
                            repo.createFolder(name, under?.id)
                            showSnackbar(
                                if (under == null) "已创建文件夹「$name」"
                                else "已在「${under.name}」里创建「$name」",
                            )
                        }
                        showCreate = false
                        createUnder = null
                    },
                    onCancel = { showCreate = false; createUnder = null },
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
        // 有子文件夹时必须**说清楚它们也会一起没** —— 不然用户以为只删了当前这一层
        val deletingChildren = deleting?.let { repo.descendantsOf(it.id).size } ?: 0
        XunjiDialog(
            show = deleting != null,
            title = "删除文件夹？",
            summary = deleting?.let {
                if (deletingChildren > 0) {
                    "「${it.name}」和它下面的 $deletingChildren 个子文件夹都会被删除；" +
                        "里面的笔记不会被删除，只取消分组"
                } else {
                    "「${it.name}」里的笔记不会被删除，只取消分组"
                }
            },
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

        // —— 每行的「更多」面板 ——
        val more = moreTarget
        XunjiBottomSheet(
            show = more != null,
            title = more?.let { repo.folderPath(it.id) ?: it.name },
            onDismissRequest = { moreTarget = null },
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                BasicComponent(
                    title = "新建子文件夹",
                    summary = "在这个文件夹里面再建一层",
                    onClick = {
                        moreTarget = null
                        createUnder = more
                        inputName = ""
                        showCreate = true
                    },
                )
                BasicComponent(
                    title = "移动到…",
                    summary = "挪到别的文件夹下面，或挪回顶层",
                    onClick = {
                        moreTarget = null
                        moveTarget = more
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        // —— 「移动到…」的目标选择 ——
        val moving = moveTarget
        XunjiBottomSheet(
            show = moving != null,
            title = "把「${moving?.name.orEmpty()}」移动到",
            onDismissRequest = { moveTarget = null },
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                if (moving != null && moving.parentId != null) {
                    BasicComponent(
                        title = "顶层",
                        summary = "挪出来，和别的文件夹平级",
                        onClick = {
                            val ok = repo.moveFolderTo(moving.id, null)
                            moveTarget = null
                            showSnackbar(if (ok) "已移到顶层" else "移动失败")
                        },
                    )
                }
                // 候选 = 除「自己 + 自己的后代」以外的所有文件夹 ——
                // 把一个文件夹挪进它自己的子文件夹里会成环，之后整棵树都遍历不出来，
                // 所以这里直接不给这个选项（repo.moveFolderTo 里还有第二道保护）。
                val candidates = remember(moving, foldersState) {
                    if (moving == null) {
                        emptyList()
                    } else {
                        val banned = repo.descendantsOf(moving.id).toSet() + moving.id
                        foldersState.filterNot { it.id in banned }
                            .map { it to (repo.folderPath(it.id) ?: it.name) }
                    }
                }
                val movingFolder = moving
                candidates.forEach { (candidate, path) ->
                    BasicComponent(
                        title = path,
                        summary = "${countDeep(candidate.id)} 条笔记",
                        onClick = {
                            if (movingFolder == null) return@BasicComponent
                            val ok = repo.moveFolderTo(movingFolder.id, candidate.id)
                            moveTarget = null
                            showSnackbar(
                                if (ok) "已移动到「${candidate.name}」" else "不能移动到它自己里面",
                            )
                        },
                    )
                }
                val moveHint = smallHint(settings, "没有别的文件夹可放；先建一个再来")
                if (candidates.isEmpty() && moveHint != null) {
                    Text(
                        text = moveHint,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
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
    // 子文件夹（多层级）：先列子文件夹，再列这个文件夹自己的笔记
    val children = remember(folders, folderId) {
        folders.filter { it.parentId == folderId }.sortedBy { it.order }
    }
    /** 某个文件夹及其子孙里的笔记数（界面显示用）。 */
    fun countDeep(folderId: String): Int {
        fun desc(id: String): List<String> {
            val ids = ArrayList<String>()
            fun walk(p: String) {
                folders.filter { it.parentId == p }.forEach { ids += it.id; walk(it.id) }
            }
            walk(id)
            return ids
        }
        return notes.count { it.folderId in desc(folderId) + folderId && !it.isDeleted }
    }
    // 面包屑：在标题上方把「上级 / 上级 / 当前」摊开 —— 深层级下才知道自己在哪
    val breadcrumb = repo.folderPath(folderId)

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
                    subtitle = buildString {
                        append("${matched.size} 条笔记")
                        if (children.isNotEmpty()) append(" · ${children.size} 个子文件夹")
                        // 深层级时把路径写在小字里（浅层级就不用，免得啰嗦）
                        if (repo.folderDepth(folderId) > 0 && breadcrumb != null) {
                            append(" · ").append(breadcrumb)
                        }
                    },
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
            // 先列子文件夹（点进去就是下一层）
            if (children.isNotEmpty()) {
                item(key = "children_title") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "子文件夹",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 6.dp),
                    )
                }
                items(items = children, key = { "child_${it.id}" }) { child ->
                    SettingsCard {
                        BasicComponent(
                            title = child.name,
                            summary = "${countDeep(child.id)} 条笔记",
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
                            onClick = {
                                repo.updateSettings { it.copy(homeFolderId = child.id) }
                                nav.push(Route.FolderNotes(child.id))
                            },
                        )
                    }
                }
                if (matched.isNotEmpty()) {
                    item(key = "notes_title") {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "笔记",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                }
            }
            noteListItems(
                notes = matched,
                settings = settings,
                selection = emptySet(),
                onClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                onLongClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                emptyHint = if (children.isNotEmpty()) {
                    "这个文件夹里还没有直接的笔记（子文件夹里的在上面）"
                } else {
                    "这个文件夹还是空的，可以在笔记里「移动到」"
                },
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
