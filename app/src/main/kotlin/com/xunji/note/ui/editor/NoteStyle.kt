package com.xunji.note.ui.editor

import com.xunji.note.ui.components.CardMetrics
import com.xunji.note.ui.components.LocalXunjiHaptics
import androidx.compose.foundation.layout.size
import top.yukonga.miuix.kmp.basic.Icon
import com.xunji.note.ui.components.solidContainerColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.vector.ImageVector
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
    /**
     * 标题列宽度。**62dp 是紧凑口径**（2026-12-21 用户嫌「整块卡又大又不美观」之后收的）：
     * 「段落样式」「列表与缩进」这类 4 个字的标题在 footnote1 下约 48dp，62 够用又不浪费；
     * 原来 76dp 白占 14dp，右边那排胶囊就更早被挤到屏幕外。
     */
    titleWidth: Dp = 62.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 行内距 9 → 5：七行叠起来省 28dp，整块卡矮一截（这是「卡片太大」的主头）
            .padding(start = CardMetrics.InnerPaddingHorizontal, top = 5.dp, bottom = 5.dp),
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
        // ⚠️ 光能滚还不够：右边被裁掉的那半截看着像「布局坏了」（用户截图里「副标」「减」
        //    就是这么被切掉的）。所以右侧压一条**底色渐隐带**——只在「右边还有内容能滑」
        //    时才出现：看到它就知道是「还能滑」，而不是被裁断了。
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = CardMetrics.InnerPaddingHorizontal),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            // ⚠️ 高度不写死 34dp：「段落样式」那行每档按自己的字号显示，
                            // ⚠️ 胶囊尺寸是**紧凑口径**（2026-12-21 用户：「还是太丑了…整个卡片又小」）：
                            //    高 34→28（下限）、左右内距 13→10、纵向 6→4、圆角 17→14。
                            //    七行叠起来光胶囊就省下 40+dp。大字号档（「标题」）仍按自己字号撑高。
                            .heightIn(min = 28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) {
                                    MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MiuixTheme.colorScheme.surfaceContainerHigh
                                },
                            )
                            .clickable { onSelect(index) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            // 默认字号也收半档（footnote1 → 12sp）：胶囊矮了，字跟着收才不显得挤
                            fontSize = optionSizes?.getOrNull(index) ?: 12.sp,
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
            // 右边还有内容没露出来 → 压一条渐隐（滑到头就自己消失）。
            // 摆位单用一层「只管靠右」的 Box：这里同时有 Row 和 Box 两个 scope，
            // 直接写 Modifier.align(...) 编译器分不清是哪个的 align，会直接编译失败。
            if (scroll.canScrollForward) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, MiuixTheme.colorScheme.surfaceVariant),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════
// 「格式」面板的大号胶囊（2026-12-21 用户给了小米那张截图，要求照它改）
//
// 三件事和以前不同：
//  ① **大号**：胶囊高 52dp、字 17sp、内距 18dp（以前是 28dp 高、12sp 的小胶囊）；
//  ② **选中 = 实心主题色 + 白字**（以前是主题色 16% 的淡底 + 主题色字，太轻）；
//  ③ **同类项合成一条胶囊**，中间用竖线分隔（[StyleCapsuleGroup]）—— 小米是这样，
//     比「每个选项各一颗」紧凑得多，也一眼看出「这几个是一组」。
// ═══════════════════════════════════════════════════════════════════

/** 大号胶囊的尺寸/配色口径（只在这里定义一次）。 */
private val CAPSULE_H = 36.dp
private val CAPSULE_CORNER = 12.dp
private val CAPSULE_H_PAD = 12.dp

/**
 * 一颗大号胶囊。
 *
 * @param selected 选中 → **实心主题色 + 白字**；未选 → 白底 + 深字。
 */
