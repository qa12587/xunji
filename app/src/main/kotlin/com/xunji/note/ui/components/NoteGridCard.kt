package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.AnnotatedString
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 卡片预览最多取多少个字符。
 *
 * ⚠️ **必须截断**（2026-12-23 定案）：预览原先直接给 `note.preview`（= 整篇正文），
 *    而 Skia 的段落布局对超长文本有硬限制 —— 一篇几万字的笔记光靠列表卡片
 *    就能把 native 内存撑爆（native abort，没有 Java 堆栈，所以「闪退却查不到原因」）。
 *    截图里那三处 `.take(120)`（提醒、桌面小组件）本来就写对了，只有列表卡片漏了。
 * 200 字 ≈ 卡片上那 3 行（溢出会 Ellipsis），够看。
 */
// 预览的截断长度见 [PREVIEW_TAKE]（MarkdownPreview.kt）

/**
 * 网格卡片的预览行数。
 *
 * 固定 **6** 行（2026-12-26 用户先要 5、随后改回 6）：超出的部分直接收住
 * （末尾不画省略号），想看全文点卡片进笔记。
 * 卡高是「内容撑开 + 下限 138dp」（见下面 `.heightIn(min = …)`），
 * 所以 6 行不会把日期裁掉。
 */
private const val GRID_PREVIEW_LINES = 6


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
    // ⚠️ 这里原本有个「展开 / 收起预览」的入口（内容被截断时卡片底部出现一颗箭头），
    //    2026-12-26 按用户要求**整个去掉**：「这是什么去掉」。
    //    卡片上不再有任何多余的图标；想看全文就点卡片进笔记（一直都能这么做）。
    Box(
        modifier = modifier
            // ⚠️ **高度由内容决定，不写死**（2026-12-24 第三轮，用户：「日期对齐啊，
            //    一个都快看不见了」）。
            //
            // 前两轮我都在猜高度：138 → 170dp。但「一行多高」受字号档（[AppSettings.fontScale]）
            // 与字数影响，猜一个数就一定会有一头出问题 —— 猜小了日期被裁（用户截图里
            // 「今天 03:30」只剩半行），猜大了短笔记留一大块空白。
            //
            // 现在：卡片只给**下限** 138dp（短笔记仍然是那个高度），内容多了自己往下长，
            // 日期永远贴底、**绝不会被裁**。同一行两张卡的高低由 [GridRow] 拉平
            //（它用 IntrinsicSize.Min + 子项 fillMaxHeight），所以日期在同一水平线上。
            .heightIn(min = 138.dp)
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

            // 同上：渲染 Markdown（网格卡片更窄，只留最大字号最小的一档）
            val previewText: AnnotatedString = if (note.kind == NoteKind.Todo) {
                AnnotatedString(note.todos.joinToString("\n") { (if (it.done) "✓ " else "○ ") + it.text })
            } else {
                // 同上：整篇正文必须先截断，否则 Skia 布局超长段落会 native 崩
                markdownPreview(
                    raw = note.preview,
                    markerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.28f),
                    dimColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    baseFontSizeSp = 12f,
                )
            }
            if (settings.showPreview && previewText.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = previewText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = GRID_PREVIEW_LINES,
                    // ⚠️ **末尾不画省略号**（2026-12-24 用户：「后面三个点不要加」）。
                    //    Clip = 到行末尾直接收住，不补「…」。
                    overflow = TextOverflow.Clip,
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
                        // 日期带上时分会更长（「12-24 20:22」），卡片又窄 ——
                        // 限死一行，挤了就省略，绝不换行把布局撑歪
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
