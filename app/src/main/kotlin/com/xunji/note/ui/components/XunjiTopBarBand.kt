package com.xunji.note.ui.components

import com.xunji.note.data.AppLog
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.nexioui.couigradientblur.CouiGradientDirection
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.ui.material.LocalUseCouiBlur
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.PROGRESSIVE_BLUR_SHADER
import com.xunji.note.ui.material.PROGRESSIVE_DENOISE_SHADER
import com.xunji.note.ui.material.guardedEffects
import com.xunji.note.ui.material.xunjiCouiGradientBlur
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.concurrent.atomic.AtomicInteger

/**
 * 顶栏渐进式模糊。
 *
 * **一律用标准高斯模糊**（`BlurEffect`），不编译任何自定义着色器 ——
 * 详情见 [GlassSafety]：自定义 AGSL 在部分机型上会让进程原生崩溃。
 *
 * 渐进观感靠两层叠出来，不需要逐像素着色器：
 *  - **半径够厚**（[XunjiBlurParams.FrostRadius]）+ 采样向外扩一圈 → 整带均匀糊；
 *  - **alpha 遮罩上浓下淡**（[easedAlphaFade]）→ 底沿平滑收尾，不硬切。
 *
 * 带子向下悬垂 [XunjiBlurParams.Overhang]，强度跟滚动进度，顶部静止时完全不显示。
 */
object XunjiBlurParams {
    /** 顶部最大模糊半径（dp）：与上游 ProgressiveBlurTopBar 的 BlurMaxRadius 一致。 */
    val BlurMaxRadius = 10.8.dp

    /** 叠在模糊层上的表面色浓度（0 = 纯模糊）。 */
    const val TintIntensity = 0.2f

    /** 底端透明淡出起点（0–1，相对糊层高度）。 */
    const val EdgeFadeStart = 0.88f

    /** COUI 样式的渐隐高度与参考模糊半径（1:1 取自上游 COUI 顶栏）。 */
    val CouiFadeHeight = 96.dp
    val CouiReferenceBlurRadius = 10.8.dp

    /** alpha 遮罩：这个位置之前全通，之后 smoothstep 渐隐到层底。 */
    const val MaskFadeStart = 0.72f

    const val IdleEpsilon = 0.001f

    /** 带子向下悬垂：过渡带的尾段落在内容上收尾，底沿不留硬边。 */
    val Overhang = 48.dp

    /** 滚动渐进距离：内容滑过约一行半就满强度（越小越早出现）。 */
    val ScrollRamp = 44.dp

    /** 无材质档的渐变遮罩色停（位置 to alpha）。 */
    val MaskStops = arrayOf(
        0.0f to 0.98f,
        0.4f to 0.92f,
        0.7f to 0.6f,
        1.0f to 0.0f,
    )
}

/** alpha 遮罩权重：起点前全通，之后 smoothstep 渐隐到 0。 */
private fun fadeWeight(t: Float): Float {
    val start = XunjiBlurParams.MaskFadeStart
    if (t <= start) return 1f
    val u = ((t - start) / (1f - start)).coerceIn(0f, 1f)
    return 1f - u * u * (3f - 2f * u)
}

private const val FADE_STOPS = 16

private fun fadeBrush(color: Color, maxAlpha: Float): Brush = Brush.verticalGradient(
    *Array(FADE_STOPS + 1) { i ->
        val t = i / FADE_STOPS.toFloat()
        t to color.copy(alpha = color.alpha * maxAlpha * fadeWeight(t))
    },
)

private val EasedAlphaMask: Brush = fadeBrush(Color.Black, 1f)

/** 每条带子一份独立 shader key：上游注册表按 key 索引，共用会串 uniform。 */
private val progressiveBlurKeySeq = AtomicInteger(0)

/** 顶栏模糊的日志只在进程内写第一条（见上方说明）。 */
private val bandLogged = java.util.concurrent.atomic.AtomicBoolean(false)

/** 遮罩画在模糊外层（画在内层盖不住录制层）。 */
private fun Modifier.easedAlphaFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(brush = EasedAlphaMask, blendMode = BlendMode.DstIn)
    }

/** 节点实际量高比槽位多 [extra]（向下悬垂），但只向上报槽位高度。 */
private fun Modifier.overhangBelow(extra: Dp): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedHeight || !constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable = measurable.measure(
        Constraints.fixed(constraints.maxWidth, constraints.maxHeight + extra.roundToPx()),
    )
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
}

/**
 * 切页 / 分页拖动期间「冻结」模糊强度。
 *
 * 换页那一两帧里两个页面同时在组合，如果模糊强度还跟着滚动逐帧更新，
 * 等于每帧都要重算一遍，观感就是切换发顿。
 */
val LocalBlurFrozen: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** 页面内容层的背景采样源（应用根提供；底栏 / 弹层 / 卡片采它）。 */
val LocalPageBackdrop: ProvidableCompositionLocal<LayerBackdrop?> = compositionLocalOf { null }

