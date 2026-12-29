package com.xunji.note.ui.components

import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInteropFilter
import android.view.MotionEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xunji.note.data.AppLog
import com.xunji.note.data.AppSettings
import com.xunji.note.data.Note
import com.xunji.note.util.formatGroupTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.MoveFile
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 列表模式：置顶区 + 按日期分组。多选模式下按住卡片上下拖可换位。 */
fun LazyListScope.noteListItems(
    notes: List<Note>,
    settings: AppSettings,
    selection: Set<String>,
    onClick: (Note) -> Unit,
    onLongClick: (Note) -> Unit,
    emptyHint: String = "点右下角的 + 写下第一条寻记",
    onReorder: ((List<String>) -> Unit)? = null,
    /** 搜索关键词：命中的部分在卡片上涂底色。 */
    highlight: String = "",
    /** 左滑快捷操作：移到文件夹（传了才有这一项）。 */
    onMoveNote: ((Note) -> Unit)? = null,
    /** 左滑快捷操作：删除。 */
    onDeleteNote: ((Note) -> Unit)? = null,
) {
    if (notes.isEmpty()) {
        item(key = "empty") { EmptyHint(emptyHint) }
        return
    }
    val pinned = notes.filter { it.pinned }
    val rest = notes.filterNot { it.pinned }
    val allIds = notes.map { it.id }

    if (pinned.isNotEmpty()) {
        item(key = "header_pinned") { GroupTitle("置顶") }
        items(items = pinned, key = { it.id }) { note ->
            SwipeableNoteCard(
                note = note,
                settings = settings,
                selection = selection,
                highlight = highlight,
                onOpen = { onClick(note) },
                onLongPress = { onLongClick(note) },
                dragModifier = dragHandle(note.id, allIds, selection.isNotEmpty(), onReorder),
                showDragHandle = onReorder != null && selection.isNotEmpty(),
                onMove = onMoveNote,
                onDelete = onDeleteNote,
            )
        }
    }

    // 按标题排序时不按日期分组（标题顺序跨日期，再套日期分组会很乱）
    val groups: Map<String?, List<Note>> = if (settings.sortMode == 3) {
        mapOf(null to rest)
    } else {
        rest.groupBy { formatGroupTitle(if (settings.sortMode == 0) it.createdAt else it.updatedAt) }
    }
    groups.forEach { (title, list) ->
        if (title != null) item(key = "header_$title") { GroupTitle(title) }
        items(items = list, key = { it.id }) { note ->
            SwipeableNoteCard(
                note = note,
                settings = settings,
                selection = selection,
                highlight = highlight,
                onOpen = { onClick(note) },
                onLongPress = { onLongClick(note) },
                dragModifier = dragHandle(note.id, allIds, selection.isNotEmpty(), onReorder),
                showDragHandle = onReorder != null && selection.isNotEmpty(),
                onMove = onMoveNote,
                onDelete = onDeleteNote,
            )
        }
    }

    item(key = "footer_space") { Spacer(Modifier.height(170.dp)) }
}

/** 画廊模式：一行一张宽卡（有图铺图、无图多显示几行正文）。 */
fun LazyListScope.noteGalleryItems(
    notes: List<Note>,
    settings: AppSettings,
    selection: Set<String>,
    onClick: (Note) -> Unit,
    onLongClick: (Note) -> Unit,
    emptyHint: String = "点右下角的 + 写下第一条寻记",
    onReorder: ((List<String>) -> Unit)? = null,
    highlight: String = "",
    onMoveNote: ((Note) -> Unit)? = null,
    onDeleteNote: ((Note) -> Unit)? = null,
) {
    if (notes.isEmpty()) {
        item(key = "gallery_empty") { EmptyHint(emptyHint) }
        return
    }
    val pinned = notes.filter { it.pinned }
    val rest = notes.filterNot { it.pinned }
    val allIds = notes.map { it.id }

    if (pinned.isNotEmpty()) {
        item(key = "gallery_header_pinned") { GroupTitle("置顶") }
        items(items = pinned, key = { it.id }) { note ->
            GalleryRow(
                note = note,
                settings = settings,
                selection = selection,
                highlight = highlight,
                onOpen = { onClick(note) },
                onLongPress = { onLongClick(note) },
                dragModifier = dragHandle(note.id, allIds, selection.isNotEmpty(), onReorder),
                showDragHandle = onReorder != null && selection.isNotEmpty(),
                onMove = onMoveNote,
                onDelete = onDeleteNote,
            )
        }
    }

    val groups: Map<String?, List<Note>> = if (settings.sortMode == 3) {
        mapOf(null to rest)
    } else {
        rest.groupBy { formatGroupTitle(if (settings.sortMode == 0) it.createdAt else it.updatedAt) }
    }
    groups.forEach { (title, list) ->
        if (title != null) item(key = "gallery_header_$title") { GroupTitle(title) }
        items(items = list, key = { it.id }) { note ->
            GalleryRow(
                note = note,
                settings = settings,
                selection = selection,
                highlight = highlight,
                onOpen = { onClick(note) },
                onLongPress = { onLongClick(note) },
                dragModifier = dragHandle(note.id, allIds, selection.isNotEmpty(), onReorder),
                showDragHandle = onReorder != null && selection.isNotEmpty(),
                onMove = onMoveNote,
                onDelete = onDeleteNote,
            )
        }
    }

    item(key = "gallery_footer_space") { Spacer(Modifier.height(170.dp)) }
}

