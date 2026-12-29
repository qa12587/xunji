package com.xunji.note.ui.search

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.Note
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.noteListItems
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.util.SearchHistory
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

@Composable
fun SearchScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()
    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)
    var query by remember { mutableStateOf("") }
    // 搜索范围：0 全部 / 1 标题 / 2 正文 / 3 标签
    var scope by remember { mutableIntStateOf(0) }
    // 最近搜过的词（存本地偏好，最多 10 条）
    var history by remember { mutableStateOf(SearchHistory.load(context)) }
    // 搜索框内容变化后停顿一下再记账，避免每敲一个字都写一次偏好
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length >= 2) {
            delay(1200)
            if (query.trim() == q) {
                history = SearchHistory.remember(context, q)
            }
        }
    }
    // 进搜索页就自动聚焦并弹出键盘
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    val results = remember(query, notes, scope) {
        val q = query.trim()
        if (q.isEmpty()) emptyList()
        // 私密空间的笔记（archived）不进全局搜索 —— 它属于「私密空间」，
        // 搜索结果里出现它的标题等于把藏起来的东西又露出来了。
        else notes.filter { note ->
            if (note.isDeleted || note.archived) return@filter false
            val inTitle = note.title.contains(q, ignoreCase = true)
            val inBody = note.content.contains(q, ignoreCase = true) ||
                note.todos.any { it.text.contains(q, ignoreCase = true) }
            val inTags = note.tags.any { it.contains(q, ignoreCase = true) }
            when (scope) {
                1 -> inTitle
                2 -> inBody
                3 -> inTags
                else -> inTitle || inBody || inTags
            }
        }.sortedByDescending { it.updatedAt }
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
                    title = "搜索",
                    // 空的时候不再显示「输入关键词开始查找」，只在有结果时提示条数
                    // 条数是「数据」，不跟小字开关走
                    subtitle = if (query.isBlank()) "" else "找到 ${results.size} 条结果",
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
        // 搜索框固定在顶栏下方，结果列表铺满整页（能滚到顶栏后面，模糊带才有东西可糊）
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    // 2026-12-22 用户：「和搜索框间隔有点远」——
                    // 搜索框占位 = 6dp（自身外距）+ 45dp（InputField 最小高）= 51dp，
                    // 原来列表留 76dp ⇒ 中间空了 25dp，外加范围那行的 8dp 外距，
                    // 一共 33dp 的缝。现在 76 → **62dp**，缝收到 15dp 左右。
                    top = padding.calculateTopPadding() + 62.dp,
                    bottom = 24.dp,
                ),
            ) {
                if (query.isBlank()) {
                    // 搜索范围切换：全部 / 标题 / 正文 / 标签
                    item(key = "scope") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            scopeLabels.forEachIndexed { index, label ->
                                val active = scope == index
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (active) {
                                                MiuixTheme.colorScheme.primary
                                            } else {
                                                MiuixTheme.colorScheme.surfaceContainer
                                            },
                                        )
                                        .clickable { scope = index }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = if (active) {
                                            MiuixTheme.colorScheme.onPrimary
                                        } else {
                                            MiuixTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        item { EmptyHint("输入任意关键词，寻记会翻遍所有笔记", emoji = "🔍") }
                    } else {
                        item(key = "history_title") {
                            Text(
                                text = "最近搜索",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp),
                            )
                        }
                        items(items = history, key = { "h_$it" }) { word ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { query = word }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "🕘",
                                    style = MiuixTheme.textStyles.main,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = word,
                                    style = MiuixTheme.textStyles.main,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        item(key = "history_clear") {
                            Text(
                                text = "清空搜索历史",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(start = 20.dp, top = 16.dp, bottom = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        SearchHistory.clear(context)
                                        history = emptyList()
                                    }
                                    .padding(4.dp),
                            )
                        }
                    }
                } else if (results.isEmpty()) {
                    item { EmptyHint("没有找到与「$query」相关的内容", emoji = "🤷") }
                } else {
                    noteListItems(
                        notes = results,
                        settings = settings,
                        selection = emptySet(),
                        onClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                        onLongClick = { note: Note -> nav.push(Route.Editor(note.id)) },
                        // 命中关键词涂底色，一眼看到"为什么这条被搜出来"
                        highlight = query.trim(),
                    )
                }
            }

            // 搜索框浮在列表之上
            InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = { },
                expanded = false,
                onExpandedChange = { },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = padding.calculateTopPadding() + 6.dp, start = 16.dp, end = 16.dp)
                    .focusRequester(focusRequester),
                // 底色跟主页那个常驻搜索框**一模一样**（surfaceVariant）：miuix InputField
                // 默认铺的是 surfaceContainerHigh（浅灰 0xFFEDEDF1），而主页那颗是白 ——
                // 两处并排一看就是两个色（2026-12-22 用户：「里面的搜索框为啥颜色和外面的不同」）。
                color = MiuixTheme.colorScheme.surfaceVariant,
                label = when (scope) {
                    1 -> "搜索标题"
                    2 -> "搜索正文与清单"
                    3 -> "搜索标签"
                    else -> "搜索标题、正文、清单、标签"
                },
            )
        }
    }
}

/** 搜索范围的四个选项（顺序与 scope 的取值一致）。 */
private val scopeLabels = listOf("全部", "标题", "正文", "标签")
