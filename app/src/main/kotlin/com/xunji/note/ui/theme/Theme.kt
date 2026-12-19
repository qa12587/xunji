package com.xunji.note.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import com.xunji.note.ui.components.LocalSmallTextPolicy
import com.xunji.note.ui.components.SmallTextPolicy
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.ui.material.LocalUseCouiBlur
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial

/**
 * 主题色预设：色值与寻音（Megurine）一致 —— 澎湃蓝 / 初音绿 / 巡音粉 / 镜音橙 / 重音红。
 *
 * 设置里存的下标 [keyColorIndex] 从 1 起，列表从 0 起。
 */
val themeKeyColors: List<Pair<String, Color>> = listOf(
    "澎湃蓝" to Color(0xFF3482FF),
    "初音绿" to Color(0xFF39C5BB),
    "巡音粉" to Color(0xFFFAAFBE),
    "镜音橙" to Color(0xFFFFA500),
    "重音红" to Color(0xFFD93A49),
)

/** 可选的预设颜色。 */
val selectableKeyColors: List<Pair<String, Color>> = themeKeyColors

/** keyColorIndex 从 1 起，列表从 0 起。 */
private fun keyIndexOf(index: Int): Int = (index - 1).coerceIn(0, themeKeyColors.lastIndex)

fun themeKeyColorName(index: Int): String = themeKeyColors[keyIndexOf(index)].first

fun themeKeyColor(index: Int): Color = themeKeyColors[keyIndexOf(index)].second

/** 字号缩放档位范围。 */
const val MIN_FONT_SCALE = 0.85f
const val MAX_FONT_SCALE = 1.30f

// 下面几套预设配色照寻音（Megurine）的 Theme.kt：澎湃蓝与初音绿是手写整套，
// 其余颜色由 accent 混合白/黑推出整套；再用 withNeutralSurfaces 把表面与文字拉回中性。

private fun hyperOsLightColors(): Colors = lightColorScheme(
    primary = Color(0xFF3482FF),
    primaryVariant = Color(0xFF3482FF),
    disabledPrimary = Color(0xFFC2D9FF),
    disabledOnPrimary = Color(0xFFF3F8FF),
    disabledPrimaryButton = Color(0xFFC2D9FF),
    disabledOnPrimaryButton = Color(0xFFFFFFFF),
    disabledPrimarySlider = Color(0xFFB8CFF5),
    primaryContainer = Color(0xFF5D9BFF),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFFEAF2FF),
    onTertiaryContainer = Color(0xFF3482FF),
    sliderKeyPointForeground = Color(0xFF6EB5FF),
)

private fun hyperOsDarkColors(): Colors = darkColorScheme(
    primary = Color(0xFF277AF7),
    primaryVariant = Color(0xFF0073DD),
    disabledPrimary = Color(0xFF253E64),
    disabledOnPrimary = Color(0xFF677993),
    disabledPrimaryButton = Color(0xFF253E64),
    disabledOnPrimaryButton = Color(0xFF677893),
    disabledPrimarySlider = Color(0xFF44587C),
    primaryContainer = Color(0xFF338FE4),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFF2B3B54),
    onTertiaryContainer = Color(0xFF4788FF),
    sliderKeyPointForeground = Color(0xFF5DAAFF),
)

private fun mikuLightColors(): Colors = lightColorScheme(
    primary = Color(0xFF39C5BB),
    primaryVariant = Color(0xFF39C5BB),
    disabledPrimary = Color(0xFFB2E6E1),
    disabledOnPrimary = Color(0xFFE6F8F5),
    disabledPrimaryButton = Color(0xFFB2E6E1),
    disabledOnPrimaryButton = Color(0xFFFFFFFF),
    disabledPrimarySlider = Color(0xFF9BDAD3),
    primaryContainer = Color(0xFF5FD6CD),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFFE6F8F5),
    onTertiaryContainer = Color(0xFF39C5BB),
    sliderKeyPointForeground = Color(0xFF52CFC4),
)

private fun mikuDarkColors(): Colors = darkColorScheme(
    primary = Color(0xFF2FB8AE),
    primaryVariant = Color(0xFF1AA89E),
    disabledPrimary = Color(0xFF1F4A47),
    disabledOnPrimary = Color(0xFF6FA8A3),
    disabledPrimaryButton = Color(0xFF1F4A47),
    disabledOnPrimaryButton = Color(0xFF6FA8A3),
    disabledPrimarySlider = Color(0xFF2E5F5B),
    primaryContainer = Color(0xFF3AC4BA),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFF1F4A47),
    onTertiaryContainer = Color(0xFF52CFC4),
    sliderKeyPointForeground = Color(0xFF40C9BE),
)