/** 画廊里的一行：外面套一层左滑（和列表视图同一套）。 */
@Composable
private fun GalleryRow(
    note: Note,
    settings: AppSettings,
    selection: Set<String>,
    highlight: String,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    dragModifier: Modifier,
    showDragHandle: Boolean,
    onMove: ((Note) -> Unit)?,
    onDelete: ((Note) -> Unit)?,
) {
    val selected = note.id in selection
    var revealed by remember(note.id) { mutableStateOf(false) }
    val actionsEnabled = !selected && selection.isEmpty() && (onMove != null || onDelete != null)
    // 外边距由 NoteGalleryCard 自带（和 NoteCard 同口径），这里不要再加一层，
    // 否则左滑按钮的缩进会和卡片对不齐。

    if (!actionsEnabled) {
        NoteGalleryCard(
            note = note,
            settings = settings,
            selected = selected,
            onClick = onOpen,
            onLongClick = onLongPress,
            dragModifier = dragModifier,
            showDragHandle = showDragHandle,
        )
        return
    }

    SwipeRevealRow(
        revealed = revealed,
        onRevealedChange = { revealed = it },
        actions = buildList {
            onMove?.let { callback ->
                add(
                    SwipeAction(
                        label = "移动",
                        color = MiuixTheme.colorScheme.primary,
                        icon = MiuixIcons.Symbol.MoveFile.toImageVector(),
                        onClick = { callback(note) },
                    ),
                )
            }
            onDelete?.let { callback ->
                add(
                    SwipeAction(
                        label = "删除",
                        color = MiuixTheme.colorScheme.error,
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        onClick = { callback(note) },
                    ),
                )
            }
        },
    ) {
        NoteGalleryCard(
            note = note,
            settings = settings,
            selected = selected,
            onClick = { if (revealed) revealed = false else onOpen() },
            onLongClick = onLongPress,
            dragModifier = dragModifier,
            showDragHandle = showDragHandle,
        )
    }
}

/** 宫格模式：两列等宽小卡片（拖动时整行一起走）。 */
fun LazyListScope.noteGridItems(
    notes: List<Note>,
    settings: AppSettings,
    selection: Set<String>,
    onClick: (Note) -> Unit,
    onLongClick: (Note) -> Unit,
    emptyHint: String = "点右下角的 + 写下第一条寻记",
    onReorder: ((List<String>) -> Unit)? = null,
) {
    if (notes.isEmpty()) {
        item(key = "grid_empty") { EmptyHint(emptyHint) }
        return
    }
    val pinned = notes.filter { it.pinned }
    val rest = notes.filterNot { it.pinned }
    val allIds = notes.map { it.id }

    if (pinned.isNotEmpty()) {
        item(key = "grid_header_pinned") { GroupTitle("置顶") }
        items(items = pinned.chunked(2), key = { row -> row.first().id }) { row ->
            GridRow(
                row, settings, selection, onClick, onLongClick,
                dragHandle(row.first().id, allIds, selection.isNotEmpty(), onReorder),
                showDragHandle = onReorder != null && selection.isNotEmpty(),
            )
        }
    }
    if (rest.isNotEmpty() && pinned.isNotEmpty()) {
        item(key = "grid_header_all") { GroupTitle("全部") }
    }
    items(items = rest.chunked(2), key = { row -> row.first().id }) { row ->
        GridRow(
            row, settings, selection, onClick, onLongClick,
            dragHandle(row.first().id, allIds, selection.isNotEmpty(), onReorder),
            showDragHandle = onReorder != null && selection.isNotEmpty(),
        )
    }

    item(key = "grid_footer_space") { Spacer(Modifier.height(170.dp)) }
}

