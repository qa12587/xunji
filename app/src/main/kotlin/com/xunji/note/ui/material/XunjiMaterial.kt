package com.xunji.note.ui.material

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.softglass.GlassMaterialLevel
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.BarFill
import com.haooz.softglass.glass.BrightLargeTone
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.GlassFill
import com.haooz.softglass.glass.GlassTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.SheetFill
import com.haooz.softglass.glass.SoftGlassStyle
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.liquidClear
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.tuning
import com.xunji.note.ui.components.LocalPageBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.concurrent.atomic.AtomicInteger

/**
 * 应用材质效果（与 Pexiov 对齐的四档）。
 *
 *  - **柔光玻璃**：玻璃体带边缘折射与方向光（自定义 AGSL，观感最"厚"）
 *  - **液态玻璃**：折射换位移场 + 清透口径，底栏还会把选中项换成跟手滑块
 *  - **清透磨砂**：无折射无边光，只留高斯模糊（**不依赖自定义着色器**）
 *  - **无材质**：纯色到底
 *
 * 能力按档降级：AGSL 用不了 → 柔光 / 液态落磨砂；连 RenderEffect 模糊都没有 → 落无材质。
 * 探测与崩溃兜底见 [GlassSafety]。
 */
object XunjiMaterial {

    const val BEST = "best"
    const val LIQUID = "liquid"
    const val BALANCED = "balanced"
    const val NONE = "none"

    /** 每条玻璃实例一份独立 shader key（上游注册表是进程级缓存，共用 key 会串 uniform）。 */
    private val keySeq = AtomicInteger(0)

    /**
     * 材质档的顺序 = 下拉列表里显示的顺序。**「无材质」排在最上面（默认档）**——
     * 用户 2026-12-21 明确要求：「把无材质移动到最上面，默认这个」。
     * 所以这里的顺序与 [com.xunji.note.data.AppSettings.appMaterial] 的默认值要一致。
     */
    fun entries(): List<Pair<String, String>> = listOf(
        NONE to "无材质",
        BEST to "柔光玻璃",
        LIQUID to "液态玻璃",
        BALANCED to "清透磨砂",
    )

    fun labels(): List<String> = entries().map { it.second }

    fun labelOf(level: String): String =
        entries().firstOrNull { it.first == level }?.second ?: "柔光玻璃"

    fun indexOf(level: String): Int =
        entries().indexOfFirst { it.first == level }.coerceAtLeast(0)

    fun valueAt(index: Int): String =
        entries().getOrElse(index.coerceIn(0, entries().lastIndex)) { entries()[0] }.first

    /** 该档在这台机器上能不能用。 */
    fun levelCapable(level: String): Boolean = when (level) {
        NONE -> true
        BALANCED -> GlassSafety.frostedCapable()
        BEST, LIQUID -> GlassSafety.frostedCapable() && GlassSafety.glassCapable()
        else -> false
    }

    /**
     * 旧值 / 非法值归一化，并按能力降级。
     *
     * 历史的 `glass` / `balanced` 都落到清透磨砂。
     */
    fun normalize(level: String): String {
        val resolved = when (level) {
            BEST, LIQUID, BALANCED, NONE -> level
            "glass" -> BALANCED
            else -> BEST
        }
        return when {
            levelCapable(resolved) -> resolved
            levelCapable(BALANCED) -> BALANCED
            else -> NONE
        }
    }

    /** 材质档是否可选：只看硬件（本机至少支持 RenderEffect 模糊），保证出得来。 */
    fun isSelectable(): Boolean = true

    /** 材质是否真的在生效（降级 / 安全模式后为 false）。 */
    fun enabled(level: String): Boolean =
        normalize(level) != NONE && GlassSafety.lastFailure == null && !GlassSafety.safeMode

    /** 小控件 / 底栏的模糊半径（dp）。 */
    fun blurDp(level: String): Float = when (normalize(level)) {
        LIQUID -> 4f
        NONE -> 0f
        else -> 6f
    }

    /** 面板 / 卡片 / 弹层的模糊半径（dp）。 */
    fun panelBlurDp(level: String): Float = when (normalize(level)) {
        LIQUID -> 8f
        NONE -> 0f
        else -> 12f
    }

    /** 对话框的模糊半径（dp）。 */
    fun dialogBlurDp(level: String): Float = when (normalize(level)) {
        LIQUID -> 12f
        NONE -> 0f
        else -> 16f
    }

    /** 底部弹层的模糊半径（dp）。 */
    fun sheetBlurDp(level: String): Float = when (normalize(level)) {
        LIQUID -> 20f
        NONE -> 0f
        else -> 24f
    }

