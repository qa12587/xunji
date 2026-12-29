package com.xunji.note.ui.components

import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleBackground
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlin.math.hypot
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import com.xunji.note.data.AppLog
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
// miuix 官方模糊（「直接沉浸」档用；与上面 softglass 那个 LayerBackdrop 是两个类型，故起别名）
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop as MiuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.xunjiGlass
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Sort2
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * **全软件统一的卡片尺寸**。
 *
 * 卡片左右各留 12dp（不贴边），上下各 6dp；弹层内部不再额外留边（卡片自己已经留了），
 * 这样无论是设置页、笔记操作弹层、私密空间还是回收站，卡片宽度与间距都一致。
 * 需要"铺满"的地方（编辑器整页底色、文件夹/回收站的列表页）另行显式说明，不要动这里的默认值。
 */
object CardMetrics {
    /** 卡片外：左右留白（不贴边）与上下间距。 */
    val HorizontalMargin = 12.dp
    val VerticalMargin = 6.dp
    val CornerRadius = 18.dp

    /** 卡片内：内容四周留白（笔记卡片、设置行通用，保证全软件一致）。 */
    val InnerPaddingHorizontal = 16.dp
    val InnerPaddingVertical = 14.dp
}

/** 设置项图标底色（小米风彩色圆角方块）。 */
object TileColors {
    val Red = Color(0xFFFF5B4A)
    val Green = Color(0xFF34C759)
    val Purple = Color(0xFF8B7BF7)
    val Yellow = Color(0xFFFFC24B)
    val Blue = Color(0xFF4A90FF)
    val Orange = Color(0xFFFF9B45)
    val Teal = Color(0xFF32C5C0)
    val Indigo = Color(0xFF5B6BFF)
    val Gray = Color(0xFF9AA3B2)
}

/**
 * 设置项卡片。
 *
 * @param glassBackdrop 传入背景采样时渲染毛玻璃（模糊 + 半透明色），用于沉浸式页面
 * @param translucent 无采样时的半透明兜底（细描边 + 半透明底色）
 */
