package com.xunji.note.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 左滑露出来的一个操作。
 *
 * @param icon 按钮里的小图标（可空；有图标就画成「图标 + 文字」上下两行）
 */
data class SwipeAction(
    val label: String,
    val color: Color,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

/**
 * 列表行**左滑**露出快捷操作（移动 / 删除）。
 *
 * 只在列表视图用（网格一行两张卡，没地方滑）。
 * 手势用 [detectHorizontalDragGestures]：只有横向拖动超过阈值才接管，
 * 所以「上下滚列表」和「点卡片」都照常；一旦认领，事件就被消费，
 * 松手后不会误触发卡片的点击。
 *
 * 按钮的形状口径（2026-12-19 用户反馈「移动和删除太挤、难看」后重做）：
 *  · 按钮之间留 [actionGap]（默认 8dp）—— 之前两颗紧挨在一起，看着像一整块；
 *  · 按钮宽 [actionWidth]（默认 60dp），和卡片**同高、同圆角**（18dp），
 *    上下各留与卡片一样的外边距，整体收进「卡片高度」这条线里；
 *  · 文字用 body2 + Medium（之前用 main 太大），配一个小图标，视觉轻一档。
 *
 * 打开状态由调用方持有（[revealed]）：这样点卡片时可以先把它收回去，
 * 而不是「滑开之后再点卡片就直接进笔记了」。
 */
@Composable
fun SwipeRevealRow(
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    actions: List<SwipeAction>,
    modifier: Modifier = Modifier,
    actionWidth: Dp = 60.dp,
    actionGap: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    if (actions.isEmpty()) {
        content()
        return
    }

    val haptics = LocalXunjiHaptics.current
    val scope = rememberCoroutineScope()
    // 露出的总宽 = 每颗按钮 + 中间的缝。必须和下面 Row 的实际占位一致，
    // 否则滑到底时卡片会和按钮之间留一条缝（或压住按钮）。
    val totalWidth = actionWidth * actions.size + actionGap * (actions.size - 1)
    val totalWidthPx = with(LocalDensity.current) { totalWidth.toPx() }
    // 0 = 收起，1 = 完全露出
    val progress = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }

    // 外部把状态改掉（点了卡片 / 执行完操作）时跟着动画回去
    LaunchedEffect(revealed) {
        if (!dragging) progress.animateTo(if (revealed) 1f else 0f, tween(200))
    }

    Box(modifier = modifier) {
        // 底层的操作按钮：右对齐、和卡片同高同圆角
        //
        // 横向要带上和卡片一样的外边距（CardMetrics.HorizontalMargin）：
        // 卡片背景是内缩了 12dp 的，按钮如果铺到容器最右边，
        // 收起状态下就会在卡片右侧露出一条 12dp 宽的按钮边。
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = CardMetrics.HorizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(actionGap, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                Column(
                    modifier = Modifier
                        .width(actionWidth)
                        .fillMaxHeight()
                        .padding(vertical = CardMetrics.VerticalMargin)
                        .clip(RoundedCornerShape(CardMetrics.CornerRadius))
                        .background(action.color)
                        .clickable {
                            haptics.tap()
                            onRevealedChange(false)
                            action.onClick()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    action.icon?.let { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = action.label,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }

        // 上层内容：跟着手指往左挪，露出下面的按钮
        Box(
            modifier = Modifier
                .offset { IntOffset(-(progress.value * totalWidthPx).roundToInt(), 0) }
                .pointerInput(actions.size) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragging = true
                            haptics.dragStart()
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch {
                                progress.snapTo((progress.value - amount / totalWidthPx).coerceIn(0f, 1f))
                            }
                        },
                        onDragEnd = {
                            dragging = false
                            haptics.dragEnd()
                            val open = progress.value > 0.35f
                            scope.launch { progress.animateTo(if (open) 1f else 0f, tween(200)) }
                            onRevealedChange(open)
                        },
                        onDragCancel = { dragging = false },
                    )
                },
        ) {
            content()
        }
    }
}
