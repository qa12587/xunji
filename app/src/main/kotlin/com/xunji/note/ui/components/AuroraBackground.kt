package com.xunji.note.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class AuroraBlob(
    val color: Color,
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
)

private val lightBlobs = listOf(
    AuroraBlob(Color(0xFFFFC7E4), 0.16f, 0.14f, 0.72f, 0.0f), // 樱粉
    AuroraBlob(Color(0xFFD8C6FF), 0.84f, 0.12f, 0.70f, 0.8f), // 藕紫
    AuroraBlob(Color(0xFFB9D3FF), 0.94f, 0.56f, 0.78f, 1.5f), // 天蓝
    AuroraBlob(Color(0xFFFFD7C4), 0.08f, 0.74f, 0.62f, 2.2f), // 暖橙
    AuroraBlob(Color(0xFFC4EEFF), 0.56f, 0.98f, 0.72f, 2.9f), // 浅青
)

private val darkBlobs = listOf(
    AuroraBlob(Color(0xFF4A3170), 0.18f, 0.14f, 0.78f, 0.0f),
    AuroraBlob(Color(0xFF233C6B), 0.86f, 0.22f, 0.74f, 0.9f),
    AuroraBlob(Color(0xFF5A2A52), 0.76f, 0.78f, 0.78f, 1.8f),
    AuroraBlob(Color(0xFF1B3B47), 0.14f, 0.88f, 0.72f, 2.6f),
)

/**
 * 流光渐变背景：底色 + 若干缓慢漂移的柔光斑。
 * 浅色下是粉紫蓝的流光，深色下是低饱和的暗色光晕。
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val blobs = if (dark) darkBlobs else lightBlobs
    val backgroundColor = if (dark) Color(0xFF121019) else Color(0xFFF8F5FF)
    val blobAlpha = if (dark) 0.55f else 0.85f

    val transition = rememberInfiniteTransition(label = "aurora")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "aurora-progress",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = backgroundColor)
            val drift = if (animated) progress else 0.5f
            val width = size.width
            val height = size.height
            val shortest = min(width, height)
            blobs.forEach { blob ->
                val angle = (blob.phase + drift * 2f) * PI.toFloat()
                val centerX = width * blob.x + sin(angle) * width * 0.07f
                val centerY = height * blob.y + cos(angle) * height * 0.05f
                val radius = shortest * blob.radius
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(blob.color.copy(alpha = blobAlpha), Color.Transparent),
                        center = Offset(centerX, centerY),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(centerX, centerY),
                )
            }
        }
        content()
    }
}