@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    glassBackdrop: LayerBackdrop? = null,
    translucent: Boolean = false,
    /**
     * **不随材质档走，永远走玻璃**（沉浸）。
     *
     * 「关于」页那种衬着渐变底色的卡片要这个：材质档一旦关掉（或降级），
     * 卡片会退回实色白块、把背景的渐变压死，整页的观感就散了
     * （用户原话：「这个卡片不要随材质，永远都是沉浸模式」）。
     */
    alwaysGlass: Boolean = false,
    /**
     * **「直接沉浸」档**：完全不看材质档，改用 miuix 官方 [textureBlur] 出玻璃。
     *
     * 为什么要它（2026-12-21 用户给参考图 + 参考实现）：
     * 关于页那几块卡衬着一整片流光，「随材质档」的结果是档位一降级就变成实色白块、
     * 把流光压死（用户原话：「不要随底栏，直接沉浸」「要像这样才行」）。
     * 参数照抄 Sakura-TWT/JMComicX 的 AboutScreens.kt：底色透明、只压一层很淡的
     * surfaceContainer 罩色（浅色 0.18 / 深色 0.25），模糊半径 64 / 72，
     * 于是背后的流光能真正透过来 —— 这才是那张参考图的观感。
     */
    immersiveBackdrop: MiuixLayerBackdrop? = null,
    horizontalMargin: Dp = CardMetrics.HorizontalMargin,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(CardMetrics.CornerRadius)
    val cardColor = when {
        translucent && dark -> Color(0xFF1B1A22).copy(alpha = 0.55f)
        translucent -> Color.White.copy(alpha = 0.52f)
        else -> MiuixTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        translucent && dark -> Color.White.copy(alpha = 0.10f)
        translucent -> Color.White.copy(alpha = 0.60f)
        else -> Color.Transparent
    }
    // 材质档要在组合期读出来（绘制期的 lambda 里不能读 CompositionLocal）
    val materialLevel = LocalXunjiMaterialLevel.current

    val base = modifier
        .fillMaxWidth()
        .padding(horizontal = horizontalMargin, vertical = CardMetrics.VerticalMargin)

    // —— 「直接沉浸」档：绕过材质档，走 miuix 官方 textureBlur（见 immersiveBackdrop 的参数说明）——
    // 底色**不铺**（卡片自己透明），罩色由 textureBlur 的混合层负责 —— 这正是参考实现的做法，
    // 两处都铺色就会叠成一层厚白，流光又透不过来了。
    if (immersiveBackdrop != null) {
        Column(
            modifier = base.textureBlur(
                backdrop = immersiveBackdrop,
                shape = shape,
                blurRadius = if (dark) 72f else 64f,
                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(
                        BlendColorEntry(
                            MiuixTheme.colorScheme.surfaceContainer.copy(
                                alpha = if (dark) 0.25f else 0.18f,
                            ),
                            BlurBlendMode.SrcOver,
                        ),
                    ),
                ),
                enabled = true,
            ),
            content = content,
        )
        return
    }

    // 无材质档 / 降级后退回实色卡片 —— 除非调用方要求「永远沉浸」（alwaysGlass）：
    // 那种情况直接把 force 透下去，让 xunjiGlass 走它自己那支强制玻璃
    // （否则卡片传了 alwaysGlass 也照旧是实色白块，见 XunjiMaterial.xunjiGlass 里的注释）。
    val useGlass = glassBackdrop != null && (alwaysGlass || XunjiMaterial.enabled(materialLevel))
    Column(
        modifier = if (useGlass) {
            base.xunjiGlass(
                level = materialLevel,
                shape = shape,
                cornerRadius = CardMetrics.CornerRadius,
                fallbackColor = cardColor,
                backdrop = glassBackdrop,
                blurOverrideDp = XunjiMaterial.panelBlurDp(materialLevel).dp,
                force = alwaysGlass,
            )
        } else {
            base
                .squircleClip(18.dp)
                .squircleBackground(cardColor, 18.dp)
                .then(Modifier)
        },
        content = content,
    )
}

/** 彩色圆角方块图标。 */
@Composable
fun AppIconTile(
    icon: ImageVector,
    color: Color,
    size: Dp = 38.dp,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            // 寻音那种图标是圆角矩形（半径约 24%），不是超椭圆
            .clip(RoundedCornerShape(size * 0.24f))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = Color.White,
        )
    }
}

