package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.xunjiGlass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.MoveFile
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.Unstar
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.xunji.note.ui.components.LocalXunjiHaptics
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 是否正在多选：多选时底栏会让位给底部操作栏。 */
val LocalMultiSelectActive: ProvidableCompositionLocal<MutableState<Boolean>> =
    compositionLocalOf { mutableStateOf(false) }

/**
 * 是否有「底层弹层」打开（例如待办页的快速添加面板）。
 *
 * 不能复用 [LocalMultiSelectActive]：那是多选专用状态，而 Pager 里相邻页面会同时存在，
 * 待办页写 false 会把笔记页的多选状态盖掉 → 多选时底栏没隐藏、和多选操作栏叠在一起。
 */
val LocalOverlayActive: ProvidableCompositionLocal<MutableState<Boolean>> =
    compositionLocalOf { mutableStateOf(false) }

/** 多选操作栏的固定候选与名称（实际顺序以设置里的 multiSelectOrder 为准）。 */
val multiSelectItemNames: List<Pair<String, String>> = listOf(
    "delete" to "删除",
    "private" to "设为私密",
    "pin" to "置顶",
    "star" to "收藏",
    "move" to "移动到",
    "tag" to "标签",
    "share" to "分享",
)

/**
 * 多选操作栏的**完整顺序**：以设置里的 multiSelectOrder 为准，
 * 设置里没记过的补在末尾（以后新增操作也不会丢）。
 */
fun multiSelectFullOrder(order: List<String>): List<String> {
    val ids = multiSelectItemNames.map { it.first }
    return order.filter { it in ids } + ids.filter { it !in order }
}

/** 供设置页的「多选操作栏」列表显示每项的图标。 */
fun multiSelectIcon(id: String): ImageVector = when (id) {
    "delete" -> MiuixIcons.Symbol.Delete.toImageVector()
    "private" -> MiuixIcons.Symbol.Lock.toImageVector()
    "pin" -> MiuixIcons.Symbol.ExpandLess.toImageVector()
    "star" -> MiuixIcons.Symbol.Starred.toImageVector()
    "tag" -> MiuixIcons.Symbol.Bookmark.toImageVector()
    "share" -> MiuixIcons.Symbol.Share.toImageVector()
    else -> MiuixIcons.Symbol.MoveFile.toImageVector()
}

/**
 * 这排栏**一次最多露出几项**（2026-12-21 用户要求：「改为最多同时显示五个」）。
 *
 * 注意：超出的项**不删**，仍然排在同一排里 —— 左滑就露出来（这是用户此前指定的做法：
 * 「其他看不到的功能还用左滑动来显示」）。
 */
private const val MULTI_BAR_VISIBLE_MAX = 5

/**
 * 栏身露出来的内容宽度 = 5 项的量。
 *
 * 一格 **60dp**（2026-12-21 定）：标签最长 4 个字（「设为私密」「取消收藏」…），
 * 11sp 下约 44dp + 左右内距 12dp ≈ 56dp，取 60 留一点余量 —— 这样五项**等宽**排开，
 * 间距一律 6dp（编辑器底栏那套口径），看着整齐。
 *
 * 上界是硬约束：屏宽 393.8dp − 左右外边距 36dp − 栏身内距 24dp = **333.8dp**，
 * 5×60 + 4×6 = 324dp 正好卡在里面（再多一格就会像 22:01 那版一样把圆角切到屏幕外）。
 */
private val MULTI_BAR_WINDOW_W = 60.dp * MULTI_BAR_VISIBLE_MAX + 6.dp * (MULTI_BAR_VISIBLE_MAX - 1)

/**
 * 多选模式下的底部操作栏（照小米笔记：一颗悬浮胶囊，若干项「图标 + 文字」）。
 *
 * 显示哪些、什么顺序，由设置里的 multiSelectOrder / multiSelectHidden 决定；
 * 万一被全部隐藏，兜底回落成「删除」一项（否则多选就没法删了）。
 */
