package com.xunji.note.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 一笔：一组点 + 颜色 + 粗细；[erase] 为真时按背景色擦。 */
private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val width: Float,
    val erase: Boolean,
)

/** 画板可选的 6 种墨色（黑、红、橙、绿、蓝、紫）。 */
private val inkColors = listOf(
    Color(0xFF1A1A1E),
    Color(0xFFE5484D),
    Color(0xFFF0883A),
    Color(0xFF2FA84F),
    Color(0xFF3B82F6),
    Color(0xFF8B5CF6),
)

/**
 * 手绘板：全屏涂鸦，画完导出成一张 PNG 交给上层插进笔记。
 *
 * 设计取舍（够用就好，不做专业画板）：
 *  · 只画「折线」（相邻点连线段），不做贝塞尔平滑 —— 手写笔迹够看，代码量小一个数量级；
 *  · 橡皮 = 用**背景色**画（导出的是白底 PNG，视觉上等价于擦除），
 *    这样导出时不用处理图层混合，`android.graphics` 那边一行就画完；
 *  · 撤销/重做就是「移除最后一笔」/「恢复刚移除的那一笔」，不做无限历史。
 */
@Composable
fun DrawingBoardDialog(
    onDismiss: () -> Unit,
    onDone: (Bitmap) -> Unit,
) {
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    val undone = remember { mutableStateListOf<DrawStroke>() }
    var current by remember { mutableStateOf<DrawStroke?>(null) }
    var colorIndex by remember { mutableIntStateOf(0) }
    var erasing by remember { mutableStateOf(false) }
    var widthIndex by remember { mutableIntStateOf(1) }
    val widths = listOf(3f, 6f, 12f)
    val bg = Color.White

    fun finish() {
        val all = strokes.toList()
        if (all.isEmpty()) {
            onDismiss()
            return
        }
        val bitmap = renderStrokes(all, bg, 1080, 1080)
        onDone(bitmap)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background)
                .padding(top = 44.dp, bottom = 20.dp, start = 16.dp, end = 16.dp),
        ) {
            // 顶栏：关闭 / 标题 / 撤销 / 重做
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss, backgroundColor = Color.Transparent) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                        contentDescription = "关闭",
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "手绘",
                    style = MiuixTheme.textStyles.title4,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        strokes.removeLastOrNull()?.let { undone.add(it) }
                    },
                    backgroundColor = Color.Transparent,
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Undo.toImageVector(),
                        contentDescription = "撤销",
                        tint = if (strokes.isNotEmpty()) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                IconButton(
                    onClick = {
                        undone.removeLastOrNull()?.let { strokes.add(it) }
                    },
                    backgroundColor = Color.Transparent,
                    enabled = undone.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Redo.toImageVector(),
                        contentDescription = "重做",
                        tint = if (undone.isNotEmpty()) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 画布：白底、圆角、细描边（和卡片同一套观感）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .border(
                        1.dp,
                        MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp),
                    )
                    .pointerInput(erasing, colorIndex, widthIndex) {
                        detectDragGestures(
                            onDragStart = { start ->
                                current = DrawStroke(
                                    points = listOf(start),
                                    color = if (erasing) bg else inkColors[colorIndex],
                                    width = widths[widthIndex] * (if (erasing) 2.2f else 1f),
                                    erase = erasing,
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                current?.let { c ->
                                    current = c.copy(points = c.points + change.position)
                                }
                            },
                            onDragEnd = {
                                current?.let { c ->
                                    strokes.add(c)
                                    // 新画一笔就把「重做」那摞清掉（和常见编辑器一致）
                                    undone.clear()
                                }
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
                    // 已落笔的
                    strokes.forEach { stroke -> drawStroke(stroke) }
                    // 正在画的那一笔（跟手显示）
                    current?.let { drawStroke(it) }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 墨色 + 橡皮 + 粗细
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                inkColors.forEachIndexed { index, c ->
                    val selected = !erasing && colorIndex == index
                    Box(
                        modifier = Modifier
                            .size(if (selected) 30.dp else 26.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        2.dp,
                                        MiuixTheme.colorScheme.primary,
                                        CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                erasing = false
                                colorIndex = index
                            },
                    )
                }
                Spacer(Modifier.weight(1f))
                // 粗细：三档
                widths.forEachIndexed { index, w ->
                    val selected = widthIndex == index && !erasing
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable { widthIndex = index },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size((6 + index * 5).dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.onSurface),
                        )
                    }
                }
                // 橡皮
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            if (erasing) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        .clickable { erasing = !erasing }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "橡皮",
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (erasing) {
                            MiuixTheme.colorScheme.onPrimary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .clickable { strokes.clear(); undone.clear(); current = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("清空", style = MiuixTheme.textStyles.main)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(MiuixTheme.colorScheme.primary)
                        .clickable { finish() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "插入笔记",
                        style = MiuixTheme.textStyles.main,
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

/** 在 Compose 画布上画一笔。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStroke(stroke: DrawStroke) {
    if (stroke.points.size < 2) {
        // 只点了一下（没拖动）：画一个点，免得"点了没反应"
        val p = stroke.points.firstOrNull() ?: return
        drawCircle(color = stroke.color, radius = stroke.width / 2f, center = p)
        return
    }
    val path = Path().apply {
        moveTo(stroke.points.first().x, stroke.points.first().y)
        stroke.points.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
    }
    drawPath(
        path = path,
        color = stroke.color,
        style = Stroke(
            width = stroke.width,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

/**
 * 把笔画画成一张位图交给上层（插进笔记时走的是现有的图片附件链路）。
 *
 * 坐标换算：画布是「按屏幕尺寸量出来的」，导出统一缩放到 [outW] x [outH]，
 * 所以这里按比例放大即可 —— 不这样做的话，不同屏幕画出来的粗细会差很多。
 */
private fun renderStrokes(
    strokes: List<DrawStroke>,
    background: Color,
    outW: Int,
    outH: Int,
): Bitmap {
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(background.toArgb())

    // 把屏幕坐标等比映射到输出尺寸
    val maxX = strokes.flatMap { it.points }.maxOfOrNull { it.x } ?: 1f
    val maxY = strokes.flatMap { it.points }.maxOfOrNull { it.y } ?: 1f
    val scale = minOf(outW / maxOf(maxX, 1f), outH / maxOf(maxY, 1f))
    val offsetX = (outW - maxX * scale) / 2f
    val offsetY = (outH - maxY * scale) / 2f

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        paint.color = stroke.color.toArgb()
        paint.strokeWidth = (stroke.width * scale).coerceAtLeast(1f)
        if (stroke.points.size < 2) {
            stroke.points.firstOrNull()?.let { p ->
                paint.style = Paint.Style.FILL
                canvas.drawCircle(offsetX + p.x * scale, offsetY + p.y * scale, paint.strokeWidth / 2f, paint)
                paint.style = Paint.Style.STROKE
            }
        } else {
            val path = android.graphics.Path()
            path.moveTo(offsetX + stroke.points.first().x * scale, offsetY + stroke.points.first().y * scale)
            stroke.points.drop(1).forEach { pt ->
                path.lineTo(offsetX + pt.x * scale, offsetY + pt.y * scale)
            }
            canvas.drawPath(path, paint)
        }
    }
    return bitmap
}
