package com.xunji.note.ui.editor

import com.xunji.note.ui.components.CardMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.Note
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/** 正文字号档位 */
val bodySizeLabels = listOf("小", "标准", "大", "特大")
private val bodySizeScales = listOf(0.9f, 1.0f, 1.15f, 1.32f)

/** 行距档位 */
val lineHeightLabels = listOf("紧凑", "标准", "宽松")
private val lineHeightScales = listOf(0.95f, 1.2f, 1.45f)

/** 对齐档位 */
val alignLabels = listOf("左", "居中", "右")

/** 内置字体（固定前三位） */
val systemFontLabels = listOf("默认", "衬线", "等宽")

/** 自定义字体从索引 3 开始 */
const val CUSTOM_FONT_OFFSET = 3

/** 字体选项 = 内置三族 + 已导入的字体（去掉扩展名）。 */
fun fontLabelsFor(customFonts: List<String>): List<String> =
    systemFontLabels + customFonts.map { it.substringBeforeLast('.') }

fun bodySizeOf(index: Int): Float = bodySizeScales[index.coerceIn(0, bodySizeScales.lastIndex)]

fun lineHeightScaleOf(index: Int): Float =
    lineHeightScales[index.coerceIn(0, lineHeightScales.lastIndex)]

fun textAlignOf(index: Int): TextAlign = when (index) {
    1 -> TextAlign.Center
    2 -> TextAlign.End
    else -> TextAlign.Start
}

/**
 * 解析笔记的字体设置：
 * 0 默认 / 1 衬线 / 2 等宽 / 3 起对应已导入的自定义字体。
 */
@Composable
fun rememberNoteFontFamily(
    fontIndex: Int,
    customFonts: List<String>,
    fontFile: (String) -> File,
): FontFamily {
    val customName = customFonts.getOrNull(fontIndex - CUSTOM_FONT_OFFSET)
    val fontPath = if (fontIndex >= CUSTOM_FONT_OFFSET && customName != null) {
        fontFile(customName).absolutePath
    } else {
        null
    }
    return remember(fontIndex, fontPath) {
        when {
            fontIndex == 1 -> FontFamily.Serif
            fontIndex == 2 -> FontFamily.Monospace
            fontPath != null && File(fontPath).exists() -> {
                runCatching { FontFamily(Font(File(fontPath))) }.getOrDefault(FontFamily.Default)
            }
            else -> FontFamily.Default
        }
    }
}

/** 依据笔记自身的样式设置生成正文 TextStyle（颜色由调用方补上）。 */
@Composable
fun noteBodyTextStyle(note: Note, fontFamily: FontFamily): TextStyle {
    val size = 17f * bodySizeOf(note.bodySizeIndex)
    val lineHeight = size * lineHeightScaleOf(note.lineHeightIndex)
    return MiuixTheme.textStyles.main.copy(
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        textAlign = textAlignOf(note.alignIndex),
        fontFamily = fontFamily,
    )
}

/** 样式面板的一行：标题 + 一排可横向滚动的胶囊选项。 */
@Composable
fun StyleOptionRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    // 卡片内的行：上下 10dp、左右 16dp（与全软件卡片内距一致），不再自己做外边距
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CardMetrics.InnerPaddingHorizontal, vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MiuixTheme.colorScheme.primary.copy(alpha = 0.15f)
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 15.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (selected) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}
