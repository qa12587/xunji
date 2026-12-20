package com.xunji.note.ui.components

import androidx.compose.foundation.background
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .navigationBarsPadding()
            .height(XunjiBar.height)
            .xunjiGlass(
                level = LocalXunjiMaterialLevel.current,
                shape = RoundedCornerShape(XunjiBar.corner),
                cornerRadius = XunjiBar.corner,
                fallbackColor = MiuixTheme.colorScheme.surfaceContainer,
                // 它画在 XunjiPage 的 bottomBar 里（在「本页内容层」之外），
                // 所以采本页内容层是安全的；绝不能采页面层（那层把整个页面都裹在里面）。
                backdrop = LocalScreenBackdrop.current ?: LocalPageBackdrop.current,
            ),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        visible.forEach { id ->
            when (id) {
                "delete" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = MiuixIcons.Symbol.Delete.toImageVector(),
                    label = "删除",
                    onClick = onDelete,
                )

                "private" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = MiuixIcons.Symbol.Lock.toImageVector(),
                    label = if (archivedAll) "取消私密" else "设为私密",
                    onClick = onArchive,
                )

                "pin" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = (
                        if (pinnedAll) MiuixIcons.Symbol.ExpandMore1 else MiuixIcons.Symbol.ExpandLess
                        ).toImageVector(),
                    label = if (pinnedAll) "取消置顶" else "置顶",
                    onClick = onPin,
                )

                // 收藏（星标）。选中项**全是收藏**时显示「取消收藏」，否则「收藏」。
                "star" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = (
                        if (starredAll) MiuixIcons.Symbol.Unstar else MiuixIcons.Symbol.Starred
                        ).toImageVector(),
                    label = if (starredAll) "取消收藏" else "收藏",
                    onClick = onStar,
                )

                "move" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = MiuixIcons.Symbol.MoveFile.toImageVector(),
                    label = "移动到",
                    onClick = onMove,
                )

                "tag" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = MiuixIcons.Symbol.Bookmark.toImageVector(),
                    label = "标签",
                    onClick = onTag,
                )

                "share" -> BarAction(
                    modifier = Modifier.weight(1f),
                    icon = MiuixIcons.Symbol.Share.toImageVector(),
                    label = "分享",
                    onClick = onShare,
                )
            }
        }
    }
}

@Composable
private fun BarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalXunjiHaptics.current
    Column(
        // weight 由调用方给：项目数变多（比如加「标签」）时按等宽分摊，
        // 否则 5 项在窄屏上会顶出屏幕。
        modifier = modifier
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
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            softWrap = false,
        )
    }
}
