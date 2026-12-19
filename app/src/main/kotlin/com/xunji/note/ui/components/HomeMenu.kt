package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.xunji.note.data.AppSettings
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.WorldClock
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.symbol.Delete

private enum class MenuArrow { Forward, Up, Down }

private fun filterName(mode: Int): String = when (mode) {
    1 -> "置顶笔记"
    2 -> "收藏笔记"
    3 -> "待办清单"
    else -> "全部笔记"
}

/**
 * 主页右上角的下拉菜单：切换视图 / 排序方式（可展开）/ 筛选（可展开）/ 设置。
 * 用 Popup 贴着菜单按钮弹出，点击卡片外的区域即关闭。
 */
@Composable
fun HomeMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimeline: () -> Unit,
) {
    if (!expanded) return

    var sortExpanded by remember { mutableStateOf(false) }
    var filterExpanded by remember { mutableStateOf(false) }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { 46.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            // 和主底栏同一套「不投影、只描边」：菜单底色与笔记卡片同为纯白，
            // 网格视图下右列的白卡就在菜单下面，没有这圈边会连成一片、看着像菜单
            // 底下拖了一截空白（用户反馈的「设置下面怎么这么空」就是这个）。
            modifier = Modifier
                .width(200.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .border(1.dp, solidBarStroke(), RoundedCornerShape(20.dp))
                .padding(vertical = 4.dp),
        ) {
            MenuRow(
                icon = MiuixIcons.Symbol.GridView.toImageVector(),
                title = "切换视图",
                // 当前值是「数据/状态」，不跟小字开关走（藏了就看不出现在是哪种视图）
                summary = when (settings.listMode) {
                    0 -> "网格视图"
                    2 -> "画廊视图"
                    else -> "列表视图"
                },
                arrow = MenuArrow.Forward,
                onClick = {
                    // 三档循环：列表 → 网格 → 画廊 → 列表
                    onUpdate {
                        it.copy(
                            listMode = when (it.listMode) {
                                1 -> 0
                                0 -> 2
                                else -> 1
                            },
                        )
                    }
                    onDismiss()
                },
            )
            MenuRow(
                icon = MiuixIcons.Symbol.Sort1.toImageVector(),
                title = "排序方式",
                summary = if (settings.sortMode == 0) "创建时间" else "更新时间",
                arrow = MenuArrow.Forward,
                onClick = { sortExpanded = !sortExpanded },
            )
            if (sortExpanded) {
                MenuOption(
                    label = "更新时间",
                    selected = settings.sortMode == 1,
                    onClick = { onUpdate { it.copy(sortMode = 1) } },
                )
                MenuOption(
                    label = "创建时间",
                    selected = settings.sortMode == 0,
                    onClick = { onUpdate { it.copy(sortMode = 0) } },
                )
                MenuOption(
                    label = "最新的排最前",
                    selected = settings.sortDescending,
                    onClick = { onUpdate { it.copy(sortDescending = true) } },
                )
                MenuOption(
                    label = "最旧的排最前",
                    selected = !settings.sortDescending,
                    onClick = { onUpdate { it.copy(sortDescending = false) } },
                )
            }
            MenuRow(
                icon = MiuixIcons.Symbol.Filter.toImageVector(),
                title = "筛选",
                summary = filterName(settings.filterMode),
                arrow = MenuArrow.Forward,
                onClick = { filterExpanded = !filterExpanded },
            )
            if (filterExpanded) {
                listOf(0 to "全部笔记", 1 to "置顶笔记", 2 to "收藏笔记", 3 to "待办清单").forEach { (mode, label) ->
                    MenuOption(
                        label = label,
                        selected = settings.filterMode == mode,
                        onClick = { onUpdate { it.copy(filterMode = mode) } },
                    )
                }
            }
            MenuRow(
                icon = MiuixIcons.Symbol.WorldClock.toImageVector(),
                title = "时间轴",
                arrow = MenuArrow.Forward,
                onClick = {
                    onDismiss()
                    onOpenTimeline()
                },
            )
            MenuRow(
                icon = MiuixIcons.Symbol.Settings.toImageVector(),
                title = "设置",
                arrow = null,
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    arrow: MenuArrow?,
    onClick: () -> Unit,
    summary: String? = null,
) {
    val haptics = LocalXunjiHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            tint = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
            )
            if (!summary.isNullOrBlank() && !LocalSmallTextPolicy.current.hides(SMALL_TEXT_MENU)) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (arrow != null) {
            Icon(
                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun MenuOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.main,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = "已选中",
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MenuDivider() {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
    }
}