/**
 * **本页内容**那一层的采样源（由 [XunjiPage] 逐页提供）。
 *
 * 顶栏模糊带必须采这一层，绝不能采 [LocalPageBackdrop] ——
 * 后者里含着顶栏自己，会形成自我引用（详见 [XunjiPage] 的说明）。
 */
val LocalScreenBackdrop: ProvidableCompositionLocal<LayerBackdrop?> = compositionLocalOf { null }

/**
 * **采样整体禁用**（2026-12-23）：长内容时由编辑器页提供 true。
 *
 * 为什么需要它：顶栏模糊取的是 `LocalScreenBackdrop ?: LocalPageBackdrop`，
 * 把前者置 null 会**回落到根部那一层**（XunjiApp 也在录整页）——
 * 层层门控永远漏一层。这个开关让调用方一次性把「本页的采样」全关掉：
 * 顶栏走无着色器的渐变兜底，底栏/面板铺实色。
 */
val LocalBackdropDisabled: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

private const val EPS = 0.0005f

private fun lazyProgress(state: LazyListState, rampPx: Float): Float =
    if (state.firstVisibleItemIndex > 0) 1f
    else (state.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)

/**
 * 滚动刻度：任何滚动都会让它变（索引 × 1e6 + 偏移）。
 *
 * 用来决定「什么时候重录采样层」—— 不能拿 0–1 的模糊进度当判据：
 * 进度滑过 [XunjiBlurParams.ScrollRamp] 之后就一直是 1，继续往下滚便不再触发重录，
 * 玻璃会定格在最早那一屏的内容上。
 */
fun xunjiScrollTick(state: LazyListState): Float =
    state.firstVisibleItemIndex * 1_000_000f + state.firstVisibleItemScrollOffset.toFloat()

/** 竖向滚动页用的滚动刻度。 */
fun xunjiScrollTick(state: ScrollState): Float = state.value.toFloat()

/** 列表滚动 → 模糊强度（滑过 [XunjiBlurParams.ScrollRamp] 满强度）。 */
@Composable
fun rememberBlurProgress(state: LazyListState): MutableState<Float> {
    val rampPx = with(LocalDensity.current) { XunjiBlurParams.ScrollRamp.toPx() }
    val progress = remember(state) { mutableFloatStateOf(lazyProgress(state, rampPx)) }
    val frozen = LocalBlurFrozen.current
    LaunchedEffect(state, rampPx, frozen) {
        if (frozen) return@LaunchedEffect
        snapshotFlow { lazyProgress(state, rampPx) }
            .distinctUntilChanged { a, b -> kotlin.math.abs(a - b) < EPS }
            .collect { progress.value = it }
    }
    return progress
}

/** 竖向滚动页（设置等）用这个。 */
@Composable
fun rememberBlurProgress(state: ScrollState): MutableState<Float> {
    val rampPx = with(LocalDensity.current) { XunjiBlurParams.ScrollRamp.toPx() }
    val progress = remember(state) { mutableFloatStateOf((state.value / rampPx).coerceIn(0f, 1f)) }
    val frozen = LocalBlurFrozen.current
    LaunchedEffect(state, rampPx, frozen) {
        if (frozen) return@LaunchedEffect
        snapshotFlow { (state.value / rampPx).coerceIn(0f, 1f) }
            .distinctUntilChanged { a, b -> kotlin.math.abs(a - b) < EPS }
            .collect { progress.value = it }
    }
    return progress
}

/** 无材质档的渐变遮罩（不采样、不模糊）。 */
private fun Modifier.gradientMask(color: Color): Modifier = background(
    Brush.verticalGradient(
        colorStops = arrayOf(
            *XunjiBlurParams.MaskStops.map { (at, alpha) -> at to color.copy(alpha = alpha) }
                .toTypedArray(),
        ),
    ),
)

/**
 * 顶栏宿主：糊带画在顶栏**后面**（标题清晰），带子向下悬垂，强度跟滚动进度。
 */
