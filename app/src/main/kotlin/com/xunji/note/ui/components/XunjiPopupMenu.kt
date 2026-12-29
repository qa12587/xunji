package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 贴按钮弹出的浮层菜单（编辑器右上角那颗「更多」用它）。
 *
 * ## 位置怎么算（这一段别删，2026-12-20 踩过一次）
 * 由调用方把**锚点按钮的窗口矩形**量好传进来（`onGloballyPositioned { it.boundsInWindow() }`），
 * 这里用 [PopupPositionProvider] 自己算：右端与锚点右端对齐、纵向从锚点下方 [gap] 处开始。
 *
 * **为什么不能用 `Popup(alignment = TopEnd)`**：实测过（2026-12-20 截图量像素 + 反编译核对），
 * androidx 的 [androidx.compose.ui.window.AlignmentOffsetPositionProvider] 算的是
 * `锚点左上 + align(0, 锚点尺寸) − align(0, 弹层尺寸) + offset`，
 * 而实机喂给它的锚点矩形是「位置在按钮左上、尺寸为 0」——
 * 于是 `align(0, 锚点尺寸)` 恒为 0，向右对齐退化成**贴在锚点左边缘**，
 * 菜单整整偏左一个按钮宽（量出来卡片右边界正好落在 ⋮ 按钮左边界上）。
 * 用自己量出来的矩形就不依赖这套内部语义了，位置可预期、可复算。
 *
 * **为什么不用 miuix 的 OverlayListPopup**：它按「占位 Spacer 的父布局 + 宿主窗口原点」换算，
 * 同样偏左；而且渲染在根 Scaffold 的独立层、入场还跑一遍 squircle 裁切动画，在编辑器上会顿。
 *
 * ## 用法
 * ```kotlin
 * var anchor by remember { mutableStateOf<IntRect?>(null) }
 * Box(Modifier.onGloballyPositioned { anchor = it.boundsInWindow() }) {
 *     IconButton(onClick = { menu = true }) { ... }
 *     XunjiPopupMenu(show = menu, anchorRect = anchor, onDismissRequest = { menu = false }) { ... }
 * }
 * ```
 * ⚠️ 菜单必须和按钮同处一个 Box —— 那个 Box 就是被量的锚点。
 */