@Composable
fun StyleBigCapsule(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    mono: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    Box(
        modifier = modifier
            .height(CAPSULE_H)
            .clip(RoundedCornerShape(CAPSULE_CORNER))
            .background(
                if (selected) {
                    MiuixTheme.colorScheme.primary
                } else {
                    solidContainerColor(MiuixTheme.colorScheme.background.luminance() < 0.5f)
                },
            )
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = CAPSULE_H_PAD),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * **统一的一排**：一张同款白卡 + 一条分段胶囊。
 *
 * 2026-12-21 用户：「所有按钮改为一样大」—— 于是**每一排都走这一个函数**：
 * 卡圆角 16、卡内距 5、胶囊高 40、字 15sp、内距 14dp，处处相同；
 * 不再按档位改字号（那正是「按钮大小不一」的来源）。
 */
@Composable
fun StyleCapsuleRow(
    options: List<CapsuleOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        // ⚠️ **不横向滚动**：滚动容器给的是「无限宽」约束，整条胶囊就退回「按内容自适应」——
        //    那不是四排各自宽窄不一、右缘参差的原因（2026-12-21 用户截图）。
        //    也不套白卡：参考图里白胶囊直接铺在浅灰面板上。
        modifier = modifier.fillMaxWidth(),
    ) {
        val haptics = LocalXunjiHaptics.current
        // **一条胶囊装整排**（不再一格一颗独立药丸）——
        // 2026-12-21 用户看那张「格格阵」说丑；参考图里每排本来也就是一条。
        StyleCapsuleGroup(
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
        )
    }
}

/**
 * 胶囊里的一项：**要么给图标、要么给文字**（2026-12-21 用户：「没必要都用文字」）。
 *
 * 能图形化的一律图形化（苹果那排就是 B / I / U / S），只有「正文 / 标题 / 小标题」这类
 * 必须靠字才认得出来的才留文字。
 */
/** 胶囊里的内容：有图标就画图标，否则画文字（字形强调由 [CapsuleOption] 决定）。 */
@Composable
private fun CapsuleContent(opt: CapsuleOption, ink: Color) {
    if (opt.icon != null) {
        Icon(
            imageVector = opt.icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = ink,
        )
    } else if (opt.label != null) {
        Text(
            text = opt.label,
            fontSize = 14.sp,
            fontFamily = if (opt.mono) FontFamily.Monospace else FontFamily.Default,
            fontWeight = if (opt.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (opt.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (opt.strike) TextDecoration.LineThrough else null,
            color = ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

data class CapsuleOption(
    val label: String? = null,
    val icon: ImageVector? = null,
    /** 字形强调：粗体（B）／斜体（I）／删除线（S）——用同一枚字形表达，不再写中文词。 */
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val mono: Boolean = false,
)

/**
 * **一条胶囊里装多项**，项与项之间一条竖线（小米那排 B|I|U|S、以及列表那排）。
 * 整条是一个白底大胶囊，点其中一段就执行那一段。
 */
@Composable
fun StyleCapsuleGroup(
    options: List<CapsuleOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalXunjiHaptics.current
    Row(
        modifier = modifier
            // **铺满一行**：配合下面每段 weight(1f)，四排宽度一致、右缘齐平
            .fillMaxWidth()
            .height(CAPSULE_H)
            .clip(RoundedCornerShape(CAPSULE_CORNER))
            // 轨道给一点灰：未选中的白段才浮得起来。
            // （原来用 surfaceContainerHigh —— 浅色主题下几乎和白段同色，整条糊成一片。）
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, opt ->
            val selected = index == selectedIndex
            val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
            Box(
                modifier = Modifier
                    // **每段均分整条宽度** —— 这一条就是「四排参差」的解药：
                    // 各段不再按自己文字长短占位，而是一样宽，整条也就一样宽。
                    .weight(1f)
                    .fillMaxHeight()
                    // 未选中 = **白色**（参考图就是白按钮衬在浅灰面板上）；
                    // 深色档下退回近黑，别用死白。
                    .background(if (selected) MiuixTheme.colorScheme.primary else solidContainerColor(dark))
                    .clickable {
                        haptics.tap()
                        onSelect(index)
                    },
                contentAlignment = Alignment.Center,
            ) {
                CapsuleContent(
                    opt = opt,
                    ink = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                )
            }
            // 段与段之间**不画竖线**（2026-12-21 用户：「不要加隔断的线」）。
            // 靠「选中项实心主题色」本身就能看出分段，加线反而把一条胶囊切碎了。
        }
    }
}
