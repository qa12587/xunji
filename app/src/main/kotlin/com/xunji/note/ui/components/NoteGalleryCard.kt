package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppSettings
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.ui.noteColor
import com.xunji.note.util.formatFriendly
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Sort2
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.symbol.toImageVector
import androidx.compose.ui.text.AnnotatedString
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 画廊卡片：**一张宽卡占满一行** —— 有图先铺图，没图就把正文多显示几行。
 *
 * 和「网格」的区别不只是尺寸：
 *  · 网格适合扫标题、快速挑；
 *  · 画廊适合"看内容"，图片和长一点的摘要都能露出来。
 * 所以高度是错落的（有图的按 16:10 裁，纯文字卡按内容自适应）。
 */
@Composable
fun NoteGalleryCard(
    note: Note,
    settings: AppSettings,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    showDragHandle: Boolean = false,
) {
    val bg = noteColor(note.colorIndex)
    val haptics = LocalXunjiHaptics.current
    val cover = note.images.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxWidth()
            // 卡片外距和 NoteCard 同一口径：左滑那层按钮的缩进就是按这个算的
            .padding(
                horizontal = CardMetrics.HorizontalMargin,
                vertical = CardMetrics.VerticalMargin,
            )
            .clip(RoundedCornerShape(CardMetrics.CornerRadius))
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
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!cover.isNullOrBlank()) {
                NoteImage(
                    file = AppGraph.repo.imageFile(cover),
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.6f),
                    cornerRadius = 0.dp,
                    requestedPx = 1080,
                )
            }

            Column(
                modifier = Modifier.padding(
                    start = CardMetrics.InnerPaddingHorizontal,
                    end = CardMetrics.InnerPaddingHorizontal,
                    top = if (cover.isNullOrBlank()) CardMetrics.InnerPaddingVertical else 12.dp,
                    bottom = CardMetrics.InnerPaddingVertical,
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
                        text = note.displayTitle,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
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

                // 画廊卡片原来直接给 `note.content`（**整篇正文、没截断**）——
                // 与列表卡片同一个 native abort 隐患，顺手一起收进 markdownPreview（内含截断）。
                val previewText: AnnotatedString = if (note.kind == NoteKind.Todo) {
                    AnnotatedString(note.todos.joinToString("\n") { (if (it.done) "✓ " else "○ ") + it.text })
                } else {
                    markdownPreview(
                        raw = note.content,
                        markerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.28f),
                        dimColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        baseFontSizeSp = 14f,
                    )
                }
                if (settings.showPreview && previewText.text.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = previewText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(10.dp))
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
                                    .background(
                                        MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                                    )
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
                        if (note.kind == NoteKind.Todo && note.todos.isNotEmpty()) {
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (note.audios.isNotEmpty()) {
                            Text(
                                text = "🎙 ${note.audios.size}",
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        if (!settings.hideDate) {
                            Text(
                                text = formatFriendly(
                                    if (settings.sortMode == 0) note.createdAt else note.updatedAt,
                                ),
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
                    }
                }
            }
        }

        if (selected && showDragHandle) {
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
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(CardMetrics.CornerRadius))
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                    contentDescription = "已选中",
                    modifier = Modifier.size(14.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
