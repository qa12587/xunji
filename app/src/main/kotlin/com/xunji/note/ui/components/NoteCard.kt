package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** 笔记卡片：MIUI 笔记风格的彩色圆角卡片。 */
@Composable
fun NoteCard(
    note: Note,
    settings: AppSettings,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    /** 是否显示右上角的 ⇅ 拖动角标（只在「排序方式 = 自定义顺序」时才给）。 */
    showDragHandle: Boolean = false,
    /** 搜索关键词：命中的部分涂底色（不传就是普通显示）。 */
    highlight: String = "",
) {
    val bg = noteColor(note.colorIndex)
    val borderColor = MiuixTheme.colorScheme.primary
    val haptics = LocalXunjiHaptics.current
    val markColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CardMetrics.HorizontalMargin, vertical = CardMetrics.VerticalMargin)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .combinedClickable(
                // 点一下开笔记、长按进多选：给两种不同的手感（长按不再额外补点击那一下）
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
            // 拖动把手：按住这里上下拖排序（拖动手势只挂在把手上，不挂整卡，避免吃掉点击）
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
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
                    .background(borderColor.copy(alpha = 0.14f)),
            )
        } else if (selected) {
            // 选中但不可拖动（非自定义顺序）：只画淡色蒙层，不出现 ⇅ 角标
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(borderColor.copy(alpha = 0.14f)),
            )
        }
        Column(
            modifier = Modifier.padding(
                horizontal = CardMetrics.InnerPaddingHorizontal,
                vertical = CardMetrics.InnerPaddingVertical,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.pinned) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ExpandLess.toImageVector(),
                        contentDescription = "置顶",
                        modifier = Modifier.size(15.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = highlightText(note.displayTitle, highlight, markColor),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.starred) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = MiuixIcons.Symbol.Starred.toImageVector(),
                        contentDescription = "星标",
                        modifier = Modifier.size(15.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }

            val previewText = if (note.kind == NoteKind.Todo) {
                note.todos.joinToString("  ") { (if (it.done) "✓ " else "○ ") + it.text }
            } else {
                note.preview.replace('\n', ' ')
            }
            if (settings.showPreview && previewText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = highlightText(previewText, highlight, markColor),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (note.kind == NoteKind.Todo && note.todos.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${note.todoDone}/${note.todoTotal}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    note.tags.take(3).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(percent = 50))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "#$tag",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
                if (!settings.hideDate) {
                    Text(
                        text = formatFriendly(if (settings.sortMode == 0) note.createdAt else note.updatedAt),
                        style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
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

/**
 * 空状态提示。
 *
 * ⚠️ 这里的文字**不受「隐藏小字提示」开关影响**（用户明确要求）。
 *
 * 理由：空状态页整页只有这一句话，它是「这一页为什么是空的、接下来该干什么」的唯一说明。
 * 跟着开关一起藏掉，整页就只剩一个 emoji —— 看着像坏了（用户截图指出过）。
 * 「隐藏小字提示」的本意是让**信息密集**的页面清爽，不是让空页面变成白板。
 */
@Composable
fun EmptyHint(
    text: String,
    modifier: Modifier = Modifier,
    emoji: String = "📝",
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = emoji, style = MiuixTheme.textStyles.title1)
        Spacer(Modifier.height(12.dp))
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/**
 * 分组小标题。
 *
 * @param onLongClick 传了就支持长按（待办页用它来「长按标题删除整条待办清单」）。
 *  用 pointerInput 而不是 combinedClickable：标题不需要点击，也不想出现按压水波纹。
 */
@Composable
fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier.pointerInput(text) {
                        detectTapGestures(onLongPress = { onLongClick() })
                    }
                } else {
                    Modifier
                },
            )
            .padding(start = 24.dp, top = 14.dp, bottom = 6.dp),
    )
}

internal fun Color.multiplyAlpha(alpha: Float): Color = copy(alpha = alpha)