@Composable
fun XunjiPopupMenu(
    show: Boolean,
    /** 锚点（把按钮包住的那层 Box）在窗口里的矩形；还没量到就传 null（菜单不显示）。 */
    anchorRect: IntRect?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 卡片宽度（固定，不再按内容自适应）。
     *
     * 168dp 是照实测量的：菜单里较长标签（6 个汉字量级，如「拍照插入图片」）
     * 正文只到 150.8dp（含图标与内距），原来 200dp 右边空着 49dp，用户反馈「太宽了」。
     */
    width: Dp = 168.dp,
    /**
     * 最大高度：超了就**上下滑动**看（**不画滚动条** —— 用户以前明确要求去掉那条灰条）。
     *
     * 2026-12-23 用户：「这页面太长了，像第二像底栏一样滑动显示，是上下滑动不是左右滑动，
     * 形态还是原来样子」。原先写死 460dp，菜单项一多就正好在里面铺满，
     * 看着像"已经到头"，其实下面还有 —— 现在按**屏幕可视高度的 62%** 算（上限 460dp）：
     * 矮屏更早开始滑、高屏也不至于长得离谱。
     */
    maxHeight: Dp = Dp.Unspecified,
    /**
     * **最多显示几行**（2026-12-24 用户定的口径）。
     *
     * 超出的部分上下滑动看。默认 7 —— 用户原话：「这页面最多显示七个，
     * 移到回收站排第七个，其他的上下滑动显示」。7 行 ≈ 358dp，
     * 比原来那套「屏幕 62%、上限 460dp」（能铺 9 行）短一截，菜单不至于顶到屏幕中间。
     */
    maxRows: Int = 7,
    /** 离锚点按钮底部的间距。 */
    gap: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show || anchorRect == null) return
    val density = LocalDensity.current

    val provider = remember(anchorRect, gap, density) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // 锚点矩形自己量（不用形参 anchorBounds：实机给到的那个矩形尺寸为 0，见类注释）
                val gapPx = with(density) { gap.roundToPx() }
                val x = anchorRect.right - popupContentSize.width
                val y = anchorRect.bottom + gapPx
                // 夹进窗口：别让菜单出屏（右边不下就往左收，下边不下就往上收）
                val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                return IntOffset(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
            }
        }
    }

    // 实际用的最大高度：调用方没指定就按「行数」算（见 maxRows 的说明）。
    // 一行 ≈ 46dp（图标 22dp + 上下各 12dp 内距 + 主文字行高），
    // 再加上 Column 自己上下各 4dp 的内距、以及底部那一条 6dp 的「露出边」
    // —— 7 行就是 336dp（见下面 MENU_ROW_H / MENU_PEEK 的说明）。
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val limit = if (maxHeight == Dp.Unspecified) {
        // 矮屏仍然要让位：取「行数高度」与「屏幕 62%」里更小的那个。
        // 多加一条 [MENU_PEEK]（6dp）：让第 8 行**只露出一个上边缘**，
        // 由底部那条渐隐柔化 —— 这才是「下面还有内容」该有的提示，
        // 而不是把一整行切一半、半截灰字杵在那里（用户截图里的那一幕）。
        minOf(MENU_ROW_H * maxRows + MENU_PAD_V * 2 + MENU_PEEK, screenH * 0.62f)
    } else {
        maxHeight
    }
    val scroll = rememberScrollState()

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        // focusable：点卡片外面收起、按返回键收起，都靠它
        properties = PopupProperties(focusable = true),
    ) {
        Box {
        Column(
            modifier = modifier
                .width(width)
                .heightIn(max = limit)
                // —— 表面：**跟主底栏同一套材质**（2026-12-21 用户：「圈中的地方材质都随底栏」）——
                // 以前这里是自己铺 surfaceContainer + solidBarStroke，主底栏一开玻璃就两套观感。
                // 现在统一走 xunjiBarSurface（底栏那个 fill / tone / 描边口径的唯一出处），
                // 采样源取应用根提供的页面层（弹层与卡片都采它，见 LocalPageBackdrop）。
                .xunjiBarSurface(LocalPageBackdrop.current, corner = 20.dp)
                // ⚠️ 最朴素的 verticalScroll，**不挂 verticalScrollBar** ——
                // 用户明确要求「下滑条去掉」。内容超高时仍然能拖，只是不画那条灰条。
                // 2026-12-23：scrollState 提到外面 remember（下面那条渐隐要读它能不能继续滑）
                .verticalScroll(scroll)
                .padding(vertical = 4.dp),
            content = content,
        )
            // 还能继续往下滑 → 底部压一条渐隐（同底栏右端那套手法）。
            // ⚠️ 它得是 Column 的**兄弟**：放进 Column 里会跟着内容一起滚走。
            // 高度取 [MENU_PEEK] + 6dp：正好把露出来的那一小条糊掉，
            // 又不至于把第 7 行（「移到回收站」）本身压淡。
            if (scroll.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(width)
                        .height(MENU_PEEK + 6.dp)
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MiuixTheme.colorScheme.surfaceContainer,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

/**
 * 浮层菜单里的一行：图标 + 文字（+ 小字）。
 *
 * 与主页那颗「视图与排序」菜单的行同一套口径（图标 22dp、行内距 16/12dp、
 * 小字受「隐藏小字提示」开关管）。
 *
 * @param danger 危险操作（删除类）→ 图标与文字标红。
 */
@Composable
fun XunjiMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    summary: String? = null,
    danger: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    val ink = if (danger) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 无小字的行统一到 [MENU_ROW_H]：行高一致，菜单按「行数 × 行高」算高度才切得整齐
            // （带小字的行本来更高，那是内容需要，不强压）
            .heightIn(min = MENU_ROW_H)
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = ink,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = ink,
            )
            // 小字（副标题，如「已有 2 段录音」）受「隐藏小字提示」开关管
            if (!summary.isNullOrBlank() && !LocalSmallTextPolicy.current.hides(SMALL_TEXT_MENU)) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (danger) {
                        ink.copy(alpha = 0.8f)
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
            }
        }
    }
}


/**
 * 菜单一行的估算高度（图标 22dp + 上下内距 24dp + 主文字行高）。
 *
 * ⚠️ 这个值必须**贴近实际行高**（2026-12-24 修：「布局弄好些」）：
 *    原来写 50dp，而实机量出来一行约 46～47dp —— 于是「7 行」的高度上限
 *    多出来半行，菜单底部露出**半截**被渐隐盖住的下一行（截图里那一行灰字），
 *    看着像布局坏了。改成 46 之后 7 行正好占满，第 8 行完整地待在滚动区里。
 */
private val MENU_ROW_H = 46.dp

/** Column 自己的上下内距（与下面 `padding(vertical = 4.dp)` 对齐）。 */
private val MENU_PAD_V = 4.dp

/**
 * 底部故意多露出来的一小条（6dp）。
 *
 * 目的是给出「下面还有内容」的信号，又**不把下一行切半** —— 一整行的半截灰字
 * 看着像布局坏了（2026-12-24 用户截图）。这一小条由底部渐隐柔化掉。
 */
private val MENU_PEEK = 6.dp
