package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 主题预览卡（配色照寻音 Megurine 的 ThemeModeIllustration）：
 *
 * 整卡是主题色的竖向渐变（primary → primary 混 45% 白），两张卡底相同，
 * 靠面板与线条区分明暗：浅色档 = 20% 白面板 + 深色线条，深色档 = 20% 黑面板 + 35% 白线条。
 *
 * @param dark 这一档是不是深色
 * @param selected 手动选中的这一档（主题色描边）
 * @param following 正在「跟随系统」，且系统当前就是这一档（淡色描边，表示"系统当前"）
 */
@Composable
fun ThemePreviewCard(
    label: String,
    dark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    following: Boolean = false,
) {
    val shape = RoundedCornerShape(22.dp)
    val outerShape = RoundedCornerShape(26.dp)
    val accent = MiuixTheme.colorScheme.primary
    val gradient = Brush.verticalGradient(
        listOf(accent, lerp(accent, Color.White, 0.45f)),
    )
    val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
    val lineColor = if (dark) {
        Color.White.copy(alpha = 0.35f)
    } else {
        lerp(accent, Color.Black, 0.48f).copy(alpha = 0.6f)
    }
    val outlined = selected || following
    val borderColor = when {
        selected -> accent
        following -> accent.copy(alpha = 0.42f)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(outerShape)
                .background(borderColor)
                .padding(if (outlined) 3.dp else 0.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(if (outlined) RoundedCornerShape(23.dp) else shape)
                    .background(gradient)
                    .padding(14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(panelColor)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(lineColor),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.46f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(lineColor),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.main,
            fontWeight = if (outlined) FontWeight.SemiBold else FontWeight.Normal,
            color = if (outlined) accent else MiuixTheme.colorScheme.onSurfaceSecondary,
        )
    }
}
