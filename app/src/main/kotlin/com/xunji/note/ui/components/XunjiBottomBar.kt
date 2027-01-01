package com.xunji.note.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.interaction.DampedDragAnimation
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.xunjiGlass
import com.xunji.note.ui.nav.Route
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.BookmarkSelected
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.ui.material.guardedEffects
import com.xunji.note.ui.material.xunjiLiquidLens



/** 底栏占位高度，供页面里需要避让底栏的元素（如悬浮按钮）读取。 */
val LocalBottomBarHeight = compositionLocalOf { 0.dp }

internal data class BarItem(
    val route: Route,
    val label: String,
    /** 未选中：线框图标。 */
    val icon: ImageVector,
    /** 选中：实心图标（小米/HyperOS 观感）。没有实心态时与 [icon] 相同。 */
    val iconSelected: ImageVector = icon,
)

/** 底栏标签的固定集合；实际显示哪些、什么顺序，由设置决定。 */
private val barItemMap: Map<String, BarItem> = mapOf(
    // 图标挑成小米那套观感：未选中线框、选中实心；「我的」用人物头像（不用齿轮）
    "notes" to BarItem(
        Route.Notes, "笔记",
        MiuixIcons.Symbol.Notes.toImageVector(),
        MiuixIcons.Symbol.NotesFill.toImageVector(),
    ),
    "todos" to BarItem(
        Route.Todos, "待办",
        MiuixIcons.Symbol.Tasks.toImageVector(),
        XunjiBarIcons.TasksFilled,
    ),
    "starred" to BarItem(
        Route.Starred, "收藏",
        MiuixIcons.Symbol.Favorites.toImageVector(),
        MiuixIcons.Symbol.FavoritesFill.toImageVector(),
    ),
    "settings" to BarItem(
        Route.Settings, "我的",
        MiuixIcons.Symbol.Profile.toImageVector(),
        XunjiBarIcons.ProfileFilled,
    ),
    // 标签页（按标签聚合笔记）；它一出现，「我的（设置）」就让位（见 visibleBarItems）
    "tags" to BarItem(
        Route.Tags, "标签",
        MiuixIcons.Symbol.Bookmark.toImageVector(),
        MiuixIcons.Symbol.BookmarkSelected.toImageVector(),
    ),
)

/** 供设置页展示：id 与名称。 */
val barItemNames: List<Pair<String, String>> = listOf(
    "notes" to "笔记",
    "todos" to "待办",
    "starred" to "收藏",
    "settings" to "我的",
    "tags" to "标签",
)

/** 供设置页的「底栏标签」列表显示每个标签的图标（用实心态）。 */
fun barItemIcon(id: String): ImageVector? = barItemMap[id]?.iconSelected

/**
 * 底栏标签的**完整顺序**：以设置里的 navBarOrder 为准，
 * 设置里没记过的新标签补在末尾（以后新增标签也不会丢）。
 *
 * ⚠️ 之前「底栏标签」弹层直接照着下面那个固定常量 [barItemNames] 渲染，
 * 于是拖动只改了设置、弹层顺序永远不动 —— 用户反馈的「拖动还是不行」就是这个。
 */
fun barFullOrder(order: List<String>): List<String> {
    val ids = barItemNames.map { it.first }
    return order.filter { it in ids } + ids.filter { it !in order }
}

/**
 * 底栏最多同时显示几个标签。
 *
 * 再多就挤到一起了；想显示别的，就去「底栏标签」里把不要的关掉。
 */
internal const val BAR_MAX_VISIBLE = 5

/**
 * 按设置的顺序与隐藏项算出实际显示的标签。
 *
 * 规则：以「底栏标签」里的勾选为准（勾上的都显示），一排最多 [BAR_MAX_VISIBLE] 个。
 * 五个正好放满（笔记 / 待办 / 收藏 / 我的 / 标签），所以都勾上就是五个。
 */
internal fun visibleBarItems(order: List<String>, hidden: List<String>): List<BarItem> =
    barFullOrder(order)
        .filterNot { it in hidden }
        .mapNotNull { barItemMap[it] }
        .take(BAR_MAX_VISIBLE)

/**
 * 应用底部导航栏。
 *
 * 外层统一由一个 Box 控制宽度与外边距（悬浮模式左右各 18dp），
 * 这样无论用哪种材质的实现，胶囊都不会顶出屏幕。
 */