    /** 磨砂档（无自定义着色器时）用的罩色：浅色提白、深色压黑。 */
    fun veil(isDark: Boolean): Color =
        if (isDark) Color(0xFF1B1B20).copy(alpha = 0.58f) else Color.White.copy(alpha = 0.62f)

    /** 悬浮控件的玻璃样式（仅 AGSL 档调用）。 */
    fun chromeGlassStyle(
        level: String,
        isDark: Boolean,
        fill: GlassFill = ThemeFill,
        tone: GlassTone = BrightTone,
    ): SoftGlassStyle {
        val resolved = NexioGlassStyle.copy(fill = fill, tone = tone).filled(isDark)
        return if (normalize(level) == LIQUID) {
            resolved.copy(liquidRefraction = true).liquidClear()
        } else {
            resolved
        }
    }

    /** 底栏这类「大面板」用的基调。 */
    val barTone: GlassTone get() = BrightLargeTone

    /** 弹层用的本色策略。 */
    val sheetFill: GlassFill get() = SheetFill

    /** 底栏用的本色策略。 */
    val barFill: GlassFill get() = BarFill

    /** 当前生效的材质档。 */
    val current: String
        @Composable get() = normalize(LocalXunjiMaterialLevel.current)

    internal fun nextKey(prefix: String): String = "${prefix}_${keySeq.getAndIncrement()}"
}

/** 当前生效的材质档。 */
val LocalXunjiMaterialLevel = compositionLocalOf { XunjiMaterial.BEST }

/**
 * 顶栏渐进模糊用哪个样式。
 *
 * false = 默认样式（AGSL 逐像素渐进）；true = COUI 样式（两遍可变半径高斯）。
 * 由设置页「渐进模糊样式」写入，主题里下发。
 */
val LocalUseCouiBlur = compositionLocalOf { false }

/**
 * 悬浮控件的玻璃背板。材质关闭 / 没采样源时退回 [fallbackColor] 实色。
 *
 *  - 柔光 / 液态：走自定义 AGSL 玻璃体（折射 + 边光），可选液态位移场；
 *  - 清透磨砂：标准高斯模糊 + 半透明罩色（不需要着色器）。
 *
 * @param force **强制沉浸**：材质档关掉（选了「无材质」）或已降级 / 走进安全模式时，
 *   也不退回实色，直接用「清透磨砂」那套固定参数出玻璃。
 *   目前只有「关于」页的卡片要它 —— 那几块衬着一整片流光渐变，退回实色白块会把渐变压死
 *   （用户原话：「这个卡片不要随材质，永远都是沉浸模式」「不要随底栏，直接沉浸」）。
 */