@Composable
fun MultiSelectBar(
    archivedAll: Boolean,
    pinnedAll: Boolean,
    starredAll: Boolean,
    onArchive: () -> Unit,
    onPin: () -> Unit,
    onStar: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onTag: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    order: List<String> = multiSelectItemNames.map { it.first },
    hidden: List<String> = emptyList(),
) {
    val visible = multiSelectFullOrder(order)
        .filter { it !in hidden }
        .ifEmpty { listOf("delete") }

    // —— 底部操作栏：**悬浮底栏**（2026-12-21 用户定稿）——
    //  ① **材质随主页底栏**：[xunjiBarSurface] 是主底栏表面的唯一出处
    //     （同一个 fill / tone / 采样源；无材质档退回**纯白 + 细描边**）。
    //     以前这里自己调 xunjiGlass、无材质时铺 surfaceContainer —— 和页面底色同色，
    //     整条栏等于隐形，只剩一圈白描边。
    //  ② **浮起来**：口径照抄主页那条栏的「悬浮底栏」档 ——
    //     外边距 18dp（横）/ 10dp（纵）、高度 [XunjiBar.height]、圆角 [XunjiBar.corner]。
    //  ③ **一次最多露五项**（用户：「改为最多同时显示五个」）：
    //     栏身宽度**按 5 项算死**（[MULTI_BAR_WINDOW_W]），所以它不会再比屏幕还宽
    //     （7 项硬排下来是 396dp，比屏宽 393.8dp 还大 —— 右边圆角会被切到屏幕外，实测过）。
    //     多出来的项**不删**，仍在这一排里，左滑就露出来。
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier
                .height(XunjiBar.height)
                .xunjiBarSurface(
                    // 它画在 XunjiPage 的 bottomBar 里（在「本页内容层」之外），
                    // 所以采本页内容层是安全的；绝不能采页面层（那层把整个页面都裹在里面）。
                    backdrop = LocalScreenBackdrop.current ?: LocalPageBackdrop.current,
                    corner = XunjiBar.corner,
                )
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    // 只露 5 项宽；第七项（分享）那会儿就在右边等着左滑
                    .widthIn(max = MULTI_BAR_WINDOW_W)
                    .horizontalScroll(scroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visible.forEach { id ->
                    when (id) {
                        "delete" -> BarAction(
                            icon = MiuixIcons.Symbol.Delete.toImageVector(),
                            label = "删除",
                            onClick = onDelete,
                        )

                        "private" -> BarAction(
                            icon = MiuixIcons.Symbol.Lock.toImageVector(),
                            label = if (archivedAll) "取消私密" else "设为私密",
                            onClick = onArchive,
                        )

                        "pin" -> BarAction(
                            icon = (
                                if (pinnedAll) MiuixIcons.Symbol.ExpandMore1 else MiuixIcons.Symbol.ExpandLess
                                ).toImageVector(),
                            label = if (pinnedAll) "取消置顶" else "置顶",
                            onClick = onPin,
                        )

                        // 收藏（星标）。选中项**全是收藏**时显示「取消收藏」，否则「收藏」。
                        "star" -> BarAction(
                            icon = (
                                if (starredAll) MiuixIcons.Symbol.Unstar else MiuixIcons.Symbol.Starred
                                ).toImageVector(),
                            label = if (starredAll) "取消收藏" else "收藏",
                            onClick = onStar,
                        )

                        "move" -> BarAction(
                            icon = MiuixIcons.Symbol.MoveFile.toImageVector(),
                            label = "移动到",
                            onClick = onMove,
                        )

                        "tag" -> BarAction(
                            icon = MiuixIcons.Symbol.Bookmark.toImageVector(),
                            label = "标签",
                            onClick = onTag,
                        )

                        "share" -> BarAction(
                            icon = MiuixIcons.Symbol.Share.toImageVector(),
                            label = "分享",
                            onClick = onShare,
                        )
                    }
                }
            }
            // ⚠️ 这里**不画渐隐**（2026-12-21 撤掉）：它的配色无论怎么取都跟栏身差一档
            //    （实测在无材质档下右端拖出一条比栏身更白的尾巴，看着像材质坏了）。
            //    用户要的是「左滑看剩下的」，滑一下就出来，本来也不需要提示条。
        }
    }
}

@Composable
private fun BarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    Column(
        // 不再由调用方按 weight 分摊整屏宽（那是「贴边一长条」的做法）——
        // 悬浮胶囊里每一项就占**一个图标格那么宽**（48dp，与编辑器底栏同口径），
        // 文字长一点自己撑开；项数多了整体横向可滑（见上面那条注释）。
        // 每项**等宽**（2026-12-21：原来按最小宽度自适应，长标签更宽、短标签更窄，
        // 摆一排看着不均）。固定 60dp 宽 = 五项等宽排开、缝一律 6dp，才是「整齐」的样子。
        modifier = Modifier
            .width(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(24.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        // 文字同受「多选操作栏的文字」那一处管（藏了只少一行字，按钮照旧可点）
        if (!LocalSmallTextPolicy.current.hides(SMALL_TEXT_BAR_MULTI)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
