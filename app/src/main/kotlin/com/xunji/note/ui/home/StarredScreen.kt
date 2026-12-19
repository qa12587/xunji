package com.xunji.note.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.components.xunjiScrollEndHaptic
import com.xunji.note.data.Note
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.noteListItems
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

@Composable
fun StarredScreen(
    nav: Navigator,
    snackbar: SnackbarHostState,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val starred = remember(notes) {
        // 同样排除私密空间（archived）：星标过的私密笔记不该跑到收藏页
        notes.filter { !it.isDeleted && !it.archived && it.starred }
            .sortedByDescending { it.updatedAt }
    }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        // 收藏/取消收藏、编辑都会改这个列表，但不一定滚动
        extraRecordSignal = {
            starred.size * 4096f + (starred.firstOrNull()?.id?.hashCode() ?: 0)
        },
        containerColor = Color.Transparent,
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
                            text = "收藏",
                            style = MiuixTheme.textStyles.title1.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.weight(1f),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        // 条数是「数据」，不跟小字开关走
                        val hint = "共 ${starred.size} 条"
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
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().xunjiScrollEndHaptic(),
            // 用 contentPadding 留出顶栏高度，这样列表能滚到顶栏后面，模糊带才有东西可糊
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
        ) {
            noteListItems(
                notes = starred,
                settings = settings,
                selection = emptySet(),
                onClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                onLongClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                emptyHint = "在笔记里点右上角的星标就能收藏到这里",
            )
            item(key = "extra_space") { Spacer(Modifier.height(20.dp)) }
        }
    }
}