private fun accentLightColors(accent: Color): Colors = lightColorScheme(
    primary = accent,
    primaryVariant = accent,
    disabledPrimary = lerp(accent, Color.White, 0.70f),
    disabledOnPrimary = lerp(accent, Color.White, 0.90f),
    disabledPrimaryButton = lerp(accent, Color.White, 0.70f),
    disabledOnPrimaryButton = Color.White,
    disabledPrimarySlider = lerp(accent, Color.White, 0.55f),
    primaryContainer = lerp(accent, Color.White, 0.22f),
    onPrimaryContainer = Color.White,
    tertiaryContainer = lerp(accent, Color.White, 0.88f),
    onTertiaryContainer = accent,
    sliderKeyPointForeground = lerp(accent, Color.White, 0.14f),
)

private fun accentDarkColors(accent: Color): Colors = darkColorScheme(
    primary = accent,
    primaryVariant = lerp(accent, Color.Black, 0.16f),
    disabledPrimary = lerp(accent, Color.Black, 0.72f),
    disabledOnPrimary = lerp(accent, Color.Black, 0.45f),
    disabledPrimaryButton = lerp(accent, Color.Black, 0.72f),
    disabledOnPrimaryButton = lerp(accent, Color.Black, 0.45f),
    disabledPrimarySlider = lerp(accent, Color.Black, 0.62f),
    primaryContainer = lerp(accent, Color.Black, 0.10f),
    onPrimaryContainer = Color.White,
    tertiaryContainer = lerp(accent, Color.Black, 0.76f),
    onTertiaryContainer = lerp(accent, Color.White, 0.12f),
    sliderKeyPointForeground = lerp(accent, Color.White, 0.08f),
)

/** 按预设下标取整套配色（深浅各一套）。 */
private fun presetColors(index: Int, dark: Boolean): Colors = when (keyIndexOf(index)) {
    0 -> if (dark) hyperOsDarkColors() else hyperOsLightColors()
    1 -> if (dark) mikuDarkColors() else mikuLightColors()
    else -> {
        val accent = themeKeyColor(index)
        if (dark) accentDarkColors(accent) else accentLightColors(accent)
    }
}

/**
 * 整套配色规则：背景、卡片、文字全部中性灰白，主题色只落在「控件」上。
 *
 * - 背景：中性（浅色 0xFFF2F2F5 / 深色 0xFF121216）
 * - 卡片：纯白（深色 0xFF1E1E24），分组 0xFFEDEDF1 / 0xFF27272E（不掺主题色）
 * - 文字：中性（正文 0xFF1A1A1E，次要 0xFF767680 一档）
 * - 控件：开关选中、滑块、底栏选中胶囊、分类标签、预览卡 —— 直接用 primary 系
 */
private fun Colors.withNeutralSurfaces(dark: Boolean): Colors = Colors(
    primary = primary,
    onPrimary = onPrimary,
    primaryVariant = primaryVariant,
    onPrimaryVariant = onPrimaryVariant,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
    disabledPrimary = disabledPrimary,
    disabledOnPrimary = disabledOnPrimary,
    disabledPrimaryButton = disabledPrimaryButton,
    disabledOnPrimaryButton = disabledOnPrimaryButton,
    disabledPrimarySlider = disabledPrimarySlider,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = if (dark) Color(0xFF2A2A30) else Color(0xFFE9E9EC),
    onSecondary = if (dark) Color(0xFFEDEDF0) else Color.White,
    secondaryVariant = if (dark) Color(0xFF23232A) else Color(0xFFF0F0F3),
    onSecondaryVariant = if (dark) Color(0xFFE8E8EC) else Color(0xFF303036),
    disabledSecondary = disabledSecondary,
    disabledOnSecondary = disabledOnSecondary,
    disabledSecondaryVariant = disabledSecondaryVariant,
    disabledOnSecondaryVariant = disabledOnSecondaryVariant,
    secondaryContainer = if (dark) Color(0xFF202027) else Color(0xFFF2F2F5),
    onSecondaryContainer = if (dark) Color(0xFFA0A0A8) else Color(0xFF8A8A90),
    secondaryContainerVariant = if (dark) Color(0xFF23232A) else Color(0xFFF0F0F3),
    onSecondaryContainerVariant = if (dark) Color(0xFF9C9CA7) else Color(0xFF8A8A90),
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    tertiaryContainerVariant = tertiaryContainerVariant,
    background = if (dark) Color(0xFF121216) else Color(0xFFF2F2F5),
    onBackground = if (dark) Color(0xFFF0F0F4) else Color(0xFF1A1A1E),
    onBackgroundVariant = if (dark) Color(0xFFA0A0A8) else Color(0xFF8A8A90),
    surface = if (dark) Color(0xFF121216) else Color(0xFFF2F2F5),
    onSurface = if (dark) Color(0xFFF0F0F4) else Color(0xFF1A1A1E),
    surfaceVariant = if (dark) Color(0xFF1E1E24) else Color.White,
    onSurfaceSecondary = if (dark) Color(0xFFD0D0D6) else Color(0xFF4D4D55),
    onSurfaceVariantSummary = if (dark) Color(0xFF9C9CA7) else Color(0xFF767680),
    onSurfaceVariantActions = if (dark) Color(0xFF8A8A90) else Color(0xFFA0A0A8),
    disabledOnSurface = if (dark) Color(0xFF5C5C66) else Color(0xFFB2B2B2),
    surfaceContainer = if (dark) Color(0xFF1E1E24) else Color.White,
    onSurfaceContainer = if (dark) Color(0xFFF0F0F4) else Color(0xFF1A1A1E),
    onSurfaceContainerVariant = if (dark) Color(0xFF9C9CA7) else Color(0xFF8A8A90),
    surfaceContainerHigh = if (dark) Color(0xFF27272E) else Color(0xFFEDEDF1),
    onSurfaceContainerHigh = if (dark) Color(0xFFA0A0A8) else Color(0xFF6E6E78),
    surfaceContainerHighest = if (dark) Color(0xFF2E2E36) else Color(0xFFE4E4EA),
    onSurfaceContainerHighest = if (dark) Color(0xFFF0F0F4) else Color(0xFF1A1A1E),
    outline = if (dark) Color(0xFF3A3A42) else Color(0xFFD9D9DE),
    dividerLine = if (dark) Color(0xFF33333A) else Color(0xFFE2E2E6),
    windowDimming = windowDimming,
    sliderKeyPoint = sliderKeyPoint,
    sliderKeyPointForeground = sliderKeyPointForeground,
    sliderBackground = sliderBackground,
)

