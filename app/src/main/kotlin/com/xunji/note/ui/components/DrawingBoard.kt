package com.xunji.note.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 画板：全屏涂鸦，画完导出成一张 PNG 交给上层插进笔记。
 *
 * 界面照小米笔记的「手绘」重做（2026-12-19）：
 *  · **4 种笔刷**：圆珠笔 / 铅笔 / 钢笔 / 马克笔 —— 差别落在「粗细倍率 + 不透明度 + 笔头形状」上
 *    （小米 先宽后窄的压感我们没有，用这三项拉开观感差异）；
 *  · **两颗橡皮**（图标直接复刻小米）：像素橡皮（按像素擦）、整笔橡皮（碰到哪笔删哪笔）；
 *  · **5 档粗细** + **不透明度滑条**（对应小米的 stroke width / stroke opacity）；
 *  · **两种纸**：白底 / 点阵；
 *  · 笔迹做了**二次贝塞尔平滑**（取相邻点中点为锚），比原来的折线顺眼很多。
 *
 * 实现取舍：
 *  · 橡皮用 `BlendMode.Clear` 在**独立图层**里擦 → 擦出来的是真正的透明，露出下面的纸，
 *    所以白底和点阵都能正确被擦（不是「用背景色画」那种粗糙做法）；
 *  · 撤销/重做用**整份快照**（而不是「移除最后一笔」）：整笔橡皮一次能删好几笔，
 *    按笔撤销对不上号。快照有上限，免得内存一直涨。
 */
