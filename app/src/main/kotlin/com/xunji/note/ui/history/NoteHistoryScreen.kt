package com.xunji.note.ui.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.xunji.note.data.NoteRevision
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.util.formatFull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.symbol.toImageVector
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
private const val PREVIEW_TAKE = 200


/**
 * 笔记的版本历史。
 *
 * 编辑器每次保存时会顺手记一条（同一篇 3 分钟内的连续改动合并成一条，每篇最多留 30 条）。
 * 这里列出所有版本，点一条能看全文并退回去 ——
 * 退回之前会自动给「当前内容」也留一条（标为「恢复前」），所以点错了还能再退回来。
 */
@Composable
fun NoteHistoryScreen(noteId: String, nav: Navigator, showSnackbar: (String) -> Unit) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val revisions by repo.revisions.collectAsState()
    val noteTitle = repo.findNote(noteId)?.let { it.title.ifBlank { it.displayTitle } } ?: "笔记"

    val mine = remember(revisions, noteId) {
        revisions.filter { it.noteId == noteId }.sortedByDescending { it.savedAt }
    }
    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    var previewTarget by remember { mutableStateOf<NoteRevision?>(null) }
    var showClear by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "版本历史",
                    subtitle = subtitleOf(settings, "「$noteTitle」· ${mine.size} 个版本"),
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
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            if (mine.isEmpty()) {
                item {
                    EmptyHint(
                        "还没有版本记录\n改动这篇笔记后会自动留一份",
                        emoji = "🕘",
                    )
                }
            } else {
                item {
                    Spacer(Modifier.height(4.dp))
                    SmallTitle("点一条可以查看并退回")
                }
                item {
                    SettingsCard {
                        mine.forEach { rev ->
                            BasicComponent(
                                title = formatFull(rev.savedAt) + if (rev.autoBackup) "（恢复前）" else "",
                                summary = revisionSummary(rev),
                                startAction = {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Undo.toImageVector(),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (rev.autoBackup) {
                                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                                        } else {
                                            MiuixTheme.colorScheme.primary
                                        },
                                    )
                                },
                                onClick = { previewTarget = rev },
                            )
                        }
                    }
                }
                item {
                    SettingsCard {
                        BasicComponent(
                            title = "清空这篇的版本历史",
                            startAction = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.error,
                                )
                            },
                            onClick = { showClear = true },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    // —— 版本预览 + 恢复 ——
    val target = previewTarget
    XunjiDialog(
        show = target != null,
        title = target?.let { formatFull(it.savedAt) } ?: "",
        onDismissRequest = { previewTarget = null },
        insideMargin = DpSize(28.dp, 28.dp),
    ) {
        val body = target?.let {
            when {
                it.kind == com.xunji.note.data.NoteKind.Todo ->
                    it.todos.joinToString("\n") { t -> "${if (t.done) "☑" else "☐"} ${t.text}" }
                else -> it.content
            }
        }.orEmpty()
        Text(
            text = buildString {
                if (target?.title?.isNotBlank() == true) {
                    appendLine(target.title)
                    appendLine()
                }
                append(body.ifBlank { "（这一版是空的）" }.take(1200))
                if (body.length > 1200) append("\n…（只预览前 1200 字）")
            },
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        ConfirmButtons(
            confirmText = "退回这一版",
            cancelText = "取消",
            onConfirm = {
                val id = target?.id
                previewTarget = null
                if (id != null && repo.restoreRevision(id)) {
                    showSnackbar("已退回这一版")
                } else {
                    showSnackbar("退回失败")
                }
            },
            onCancel = { previewTarget = null },
        )
    }

    XunjiDialog(
        show = showClear,
        title = "清空版本历史？",
        summary = "只删掉这篇笔记的历史版本，笔记本身不受影响",
        onDismissRequest = { showClear = false },
    ) {
        ConfirmButtons(
            confirmText = "清空",
            onConfirm = {
                repo.clearRevisions(noteId)
                showClear = false
                showSnackbar("已清空")
            },
            onCancel = { showClear = false },
        )
    }
}

/** 版本在列表里那行小字：先给内容摘要，空的话退回标题。 */
private fun revisionSummary(rev: NoteRevision): String {
    // 同上：版本历史的预览也要截断，别把整篇正文交给 Text
    val body = rev.preview.replace("\n", " ").trim().take(PREVIEW_TAKE)
    val text = when {
        body.isNotBlank() -> body
        rev.title.isNotBlank() -> rev.title
        else -> "（空）"
    }
    val chars = if (rev.kind == com.xunji.note.data.NoteKind.Todo) {
        "${rev.todos.size} 项"
    } else {
        "${rev.content.length} 字"
    }
    return "$chars · ${text.take(48)}"
}