@Composable
fun XunjiTopBarBandHost(
    enabled: Boolean,
    progress: () -> Float,
    // 优先采「本页内容」那一层（不含顶栏自己）；没有就退回页面层
    backdrop: LayerBackdrop? = if (LocalBackdropDisabled.current) {
        null
    } else {
        LocalScreenBackdrop.current ?: LocalPageBackdrop.current
    },
    /**
     * 关掉模糊时顶栏用的**不透明**底色。默认取页面底色，页面看着和没上滑时一样；
     * 编辑器这种整页有底色的页面要传自己的颜色进来。
     */
    disabledBackground: Color = MiuixTheme.colorScheme.background,
    bar: @Composable () -> Unit,
) {
    val materialLevel = LocalXunjiMaterialLevel.current
    val useCouiStyle = LocalUseCouiBlur.current
    val noneTier = XunjiMaterial.normalize(materialLevel) == XunjiMaterial.NONE

    if (!enabled || backdrop == null || noneTier) {
        // 模糊关掉时，顶栏必须铺一层不透明底色：
        // 否则内容会从透明顶栏底下滑过去，出现「标题压着搜索框」这种破相。
        Box(modifier = Modifier.fillMaxWidth().background(disabledBackground)) {
            bar()
        }
        return
    }

    // 这一条以前每进入一次组合就写一遍（实测 80 分钟里刷了 195 行，
    // 把排查用的记录全挤出缓冲区）—— 改成**一个进程只写一条**。
    LaunchedEffect(Unit) {
        if (bandLogged.compareAndSet(false, true)) {
            AppLog.debug(
                "顶栏模糊",
                "模糊带就绪（材质 ${XunjiMaterial.labelOf(materialLevel)}｜" +
                    if (useCouiStyle) "COUI 样式）" else "默认样式）",
            )
        }
    }

    val surface = MiuixTheme.colorScheme.surface
    val alpha = progress().coerceIn(0f, 1f)
    val active = alpha > XunjiBlurParams.IdleEpsilon
    val density = LocalDensity.current
    val shaderKeys = remember {
        val seq = progressiveBlurKeySeq.getAndIncrement()
        "XunjiProgressiveBlur_$seq" to "XunjiProgressiveDenoise_$seq"
    }

    // 顶部静止时不画糊带：省掉整条「采样 + 模糊 + Offscreen 合成」，
    // 观感完全一样（强度本来就是 0）。开始滚动时才挂上。
    val band: Modifier = if (!active) {
        Modifier
    } else when {
        // COUI 样式：两遍可变半径高斯（在 RenderEffect 上跑，不编译自定义着色器）
        useCouiStyle && GlassSafety.couiCapable() -> Modifier.xunjiCouiGradientBlur(
            backdrop = backdrop,
            fadeHeightPx = with(density) { XunjiBlurParams.CouiFadeHeight.toPx() },
            referenceBlurRadiusPx = with(density) { XunjiBlurParams.CouiReferenceBlurRadius.toPx() },
            // smoothstep：原项目顶栏固定渐隐
            gradientSpeed = null,
            direction = CouiGradientDirection.TopToBottom,
            fullBlurFraction = 0f,
            effects = {},
        )

        // 采样被禁用 / 没有采样源 → 无着色器渐变兜底（绝不拿 null 去 drawBackdrop）
        backdrop == null -> Modifier.gradientMask(surface)

        // 默认样式：AGSL 逐像素渐进
        !useCouiStyle && GlassSafety.progressiveCapable() -> Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { RectangleShape },
            shadow = null,
            effects = guardedEffects("顶栏渐进模糊") {
                // padding = 0：shader 的采样全部镜像折回内容区
                padding = 0f
                val scale = downsampleScale
                val contentW = size.width * scale
                val contentH = size.height * scale
                val maxRadiusPx = XunjiBlurParams.BlurMaxRadius.toPx() * scale
                runtimeShaderEffect(shaderKeys.first, PROGRESSIVE_BLUR_SHADER, "content") {
                    setFloatUniform("contentOrigin", 0f, 0f)
                    setFloatUniform("contentSize", contentW, contentH)
                    setFloatUniform("maxRadius", maxRadiusPx)
                    setFloatUniform("edgeFadeStart", XunjiBlurParams.EdgeFadeStart)
                    setColorUniform("tint", surface)
                    setFloatUniform("tintIntensity", XunjiBlurParams.TintIntensity)
                }
                runtimeShaderEffect(shaderKeys.second, PROGRESSIVE_DENOISE_SHADER, "content") {
                    setFloatUniform("contentOrigin", 0f, 0f)
                    setFloatUniform("contentSize", contentW, contentH)
                    setFloatUniform("maxRadius", maxRadiusPx)
                }
            },
        )

        // 兜底：着色器不可用（探测没过 / 绘制异常降级）→ 渐变遮罩，不留一条空白
        else -> Modifier.gradientMask(surface)
    }

    Layout(
        content = {
            Box(
                // 静止时这里只是一个占位的空 Box：连 Offscreen 合成层都不建，
                // 省掉整条「采样 + 模糊 + 合成」；开始滚动才把糊带挂上去。
                modifier = Modifier
                    .overhangBelow(XunjiBlurParams.Overhang)
                    .then(
                        if (active) {
                            Modifier
                                .graphicsLayer { this.alpha = alpha }
                                .easedAlphaFade()
                                .then(band)
                        } else {
                            Modifier
                        },
                    ),
            )
            bar()
        },
    ) { measurables, constraints ->
        val barPlaceable = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val bandPlaceable = measurables[0].measure(
            Constraints.fixed(barPlaceable.width, barPlaceable.height.coerceAtLeast(1)),
        )
        layout(barPlaceable.width, barPlaceable.height) {
            bandPlaceable.placeRelative(0, 0)
            barPlaceable.placeRelative(0, 0)
        }
    }
}
