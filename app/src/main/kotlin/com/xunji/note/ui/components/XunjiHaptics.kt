package com.xunji.note.ui.components

import android.os.Build
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

/**
 * 触感反馈的唯一入口（与 Pexiov / NexioUI 的语义映射保持一致）。
 *
 * 不需要 VIBRATE 权限：底下的 [HapticFeedback.performHapticFeedback] 走的是系统视图触感，
 * 与小米/澎湃自带的按压、开关、拖动手感同源；关掉开关时全部静默。
 *
 * 调用方一律读 [LocalXunjiHaptics]，不要直接用 LocalHapticFeedback —— 那样开关就管不住它。
 */
@Stable
class XunjiHaptics internal constructor(
    private val feedback: HapticFeedback,
    /** 用户在设置里是否开着触感反馈。 */
    val enabled: Boolean,
) {

    /** 系统是否认「开/关」这类专用触感（Android 14 起）。 */
    private val modernTypes: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    /** 轻点：底栏标签、按钮、卡片。 */
    fun tap() = fire(HapticFeedbackType.Confirm, HapticFeedbackType.ContextClick)

    /** 长按：进多选、长按菜单。 */
    fun longPress() = fire(HapticFeedbackType.LongPress)

    /** 开关切换：按新状态给「打开」或「关闭」的手感。 */
    fun toggle(on: Boolean) = fire(
        if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
        HapticFeedbackType.Confirm,
    )

    /** 拖动 / 滚轮每过一格的刻度感。 */
    fun step() = fire(HapticFeedbackType.TextHandleMove)

    /** 拖动开始（越过启动阈值那一下）。 */
    fun dragStart() = fire(HapticFeedbackType.GestureThresholdActivate, HapticFeedbackType.SegmentTick)

    /** 拖动落定。 */
    fun dragEnd() = fire(HapticFeedbackType.GestureEnd, HapticFeedbackType.SegmentTick)

    /** 到达边界：列表甩到尽头、滑块触底。 */
    fun edge() = fire(HapticFeedbackType.GestureThresholdActivate, HapticFeedbackType.TextHandleMove)

    /** 删除、失败这类「拒绝」语义。 */
    fun reject() = fire(HapticFeedbackType.Reject, HapticFeedbackType.ContextClick)

    /** 键盘回车 / 输入提交。 */
    fun keyTap() = fire(HapticFeedbackType.KeyboardTap, HapticFeedbackType.TextHandleMove)

    private fun fire(type: HapticFeedbackType, fallback: HapticFeedbackType = type) {
        if (!enabled) return
        // 低版本认不得的类型会静默无反馈，统一换成同类里更老的那个
        feedback.performHapticFeedback(if (modernTypes) type else fallback)
    }

    companion object {
        /** 开关关掉时的实例（不再需要 LocalHapticFeedback）。 */
        val Disabled: XunjiHaptics = XunjiHaptics(
            feedback = object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
            },
            enabled = false,
        )
    }
}

/** 全应用共用的触感对象；默认关（没套主题的地方不会误振）。 */
val LocalXunjiHaptics = staticCompositionLocalOf { XunjiHaptics.Disabled }

/** 在应用根构造一次，配合 [LocalXunjiHaptics] 下发。 */
@Composable
fun rememberXunjiHaptics(enabled: Boolean): XunjiHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback, enabled) {
        if (enabled) XunjiHaptics(feedback, true) else XunjiHaptics.Disabled
    }
}

private const val PRE_SCROLL_RESET_THRESHOLD = 1.0f
private const val POST_FLING_AVAILABLE_VELOCITY_THRESHOLD = 1.0f
private const val POST_FLING_CONSUMED_VELOCITY_THRESHOLD = 25.0f

/**
 * 列表甩到边界时给一次触感（派生自 compose-miuix-ui / NexioUI 的 ScrollEndHaptic，Apache-2.0）。
 *
 * 只认甩动到边界那一瞬：正常滚动、有剩余内容可滚都不触发。
 * 触感对象从 [LocalXunjiHaptics] 现取，所以设置里的开关一律生效。
 */
fun Modifier.xunjiScrollEndHaptic(
    orientation: Orientation = Orientation.Vertical,
): Modifier = this then ScrollEndHapticElement(orientation)

private class ScrollEndHapticNode(
    private var orientation: Orientation,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    NestedScrollConnection {

    private val haptics: XunjiHaptics
        get() = currentValueOf(LocalXunjiHaptics)

    private enum class ScrollEndHapticState { Idle, TopBoundaryHit, BottomBoundaryHit }

    private var state = ScrollEndHapticState.Idle

    private val Offset.axis: Float
        get() = if (orientation == Orientation.Vertical) y else x

    private val Velocity.axis: Float
        get() = if (orientation == Orientation.Vertical) y else x

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!isAttached) return Offset.Zero
        val delta = available.axis
        // 从边界滚回内容里，状态复位，下次再撞边界还会振
        if (state == ScrollEndHapticState.TopBoundaryHit && delta < -PRE_SCROLL_RESET_THRESHOLD) {
            state = ScrollEndHapticState.Idle
        } else if (state == ScrollEndHapticState.BottomBoundaryHit && delta > PRE_SCROLL_RESET_THRESHOLD) {
            state = ScrollEndHapticState.Idle
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isAttached) return Velocity.Zero
        val availableAxis = available.axis
        val consumedAxis = consumed.axis
        // 向上/向左甩过头
        if (availableAxis > POST_FLING_AVAILABLE_VELOCITY_THRESHOLD &&
            abs(consumedAxis) < POST_FLING_CONSUMED_VELOCITY_THRESHOLD
        ) {
            if (state != ScrollEndHapticState.TopBoundaryHit) {
                haptics.edge()
                state = ScrollEndHapticState.TopBoundaryHit
            }
        }
        // 向下/向右甩过头
        else if (availableAxis < -POST_FLING_AVAILABLE_VELOCITY_THRESHOLD &&
            abs(consumedAxis) < POST_FLING_CONSUMED_VELOCITY_THRESHOLD
        ) {
            if (state != ScrollEndHapticState.BottomBoundaryHit) {
                haptics.edge()
                state = ScrollEndHapticState.BottomBoundaryHit
            }
        }
        return Velocity.Zero
    }

    override fun onAttach() {
        delegate(nestedScrollModifierNode(this, null))
    }

    override fun onDetach() {
        super.onDetach()
        state = ScrollEndHapticState.Idle
    }

    fun update(orientation: Orientation) {
        this.orientation = orientation
    }
}

private data class ScrollEndHapticElement(
    private val orientation: Orientation,
) : ModifierNodeElement<ScrollEndHapticNode>() {
    override fun create() = ScrollEndHapticNode(orientation)

    override fun update(node: ScrollEndHapticNode) {
        node.update(orientation)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "xunjiScrollEndHaptic"
        properties["orientation"] = orientation
    }
}