@Composable
private fun GridRow(
    row: List<Note>,
    settings: AppSettings,
    selection: Set<String>,
    onClick: (Note) -> Unit,
    onLongClick: (Note) -> Unit,
    dragModifier: Modifier,
    showDragHandle: Boolean,
) {
    Row(
        modifier = dragModifier
            .fillMaxWidth()
            // ⚠️ **同一行两张卡拉成等高**（2026-12-24 用户：「日期对齐啊」）。
            //    卡片高度改为「由内容决定」之后，两张卡会各长各的 —— 日期就不在一条线上了。
            //    IntrinsicSize.Min 让这一行的高度先按「两张卡里更高的那张」定下来，
            //    再配合子项的 fillMaxHeight 把矮的那张撑到同样高；
            //    卡内底部的 weight Spacer 会把日期顶到最下面，于是**两张卡的日期齐平**。
            .height(IntrinsicSize.Min)
            .padding(horizontal = CardMetrics.HorizontalMargin, vertical = CardMetrics.VerticalMargin),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        row.forEach { note ->
            NoteGridCard(
                note = note,
                settings = settings,
                selected = note.id in selection,
                onClick = { onClick(note) },
                onLongClick = { onLongClick(note) },
                showDragHandle = showDragHandle,
                // fillMaxHeight 配合上面的 IntrinsicSize.Min：与同行的另一张卡齐高
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        if (row.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * 拖拽排序（多选模式下生效，对应小米笔记的 ItemTouchHelper 长按拖拽）。
 *
 * 用 Compose 官方底层拖动 API [draggable]：按住卡片上下拖，拖过 52dp 与相邻换位，
 * 拖动中卡片跟手抬起（放大 4% + 浮到最上层），松手落位。
 * 注意要作为「卡片内部、点击手势之后」的修饰符传入（NoteCard 的 dragModifier 参数），
 * 否则会被卡片的点击手势抢走。
 */
@Composable
private fun dragHandle(
    noteId: String,
    allIds: List<String>,
    enabled: Boolean,
    onReorder: ((List<String>) -> Unit)?,
): Modifier {
    if (!enabled || onReorder == null) return Modifier
    val idsState = rememberUpdatedState(allIds)
    val reorderState = rememberUpdatedState(onReorder)
    // 拖过 52dp 就和相邻换位（固定的「一行」高度；不要再读挂载元素的高度 ——
    // 这个修饰符现在是挂在 30dp 的拖动把手上，用把手高度换算会一格跳好几行）
    val swapStepPx = with(LocalDensity.current) { 52.dp.toPx() }
    var lastY by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    return Modifier
        .zIndex(if (dragging) 1f else 0f)
        .graphicsLayer {
            translationY = offsetY
            if (dragging) {
                scaleX = 1.04f
                scaleY = 1.04f
            }
        }
        // 直接吃原生触摸事件；拖动期间只跟手不改数据（避免列表重组把手指甩掉），
        // 松手时才一次性落位 —— 跟小米笔记 ItemTouchHelper 的行为一致
        .pointerInteropFilter { event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragging = true
                    offsetY = 0f
                    lastY = event.y
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dy = event.y - lastY
                    lastY = event.y
                    offsetY += dy
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val shift = (offsetY / swapStepPx).roundToInt()
                    if (shift != 0) {
                        val ids = idsState.value
                        val index = ids.indexOf(noteId)
                        if (index >= 0) {
                            val target = (index + shift).coerceIn(0, ids.lastIndex)
                            if (target != index) {
                                val next = ids.toMutableList()
                                next.removeAt(index)
                                next.add(target, noteId)
                                reorderState.value(next)
                                AppLog.add("拖动", "移动 $shift 格（第 ${index + 1} → 第 ${target + 1}）")
                            }
                        }
                    }
                    dragging = false
                    offsetY = 0f
                    true
                }

                else -> false
            }
        }
}

/**
 * 列表里的一行：外面套一层左滑快捷操作（移动 / 删除）。
 *
 * 每行自己记「有没有被滑开」—— 滑开之后再点卡片是**先收回去**，
 * 而不是直接进笔记（滑开多半是想删它，结果进去了就很别扭）。
 * 多选状态下不给左滑：那会儿点卡片是勾选，手势重叠容易误触。
 */
@Composable
private fun SwipeableNoteCard(
    note: Note,
    settings: AppSettings,
    selection: Set<String>,
    highlight: String,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    dragModifier: Modifier,
    showDragHandle: Boolean,
    onMove: ((Note) -> Unit)?,
    onDelete: ((Note) -> Unit)?,
) {
    val selected = note.id in selection
    var revealed by remember(note.id) { mutableStateOf(false) }
    val actionsEnabled = !selected && selection.isEmpty() && (onMove != null || onDelete != null)

    if (!actionsEnabled) {
        NoteCard(
            note = note,
            settings = settings,
            selected = selected,
            onClick = onOpen,
            onLongClick = onLongPress,
            dragModifier = dragModifier,
            showDragHandle = showDragHandle,
            highlight = highlight,
        )
        return
    }

    SwipeRevealRow(
        revealed = revealed,
        onRevealedChange = { revealed = it },
        actions = buildList {
            onMove?.let { callback ->
                add(
                    SwipeAction(
                        label = "移动",
                        color = MiuixTheme.colorScheme.primary,
                        icon = MiuixIcons.Symbol.MoveFile.toImageVector(),
                        onClick = { callback(note) },
                    ),
                )
            }
            onDelete?.let { callback ->
                add(
                    SwipeAction(
                        label = "删除",
                        color = MiuixTheme.colorScheme.error,
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        onClick = { callback(note) },
                    ),
                )
            }
        },
    ) {
        NoteCard(
            note = note,
            settings = settings,
            selected = selected,
            // 已经滑开时，点卡片先把抽屉收回去
            onClick = { if (revealed) revealed = false else onOpen() },
            onLongClick = onLongPress,
            dragModifier = dragModifier,
            showDragHandle = showDragHandle,
            highlight = highlight,
        )
    }
}
