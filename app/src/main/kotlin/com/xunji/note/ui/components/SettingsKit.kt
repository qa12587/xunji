package com.xunji.note.ui.components

import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleBackground
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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

    // 无材质档 / 降级后退回实色卡片
    val useGlass = glassBackdrop != null && XunjiMaterial.enabled(materialLevel)
    Column(
        modifier = if (useGlass) {
            base.xunjiGlass(
                level = materialLevel,
                shape = shape,
                cornerRadius = CardMetrics.CornerRadius,
                fallbackColor = cardColor,
                backdrop = glassBackdrop,
                blurOverrideDp = XunjiMaterial.panelBlurDp(materialLevel).dp,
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
 * 显示 / 隐藏 + 长按拖动排序列表。
 *
 * 外观页的「底栏标签」与编辑器的「底栏按钮」共用这一套。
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
    hint: String = "按住上下拖动排序",
) {
    val itemsState = rememberUpdatedState(items)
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
            items.forEachIndexed { index, item ->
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
                                val h = if (rowHeightPx > 0f) rowHeightPx else fallbackRowHeightPx
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> {
                                        haptics.dragStart()
                                        val idx = itemsState.value.indexOfFirst { it.id == item.id }
                                        AppLog.debug("拖动", "开始拖 ${item.label}（第 ${idx + 1} 行）")
                                        if (idx >= 0) {
                                            dragStartIndex = idx
                                            dragTargetIndex = idx
                                            dragOffset = 0f
                                            draggingId = item.id
                                        }
                                        lastDragRawY = event.rawY
                                        true
                                    }

                                    MotionEvent.ACTION_MOVE -> {
                                        val start = dragStartIndex
                                        if (start >= 0) {
                                            val dy = event.rawY - lastDragRawY
                                            lastDragRawY = event.rawY
                                            val last = itemsState.value.lastIndex
                                            // 限制在列表范围内（卡片是裁切的，别让行飞出卡片）
                                            val min = -start * h
                                            val max = (last - start) * h
                                            dragOffset = (dragOffset + dy).coerceIn(min, max)
                                            val nextTarget =
                                                (start + (dragOffset / h).roundToInt()).coerceIn(0, last)
                                            // 每换一行给一次刻度感（换行才振，同一行内移动不刷手感）
                                            if (nextTarget != dragTargetIndex) haptics.step()
                                            dragTargetIndex = nextTarget
                                        }
                                        true
                                    }

                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                        haptics.dragEnd()
                                        val start = dragStartIndex
                                        val target = dragTargetIndex
                                        AppLog.debug("拖动", "松手 ${item.label}：${start + 1} → ${target + 1}")
                                        draggingId = null
                                        dragOffset = 0f
                                        dragStartIndex = -1
                                        dragTargetIndex = -1
                                        lastDragEndAt = System.currentTimeMillis()
                                        if (start >= 0 && target >= 0 && target != start) {
                                            val step = if (target > start) 1 else -1
                                            repeat(abs(target - start)) { onMoveState.value(item.id, step) }
                                        }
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
