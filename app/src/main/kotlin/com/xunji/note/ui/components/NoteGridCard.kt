package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppSettings
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.ui.noteColor
import com.xunji.note.util.formatFriendly
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Sort2
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.xunji.note.ui.components.LocalXunjiHaptics
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 宫格模式用的小卡片：固定高度、信息精简（标题 + 两行摘要 + 一行状态）。 */
@Composable
fun NoteGridCard(
    note: Note,
    settings: AppSettings,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    /** 是否显示右上角的 ⇅ 拖动角标（只在「排序方式 = 自定义顺序」时才给）。 */
    showDragHandle: Boolean = false,
) {
    val bg = noteColor(note.colorIndex)
    val haptics = LocalXunjiHaptics.current
    Box(
        modifier = modifier
            .height(138.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .combinedClickable(
                onClick = {
                    haptics.tap()
                    onClick()
                },
                onLongClick = onLongClick?.let { callback ->
                    {
                        haptics.longPress()
                        callback()
                    }
                },
            ),
    ) {
        if (selected && showDragHandle) {
            // 拖动把手：按住这里上下拖排序。
            // 注意**只**在把手上挂拖动手势：整卡也挂的话，pointerInterop 会在 ACTION_DOWN
            // 就消费事件，把「点卡片切换选中」的点击手势吃掉（表现：全选后点卡片取消不掉）。
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(30.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .then(dragModifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Sort2.toImageVector(),
                    contentDescription = "拖动排序",
                    modifier = Modifier.size(16.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
            )
        } else if (selected) {
            // 选中但不可拖动（非自定义顺序）：只画淡色蒙层，不出现 ⇅ 角标
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = CardMetrics.InnerPaddingHorizontal,
                    vertical = CardMetrics.InnerPaddingVertical,
                ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.pinned) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ExpandLess.toImageVector(),
                        contentDescription = "置顶",
                        modifier = Modifier.size(13.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = note.displayTitle,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.starred) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = MiuixIcons.Symbol.Starred.toImageVector(),
                        contentDescription = "星标",
                        modifier = Modifier.size(13.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }

            val previewText = if (note.kind == NoteKind.Todo) {
                note.todos.joinToString("\n") { (if (it.done) "✓ " else "○ ") + it.text }
            } else {
                note.preview.replace('\n', ' ')
            }
            if (settings.showPreview && previewText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = previewText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 中间剩余空间**始终**由这个 Spacer 占掉，
            // 这样不管有没有摘要，最下面那行（日期）都稳稳贴在卡片右下角。
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.images.isNotEmpty()) {
                    Text(
                        text = "🖼 ${note.images.size}",
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (note.kind == NoteKind.Todo && note.todos.isNotEmpty()) {
                    Text(
                        text = "${note.todoDone}/${note.todoTotal}",
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                        color = MiuixTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Spacer(Modifier.weight(1f))
                if (!settings.hideDate) {
                    Text(
                        text = formatFriendly(if (settings.sortMode == 0) note.createdAt else note.updatedAt),
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (note.reminderAt > 0) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = MiuixIcons.Symbol.Alarm.toImageVector(),
                        contentDescription = "已设提醒",
                        modifier = Modifier.size(13.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
                if (selected) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                            contentDescription = "已选中",
                            modifier = Modifier.size(13.dp),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}