@Composable
fun XunjiBottomBar(
    current: Route,
    floating: Boolean,
    /** 材质档（XunjiMaterial 的档位值）：无材质档走实心，其余档走 SoftGlass 玻璃。 */
    material: String,
    backdrop: LayerBackdrop?,
    /** 液态档滑块用的连续位置（来自主页分页器，单位＝「可见标签」序号）；不给就只跟选中项。 */
    liveTabFraction: (() -> Float)? = null,
    /** 液态档滑块的回弹：拖动时拉伸、松手弹回；关掉就是一个只跟手移动的滑块。 */
    sliderBounce: Boolean = true,
    order: List<String>,
    hidden: List<String>,
    onSelect: (Route) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = visibleBarItems(order, hidden)
    val selectedIndex = items.indexOfFirst { it.route::class == current::class }.coerceAtLeast(0)
    // 跟随 App 主题（选了深色模式但系统是浅色时，底栏也得是深的）
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    // 无材质档直接走实心；玻璃档要求采样源与模糊能力都在
    val glassActive = XunjiMaterial.enabled(material) && backdrop != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (floating) {
                    Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        when {
            // 液态玻璃档：选中项换成一颗会跟手拉伸、带透镜折射的果冻滑块
            glassActive && material == XunjiMaterial.LIQUID -> LiquidBar(
                items = items,
                selectedIndex = selectedIndex,
                backdrop = backdrop!!,
                floating = floating,
                dark = dark,
                material = material,
                liveTabFraction = liveTabFraction,
                bounce = sliderBounce,
                onSelect = onSelect,
                modifier = Modifier.fillMaxWidth(),
            )

            glassActive -> GlassBar(
                items = items,
                selectedIndex = selectedIndex,
                backdrop = backdrop,
                floating = floating,
                dark = dark,
                material = material,
                onSelect = onSelect,
                modifier = Modifier.fillMaxWidth(),
            )

            else -> SolidBar(
                items = items,
                selectedIndex = selectedIndex,
                floating = floating,
                dark = dark,
                onSelect = onSelect,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * 实心底栏的不透明底色（浅色纯白 / 深色 #1B1B20）。
 *
 * 公开出去给编辑器的悬浮工具栏共用 —— 两处底栏要是同一套材质。
 */
internal fun solidContainerColor(dark: Boolean): Color =
    if (dark) Color(0xFF1B1B20) else Color.White

internal fun barEdgeStroke(dark: Boolean) =
    if (dark) GlassEdgeStrokes.MiddleDark else GlassEdgeStrokes.MiddleLight

/** 实心底栏那圈细描边，主底栏与编辑器共用。 */
@Composable
internal fun solidBarStroke(): Color = MiuixTheme.colorScheme.outline.copy(alpha = 0.55f)

/**
 * 实心材质。
 *
 * 投影一律不要（用户要求）；但要一圈**细描边**，
 * 否则在和底栏同色的页面（白底笔记、收藏页）上整条栏会糊进背景里。
 * 贴底档只加顶部一条发丝线（贴底平层不需要整圈边）。
 */
@Composable
private fun SolidBar(
    items: List<BarItem>,
    selectedIndex: Int,
    floating: Boolean,
    dark: Boolean,
    onSelect: (Route) -> Unit,
    modifier: Modifier,
) {
    val containerColor = solidContainerColor(dark)
    val indicatorColor = MiuixTheme.colorScheme.primary
    val shape = if (floating) RoundedCornerShape(XunjiBar.corner) else RoundedCornerShape(0.dp)

    // 不投影；用细描边把栏从同色背景里"勾"出来（和编辑器悬浮工具栏共用同一条）
    val stroke = solidBarStroke()
    val surface = if (floating) {
        modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, stroke, shape)
    } else {
        modifier
            .clip(shape)
            .background(containerColor)
            .drawWithContent {
                drawContent()
                // 贴底档：只画顶部一条发丝线
                drawLine(
                    color = stroke,
                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                    strokeWidth = density,
                )
            }
    }

    Box(modifier = surface) {
        BarRow(items, selectedIndex, onSelect, indicatorColor)
    }
}

/**
 * 玻璃底栏：标准高斯模糊 + 半透明罩色 + 细描边。
 *
 * 不用任何自定义着色器（见 GlassSafety 的说明）。
 */
@Composable
private fun GlassBar(
    items: List<BarItem>,
    selectedIndex: Int,
    backdrop: LayerBackdrop,
    floating: Boolean,
    dark: Boolean,
    material: String,
    onSelect: (Route) -> Unit,
    modifier: Modifier,
) {
    val shape = if (floating) RoundedCornerShape(XunjiBar.corner) else RoundedCornerShape(0.dp)
    val indicatorColor = MiuixTheme.colorScheme.primary

    val surface = modifier
        .xunjiGlass(
            level = material,
            shape = shape,
            cornerRadius = if (floating) XunjiBar.corner else 0.dp,
            fallbackColor = solidContainerColor(dark),
            backdrop = backdrop,
            fill = XunjiMaterial.barFill,
            tone = XunjiMaterial.barTone,
        )
        .edgeStroke(shape = shape, stroke = barEdgeStroke(dark))

    Box(modifier = surface) {
        BarRow(items, selectedIndex, onSelect, indicatorColor)
    }
}

/**
 * 液态档底栏。
 *
 * 保留了原版最抓眼的那部分：**选中胶囊是一颗会跟手滑动、松手弹到最近标签的滑块**，
 * 滑页面时它也跟着走。去掉了原版的透镜折射与按压高光（那两样都依赖自定义着色器）。
 */
@Composable
private fun LiquidBar(
    items: List<BarItem>,
    selectedIndex: Int,
    backdrop: LayerBackdrop,
    floating: Boolean,
    dark: Boolean,
    material: String,
    liveTabFraction: (() -> Float)?,
    /** 是否回弹：false = 只跟手移动，不放大、不拉伸。 */
    bounce: Boolean,
    onSelect: (Route) -> Unit,
    modifier: Modifier,
) {
    val haptics = LocalXunjiHaptics.current
    val shape = if (floating) RoundedCornerShape(XunjiBar.corner) else RoundedCornerShape(0.dp)
    // 与普通底栏同步：条高 56 → 60、滑块 48 → 52
    val barHeight = XunjiBar.height
    val sliderHeight = XunjiBar.sliderHeight
    val maxIndex = (items.size - 1).coerceAtLeast(0)

    val containerColor = if (dark) {
        Color(0xFF121212).copy(alpha = 0.4f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = 0.4f)
    }
    // 绘制期 lambda 里不能读 MiuixTheme，主题色先取出来
    val selectedTint = MiuixTheme.colorScheme.primary
    val unselectedTint = MiuixTheme.colorScheme.onSurface
    val density = LocalDensity.current.density
    // 滑块采样源 = 页面层 + 底栏自己那份录制层（要「隔着玻璃看标签」）
    val tabsBackdrop = rememberLayerBackdrop()
    val sliderBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
    val lensKey = remember { XunjiMaterial.nextKey("XunjiLiquidLens") }
    val barKey = remember { XunjiMaterial.nextKey("XunjiLiquidBar") }

    val scope = rememberCoroutineScope()
    val itemsState = rememberUpdatedState(items)
    val onSelectState = rememberUpdatedState(onSelect)
    var currentIndex by remember(items.size) { mutableIntStateOf(selectedIndex.coerceIn(0, maxIndex)) }

    val damping = remember(scope, maxIndex) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex.coerceIn(0, maxIndex).toFloat(),
            valueRange = 0f..maxIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            // 关掉回弹时按下去不放大（松手也就没有回弹那一下）
            pressedScale = if (bounce) 78f / 56f else 1f,
            onDragStarted = { haptics.dragStart() },
            onDragStopped = {
                haptics.dragEnd()
                val target = targetValue.roundToInt().coerceIn(0, maxIndex)
                animateToValue(target.toFloat())
                if (target != currentIndex) {
                    currentIndex = target
                    itemsState.value.getOrNull(target)?.let { onSelectState.value(it.route) }
                }
            },
            onDrag = { size, amount ->
                val tabWidth = size.width.toFloat() / itemsState.value.size.coerceAtLeast(1)
                val next = (targetValue + amount.x / tabWidth).coerceIn(0f, maxIndex.toFloat())
                updateValue(next)
                val rounded = next.roundToInt().coerceIn(0, maxIndex)
                // 每滑过一格给一次刻度感
                if (rounded != currentIndex) {
                    currentIndex = rounded
                    haptics.step()
                }
            },
        )
    }
    val recProbe = remember { FloatArray(2) }
    val mustRecord: () -> Boolean = remember {
        {
            val p = recProbe
            val v = damping.value
            val press = damping.pressProgress
            val changed = v != p[0] || press != p[1]
            p[0] = v
            p[1] = press
            changed
        }
    }

    // 外部改选中项（点标签、点分页）时，滑块弹簧跟过去
    LaunchedEffect(selectedIndex, maxIndex) {
        val target = selectedIndex.coerceIn(0, maxIndex)
        currentIndex = target
        damping.animateToValue(target.toFloat())
    }

    val tabsRow: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalLiquidTabScale provides { 1f + 0.2f * damping.pressProgress },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(barHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    LiquidTab(
                        selected = index == selectedIndex,
                        onClick = { onSelectState.value(item.route) },
                        icon = item.icon,
                        iconSelected = item.iconSelected,
                        label = item.label,
                        selectedColor = selectedTint,
                        unselectedColor = unselectedTint,
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // 录制副本：与可见底栏同位置的一份离屏副本，专门喂滑块采样（不可见、不吃事件）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clearAndSetSemantics {}
                .layerBackdrop(tabsBackdrop, mustRecord = mustRecord),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .xunjiGlass(
                        level = material,
                        shape = shape,
                        cornerRadius = if (floating) XunjiBar.corner else 0.dp,
                        fallbackColor = solidContainerColor(dark),
                        backdrop = backdrop,
                        fill = XunjiMaterial.barFill,
                        tone = XunjiMaterial.barTone,
                    ),
            )
            tabsRow()
        }

        // 可见底栏：玻璃条 + 各标签
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .xunjiGlass(
                    level = material,
                    shape = shape,
                    cornerRadius = if (floating) XunjiBar.corner else 0.dp,
                    fallbackColor = solidContainerColor(dark),
                    backdrop = backdrop,
                ),
        ) {
            tabsRow()
        }

        LiquidSlider(
            liveTabFraction = liveTabFraction,
            damping = damping,
            bounce = bounce,
            selectedTint = selectedTint,
            dark = dark,
            density = density,
            sliderBackdrop = sliderBackdrop,
            lensKey = lensKey,
            itemsCount = items.size,
            sliderHeight = sliderHeight,
        )
    }
}