@Composable
fun DrawingBoardDialog(
    onDismiss: () -> Unit,
    onDone: (Bitmap) -> Unit,
) {
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    /** 撤销栈：每次改动前压一份快照。 */
    val undoS = remember { mutableStateListOf<List<DrawStroke>>() }
    /** 重做栈：撤销出来的那份。 */
    val redoS = remember { mutableStateListOf<List<DrawStroke>>() }
    var current by remember { mutableStateOf<DrawStroke?>(null) }
    /** 0..3 = 四种笔刷，[BRUSH_COUNT] = 像素橡皮，[BRUSH_COUNT]+1 = 整笔橡皮。 */
    var toolIndex by remember { mutableIntStateOf(0) }
    var colorIndex by remember { mutableIntStateOf(0) }
    var widthIndex by remember { mutableIntStateOf(2) }
    var strokeAlpha by remember { mutableFloatStateOf(1f) }
    /** 0 = 白底，1 = 点阵。 */
    var paperIndex by remember { mutableIntStateOf(0) }
    /** 笔刷配置面板（再点一次同一支笔就展开：笔迹预览 + 画笔粗细 + 不透明度）。 */
    var showBrushConfig by remember { mutableStateOf(false) }
    val haptics = LocalXunjiHaptics.current

    val paper = if (paperIndex == 1) DoodlePaper.Dot else DoodlePaper.White
    val brush = doodleBrushes[toolIndex.coerceIn(0, doodleBrushes.lastIndex)]
    val isPixelEraser = toolIndex == BRUSH_COUNT
    val isStrokeEraser = toolIndex == BRUSH_COUNT + 1
    val inkColor = doodleInkColors[colorIndex]
    // dp → px 只在这里换算一次：画布（Compose）与导出（Bitmap）都吃 px
    val density = LocalDensity.current
    /** 这一笔在屏幕上的线宽（px）。 */
    fun widthPxOf(): Float = with(density) {
        (doodleWidthLevels[widthIndex] * (if (isPixelEraser) 2.2f else brush.widthMul)).dp.toPx()
    }
    /** 整笔橡皮的命中半径（px），同样先算好 —— 手势回调里没有 Density 作用域。 */
    val eraserRadiusPx = with(density) { ERASER_TOUCH_DP.dp.toPx() }

    fun snapshot() {
        undoS.add(strokes.toList())
        if (undoS.size > MAX_HISTORY) undoS.removeAt(0)
        redoS.clear()
    }

    fun finish() {
        if (strokes.isEmpty()) {
            onDismiss()
            return
        }
        onDone(renderStrokes(strokes.toList(), paper, DOODLE_OUT_SIZE, DOODLE_OUT_SIZE))
    }

    Dialog(
        onDismissRequest = onDismiss,
        // decorFitsSystemWindows = false：让内容与背景**延伸到状态栏区域**。
        // 默认 true 时窗口内容区不含状态栏 ⇒ 背景铺不到那里，状态栏露出窗口空白（灰带）。
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 背景先铺满（含状态栏与导航条区域）
                .background(MiuixTheme.colorScheme.background)
                // ⚠️ 顺序不能反：insets 让位必须放在 background **之后** ——
                // 反过来背景就只铺到让位后的区域内，状态栏又露灰带。
                // decorFitsSystemWindows = false 之后内容会顶到屏幕边缘，所以要自己让开。
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 44.dp, bottom = 20.dp, start = 16.dp, end = 16.dp),
        ) {
            // 顶栏：关闭 / 标题 / 撤销 / 重做 / 清空 / 完成（小米也是「撤销·重做·完成」在顶栏）
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss, backgroundColor = Color.Transparent) {
                    Icon(MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = "关闭")
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "手绘",
                    style = MiuixTheme.textStyles.title4,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val prev = undoS.removeLastOrNull() ?: return@IconButton
                        haptics.tap()
                        redoS.add(strokes.toList())
                        strokes.clear()
                        strokes.addAll(prev)
                    },
                    backgroundColor = Color.Transparent,
                    enabled = undoS.isNotEmpty(),
                ) {
                    Icon(
                        MiuixIcons.Symbol.Undo.toImageVector(),
                        contentDescription = "撤销",
                        tint = if (undoS.isNotEmpty()) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                IconButton(
                    onClick = {
                        val next = redoS.removeLastOrNull() ?: return@IconButton
                        haptics.tap()
                        undoS.add(strokes.toList())
                        strokes.clear()
                        strokes.addAll(next)
                    },
                    backgroundColor = Color.Transparent,
                    enabled = redoS.isNotEmpty(),
                ) {
                    Icon(
                        MiuixIcons.Symbol.Redo.toImageVector(),
                        contentDescription = "重做",
                        tint = if (redoS.isNotEmpty()) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                IconButton(
                    onClick = {
                        if (strokes.isEmpty()) return@IconButton
                        haptics.reject()
                        snapshot()
                        strokes.clear()
                        current = null
                    },
                    backgroundColor = Color.Transparent,
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(
                        MiuixIcons.Symbol.Delete.toImageVector(),
                        contentDescription = "清空",
                        tint = if (strokes.isNotEmpty()) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (strokes.isEmpty()) {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MiuixTheme.colorScheme.primary
                            },
                        )
                        .clickable {
                            if (strokes.isNotEmpty()) haptics.tap()
                            finish()
                        }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "完成",
                        style = MiuixTheme.textStyles.main,
                        color = if (strokes.isEmpty()) {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            MiuixTheme.colorScheme.onPrimary
                        },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 画布：纸色 + 圆角 + 细描边
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(
                        1.dp,
                        MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp),
                    )
                    .pointerInput(toolIndex, colorIndex, widthIndex, strokeAlpha) {
                        detectDragGestures(
                            onDragStart = { start ->
                                snapshot()
                                if (isStrokeEraser) {
                                    eraseStrokesAt(strokes, start, eraserRadiusPx)
                                } else {
                                    current = DrawStroke(
                                        points = listOf(start),
                                        color = if (isPixelEraser) Color.Black else inkColor,
                                        widthPx = widthPxOf(),
                                        alpha = if (isPixelEraser) 1f else strokeAlpha * brush.alphaMul,
                                        cap = if (isPixelEraser) StrokeCap.Round else brush.cap,
                                        erase = isPixelEraser,
                                    )
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (isStrokeEraser) {
                                    eraseStrokesAt(strokes, change.position, eraserRadiusPx)
                                } else {
                                    current?.let { c ->
                                        current = c.copy(points = c.points + change.position)
                                    }
                                }
                            },
                            onDragEnd = {
                                current?.let { strokes.add(it) }
                                current = null
                            },
                            onDragCancel = {
                                current?.let { strokes.add(it) }
                                current = null
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // 1) 纸先铺上（点阵就是白底 + 一层小点）
                    drawDoodlePaper(paper)
                    // 2) 笔迹画在独立图层里：橡皮那几笔用 Clear 真擦，露出下面的纸
                    drawIntoCanvas { canvas ->
                        // 这里的 Paint 是 Compose 的（导出那段用的是 android.graphics.Paint，两者别混）
                        canvas.saveLayer(Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint())
                        strokes.forEach { drawDoodleStroke(it) }
                        current?.let { drawDoodleStroke(it) }
                        canvas.restore()
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // —— 笔刷配置（小米那套：笔迹预览 + 画笔粗细 5 级 + 不透明度）——
            // 只对四支笔有效；切到橡皮会自动收起（橡皮没有粗细/不透明度可调）。
            if (showBrushConfig) {
                SettingsCard {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = "笔迹预览",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(8.dp))
                        // 用当前笔刷的真实参数（粗细倍率 / 不透明度 / 笔头）画一段 S 形
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) {
                            val pts = listOf(
                                Offset(size.width * 0.05f, size.height * 0.72f),
                                Offset(size.width * 0.28f, size.height * 0.22f),
                                Offset(size.width * 0.50f, size.height * 0.76f),
                                Offset(size.width * 0.72f, size.height * 0.24f),
                                Offset(size.width * 0.95f, size.height * 0.60f),
                            )
                            drawPath(
                                path = doodleSmoothPath(pts),
                                color = inkColor,
                                alpha = strokeAlpha * brush.alphaMul,
                                style = Stroke(
                                    width = (doodleWidthLevels[widthIndex] * brush.widthMul).dp.toPx()
                                        .coerceAtMost(size.height * 0.85f),
                                    cap = brush.cap,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "画笔粗细",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            doodleWidthLevels.forEachIndexed { index, _ ->
                                val selected = widthIndex == index
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .clickable {
                                            haptics.step()
                                            widthIndex = index
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((4 + index * 4).dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) {
                                                    MiuixTheme.colorScheme.primary
                                                } else {
                                                    MiuixTheme.colorScheme.onSurface
                                                },
                                            ),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "不透明度",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Slider(
                                value = strokeAlpha,
                                onValueChange = { strokeAlpha = it },
                                modifier = Modifier.weight(1f),
                                valueRange = 0.1f..1f,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${(strokeAlpha * 100).toInt()}%",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // —— 工具排：四种笔刷（按钮上直接画出该笔刷的样笔）+ 两颗橡皮 ——
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                doodleBrushes.forEachIndexed { index, b ->
                    val selected = toolIndex == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else Color.Transparent,
                            )
                            .clickable {
                                haptics.tap()
                                // 小米的做法：第一次点选中这支笔，**再点一次**才展开
                                // 「笔迹预览 / 画笔粗细 / 不透明度」那个配置面板
                                if (toolIndex == index) {
                                    showBrushConfig = !showBrushConfig
                                } else {
                                    toolIndex = index
                                    showBrushConfig = false
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        // 样笔：用这个笔刷自己的参数画一段 S 形，一眼看出差别
                        Canvas(modifier = Modifier.size(30.dp)) {
                            val pts = listOf(
                                Offset(size.width * 0.16f, size.height * 0.74f),
                                Offset(size.width * 0.40f, size.height * 0.28f),
                                Offset(size.width * 0.64f, size.height * 0.72f),
                                Offset(size.width * 0.88f, size.height * 0.30f),
                            )
                            drawPath(
                                path = doodleSmoothPath(pts),
                                color = inkColor,
                                alpha = strokeAlpha * b.alphaMul,
                                style = Stroke(
                                    width = (doodleWidthLevels[widthIndex] * b.widthMul * 0.42f)
                                        .dp.toPx()
                                        .coerceIn(1.2f, size.height * 0.30f),
                                    cap = b.cap,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        Text(
                            text = b.label,
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (selected) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }
                DoodleToolItem(
                    label = "像素橡皮",
                    selected = isPixelEraser,
                    onClick = {
                        haptics.tap()
                        toolIndex = BRUSH_COUNT
                        showBrushConfig = false
                    },
                ) {
                    Icon(
                        imageVector = DoodlePixelEraserIcon,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = if (isPixelEraser) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                    )
                }
                DoodleToolItem(
                    label = "整笔橡皮",
                    selected = isStrokeEraser,
                    onClick = {
                        haptics.tap()
                        toolIndex = BRUSH_COUNT + 1
                        showBrushConfig = false
                    },
                ) {
                    Icon(
                        imageVector = DoodleStrokeEraserIcon,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = if (isStrokeEraser) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // —— 颜色 + 纸 ——
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                doodleInkColors.forEachIndexed { index, c ->
                    val selected = colorIndex == index && !isPixelEraser && !isStrokeEraser
                    Box(
                        modifier = Modifier
                            .size(if (selected) 30.dp else 26.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MiuixTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                haptics.tap()
                                colorIndex = index
                                if (isPixelEraser || isStrokeEraser) toolIndex = 0
                            },
                    )
                }
                Spacer(Modifier.weight(1f))
                // 换纸：白底 / 点阵（小米是「White / Dotted」）
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .clickable {
                            haptics.toggle(paperIndex == 1)
                            paperIndex = if (paperIndex == 1) 0 else 1
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (paperIndex == 1) "点阵" else "白底",
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
            }

        }
    }
}

/** 工具按钮（橡皮那两个）—— 选中时底色 + 主题色。 */
@Composable
private fun DoodleToolItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) { icon() }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = if (selected) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
        )
    }
}

/** 一种笔刷：名称 + 粗细倍率 + 不透明度倍率 + 笔头形状。 */
private class DoodleBrush(
    val label: String,
    val widthMul: Float,
    val alphaMul: Float,
    val cap: StrokeCap,
)

private val doodleBrushes = listOf(
    // 圆珠笔：细、实、圆头 —— 最常用
    DoodleBrush("圆珠笔", 1f, 1f, StrokeCap.Round),
    // 铅笔：更细、更淡（画出「轻」的感觉）
    DoodleBrush("铅笔", 0.72f, 0.62f, StrokeCap.Round),
    // 钢笔：略粗、极实，适合写字
    DoodleBrush("钢笔", 1.35f, 1f, StrokeCap.Round),
    // 马克笔：最宽、半透明（叠涂会变深）、方头
    DoodleBrush("马克笔", 2.1f, 0.42f, StrokeCap.Square),
)

private val BRUSH_COUNT = doodleBrushes.size

/** 5 档粗细（dp 基准，乘上笔刷倍率才是实际线宽）—— 小米也是 5 级。 */
private val doodleWidthLevels = listOf(2f, 4f, 7f, 11f, 16f)

/** 整笔橡皮的命中半径（手指按到这个范围内就算碰到那一笔）。 */
private const val ERASER_TOUCH_DP = 14f

/** 撤销栈上限。 */
private const val MAX_HISTORY = 40

/** 导出尺寸（正方形）。 */
private const val DOODLE_OUT_SIZE = 1080

/**
 * 画板的 6 种墨色 —— 对齐小米那排（黑 / 红 / 橙 / 黄 / 绿 / 蓝 / 紫…），
 * 取了最常用且互相拉得开的六个。
 */
private val doodleInkColors = listOf(
    Color(0xFF1A1A1E), // 黑
    Color(0xFFE5484D), // 红
    Color(0xFFF0883A), // 橙
    Color(0xFF2FA84F), // 绿
    Color(0xFF3B82F6), // 蓝
    Color(0xFF8B5CF6), // 紫
)

/** 纸：白底 / 点阵（小米的 White / Dotted）。 */
internal enum class DoodlePaper { White, Dot }

/** 一笔：点序列 + 颜色 + 线宽 + 不透明度 + 笔头 + 是否是橡皮（擦出透明）。 */
internal data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float,
    val alpha: Float,
    val cap: StrokeCap,
    val erase: Boolean,
)

private val DOODLE_DOT_COLOR = Color(0xFFCFCFD4)

/** 铺纸：白底什么都不用画（盒子本身就是白的）；点阵加一层小点。 */
private fun DrawScope.drawDoodlePaper(paper: DoodlePaper) {
    if (paper != DoodlePaper.Dot) return
    val step = 22.dp.toPx()
    val r = 1.1.dp.toPx()
    var y = step / 2f
    while (y < size.height) {
        var x = step / 2f
        while (x < size.width) {
            drawCircle(color = DOODLE_DOT_COLOR, radius = r, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

/** 把点序列转成平滑路径：用相邻点的中点当锚，中间以原顶点为控制点做二次贝塞尔。 */
private fun doodleSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    if (points.size == 1) {
        path.moveTo(points[0].x, points[0].y)
        return path
    }
    path.moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size - 1) {
        val mid = (points[i] + points[i + 1]) / 2f
        path.quadraticTo(points[i].x, points[i].y, mid.x, mid.y)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

/** 在 Compose 画布上画一笔（橡皮那笔走 Clear，抹成透明露出纸）。 */
private fun DrawScope.drawDoodleStroke(stroke: DrawStroke) {
    val blend = if (stroke.erase) BlendMode.Clear else BlendMode.SrcOver
    if (stroke.points.size < 2) {
        // 只点了一下（没拖动）：画个点，免得「点了没反应」
        val p = stroke.points.firstOrNull() ?: return
        drawCircle(
            color = stroke.color,
            radius = stroke.widthPx / 2f,
            center = p,
            alpha = stroke.alpha,
            blendMode = blend,
        )
        return
    }
    drawPath(
        path = doodleSmoothPath(stroke.points),
        color = stroke.color,
        alpha = stroke.alpha,
        style = Stroke(width = stroke.widthPx, cap = stroke.cap, join = StrokeJoin.Round),
        blendMode = blend,
    )
}

/** 整笔橡皮：把手指碰到的那些笔整条删掉。 */
internal fun eraseStrokesAt(strokes: MutableList<DrawStroke>, at: Offset, radiusPx: Float) {
    var i = strokes.size - 1
    while (i >= 0) {
        val s = strokes[i]
        // 橡皮自己擦出来的那几笔不再被「整笔橡皮」删（它们本来就是透明的）
        if (!s.erase && doodleStrokeHit(s.points, at, radiusPx + s.widthPx / 2f)) {
            strokes.removeAt(i)
        }
        i--
    }
}

/** 点到折线的最短距离是否落在 [radiusPx] 内。 */
private fun doodleStrokeHit(points: List<Offset>, at: Offset, radiusPx: Float): Boolean {
    if (points.isEmpty()) return false
    if (points.size == 1) return (points[0] - at).getDistance() <= radiusPx
    for (i in 0 until points.size - 1) {
        if (doodlePointSegmentDistance(at, points[i], points[i + 1]) <= radiusPx) return true
    }
    return false
}

private fun doodlePointSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    if (len2 <= 1e-6f) return (p - a).getDistance()
    val ap = p - a
    val t = ((ap.x * ab.x + ap.y * ab.y) / len2).coerceIn(0f, 1f)
    return (p - (a + ab * t)).getDistance()
}

/**
 * 把笔画画成一张位图交给上层（插进笔记时走的是现有的图片附件链路）。
 *
 * 与屏幕上同一套画法：先铺纸（白底 / 点阵），再把笔迹画进独立图层、
 * 橡皮那几笔用 `CLEAR` 真擦（露出纸），最后整体等比缩放到 [outW] x [outH]。
 */
internal fun renderStrokes(
    strokes: List<DrawStroke>,
    paper: DoodlePaper,
    outW: Int,
    outH: Int,
): Bitmap {
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(Color.White.toArgb())

    // 点阵纸
    if (paper == DoodlePaper.Dot) {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DOODLE_DOT_COLOR.toArgb()
            style = Paint.Style.FILL
        }
        val step = outW / 49f   // 与屏幕上 22dp 的点距观感接近
        val r = step * 0.05f
        var y = step / 2f
        while (y < outH) {
            var x = step / 2f
            while (x < outW) {
                canvas.drawCircle(x, y, r, dotPaint)
                x += step
            }
            y += step
        }
    }

    // 笔画包围盒 → 等比映射到输出尺寸
    val pts = strokes.flatMap { it.points }
    val maxX = pts.maxOfOrNull { it.x } ?: 1f
    val maxY = pts.maxOfOrNull { it.y } ?: 1f
    val scale = minOf(outW / maxOf(maxX, 1f), outH / maxOf(maxY, 1f))
    val offsetX = (outW - maxX * scale) / 2f
    val offsetY = (outH - maxY * scale) / 2f

    val needLayer = strokes.any { it.erase }
    if (needLayer) canvas.saveLayer(null, null)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        paint.alpha = (stroke.alpha.coerceIn(0f, 1f) * 255).toInt()
        paint.strokeCap = when (stroke.cap) {
            StrokeCap.Square -> Paint.Cap.SQUARE
            StrokeCap.Butt -> Paint.Cap.BUTT
            else -> Paint.Cap.ROUND
        }
        paint.strokeWidth = (stroke.widthPx * scale).coerceAtLeast(1f)
        paint.xfermode = if (stroke.erase) android.graphics.PorterDuffXfermode(
            android.graphics.PorterDuff.Mode.CLEAR,
        ) else null
        paint.color = if (stroke.erase) android.graphics.Color.BLACK else stroke.color.toArgb()
        if (stroke.points.size < 2) {
            val p = stroke.points.firstOrNull() ?: return@forEach
            paint.style = Paint.Style.FILL
            canvas.drawCircle(
                offsetX + p.x * scale,
                offsetY + p.y * scale,
                paint.strokeWidth / 2f,
                paint,
            )
            paint.style = Paint.Style.STROKE
        } else {
            // 与屏幕同一套平滑：相邻点中点当锚，原顶点当控制点
            val path = android.graphics.Path()
            val mapped = stroke.points.map { Offset(offsetX + it.x * scale, offsetY + it.y * scale) }
            path.moveTo(mapped[0].x, mapped[0].y)
            for (i in 1 until mapped.size - 1) {
                val midX = (mapped[i].x + mapped[i + 1].x) / 2f
                val midY = (mapped[i].y + mapped[i + 1].y) / 2f
                path.quadTo(mapped[i].x, mapped[i].y, midX, midY)
            }
            path.lineTo(mapped.last().x, mapped.last().y)
            canvas.drawPath(path, paint)
        }
    }
    if (needLayer) canvas.restore()
    return bitmap
}
