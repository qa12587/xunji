package com.xunji.note.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.xunjiScrollTick
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 时间轴：按「天」把笔记竖着排成一条线。
 *
 * 和列表/画廊的区别在分组口径：列表是「今天/昨天/前 7 天/按月」粗分，
 * 时间轴细分到每一天 + 左侧一条竖线，隔一阵回头看时最容易看出"哪天写了什么"。
 */
@Composable
fun TimelineScreen(nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    val activeCount = notes.count { !it.isDeleted && !it.archived }
    val days = remember(notes, settings.sortMode) {
        notes.asSequence()
            .filter { !it.isDeleted && !it.archived }
            .sortedByDescending { if (settings.sortMode == 0) it.createdAt else it.updatedAt }
            .groupBy { dayKey(if (settings.sortMode == 0) it.createdAt else it.updatedAt) }
            .toList()
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "时间轴",
                    subtitle = subtitleOf(settings, "${days.size} 天 · $activeCount 条"),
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
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = 120.dp,
            ),
        ) {
            if (days.isEmpty()) {
                item { EmptyHint("还没有笔记", emoji = "🕰️") }
            }
            days.forEach { (day, dayNotes) ->
                item(key = "day_$day") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dayLabel(
                                dayNotes.first().let { if (settings.sortMode == 0) it.createdAt else it.updatedAt },
                            ),
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${dayNotes.size} 条",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                items(dayNotes, key = { it.id }) { note ->
                    TimelineRow(
                        note = note,
                        useCreatedAt = settings.sortMode == 0,
                        onClick = { nav.push(Route.Editor(note.id)) },
                    )
                }
            }
        }
    }
}

/** 时间轴一行：左侧竖线 + 圆点 + 时刻，右侧笔记卡片。 */
@Composable
private fun TimelineRow(
    note: Note,
    useCreatedAt: Boolean,
    onClick: () -> Unit,
) {
    val time = if (useCreatedAt) note.createdAt else note.updatedAt
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp)
            // height(IntrinsicSize.Min)：让左边那条竖线能拿整行的实际高度。
            // 之前是写死 64dp —— 卡片一旦比它高（多行摘要、带标签），线就断了。
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.width(38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = hourMinute(time),
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.75f)),
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.25f)),
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                // ⚠️ 缝加在**卡片**上，不是加在整行的 Row 上（2026-12-24）：
                //    加在 Row 上会让左侧那条竖线跟着断开，变成一段段的虚线
                //    （线是 fillMaxHeight 撑满整行的）。加在这里，行照旧被撑高，
                //    线连续，只有卡片之间空出一条。
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = note.displayTitle,
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val previewText = if (note.kind == NoteKind.Todo) {
                    note.todos.joinToString("  ") { (if (it.done) "✓ " else "○ ") + it.text }
                } else {
                    note.content.replace('\n', ' ')
                }
                if (previewText.isNotBlank()) {
                    Text(
                        text = previewText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (note.tags.isNotEmpty() || note.images.isNotEmpty() || note.audios.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (note.images.isNotEmpty()) {
                            Text(
                                text = "🖼 ${note.images.size}",
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (note.audios.isNotEmpty()) {
                            Text(
                                text = "🎙 ${note.audios.size}",
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        note.tags.take(3).forEach { tag ->
                            Text(
                                text = "#$tag",
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                                color = MiuixTheme.colorScheme.primary.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 分组用的「天」标识。 */
private fun dayKey(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ts))

/** 天的显示名：今天 / 昨天 / 前天 / 具体日期。 */
private fun dayLabel(ts: Long): String {
    val today = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = ts }
    val sameYear = today.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val diff = today.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && diff == 0 -> "今天"
        sameYear && diff == 1 -> "昨天"
        sameYear && diff == 2 -> "前天"
        sameYear -> SimpleDateFormat("M 月 d 日 EEEE", Locale.CHINA).format(Date(ts))
        else -> SimpleDateFormat("yyyy 年 M 月 d 日", Locale.CHINA).format(Date(ts))
    }
}

private fun hourMinute(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(ts))
