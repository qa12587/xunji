package com.xunji.note.ui.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppLog
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.xunjiScrollTick
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.util.PdfStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * PDF 列表：已经导入到应用里的 PDF，点进阅读器，点垃圾桶删除。
 *
 * 对照小米笔记：它有「导入 PDF + 内置阅读器（大纲 / 书签 / 缩略图）」。
 * 我们是**轻量版** —— 用系统自带的 `PdfRenderer` 渲染：不引第三方库，
 * 也不做大纲/书签解析（那要把 PDF 结构解一遍，成本与收益不成比例）。
 */
@Composable
fun PdfListScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(PdfStore.list(context)) }
    // 进页面时记一条：排查「用别的软件打开 PDF 没反应」时，
    // 这条能立刻回答「到底导进来没有」。
    LaunchedEffect(Unit) { AppLog.debug("PDF", "PDF 列表：${files.size} 个") }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    /** 一键清空的确认框 */
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val f = withContext(Dispatchers.IO) { PdfStore.import(context, uri) }
            if (f == null) {
                showSnackbar("导入失败（可能不是 PDF，或超过 200MB）")
            } else {
                AppLog.info("PDF", "已导入 ${f.name}（${PdfStore.sizeText(f.length())}）")
                files = PdfStore.list(context)
                showSnackbar("已导入 ${f.name}")
                nav.push(Route.PdfReader(f.name))
            }
        }
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(enabled = true, progress = { blurProgress.value }) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "PDF 阅读",
                    navigationIcon = {
                        IconButton(
                            onClick = { nav.pop() },
                            backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                        ) {
                            Icon(MiuixIcons.Symbol.Back.toImageVector(), contentDescription = "返回")
                        }
                    },
                    actions = {
                        // 一键清空（删除类操作按规矩放**左**，在「导入」之前）
                        // 列表为空时不摆它，免得点了个没意义的按钮
                        if (files.isNotEmpty()) {
                            IconButton(
                                onClick = { confirmClear = true },
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                            ) {
                                Icon(
                                    MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "清空全部",
                                    tint = MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                        IconButton(
                            onClick = { picker.launch(arrayOf("application/pdf")) },
                            backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                        ) {
                            Icon(MiuixIcons.Symbol.Add.toImageVector(), contentDescription = "导入 PDF")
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
            if (files.isEmpty()) {
                item { EmptyHint("还没有 PDF。点右上角 + 导入一个", emoji = "\uD83D\uDCC4") }
            }
            items(files, key = { it.name }) { f ->
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.push(Route.PdfReader(f.name)) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = f.name, style = MiuixTheme.textStyles.main)
                                Text(
                                    text = PdfStore.sizeText(f.length()),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = f.name },
                                backgroundColor = Color.Transparent,
                            ) {
                                Icon(
                                    MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除",
                                    tint = MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        XunjiDialog(
            show = true,
            title = "清空全部 PDF？",
            summary = "会删掉已导入的 ${files.size} 个 PDF（只删应用里这些副本，" +
                "你原来的文件在文件管理器/下载里不受影响）。",
            onDismissRequest = { confirmClear = false },
        ) {
            ConfirmButtons(
                confirmText = "清空",
                onConfirm = {
                    val n = PdfStore.clearAll(context)
                    files = PdfStore.list(context)
                    confirmClear = false
                    showSnackbar("已清空 $n 个 PDF")
                },
                onCancel = { confirmClear = false },
            )
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        XunjiDialog(
            show = true,
            title = "删除这个 PDF？",
            summary = "只删应用里这份副本，你原来的文件不动。",
            onDismissRequest = { pendingDelete = null },
        ) {
            ConfirmButtons(
                confirmText = "删除",
                onConfirm = {
                    PdfStore.delete(context, toDelete)
                    files = PdfStore.list(context)
                    pendingDelete = null
                    showSnackbar("已删除")
                },
                onCancel = { pendingDelete = null },
            )
        }
    }
}

/**
 * PDF 阅读器：一页一张位图，双指缩放 + 单击复位 + 双击放大，底部翻页。
 *
 * 渲染走 `android.graphics.pdf.PdfRenderer`（系统自带，API 21+）。
 * 它在 IO 线程渲染，且**每次都要 close** —— 否则大文件会一直占着内存。
 */
@Composable
fun PdfReaderScreen(name: String, nav: Navigator) {
    val context = LocalContext.current
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val file = remember(name) { PdfStore.file(context, name) }

    LaunchedEffect(name) {
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { r -> pageCount = r.pageCount }
                }
            }.onFailure {
                AppLog.warn("PDF", "打开失败：${it.message}")
                failed = true
            }
        }
    }

    LaunchedEffect(name, pageIndex, pageCount) {
        if (pageCount <= 0) return@LaunchedEffect
        // 翻页前先把上一张回收掉：每页位图最多 2400px 宽，
        // 不回收的话连翻几十页会堆一批大 Bitmap 等 GC（低内存机型容易 OOM）
        bitmap?.let { old ->
            bitmap = null
            runCatching { old.recycle() }
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { r ->
                        r.openPage(pageIndex).use { page ->
                            // 2 倍宽度渲染：放大时不糊，也不至于爆内存
                            val w = (page.width * 2).coerceAtMost(2400)
                            val h = (page.height.toFloat() * w / page.width).toInt()
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // 走系统内边距，别硬编码 44dp（各机型状态栏高度不同）
                .statusBarsPadding()
                .padding(start = 6.dp, end = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { nav.pop() }, backgroundColor = Color.Transparent) {
                Icon(MiuixIcons.Symbol.Back.toImageVector(), contentDescription = "返回")
            }
            Text(
                text = name,
                style = MiuixTheme.textStyles.title4,
                modifier = Modifier.weight(1f),
            )
            if (pageCount > 0) {
                Text(
                    text = "${pageIndex + 1} / $pageCount",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .pointerInput(pageCount) {
                    detectTapGestures(
                        onTap = { scale = 1f; offsetX = 0f; offsetY = 0f },
                        onDoubleTap = { scale = if (scale > 1f) 1f else 2f },
                    )
                }
                .transformable(
                    state = rememberTransformableState { zoomChange, panChange, _ ->
                        scale = (scale * zoomChange).coerceIn(1f, 6f)
                        if (scale > 1f) {
                            offsetX += panChange.x
                            offsetY += panChange.y
                        } else {
                            offsetX = 0f; offsetY = 0f
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = bitmap
            when {
                failed -> Text(
                    "这个 PDF 打不开",
                    style = MiuixTheme.textStyles.main,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )

                bmp == null -> Text(
                    "正在渲染…",
                    style = MiuixTheme.textStyles.main,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )

                else -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "第 ${pageIndex + 1} 页",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY,
                        ),
                )
            }
        }

        if (pageCount > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (pageIndex > 0) MiuixTheme.colorScheme.surfaceContainerHigh
                            else MiuixTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { if (pageIndex > 0) pageIndex-- },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("上一页", style = MiuixTheme.textStyles.main)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (pageIndex < pageCount - 1) MiuixTheme.colorScheme.surfaceContainerHigh
                            else MiuixTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { if (pageIndex < pageCount - 1) pageIndex++ },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("下一页", style = MiuixTheme.textStyles.main)
                }
            }
        }
    }
}
