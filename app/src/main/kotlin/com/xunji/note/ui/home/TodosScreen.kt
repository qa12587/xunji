package com.xunji.note.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.data.TodoItem
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.GroupTitle
import com.xunji.note.ui.components.LocalBottomBarHeight
import com.xunji.note.ui.components.LocalOverlayActive
import com.xunji.note.ui.components.XunjiDatePickerDialog
import com.xunji.note.ui.components.XunjiTimePickerDialog
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.util.formatFull
import com.xunji.note.util.ReminderScheduler
import top.yukonga.miuix.kmp.basic.BasicComponent
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.xunji.note.ui.components.xunjiScrollEndHaptic
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Remove1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/** 快速添加面板里的一行草稿。 */
private data class DraftTodo(val id: String, val text: String)

@Composable
fun TodosScreen(
    nav: Navigator,
    snackbar: SnackbarHostState,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val context = LocalContext.current
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val todoNotes = remember(notes) {
        notes.filter { !it.isDeleted && !it.archived && it.todos.isNotEmpty() }
            .sortedByDescending { it.updatedAt }
    }
    val total = todoNotes.sumOf { it.todos.size }
    val done = todoNotes.sumOf { it.todoDone }

    // 待删除的目标：整条待办清单 / 单条事项（长按触发，弹确认框）
    var deleteNoteTarget by remember { mutableStateOf<Note?>(null) }
    var deleteItemTarget by remember { mutableStateOf<Pair<String, TodoItem>?>(null) }

    // —— 快速添加面板（对齐小米笔记：底部一张白卡片，回车连续添加） ——
    var quickAddVisible by remember { mutableStateOf(false) }
    val drafts = remember { mutableStateListOf<DraftTodo>() }
    var draftReminderAt by remember { mutableStateOf(0L) }
    var focusDraftId by remember { mutableStateOf<String?>(null) }
    // 提醒时间：两步选（先日期、再时间）
    var reminderStep by remember { mutableIntStateOf(0) }
    var reminderYear by remember { mutableIntStateOf(0) }
    var reminderMonth by remember { mutableIntStateOf(1) }
    var reminderDay by remember { mutableIntStateOf(1) }

    fun newDraftId() = java.util.UUID.randomUUID().toString()

    fun openQuickAdd() {
        drafts.clear()
        val first = DraftTodo(newDraftId(), "")
        drafts.add(first)
        draftReminderAt = 0L
        focusDraftId = first.id
        quickAddVisible = true
    }

    fun closeQuickAdd() {
        quickAddVisible = false
        drafts.clear()
        draftReminderAt = 0L
        focusDraftId = null
    }

    // 面板打开时把底栏收起来（小米那套是用一层遮罩盖住整屏，底栏不该露在卡片后面）。
    // 用 LocalOverlayActive 而不是多选状态：见 LocalOverlayActive 的注释。
    val overlayActive = LocalOverlayActive.current
    LaunchedEffect(quickAddVisible) { overlayActive.value = quickAddVisible }
    // 离开这一页时务必恢复，否则底栏会一直藏着
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { overlayActive.value = false }
    }

    // 返回键：面板开着就先收面板
    androidx.activity.compose.BackHandler(enabled = quickAddVisible) { closeQuickAdd() }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        // 勾选待办不会滚动，但内容会变 —— 用「笔记数 + 已完成项数」当信号
        extraRecordSignal = {
            todoNotes.size + todoNotes.sumOf { note -> note.todos.count { it.done } }.toFloat()
        },
        containerColor = Color.Transparent,
        floatingActionButtonPosition = FabPosition.End,
        floatingActionButton = {
            // 面板打开时把 + 收起来：它画在最上层，会把面板右下角的「完成」按钮压住
            if (!quickAddVisible) {
                FloatingActionButton(
                    onClick = { openQuickAdd() },
                    modifier = Modifier.padding(end = 6.dp, bottom = LocalBottomBarHeight.current),
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = "新建待办清单",
                    )
                }
            }
        },
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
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
                        Text(
                            text = "待办",
                            style = MiuixTheme.textStyles.title1.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.weight(1f),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        // 主页的完成度是「数据」，不跟小字开关走
                        val hint = "已完成 $done / $total"
                        if (hint.isNotBlank()) {
                            Text(
                                text = hint,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // 常驻搜索框：和主页那个一套样式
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

                    Spacer(Modifier.height(14.dp))
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                // 甩到尽头时给一次触感（配合顶栏渐进模糊，滚动到边界这件事「有回应」）
                modifier = Modifier.fillMaxSize().xunjiScrollEndHaptic(),
                // 用 contentPadding 留出顶栏高度，这样列表能滚到顶栏后面，模糊带才有东西可糊
                contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
            ) {
                if (todoNotes.isEmpty()) {
                    item { EmptyHint("点右下角的 + 新建一条待办清单", emoji = "✅") }
                    return@LazyColumn
                }
                todoNotes.forEach { note ->
                    item(key = "header_${note.id}") {
                        // 长按这条待办清单的标题 → 删除整条清单
                        GroupTitle(
                            text = note.displayTitle,
                            onLongClick = { deleteNoteTarget = note },
                        )
                    }
                    items(items = note.todos, key = { "${note.id}_${it.id}" }) { item ->
                        TodoLine(
                            item = item,
                            onClickText = {
                                if (item.text.isNotBlank()) nav.push(Route.Editor(note.id))
                            },
                            onToggle = { checked -> repo.setTodoDone(note.id, item.id, checked) },
                            onLongClick = { deleteItemTarget = note.id to item },
                        )
                    }
                }
                item(key = "footer_space") { Spacer(Modifier.height(170.dp)) }
            }

            // —— 快速添加面板：照小米笔记（底部白卡片 + 回车连续添加 + 设置提醒 / 完成） ——
            if (quickAddVisible) {
                // 遮罩：点空白处收起（未输入任何内容时）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // 遮罩浓度照小米：dialog_root_bg_color = #33000000（20% 黑）
                        .background(Color.Black.copy(alpha = 0.20f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { closeQuickAdd() },
                )

                QuickAddPanel(
                    drafts = drafts,
                    reminderAt = draftReminderAt,
                    focusDraftId = focusDraftId,
                    onDraftChange = { id, text ->
                        val i = drafts.indexOfFirst { it.id == id }
                        if (i >= 0) drafts[i] = drafts[i].copy(text = text)
                    },
                    onDraftSubmit = { id ->
                        // 回车：在当前行后面插一条空行并聚焦（连续添加）
                        val i = drafts.indexOfFirst { it.id == id }
                        val next = DraftTodo(newDraftId(), "")
                        drafts.add(if (i >= 0) i + 1 else drafts.size, next)
                        if (i >= 0 && drafts[i].text.isBlank()) drafts.removeAt(i)
                        focusDraftId = next.id
                    },
                    onDraftDelete = { id ->
                        if (drafts.size > 1) drafts.removeAll { it.id == id }
                        else {
                            val i = drafts.indexOfFirst { it.id == id }
                            if (i >= 0) drafts[i] = drafts[i].copy(text = "")
                        }
                    },
                    onFocusHandled = { focusDraftId = null },
                    onDone = {
                        val items = drafts.map { it.text.trim() }.filter { it.isNotBlank() }
                        if (items.isEmpty()) {
                            showSnackbar("先写点什么吧")
                        } else {
                            val note = repo.createNote(kind = NoteKind.Todo)
                            val todoItems = items.map {
                                TodoItem(id = java.util.UUID.randomUUID().toString(), text = it)
                            }
                            repo.updateNote(note.id) { it.copy(todos = todoItems) }
                            if (draftReminderAt > 0) {
                                repo.setReminder(note.id, draftReminderAt)
                                repo.findNote(note.id)?.let { ReminderScheduler.schedule(context, it) }
                            }
                            showSnackbar(
                                if (draftReminderAt > 0) "已添加 ${items.size} 条待办，并设了提醒"
                                else "已添加 ${items.size} 条待办",
                            )
                            closeQuickAdd()
                        }
                    },
                    onPickReminder = {
                        val base = if (draftReminderAt > System.currentTimeMillis()) {
                            draftReminderAt
                        } else {
                            System.currentTimeMillis() + 60 * 60 * 1000L
                        }
                        val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
                        reminderYear = c.get(java.util.Calendar.YEAR)
                        reminderMonth = c.get(java.util.Calendar.MONTH) + 1
                        reminderDay = c.get(java.util.Calendar.DAY_OF_MONTH)
                        reminderStep = 1
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // —— 删除整条待办清单 ——
            XunjiDialog(
                show = deleteNoteTarget != null,
                title = if (settings.useTrash) "移到回收站？" else "删除这条待办清单？",
                summary = deleteNoteTarget?.displayTitle,
                onDismissRequest = { deleteNoteTarget = null },
            ) {
                val target = deleteNoteTarget
                ConfirmButtons(
                    confirmText = if (settings.useTrash) "移到回收站" else "删除",
                    cancelText = "取消",
                    onConfirm = {
                        target?.let { repo.deleteNote(it.id) }
                        deleteNoteTarget = null
                        showSnackbar(if (settings.useTrash) "已移到回收站" else "已删除")
                    },
                    onCancel = { deleteNoteTarget = null },
                )
            }

            // —— 删除单条事项 ——
            XunjiDialog(
                show = deleteItemTarget != null,
                title = "删除这条事项？",
                summary = deleteItemTarget?.second?.text?.ifBlank { "未命名事项" },
                onDismissRequest = { deleteItemTarget = null },
            ) {
                val target = deleteItemTarget
                ConfirmButtons(
                    confirmText = "删除",
                    cancelText = "取消",
                    onConfirm = {
                        target?.let { (noteId, item) -> repo.deleteTodo(noteId, item.id) }
                        deleteItemTarget = null
                        showSnackbar("已删除事项")
                    },
                    onCancel = { deleteItemTarget = null },
                )
            }
        }

        // 提醒时间：两步滚轮（日期 → 时间）
        XunjiDatePickerDialog(
            show = reminderStep == 1,
            initialMillis = if (draftReminderAt > System.currentTimeMillis()) {
                draftReminderAt
            } else {
                System.currentTimeMillis() + 60 * 60 * 1000L
            },
            onDismiss = { reminderStep = 0 },
            onConfirm = { y, m, d ->
                reminderYear = y
                reminderMonth = m
                reminderDay = d
                reminderStep = 2
            },
        )
        XunjiTimePickerDialog(
            show = reminderStep == 2,
            initialHour = 9,
            initialMinute = 0,
            onDismiss = { reminderStep = 0 },
            onConfirm = { hour, minute ->
                reminderStep = 0
                val cal = java.util.Calendar.getInstance()
                cal.set(reminderYear, reminderMonth - 1, reminderDay, hour, minute, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                draftReminderAt = cal.timeInMillis
            },
        )
    }

}

/**
 * 快速添加面板（照小米笔记 `todo_edit_panel_bg` + `new_todo_edit_layout`）：
 *
 * - 白底卡片、圆角 36dp、左右各 12dp、内容左右内距 24dp
 * - 每行：勾选框 + 单行输入；占位「回车即可连续添加待办」；回车 = 在其后插一条空行并聚焦
 * - 底部一行：「设置提醒」胶囊（圆角 30dp / 高 32dp / 6% 黑底）+「完成」按钮（同尺寸，主色时可用）
 */
@Composable
private fun QuickAddPanel(
    drafts: List<DraftTodo>,
    reminderAt: Long,
    focusDraftId: String?,
    onDraftChange: (String, String) -> Unit,
    onDraftSubmit: (String) -> Unit,
    onDraftDelete: (String) -> Unit,
    onFocusHandled: () -> Unit,
    onPickReminder: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val pillBg = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val hasText = drafts.any { it.text.isNotBlank() }
    val haptics = LocalXunjiHaptics.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(36.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 24.dp, vertical = 24.dp),
    ) {
        Column(modifier = Modifier.heightIn(min = 96.dp)) {
            drafts.forEachIndexed { index, draft ->
                val requester = remember(draft.id) { FocusRequester() }
                LaunchedEffect(focusDraftId) {
                    if (focusDraftId == draft.id) {
                        runCatching { requester.requestFocus() }
                        onFocusHandled()
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 勾选框（和小米一致的圆角方框；面板里仅作视觉，勾选状态留给正式列表）
                    val boxShape = RoundedCornerShape(6.dp)
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(boxShape)
                            .border(1.4.dp, hintColor.copy(alpha = 0.5f), boxShape),
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (draft.text.isEmpty()) {
                            Text(
                                // 面板不能用小字提示开关挡掉：这是输入提示，必须常显
                                text = "回车即可连续添加待办",
                                style = MiuixTheme.textStyles.main.copy(fontSize = 16.sp),
                                color = hintColor,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                        BasicTextField(
                            value = draft.text,
                            onValueChange = { onDraftChange(draft.id, it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(requester),
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                color = MiuixTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                // 回车连续添加：每加一条给一次键盘触感
                                haptics.keyTap()
                                onDraftSubmit(draft.id)
                            }),
                            decorationBox = { inner -> Box(modifier = Modifier.padding(vertical = 8.dp)) { inner() } },
                        )
                    }
                    if (drafts.size > 1) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Remove1.toImageVector(),
                            contentDescription = "删除这一行",
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onDraftDelete(draft.id) },
                            tint = hintColor.copy(alpha = 0.55f),
                        )
                    }
                }
                if (index == drafts.lastIndex) Spacer(Modifier.height(4.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            // 设置提醒：胶囊（圆角 30dp、高 32dp、6% 黑底）
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .background(pillBg)
                    .clickable(onClick = onPickReminder)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Alarm.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (reminderAt > 0) com.xunji.note.util.formatFull(reminderAt) else "设置提醒",
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 14.sp),
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.weight(1f))

            // 完成：没内容时是灰的、不可点（和小米一致）
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .background(if (hasText) MiuixTheme.colorScheme.primary else pillBg)
                    .clickable(enabled = hasText) {
                        haptics.tap()
                        onDone()
                    }
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "完成",
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = if (hasText) MiuixTheme.colorScheme.onPrimary else hintColor,
                )
            }
        }
    }
}

@Composable
private fun TodoLine(
    item: TodoItem,
    onClickText: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onLongClick: () -> Unit,
) {
    // 用我们自己的 combinedClickable 包一层（BasicComponent 只有 onClick，没有长按），
    // 这样点一下切换完成、长按弹出「删除这条事项」
    val haptics = LocalXunjiHaptics.current
    Box(
        modifier = Modifier.combinedClickable(
            onClick = {
                haptics.toggle(!item.done)
                onToggle(!item.done)
            },
            onLongClick = {
                haptics.longPress()
                onLongClick()
            },
        ),
    ) {
        BasicComponent(
            title = item.text.ifBlank { "未命名事项" },
            onClick = null,
            startAction = {
                Checkbox(
                    state = if (item.done) androidx.compose.ui.state.ToggleableState.On
                    else androidx.compose.ui.state.ToggleableState.Off,
                    onClick = {
                        haptics.toggle(!item.done)
                        onToggle(!item.done)
                    },
                )
            },
            bottomAction = null,
        )
    }
}

@Composable
internal fun TodoTextPreview(text: String, done: Boolean) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.main,
        color = if (done) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.onSurface,
        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
    )
}

@Composable
internal fun NoteRowClickable(note: Note, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = note.displayTitle, style = MiuixTheme.textStyles.main)
        Spacer(Modifier.width(8.dp))
    }
}
