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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * 「样式」面板的一行：**标题在左、选项在右**（一行放下，不再标题占一行、胶囊再占一行）。
 *
 * ⚠️ 为什么改（2026-12-20 用户反馈「这页面太大太不美观」）：
 * 原来是「每条一行一张 SettingsCard」，7 条 = 7 张卡 × (标题行 + 胶囊行)，
 * 实测占掉屏幕 84%（≈620dp），最下面几张得滚才看得到。
 * 对照参考实现（memo-notes 的 `FormatPanel`）：它整块**只有 3 行** ——
 * 段落样式一行 chip、字符样式一组 segmented 控件、列表缩进一行。
 * 这里按同样思路压：标题内联、胶囊压扁，7 行塞进**一张卡**里。
 *
 * @param optionSizes 每项可选字号 —— 给「段落样式」做**视觉预览**用
 *   （标题/小标题/副标题直接按各自字号显示，一眼看出档位差别；不传就统一字号）。
 * @param monoIndexes 这些下标用等宽字体显示（「等宽」那一档）。
 * @param titleWidth 标题列固定宽度（左右对齐才整齐）。
 */
@Composable
fun StyleOptionRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    optionSizes: List<TextUnit>? = null,
    monoIndexes: Set<Int> = emptySet(),
    titleWidth: Dp = 76.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CardMetrics.InnerPaddingHorizontal, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(titleWidth),
        )
        // 选项：横向可滚（列多了不至于被压成一团）
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = CardMetrics.InnerPaddingHorizontal)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            if (selected) {
                                MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = optionSizes?.getOrNull(index) ?: MiuixTheme.textStyles.footnote1.fontSize,
                        fontFamily = if (index in monoIndexes) FontFamily.Monospace else FontFamily.Default,
                        color = if (selected) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