@Composable
fun Modifier.xunjiGlass(
    level: String,
    shape: Shape,
    cornerRadius: Dp = 28.dp,
    fallbackColor: Color,
    backdrop: LayerBackdrop?,
    fill: GlassFill = ThemeFill,
    tone: GlassTone = BrightTone,
    blurOverrideDp: Dp? = null,
    force: Boolean = false,
    /**
     * **强制走「磨砂」路径**（标准模糊 + 罩色，不编译任何自定义着色器）。
     *
     * 用途：绘制尺寸可能为 0 的那一帧（比如刚弹出的浮动卡片）—— 自定义 AGSL 玻璃体里
     * 按尺寸做除法，尺寸为 0 会得到 NaN/Inf，部分驱动遇 NaN 直接 abort，
     * 而 turn/catch 拦不住原生崩溃。磨砂这条路径没有自定义着色器，永远不会这样死。
     */
    forceFrosted: Boolean = false,
): Modifier {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val normalized = XunjiMaterial.normalize(level)
    if (backdrop == null || (!XunjiMaterial.enabled(level) && !force)) {
        return this.clip(shape).background(fallbackColor)
    }

    // ⚠️ 「永远沉浸」的关键就在这一支：材质档不可用时，这里**不能**直接 fallback，
    //    否则调用方传了 force 也白搭 —— 卡片照旧是实色白块（用户截图里那样）。
    //    走标准高斯模糊 + 半透明罩色（12dp，跟「面板」档一个口径），
    //    刻意**不碰**自定义 AGSL 着色器：降级 / 安全模式十有八九就是它惹的祸。
    if (!XunjiMaterial.enabled(level)) {
        val forcedBlurPx = with(LocalDensity.current) { 12.dp.toPx() }
        val veil = remember(dark) { XunjiMaterial.veil(dark) }
        val forcedEffects: GlassEffectScope.() -> Unit = remember(forcedBlurPx) {
            guardedEffects("强制沉浸") {
                padding = maxOf(padding, forcedBlurPx)
                blur(forcedBlurPx, TileMode.Mirror)
            }
        }
        val forcedSurface: DrawScope.() -> Unit = remember(veil) { { drawRect(veil) } }
        return this.clip(shape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                shadow = null,
                effects = forcedEffects,
                onDrawSurface = forcedSurface,
            )
    }

    val useAgs = !forceFrosted &&
        (normalized == XunjiMaterial.BEST || normalized == XunjiMaterial.LIQUID) &&
        GlassSafety.glassCapable()
    val blurDp = blurOverrideDp ?: XunjiMaterial.blurDp(normalized).dp
    val blurPx = with(LocalDensity.current) { blurDp.toPx() }
    val cornerPx = with(LocalDensity.current) { cornerRadius.toPx() }

    if (useAgs) {
        val style = remember(normalized, dark, fill, tone) {
            XunjiMaterial.chromeGlassStyle(normalized, dark, fill, tone)
        }
        val key = remember { XunjiMaterial.nextKey("XunjiGlass") }
        val effects: GlassEffectScope.() -> Unit = remember(style, blurPx, cornerPx, key) {
            guardedEffects("玻璃体") {
                // ⚠️ **尺寸为 0 的帧直接不画**：着色器里按尺寸做除法会得到 NaN/Inf，
                //    部分驱动遇 NaN 直接 abort —— 那是原生崩溃，guardedEffects 也拦不住。
                //    这一帧本来什么都看不见，跳过它零损失，却能挡住「一弹出就闪退」这类问题。
                if (size.width <= 0f || size.height <= 0f) return@guardedEffects
                if (blurPx > 0f) blur(blurPx, TileMode.Mirror)
                padding = 0f
                runtimeShaderEffect(key, SOFT_GLASS_LIVE_SHADER, "content") {
                    applySoftGlass(
                        style = style,
                        width = size.width,
                        height = size.height,
                        radiusPx = cornerPx,
                    )
                }
            }
        }
        // 不投影：全项目统一
        return this.clip(shape)
            .drawBackdrop(backdrop = backdrop, shape = { shape }, shadow = null, effects = effects)
    }

    // 磨砂档：标准高斯模糊 + 罩色（这条路径不编译任何自定义着色器）
    val veil = remember(dark) { XunjiMaterial.veil(dark) }
    val effects: GlassEffectScope.() -> Unit = remember(blurPx) {
        guardedEffects("磨砂玻璃") {
            padding = maxOf(padding, blurPx)
            blur(blurPx, TileMode.Mirror)
        }
    }
    val surface: DrawScope.() -> Unit = remember(veil) { { drawRect(veil) } }
    return this.clip(shape)
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            shadow = null,
            effects = effects,
            onDrawSurface = surface,
        )
}

/** 底部弹层的玻璃面板（贴着屏幕底边，只有上面两角带圆角）。 */
@Composable
fun xunjiGlassSheetSurface(
    cornerRadius: Dp,
    isOverscroll: Boolean,
    /** 四角都圆 —— 面板窄成一张**浮动卡片**时用（默认 false = 底部弹层那种「只圆上两角」）。 */
    allCorners: Boolean = false,
    /** 强制走磨砂路径（见 [xunjiGlass] 里 forceFrosted 的说明）。 */
    forceFrosted: Boolean = false,
): Modifier {
    val level = XunjiMaterial.current
    val fallback = MiuixTheme.colorScheme.surface
    if (isOverscroll) return Modifier.clip(RoundedCornerShape(0.dp)).background(fallback)
    return Modifier.xunjiGlass(
        level = level,
        shape = if (allCorners) {
            RoundedCornerShape(cornerRadius)
        } else {
            RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
        },
        cornerRadius = cornerRadius,
        fallbackColor = fallback,
        backdrop = LocalPageBackdrop.current,
        fill = XunjiMaterial.sheetFill,
        tone = XunjiMaterial.barTone,
        blurOverrideDp = XunjiMaterial.sheetBlurDp(level).dp,
        forceFrosted = forceFrosted,
    )
}

/** 对话框的玻璃面板。 */
@Composable
fun xunjiGlassDialogSurface(cornerRadius: Dp): Modifier {
    val level = XunjiMaterial.current
    return Modifier.xunjiGlass(
        level = level,
        shape = RoundedCornerShape(cornerRadius),
        cornerRadius = cornerRadius,
        fallbackColor = MiuixTheme.colorScheme.surface,
        backdrop = LocalPageBackdrop.current,
        fill = XunjiMaterial.barFill,
        tone = XunjiMaterial.barTone,
        blurOverrideDp = XunjiMaterial.dialogBlurDp(level).dp,
    )
}

/** 液态档滑块用的胶囊形状（给底栏调用方复用）。 */