/**
 * 寻记主题。
 *
 * colorMode: 0/3 跟随系统，1/4 浅色，2/5 深色（历史值保留兼容）。
 * keyColorIndex: 主题色预设下标（1 起，见 themeKeyColors）。
 * fontScale: 应用内字号整体缩放，通过覆盖 LocalDensity 的 fontScale 实现。
 * appMaterial: 应用材质效果（best 柔光玻璃 / liquid 液态玻璃 / balanced 清透磨砂 / none 无材质）。
 * progressiveBlurStyle: 顶栏渐进模糊样式，true = 默认样式（AGSL 逐像素渐变），false = COUI 样式（两遍高斯）。
 */
@Composable
fun XunjiTheme(
    colorMode: Int = 0,
    keyColorIndex: Int = 1,
    fontScale: Float = 1f,
    appMaterial: String = XunjiMaterial.BEST,
    progressiveBlurStyle: Boolean = true,
    hideSmallText: Boolean = false,
    hiddenSmallTextSpots: List<Int> = listOf(0, 1, 2),
    content: @Composable () -> Unit,
) {
    val mode = when (colorMode) {
        1, 4 -> ColorSchemeMode.MonetLight
        2, 5 -> ColorSchemeMode.MonetDark
        else -> ColorSchemeMode.MonetSystem
    }
    val dark = isDarkMode(mode)
    val baseColors = remember(keyColorIndex, dark) { presetColors(keyColorIndex, dark) }
    val neutralColors = remember(baseColors, dark) { baseColors.withNeutralSurfaces(dark) }

    val systemDensity = LocalDensity.current
    val scaledDensity = remember(systemDensity, fontScale) {
        Density(
            density = systemDensity.density,
            fontScale = systemDensity.fontScale * fontScale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE),
        )
    }

    // 订阅保底闸门：探测降级 / 绘制异常 / 安全模式都会 +1，这里跟着重算档位
    val safetyRevision = GlassSafety.revision
    val materialLevel = remember(appMaterial, safetyRevision) {
        XunjiMaterial.normalize(appMaterial)
    }

    // —— 状态栏 / 导航栏图标随「实际生效的深浅色」走 ——
    // 不能只看系统深色：应用内的深浅色设置可以跟系统不一致。
    // 主题里已经把系统栏设成透明了（为了不让最近任务的占位卡片顶一条黑带），
    // 所以图标的对比度必须自己保证，否则会出现「深底 + 深图标」看不见的情况。
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = com.xunji.note.util.BiometricUnlock.findActivity(view.context)?.window
                ?: return@SideEffect
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    MiuixTheme(
        colors = neutralColors,
    ) {
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalXunjiMaterialLevel provides materialLevel,
                // COUI 样式 = 关闭「默认样式」
                LocalUseCouiBlur provides !progressiveBlurStyle,
                // 「隐藏小字提示」：总开关 + 分处开关，统一在这里下发
                LocalSmallTextPolicy provides SmallTextPolicy(
                    enabled = hideSmallText,
                    hiddenSpots = hiddenSmallTextSpots.toSet(),
                ),
        ) {
            content()
        }
    }
}

@Composable
private fun isDarkMode(mode: ColorSchemeMode): Boolean = when (mode) {
    ColorSchemeMode.MonetLight, ColorSchemeMode.Light -> false
    ColorSchemeMode.MonetDark, ColorSchemeMode.Dark -> true
    else -> androidx.compose.foundation.isSystemInDarkTheme()
}