/**
 * 选中滑块：跟手滑动 + 松手弹到位；位置跟页面分页器的连续进度。
 *
 * ⚠️ 位置**必须在组合期读出来**（[fraction] 在这里就算好），不能只写在 graphicsLayer 的
 * lambda 里：那段 lambda 是绘制期跑的，它读到的状态变化未必能把这一层重新失效，
 * 结果就是用户 2026-12-29 录屏里那一幕 —— 页面已经切过去了、底栏高亮还杵在旧标签上，
 * 要等下一次因为别的原因（选中项变了）重组才「啪」地跳过去。
 * 组合期读 = 分页器每帧一变就重组这一小块，位置稳稳跟手跟页。
 */
@Composable
private fun LiquidSlider(
    liveTabFraction: (() -> Float)?,
    damping: DampedDragAnimation,
    bounce: Boolean,
    selectedTint: Color,
    dark: Boolean,
    density: Float,
    sliderBackdrop: GlassBackdrop,
    lensKey: String,
    itemsCount: Int,
    sliderHeight: Dp,
) {
    // 手指按在滑块上时跟手；否则跟分页器的连续进度（滑页面时滑块同步走）
    val pressed = damping.pressProgress > 0.001f
    val fraction = if (pressed) damping.value else liveTabFraction?.invoke() ?: damping.value
    Box(
        modifier = Modifier
            .graphicsLayer {
                translationX = fraction * size.width
                if (bounce) {
                    // 按下去微微放大（松手弹回）+ 拖得越快横向拉得越长（果冻拉伸）
                    scaleX = damping.scaleX
                    scaleY = damping.scaleY
                    val velocity = damping.velocity / 10f
                    scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                    scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                } else {
                    // 关掉回弹：滑块只平移，尺寸始终不变
                    scaleX = 1f
                    scaleY = 1f
                }
            }
            .then(damping.modifier)
            .height(sliderHeight)
            .fillMaxWidth(1f / itemsCount.coerceAtLeast(1)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp)
                .clip(ContinuousCapsule())
                // 滑块要「隔着玻璃看标签」：采的就是底栏那份录制层 + 页面层
                .drawBackdrop(
                    backdrop = sliderBackdrop,
                    shape = { ContinuousCapsule() },
                    // 原版按压时会浮出一圈阴影；全项目不要投影，这里保持关掉
                    shadow = null,
                    effects = guardedEffects("液态滑块透镜") {
                        val progress = damping.pressProgress
                        // 透镜探测不过就只留跟手滑块，不加折射
                        if (GlassSafety.lensCapable()) {
                            xunjiLiquidLens(
                                key = lensKey,
                                heightPx = 10f * density * progress,
                                amountPx = 14f * density * progress,
                                dispersion = progress,
                            )
                        }
                    },
                    onDrawSurface = {
                        val progress = damping.pressProgress
                        // 静止时就是那颗主题色选中胶囊；按下去让位给透镜折射
                        drawRect(
                            selectedTint.copy(alpha = 0.16f),
                            alpha = 1f - progress,
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                )
                .sliderBorder(
                    width = 1.2.dp,
                    color = if (dark) Color.Gray else Color.White,
                    progress = { damping.pressProgress },
                    shape = ContinuousCapsule(),
                ),
        )
    }
}

/** 液态底栏每颗标签的缩放（按压时随滑块一起放大）。 */
private val LocalLiquidTabScale = staticCompositionLocalOf { { 1f } }

@Composable
private fun RowScope.LiquidTab(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    iconSelected: ImageVector,
    label: String,
    selectedColor: Color,
    unselectedColor: Color,
) {
    val scale = LocalLiquidTabScale.current
    val haptics = LocalXunjiHaptics.current
    Column(
        modifier = Modifier
            .clip(ContinuousCapsule())
            .clickable {
                haptics.tap()
                onClick()
            }
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val current = scale()
                scaleX = current
                scaleY = current
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (selected) iconSelected else icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (selected) selectedColor else unselectedColor,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
            color = if (selected) selectedColor else unselectedColor.copy(alpha = 0.85f),
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/** 滑块外圈那道只在按压时亮起来的细描边。 */
private fun Modifier.sliderBorder(
    width: Dp,
    color: Color,
    progress: () -> Float,
    shape: Shape,
): Modifier = drawWithContent {
    drawContent()
    val alpha = 0.5f * progress()
    if (alpha <= 0.001f) return@drawWithContent
    val path = when (val outline = shape.createOutline(size, layoutDirection, this)) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
    }
    drawPath(path, color = color, alpha = alpha, style = Stroke(width.toPx()))
}

/** 三种材质共用的选项行。 */
@Composable
private fun BarRow(
    items: List<BarItem>,
    selectedIndex: Int,
    onSelect: (Route) -> Unit,
    indicatorColor: Color,
) {
    Row(
        // 行高 56 → 60：选中那个框跟着变大一点
        modifier = Modifier.fillMaxWidth().height(XunjiBar.height),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            BarTabItem(
                selected = index == selectedIndex,
                onClick = { onSelect(item.route) },
                icon = item.icon,
                iconSelected = item.iconSelected,
                label = item.label,
                indicatorColor = indicatorColor,
                selectedColor = MiuixTheme.colorScheme.primary,
                // 未选中用近黑（小米底栏那种），不用浅灰——灰的在白底上显得发虚
                unselectedColor = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 自绘标签项：三种材质共用，保证选中高亮一致。 */
@Composable
private fun RowScope.BarTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    iconSelected: ImageVector,
    label: String,
    indicatorColor: Color,
    selectedColor: Color,
    unselectedColor: Color,
) {
    val haptics = LocalXunjiHaptics.current
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(percent = 50))
            // 选中胶囊：原来是从上到下 30% → 6% 的渐变，看着上深下浅不均匀，改成一层均匀的淡色
            .background(
                if (selected) indicatorColor.copy(alpha = 0.16f) else Color.Transparent,
            )
            .clickable {
                haptics.tap()
                onClick()
            }
            // 这一圈内距就是「框到图标 / 框到字」的距离（5 → 7 更松一点）。
            // 它和上面的图文间距是两回事：那个管的是图标和文字之间。
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (selected) iconSelected else icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (selected) selectedColor else unselectedColor,
        )
        Spacer(Modifier.height(3.dp))
        // 标签文字受「隐藏小字提示 → **主页底栏的文字**」管
        // （2026-12-21：四处底栏已拆成四条独立开关，各自能单独关）。
        // 藏了只少这行字，图标与点击照旧。
        if (!LocalSmallTextPolicy.current.hides(SMALL_TEXT_BAR_HOME)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                // 图标近黑、文字略淡一档，与小米底栏的层次一致
                color = if (selected) selectedColor else unselectedColor.copy(alpha = 0.85f),
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}
