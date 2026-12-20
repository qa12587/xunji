package com.xunji.note.ui.home

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Lock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.components.xunjiScrollEndHaptic
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.util.NoteShare
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.MultiSelectBar
import com.xunji.note.ui.components.NoteCard
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.LocalMultiSelectActive
import com.xunji.note.ui.components.HomeMenu
import com.xunji.note.ui.components.LocalBottomBarHeight
import com.xunji.note.ui.components.noteGridItems
import com.xunji.note.ui.components.noteGalleryItems
import com.xunji.note.ui.components.noteListItems
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Close2
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import com.xunji.note.ui.components.TagChip
import com.xunji.note.ui.components.LocalXunjiHaptics
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextField
import com.xunji.note.ui.components.TagEditorPanel
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.XunjiDialog

@Composable
fun NotesScreen(
    nav: Navigator,
    snackbar: SnackbarHostState,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val foldersState by repo.folders.collectAsState()
    val settings by repo.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    // 主页的「标签」筛选：和文件夹筛选互斥（选了一个就把另一个清掉，避免两个条件叠一起
    // 让用户看不懂为什么列表是空的）
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var showTagFilterSheet by remember { mutableStateOf(false) }
    var showMoveSheet by remember { mutableStateOf(false) }
    // 左滑「移动」只动这一条；为 null 时表示是多选批量移动
    var moveSingleId by remember { mutableStateOf<String?>(null) }
    // 多选「标签」：批量给选中的笔记打标签
    val haptics = LocalXunjiHaptics.current
    var showTagSheet by remember { mutableStateOf(false) }
    var tagInput by remember { mutableStateOf("") }
    // 私密：主页列表拉到顶后继续下拉 → 进入「私密空间」页面（不再就地展开）
    val archivedCount = remember(notes) { notes.count { it.archived && !it.isDeleted } }
    val selectionActive = rememberUpdatedState(selection.isNotEmpty())
    val multiSelectActive = LocalMultiSelectActive.current
    // 多选状态下按返回：先退出多选，而不是直接跳走
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    LaunchedEffect(selection.isEmpty()) { multiSelectActive.value = selection.isNotEmpty() }
    DisposableEffect(Unit) { onDispose { multiSelectActive.value = false } }

    // 拖动排序
    var draggingFolderId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    val chipStepPx = with(LocalDensity.current) { 92.dp.toPx() }

    val folders = remember(foldersState) { foldersState.filter { !it.hidden }.sortedBy { it.order } }

    val visible = remember(
        notes, settings.sortMode, settings.sortDescending, settings.filterMode,
        selectedFolderId, selectedTag,
    ) {
        val base = notes.filter { !it.isDeleted && !it.archived }
            .filter { selectedFolderId == null || it.folderId == selectedFolderId }
            .filter { selectedTag == null || selectedTag in it.tags }
        val filtered = when (settings.filterMode) {
            1 -> base.filter { it.pinned }
            2 -> base.filter { it.starred }
            3 -> base.filter { it.todos.isNotEmpty() }
            else -> base
        }
        // 排序：自定义顺序（拖动排序，sortMode == 2）时按 orderIndex，其余按时间
        if (settings.sortMode == 2) {
            filtered.sortedWith(
                compareBy<Note> { it.orderIndex.takeIf { index -> index > 0 } ?: Int.MAX_VALUE }
                    .thenBy { it.updatedAt },
            )
        } else {
            val comparator = compareBy<Note> { if (settings.sortMode == 0) it.createdAt else it.updatedAt }
            if (settings.sortDescending) filtered.sortedWith(comparator.reversed())
            else filtered.sortedWith(comparator)
        }
    }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    // 下拉进入私密：整片内容跟着手指下移、露出顶部的「私密空间」入口（照小米那种做法），
    // 松手超过阈值进页面，没拉够弹回原位。
    val pullThreshold = with(LocalDensity.current) { 76.dp.toPx() }
    val pullOffset = remember { mutableFloatStateOf(0f) }
    var pulling by remember { mutableStateOf(false) }
    val listAtTop = rememberUpdatedState(listState)
    val pullEnabled = rememberUpdatedState(selection.isEmpty())
    // 松手后回弹（pulling=false 时从当前位置动画回 0）
    val reboundOffset by animateFloatAsState(
        targetValue = if (pulling) pullOffset.value else 0f,
        // 跟手时直接贴住（不平滑），松手才走 260ms 回弹
        animationSpec = if (pulling) snap() else tween(durationMillis = 260),
        label = "privatePullRebound",
    )
    val appliedOffset = if (pulling) pullOffset.value else reboundOffset
    val privatePullConnection = remember(pullThreshold) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val state = listAtTop.value
                val atTop = state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset <= 2
                if (pullEnabled.value && atTop && available.y > 0f) {
                    pulling = true
                    // 阻尼 0.55，拉到底就停住，别拉出屏幕
                    pullOffset.value = (pullOffset.value + available.y * 0.55f)
                        .coerceIn(0f, pullThreshold * 1.15f)
                } else if (available.y < 0f && pullOffset.value > 0f) {
                    pullOffset.value = (pullOffset.value + available.y).coerceAtLeast(0f)
                    if (pullOffset.value <= 0f) pulling = false
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val reached = pullOffset.value >= pullThreshold
                pulling = false
                if (reached) {
                    pullOffset.value = 0f
                    nav.push(Route.Private)
                }
                return Velocity.Zero
            }
        }
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        // 新建/删除/排序变化都不会滚动，但顶部内容会变 —— 用「条数 + 第一条 id」当信号（O(1)）
        extraRecordSignal = {
            visible.size * 4096f + (visible.firstOrNull()?.id?.hashCode() ?: 0)
        },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                if (selection.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 6.dp),
                    ) {
                        // 大标题 + 右侧操作
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "笔记",
                                style = MiuixTheme.textStyles.title1.copy(
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            // 多选 / 视图与排序：回到右上角
                            IconButton(onClick = { selection = visible.map { it.id }.toSet() }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(),
                                    contentDescription = "多选",
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Sort1.toImageVector(),
                                        contentDescription = "视图与排序",
                                    )
                                }
                                HomeMenu(
                                    expanded = menuExpanded,
                                    onDismiss = { menuExpanded = false },
                                    settings = settings,
                                    onUpdate = { transform -> repo.updateSettings(transform) },
                                    onOpenSettings = { nav.push(Route.Settings) },
                                    onOpenTimeline = { nav.push(Route.Timeline) },
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // 常驻搜索框：底色原来是 surface（和页面底色一样），所以只剩一行字、看不到框；
                        // 现在纯白底 + 淡描边 + 44dp 高，和设置页那个搜索框一套样式
                        // 常驻搜索框：整宽
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant)
                                .clickable { nav.push(Route.Search) }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "搜索",
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // 分类标签栏：文件夹入口 + 全部 + 自建分类（长按可拖动排序）
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    // 跟旁边「全部 / 密码」一样长：66dp 宽、38dp 高的药丸
                                    .width(66.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(MiuixTheme.colorScheme.surfaceVariant)
                                    .clickable { nav.push(Route.Folders) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Folder.toImageVector(),
                                    contentDescription = "分类管理",
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }

                            if (settings.showAllChip || folders.isEmpty()) {
                                CategoryChip(
                                    label = "全部",
                                    selected = selectedFolderId == null && selectedTag == null,
                                    onClick = {
                                        selectedFolderId = null
                                        selectedTag = null
                                    },
                                )
                            }

                            // 标签筛选入口：选了标签就显示「#标签名」，点一下能换/清
                            CategoryChip(
                                label = selectedTag?.let { "#$it" } ?: "标签",
                                selected = selectedTag != null,
                                onClick = { showTagFilterSheet = true },
                            )

                            folders.forEach { folder ->
                                val isDragging = draggingFolderId == folder.id
                                CategoryChip(
                                    label = folder.name,
                                    selected = selectedFolderId == folder.id,
                                    onClick = {
                                        selectedFolderId = folder.id
                                        selectedTag = null
                                    },
                                    modifier = Modifier
                                        .offset { IntOffset(if (isDragging) dragOffsetX.roundToInt() else 0, 0) }
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .pointerInput(folder.id) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    draggingFolderId = folder.id
                                                    dragOffsetX = 0f
                                                },
                                                onDrag = { change, delta ->
                                                    change.consume()
                                                    dragOffsetX += delta.x
                                                },
                                                onDragEnd = {
                                                    val shift = (dragOffsetX / chipStepPx).roundToInt()
                                                    if (shift != 0) repo.moveFolder(folder.id, shift)
                                                    draggingFolderId = null
                                                    dragOffsetX = 0f
                                                },
                                                onDragCancel = {
                                                    draggingFolderId = null
                                                    dragOffsetX = 0f
                                                },
                                            )
                                        },
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                    }
                } else {
                    // 多选顶栏：左 X、中间居中的「已选中 N 项」、右全选（照小米笔记）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp),
                    ) {
                        IconButton(
                            onClick = { selection = emptySet() },
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                                contentDescription = "退出多选",
                            )
                        }
                        Text(
                            text = "已选 ${selection.size} 项",
                            style = MiuixTheme.textStyles.main,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        // 全选 / 取消全选：已经全选时再点一下就是全部取消
                        val allSelected = visible.isNotEmpty() && selection.size == visible.size
                        IconButton(
                            onClick = {
                                selection = if (allSelected) emptySet() else visible.map { it.id }.toSet()
                            },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        ) {
                            Icon(
                                imageVector = if (allSelected) {
                                    MiuixIcons.Symbol.Close2.toImageVector()
                                } else {
                                    MiuixIcons.Symbol.SelectAll.toImageVector()
                                },
                                contentDescription = if (allSelected) "取消全选" else "全选",
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (selection.isNotEmpty()) {
                val archivedAll = selection.all { id -> notes.any { it.id == id && it.archived } }
                val pinnedAll = selection.all { id -> notes.any { it.id == id && it.pinned } }
                val starredAll = selection.all { id -> notes.any { it.id == id && it.starred } }
                MultiSelectBar(
                    archivedAll = archivedAll,
                    pinnedAll = pinnedAll,
                    starredAll = starredAll,
                    // 显示哪些、什么顺序，由「设置 → 外观与主题 → 多选操作栏」决定
                    order = settings.multiSelectOrder,
                    hidden = settings.multiSelectHidden,
                    onArchive = {
                        val target = !archivedAll
                        selection.forEach { repo.setArchived(it, target) }
                        showSnackbar(
                            if (target) {
                                "已设为私密 ${selection.size} 条"
                            } else {
                                "已取消私密 ${selection.size} 条"
                            },
                        )
                        selection = emptySet()
                    },
                    onPin = {
                        selection.forEach { repo.setPinned(it, !pinnedAll) }
                        showSnackbar(
                            if (pinnedAll) {
                                "已取消置顶 ${selection.size} 条"
                            } else {
                                "已置顶 ${selection.size} 条"
                            },
                        )
                        selection = emptySet()
                    },
                    onStar = {
                        selection.forEach { repo.setStarred(it, !starredAll) }
                        showSnackbar(
                            if (starredAll) {
                                "已取消收藏 ${selection.size} 条"
                            } else {
                                "已收藏 ${selection.size} 条"
                            },
                        )
                        selection = emptySet()
                    },
                    onMove = { showMoveSheet = true },
                    onTag = {
                        tagInput = ""
                        showTagSheet = true
                    },
                    onShare = {
                        // 多选分享：把选中的每条按纯文本拼成一段（多条之间用分隔线），
                        // 走系统分享面板。和编辑器里的「分享笔记」是同一份实现（NoteShare）。
                        val picked = notes.filter { it.id in selection }
                        if (picked.isNotEmpty()) {
                            val body = picked.joinToString("\n\n---\n\n") { note ->
                                NoteShare.toPlainText(
                                    title = note.displayTitle,
                                    content = note.content,
                                    todos = note.todos,
                                    tags = note.tags,
                                    isTodo = note.kind == NoteKind.Todo,
                                    images = note.images.size,
                                )
                            }
                            NoteShare.shareText(
                                context,
                                if (picked.size == 1) picked[0].displayTitle else "${picked.size} 条笔记",
                                body,
                            )
                        }
                        selection = emptySet()
                    },
                    onDelete = {
                        selection.forEach { repo.deleteNote(it) }
                        showSnackbar(
                            if (settings.useTrash) {
                                "已移到回收站 ${selection.size} 条"
                            } else {
                                "已删除 ${selection.size} 条"
                            },
                        )
                        selection = emptySet()
                    },
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val kind = if (settings.defaultNewKind == 1) NoteKind.Todo else NoteKind.Text
                    val note = repo.createNote(kind = kind)
                    // 标成草稿：如果进去什么都没写就返回，退出时会被丢掉
                    repo.markDraft(note.id)
                    nav.push(Route.Editor(note.id))
                },
                modifier = Modifier.padding(end = 6.dp, bottom = LocalBottomBarHeight.current),
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                    contentDescription = "新建笔记",
                )
            }
        },
    ) { padding ->
        // —— 主页「标签」筛选面板 ——
        XunjiBottomSheet(
            show = showTagFilterSheet,
            onDismissRequest = { showTagFilterSheet = false },
            title = "按标签筛选",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            val allTags = remember(notes) {
                notes.asSequence()
                    .filter { !it.isDeleted && !it.archived }
                    .flatMap { it.tags.asSequence() }
                    .distinct()
                    .sorted()
                    .toList()
            }
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                SettingsCard {
                    BasicComponent(
                        title = "全部标签（不筛选）",
                        onClick = {
                            selectedTag = null
                            showTagFilterSheet = false
                        },
                    )
                    allTags.forEach { tag ->
                        BasicComponent(
                            title = "#$tag",
                            summary = "${notes.count { !it.isDeleted && !it.archived && tag in it.tags }} 条笔记",
                            onClick = {
                                selectedTag = tag
                                selectedFolderId = null
                                showTagFilterSheet = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        XunjiBottomSheet(
            show = showMoveSheet,
            onDismissRequest = {
                showMoveSheet = false
                moveSingleId = null
            },
            title = "移动到",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            // 左滑单条移动 vs 多选批量移动，走同一个面板，只是目标集合不同
            val movingIds = moveSingleId?.let { setOf(it) } ?: selection
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                SettingsCard {
                    BasicComponent(
                        title = "无文件夹",
                        onClick = {
                            movingIds.forEach { repo.setFolder(it, null) }
                            showSnackbar("已移出文件夹 ${movingIds.size} 条")
                            selection = emptySet()
                            moveSingleId = null
                            showMoveSheet = false
                        },
                    )
                    folders.forEach { folder ->
                        BasicComponent(
                            title = folder.name,
                            onClick = {
                                movingIds.forEach { repo.setFolder(it, folder.id) }
                                showSnackbar("已移动到「${folder.name}」${movingIds.size} 条")
                                selection = emptySet()
                                moveSingleId = null
                                showMoveSheet = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        // —— 批量打标签（多选 → 标签）——
        XunjiBottomSheet(
            show = showTagSheet,
                onDismissRequest = {
                    showTagSheet = false
                    tagInput = ""
                },
                title = "标签",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            // 只有面板显示时才计算（见编辑器那边同样的说明）
            val usedTags = repo.notes.value
                .filter { !it.isDeleted }
                .flatMap { it.tags }
                .distinct()
            // 选中这些笔记**都**有的标签才算「已有」
            val selectedNotes = repo.notes.value.filter { it.id in selection }
            val sharedTags = usedTags.filter { tag -> selectedNotes.all { tag in it.tags } }
            Column {
                Spacer(Modifier.height(4.dp))
                TagEditorPanel(
                    input = tagInput,
                    onInputChange = { tagInput = it },
                    existingTags = sharedTags,
                    usedTags = usedTags,
                        onApply = { tags ->
                            selection.forEach { id ->
                                val current = repo.findNote(id)?.tags.orEmpty()
                                repo.setTags(id, (current + tags).distinct())
                            }
                            showSnackbar(
                                "已给 ${selection.size} 条加上 " +
                                    tags.joinToString(" ") { "#$it" },
                            )
                        },
                        onRemove = { tag ->
                            selection.forEach { id ->
                                val current = repo.findNote(id)?.tags.orEmpty()
                                repo.setTags(id, current - tag)
                            }
                        },
                        // 这行不是"使用说明"，而是操作范围（会影响几条笔记），保留
                        hint = "应用到已选 ${selection.size} 条",
                        existingTitle = "选中项已有的标签",
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

        // 下拉露出来的「私密空间」入口：位置固定在列表顶部，内容整体下移后它才露脸
        if (appliedOffset > 0.5f) {
            val progress = (appliedOffset / pullThreshold).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = with(LocalDensity.current) {
                            padding.calculateTopPadding() + 10.dp
                        },
                        start = 16.dp,
                        end = 16.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = progress
                            scaleX = 0.94f + 0.06f * progress
                            scaleY = 0.94f + 0.06f * progress
                        }
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (progress >= 1f) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.surfaceVariant
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Lock.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (progress >= 1f) {
                                MiuixTheme.colorScheme.onPrimary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "私密空间",
                            style = MiuixTheme.textStyles.main,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (progress >= 1f) {
                                "松开进入 · ${archivedCount} 条"
                            } else {
                                "继续下拉进入 · ${archivedCount} 条"
                            },
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (progress >= 1f) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            // 只有「自定义顺序 + 多选」（也就是真能拖卡片）时才锁滚动，否则拖动会被列表滚动吃掉
            // 画廊同样是整卡拖动，条件一致（listMode 0/1/2 都适用）
            userScrollEnabled = settings.sortMode != 2 || selection.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .xunjiScrollEndHaptic()
                .nestedScroll(privatePullConnection)
                // 下拉时整片内容跟着手指走（小米那种：下面跟着一起动）
                .graphicsLayer { translationY = appliedOffset },
            // 用 contentPadding 留出顶栏高度，这样列表能滚到顶栏后面，模糊带才有东西可糊
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 18.dp),
        ) {
            if (settings.listMode == 0) {
                noteGridItems(
                    notes = visible,
                    settings = settings,
                    selection = selection,
                    // 拖动排序只在「排序方式 = 自定义顺序」时可用：不再拖一下就偷偷改设置（用户反馈的「自动排序」）
                    onReorder = if (settings.sortMode == 2) {
                        { ids -> repo.applyManualOrder(ids) }
                    } else {
                        null
                    },
                    onClick = { note: Note ->
                        if (selection.isEmpty()) nav.push(Route.Editor(note.id))
                        else selection = selection.toggle(note.id)
                    },
                    // 长按也走 toggle：已选中的长按可以取消（不只是「加进选中」）
                    onLongClick = { note: Note -> selection = selection.toggle(note.id) },
                )
            } else if (settings.listMode == 2) {
                noteGalleryItems(
                    notes = visible,
                    settings = settings,
                    selection = selection,
                    onReorder = if (settings.sortMode == 2) {
                        { ids -> repo.applyManualOrder(ids) }
                    } else {
                        null
                    },
                    onClick = { note: Note ->
                        if (selection.isEmpty()) nav.push(Route.Editor(note.id))
                        else selection = selection.toggle(note.id)
                    },
                    onLongClick = { note: Note -> selection = selection.toggle(note.id) },
                    onMoveNote = { note: Note ->
                        moveSingleId = note.id
                        showMoveSheet = true
                    },
                    onDeleteNote = { note: Note ->
                        repo.deleteNote(note.id)
                        showSnackbar(if (settings.useTrash) "已移到回收站" else "已删除")
                    },
                )
            } else {
                noteListItems(
                    notes = visible,
                    settings = settings,
                    selection = selection,
                    // 拖动排序只在「排序方式 = 自定义顺序」时可用：不再拖一下就偷偷改设置（用户反馈的「自动排序」）
                    onReorder = if (settings.sortMode == 2) {
                        { ids -> repo.applyManualOrder(ids) }
                    } else {
                        null
                    },
                    onClick = { note: Note ->
                        if (selection.isEmpty()) nav.push(Route.Editor(note.id))
                        else selection = selection.toggle(note.id)
                    },
                    // 长按也走 toggle：已选中的长按可以取消（不只是「加进选中」）
                    onLongClick = { note: Note -> selection = selection.toggle(note.id) },
                    // 左滑：移动（单条走同一个面板）/ 删除（按设置决定进不进回收站）
                    onMoveNote = { note: Note ->
                        moveSingleId = note.id
                        showMoveSheet = true
                    },
                    onDeleteNote = { note: Note ->
                        repo.deleteNote(note.id)
                        showSnackbar(
                            if (settings.useTrash) "已移到回收站" else "已删除",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 未选中：实心白胶囊 + 一圈很淡的描边（纯白和背景只差一点点，不描边看不出来是胶囊）
    Box(
        modifier = modifier
            .widthIn(min = 62.dp)
            .clip(CircleShape)
            .background(
                if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            color = if (selected) {
                MiuixTheme.colorScheme.onPrimary
            } else {
                MiuixTheme.colorScheme.onSurface
            },
            maxLines = 1,
        )
    }
}


internal fun Set<String>.toggle(id: String): Set<String> =
    if (id in this) this - id else this + id
