package com.xunji.note.util

import android.view.Choreographer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.xunji.note.data.AppLog

/**
 * 帧率采样：每 5 秒统计一次当前页面的帧率，只有掉到 45fps 以下才记一条日志（免得刷屏）。
 *
 * 用 Choreographer 的帧回调，不额外驱动重绘。
 *
 * ⚠️ 2026-12-19 修：**要区分「真的卡」和「界面根本没在前台」**。
 * 界面退到后台时系统不再派发 vsync，帧回调跟着停，这一窗口就会被算成 0~5 fps；
 * 直接记成「笔记 1 fps」会让人误以为卡成幻灯片（用户的日志里就有 6 条这种）。
 * 所以记录时带上界面是不是 RESUMED：不在前台的一律标注「界面未在前台」。
 */
@Composable
fun FpsLogger(pageName: String, enabled: Boolean = false) {
    // 没开就完全不挂帧回调（连 DisposableEffect 都不进）—— 开关默认是关的
    if (!enabled) return
    val nameState = rememberUpdatedState(pageName)
    // 生命周期读的是实时值（doFrame 里现读现取），不是组合时快照
    val owner = LocalLifecycleOwner.current
    val ownerState = rememberUpdatedState(owner)
    DisposableEffect(Unit) {
        val choreographer = Choreographer.getInstance()
        var frames = 0L
        var windowStart = 0L
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (windowStart == 0L) windowStart = frameTimeNanos
                frames++
                val elapsed = frameTimeNanos - windowStart
                if (elapsed >= 5_000_000_000L) {
                    val fps = (frames * 1_000_000_000L / elapsed).toInt()
                    if (fps < 45) {
                        val foreground = ownerState.value.lifecycle.currentState
                            .isAtLeast(Lifecycle.State.RESUMED)
                        AppLog.add(
                            "帧率",
                            if (foreground) {
                                "${nameState.value} $fps fps"
                            } else {
                                "${nameState.value} $fps fps（界面未在前台）"
                            },
                        )
                    }
                    frames = 0
                    windowStart = frameTimeNanos
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose { choreographer.removeFrameCallback(callback) }
    }
}