/** 设置项行：彩色图标 + 标题（可带摘要）+ 右箭头。 */
@Composable
fun SettingsTileRow(
    title: String,
    icon: ImageVector,
    tileColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    // 副标题是「数据」还是「说明」：数据（条数、大小、状态）不受小字开关影响
    subtitleHideable: Boolean = true,
    showArrow: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconTile(icon = icon, color = tileColor)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MiuixTheme.textStyles.main)
            if (!subtitle.isNullOrBlank() &&
                (!subtitleHideable || !LocalSmallTextPolicy.current.hides(SMALL_TEXT_SETTINGS))
            ) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (showArrow) {
            Icon(
                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/** 设置项搜索匹配。 */
fun matchesSettingQuery(query: String, vararg keys: String): Boolean =
    query.isBlank() || keys.any { it.contains(query, ignoreCase = true) }

/** 无左侧图标的信息行：标题（可带副标题）+ 右侧浅色数值 + 箭头。 */
@Composable
fun SettingsValueRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    subtitle: String? = null,
    // 副标题是「数据」还是「说明」：数据（条数、大小、状态）不受小字开关影响
    subtitleHideable: Boolean = true,
    showArrow: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MiuixTheme.textStyles.main)
            if (!subtitle.isNullOrBlank() &&
                (!subtitleHideable || !LocalSmallTextPolicy.current.hides(SMALL_TEXT_SETTINGS))
            ) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(6.dp))
        }
        if (showArrow) {
            Icon(
                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

/** 「底栏标签 / 底栏按钮」列表里的一行：id、名称、图标。 */
data class ToggleOrderItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * 「隐藏的自动沉底」：把 [ids] 重排成**显示的在前、隐藏的在后**，两组各自保持原有相对顺序。
 *
 * 设置页那几张「显示 / 隐藏 + 拖动排序」的列表都按这个规则渲染。
 * 关掉的项不再夹在中间把列表撑长，一律沉到底部待着 —— 想再打开，往下翻就行。
 */
fun orderHiddenLast(ids: List<String>, hidden: List<String>): List<String> =
    ids.filter { it !in hidden } + ids.filter { it in hidden }

/**
 * 在「显示的在前、隐藏的在后」这个视图里，把 [id] 往 [delta] 方向挪一格，返回新的完整顺序。
 *
 * **只跟同一组（都显示 / 都隐藏）的邻居换位**：隐藏的沉在底部，
 * 拖动既不会把隐藏项拽进上面那排，也不会把显示项拖下去 —— 沉底规则永远成立。
 * 已经在组边缘还往外拖时原样返回（不写设置，也就不会「拖不动却把顺序改乱」）。
 */
fun moveWithinGroup(ids: List<String>, hidden: List<String>, id: String, delta: Int): List<String> {
    val group = if (id in hidden) ids.filter { it in hidden } else ids.filter { it !in hidden }
    val index = group.indexOf(id)
    val target = index + delta
    if (index < 0 || target !in group.indices) return ids
    val a = ids.indexOf(id)
    val b = ids.indexOf(group[target])
    if (a < 0 || b < 0) return ids
    return ids.toMutableList().also { it[a] = ids[b]; it[b] = ids[a] }
}

/**
 * 把 [reordered] 的顺序套回它在 [order] 里原本占的那几个位置（不在 [reordered] 里的项原地不动）。
 *
 * 给「列表里只显示一部分项」的场景用（比如「笔记操作项」会滤掉已经摆在底栏上的那些）：
 * 拖动只在**看得见的那些行**之间换位，写回时不能把看不见的项挤跑。数目对不上就原样返回，不乱写。
 */
fun applyOrderSubset(order: List<String>, reordered: List<String>): List<String> {
    val slots = order.indices.filter { order[it] in reordered }
    if (slots.size != reordered.size) return order
    return order.toMutableList().also { out ->
        slots.forEachIndexed { i, slot -> out[slot] = reordered[i] }
    }
}

/**
 * 显示 / 隐藏 + 长按拖动排序列表。
 *
 * 外观页的「底栏标签」「划词浮层按钮」「多选操作栏」等共用这一套。
 *
 * 两条规矩：
 *  1. **隐藏的自动沉底** —— 关掉的项一律排在下面（见 [orderHiddenLast]）；
 *  2. 拖动**只在本组内换位**，不跨过那排隐藏项；写回设置用配套的 [moveWithinGroup]，
 *     于是「屏幕上换一格」和「设置里换一格」永远对得上。
 *
 * 注意：这里**没有**直接用 Miuix 的 `SwitchPreference` —— 它整行带点击/按压手势，
 * 会把长按拖动吃掉（表现为「长按能按下去，但拖不动」）。所以整行自己搭：
 * 外层 Row 上挂一个 pointerInput 管长按拖动、一个 clickable 管点击切换，
 * 右侧的 Switch 只用来显示状态（`onCheckedChange = null`，不参与手势，颜色也保持正常）。
 */
@Composable
fun ToggleOrderList(
    items: List<ToggleOrderItem>,
    hidden: List<String>,
    onToggle: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "按住上下拖动排序；隐藏的自动沉到底部",
) {
    // 「隐藏的自动沉底」：上面一段是显示中的，下面一段是关掉的（两组各自保持原顺序）。
    // 屏幕上第几行，就是下面 itemsState 的第几项 —— 拖动时的行号换算全部按这份顺序来。
    val byId = items.associateBy { it.id }
    val displayItems = orderHiddenLast(items.map { it.id }, hidden).mapNotNull { byId[it] }
    // 两组在屏幕上各占一段连续区间，拖动时拿它当边界（不许跨过那排隐藏项）
    val shownCount = displayItems.count { it.id !in hidden }
    val itemsState = rememberUpdatedState(displayItems)
    val onMoveState = rememberUpdatedState(onMove)
    // 拖动与切换的触感：拖动开始 / 换行 / 落定三段，与 Pexiov 的底栏拖动手感同一套
    val haptics = LocalXunjiHaptics.current

    // 拖动状态：一次只会拖一行，所以放在列表这一级
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragTargetIndex by remember { mutableIntStateOf(-1) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    // 刚拖动过就别把「松手」当成点击（否则长按拖动会顺手把开关切一下）
    var lastDragEndAt by remember { mutableLongStateOf(0L) }
    // 最近一次触摸的真实 Y（用 rawY，避免行跟手后节点位移影响换算）
    var lastDragRawY by remember { mutableFloatStateOf(0f) }
    // 行高拿不到时的兜底（正常一行的实测高度约 50dp）
    val fallbackRowHeightPx = with(LocalDensity.current) { 50.dp.toPx() }

    // —— 拖动三段：开始 / 移动 / 松手 ——
    // 抽成函数是因为有两处入口（右侧握把 + 整行长按），必须共用同一份逻辑，
    // 否则早晚会走偏（改了一处忘了另一处）。

    /** 开始拖：记下起始行，把这行标记成「跟手中」。 */
    fun beginDrag(id: String, how: String) {
        haptics.dragStart()
        val idx = itemsState.value.indexOfFirst { it.id == id }
        AppLog.debug("拖动", "开始拖（$how）第 ${idx + 1} 行")
        if (idx >= 0) {
            dragStartIndex = idx
            dragTargetIndex = idx
            dragOffset = 0f
            draggingId = id
        }
    }

    /** 拖动中：[dy] 是本次位移（px）。换算成目标行号，并**限制在本段内**（沉底那批不跨段）。 */
    fun advanceDrag(dy: Float) {
        val start = dragStartIndex
        if (start < 0) return
        val h = if (rowHeightPx > 0f) rowHeightPx else fallbackRowHeightPx
        val last = itemsState.value.lastIndex
        // 「隐藏的自动沉底」之后屏幕分两段：上面显示、下面隐藏。拖动只在本段内换位。
        val inShownSeg = start < shownCount
        val segStart = if (inShownSeg) 0 else shownCount
        val segEnd = if (inShownSeg) (shownCount - 1).coerceIn(0, last) else last
        dragOffset = (dragOffset + dy).coerceIn(
            -(start - segStart) * h,
            (segEnd - start) * h,
        )
        val next = (start + (dragOffset / h).roundToInt()).coerceIn(segStart, segEnd)
        if (next != dragTargetIndex) haptics.step()
        dragTargetIndex = next
    }

    /** 松手：把「屏幕上的格数差」换算成一串上/下移，交给 onMove 写回设置。 */
    fun endDrag(id: String, label: String) {
        haptics.dragEnd()
        val start = dragStartIndex
        val target = dragTargetIndex
        AppLog.debug("拖动", "松手 ${label}：${start + 1} → ${target + 1}")
        draggingId = null
        dragOffset = 0f
        dragStartIndex = -1
        dragTargetIndex = -1
        lastDragEndAt = System.currentTimeMillis()
        if (start >= 0 && target >= 0 && target != start) {
            val step = if (target > start) 1 else -1
            repeat(abs(target - start)) { onMoveState.value(id, step) }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (hint.isNotBlank() && !LocalSmallTextPolicy.current.hides(SMALL_TEXT_MENU)) {
            Text(
                text = hint,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
            )
        }
        SettingsCard {
            displayItems.forEachIndexed { index, item ->
                key(item.id) {
                val shown = item.id !in hidden
                val dragging = draggingId == item.id

                // 「让位」：拖到哪一格，中间那些兄弟行就整体往反方向挪一格，给被拖的行腾位置
                val makeRoom = when {
                    draggingId == null || dragging -> 0f
                    dragTargetIndex > dragStartIndex && index in (dragStartIndex + 1)..dragTargetIndex -> -rowHeightPx
                    dragTargetIndex in 0 until dragStartIndex && index in dragTargetIndex until dragStartIndex -> rowHeightPx
                    else -> 0f
                }
                val animatedMakeRoom by animateFloatAsState(
                    targetValue = makeRoom,
                    animationSpec = tween(durationMillis = 140),
                    label = "makeRoom",
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        // 位移用**参数形式**（每次重组都会重新应用，绝不会「状态变了却没生效」）：
                        // 被拖的行直接跟手（不做动画），其他行让位（带 140ms 动画）
                        .graphicsLayer(
                            translationY = if (dragging) dragOffset else animatedMakeRoom,
                            scaleX = if (dragging) 1.03f else 1f,
                            scaleY = if (dragging) 1.03f else 1f,
                        )
                        .onGloballyPositioned { rowHeightPx = it.size.height.toFloat() }
                        .clip(RoundedCornerShape(CardMetrics.CornerRadius - 6.dp))
                        .background(
                            if (dragging) {
                                MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                Color.Transparent
                            },
                        )
                        // **整行长按也能拖**（不只是右边那个小握把）：
                        // 用户反馈「不能拖动排序」——他拖的是整行，而手势原来只挂在握把上。
                        // 用「长按后再拖」：不需要长按就能拖会和行的点击抢事件（之前翻过车），
                        // 要求先长按就两者都保得住。
                        .pointerInput(item.id, shownCount, displayItems.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { beginDrag(item.id, "整行") },
                                onDrag = { change, amount ->
                                    change.consume()
                                    advanceDrag(amount.y)
                                },
                                onDragEnd = { endDrag(item.id, item.label) },
                                onDragCancel = { endDrag(item.id, item.label) },
                            )
                        }
                        .clickable {
                            // 刚拖完的那一下不算点击
                            if (System.currentTimeMillis() - lastDragEndAt > 250L) {
                                haptics.toggle(!shown)
                                onToggle(item.id)
                            }
                        }
                        .padding(
                            horizontal = CardMetrics.InnerPaddingHorizontal,
                            vertical = CardMetrics.InnerPaddingVertical,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (shown) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = item.label,
                        style = MiuixTheme.textStyles.main,
                        color = if (shown) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                        modifier = Modifier.weight(1f),
                    )
                    // 只显示状态，不接管手势（否则会和拖动打架）
                    Switch(checked = shown, onCheckedChange = null)
                    Spacer(Modifier.width(6.dp))
                    // 「≡」握把：**拖动手势只挂在这里**（和笔记卡片的 ⇅ 握把同一套做法）。
                    // 整行挂手势会跟行的点击 / Switch 抢事件，之前几版就是这么翻车的。
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (dragging) {
                                    MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            // 点一下握把不要触发整行的「显示/隐藏」
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                            // 拖动手势：用 pointerInteropFilter 直接吃原生触摸事件
                            // （和笔记卡片的 ⇅ 握把同一套；Compose 的手势 API 在这里会被行的点击/Switch 抢）
                            .pointerInteropFilter { event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        beginDrag(item.id, "握把")
                                        lastDragRawY = event.rawY
                                        true
                                    }

                                    MotionEvent.ACTION_MOVE -> {
                                        advanceDrag(event.rawY - lastDragRawY)
                                        lastDragRawY = event.rawY
                                        true
                                    }

                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        endDrag(item.id, item.label)
                                        true
                                    }

                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Sort2.toImageVector(),
                            contentDescription = "拖动排序",
                            modifier = Modifier.size(18.dp),
                            tint = if (dragging) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }
                }
            }
        }
    }
}
