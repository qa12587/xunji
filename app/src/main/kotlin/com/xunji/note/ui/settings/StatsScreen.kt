package com.xunji.note.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.xunji.note.util.PdfStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.util.formatFull
import java.util.concurrent.TimeUnit
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/** 数据统计：笔记 / 字数 / 图片这一类数字，以及时间维度的数字。 */
@Composable
fun StatsScreen(nav: Navigator) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val foldersState by repo.folders.collectAsState()
    val settings by repo.settings.collectAsState()
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)

    // ⚠️ 排除私密（archived）：搜索 / 收藏 / 待办 / 时间轴都排除，统计页也不该例外 ——
    // 否则「没解锁私密空间」也能从这里推出私密区有多少字、多少图。私密篇数单独一行显示。
    val active = remember(notes) { notes.filter { !it.isDeleted && !it.archived } }
    var showClearStats by remember { mutableStateOf(false) }

    // 导入的 PDF 个数：列目录是 IO，放协程里做，加载完再刷这一行
    val context = LocalContext.current
    var pdfCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        pdfCount = withContext(Dispatchers.IO) { PdfStore.list(context).size }
    }

    val stat = remember(active, foldersState) {
        val todos = active.sumOf { it.todos.size }
        val todosDone = active.sumOf { it.todoDone }
        val chars = active.sumOf { it.title.length + it.content.length }
        val images = active.sumOf { it.images.size }
        // 录音附件也数一下（以前只统计图片，录音成了「看不见的数据」）
        val audios = active.sumOf { it.audios.size }
        val tagCount = active.flatMap { it.tags }.distinct().size
        val archived = notes.count { it.archived && !it.isDeleted }
        val trashed = notes.count { it.isDeleted }
        val rawEarliest = active.minOfOrNull { if (it.createdAt > 0) it.createdAt else it.updatedAt } ?: 0L
        // 清空过统计就从那天重新算，否则用最早一条笔记的时间
        val earliest = if (settings.statsStartAt > 0) settings.statsStartAt else rawEarliest
        val latest = active.maxOfOrNull { it.updatedAt } ?: 0L
        val days = if (earliest > 0 && latest > earliest) {
            TimeUnit.MILLISECONDS.toDays(latest - earliest) + 1
        } else if (earliest > 0) {
            1L
        } else {
            0L
        }
        Stat(
            notes = active.size,
            todos = todos,
            todosDone = todosDone,
            chars = chars,
            images = images,
            audios = audios,
            tags = tagCount,
            folders = foldersState.size,
            archived = archived,
            trashed = trashed,
            earliest = earliest,
            latest = latest,
            days = days,
        )
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "数据统计",
                    subtitle = subtitleOf(settings, "笔记 · 字数 · 时间"),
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = padding.calculateTopPadding()),
        ) {
            SmallTitle("内容")
            SettingsCard {
                StatRow("笔记", "${stat.notes} 篇")
                StatRow("待办", "${stat.todosDone} / ${stat.todos} 项已完成")
                StatRow("字数", "${stat.chars} 字")
                StatRow("图片", "${stat.images} 张")
                StatRow("录音", "${stat.audios} 段")
                if (pdfCount >= 0) StatRow("PDF", "${pdfCount} 个")
                StatRow("标签", "${stat.tags} 个")
                StatRow("文件夹", "${stat.folders} 个")
            }

            SmallTitle("时间")
            SettingsCard {
                StatRow("最早记录", if (stat.earliest > 0) formatFull(stat.earliest) else "还没有记录")
                StatRow("最近编辑", if (stat.latest > 0) formatFull(stat.latest) else "还没有记录")
                StatRow("已记录", "${stat.days} 天")
            }

            SmallTitle("其他")
            SettingsCard {
                StatRow("私密", "${stat.archived} 篇")
                StatRow("回收站", "${stat.trashed} 篇")
            }

            SmallTitle("统计")
            SettingsCard {
                BasicComponent(
                    title = "清空统计",
                    onClick = { showClearStats = true },
                )
            }

            Spacer(Modifier.height(130.dp))
        }

        XunjiDialog(
            show = showClearStats,
            title = "清空统计？",
            summary = "把「最早记录」和「已记录天数」重置为今天；笔记本身不受影响",
            onDismissRequest = { showClearStats = false },
        ) {
            ConfirmButtons(
                confirmText = "清空",
                onConfirm = {
                    repo.updateSettings { s -> s.copy(statsStartAt = System.currentTimeMillis()) }
                    showClearStats = false
                },
                onCancel = { showClearStats = false },
            )
        }
    }
}

private data class Stat(
    val notes: Int,
    val todos: Int,
    val todosDone: Int,
    val chars: Int,
    val images: Int,
    val audios: Int,
    val tags: Int,
    val folders: Int,
    val archived: Int,
    val trashed: Int,
    val earliest: Long,
    val latest: Long,
    val days: Long,
)

@Composable
private fun StatRow(label: String, value: String) {
    BasicComponent(
        title = label,
        endActions = {
            Text(
                text = value,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        },
    )
}
