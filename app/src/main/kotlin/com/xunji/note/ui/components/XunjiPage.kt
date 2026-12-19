package com.xunji.note.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.Scaffold

/**
 * 页面壳：等价于 [Scaffold]，但**把内容单独录进一层用来做玻璃采样**。
 *
 * 为什么必须这样（2026-12-18 真机确诊的闪退真因）：
 *
 * 之前顶栏那条模糊带是画在页面内容**里面**的，而它采样的是「整页」那一层 ——
 * 于是这一层里包含了它自己：录制这一层时，带子又去读这一层，
 * 形成**自我引用的反馈**；再叠加当时用的「每帧重录」，每帧都会把上一帧的自己画进去，
 * 最终把进程拖死（原生崩溃，Java 侧一点痕迹都没有）。
 *
 * 对照 Pexiov：它的顶栏在内容层**外面**（Scaffold 的 topBar 槽），内容单独录一层，
 * 顶栏采样那一层但永不采到自己 —— 所以它一直没事。这里就是把结构改成和它一样：
 *
 *  - [topBar] 画在录制层**之外**，采样 [LocalScreenBackdrop]（= 下面内容那一层）；
 *  - [content] 在录制层**之内**，不含任何玻璃件 → 采样链不闭环。
 */
/**
 * 「页面正在动」的共享刻度：由 [XunjiPage] 在重录采样层时顺手写一笔。
 *
 * 外层那个页面层（底栏 / 弹层 / 卡片采它）就靠它决定要不要重录 —— 静止时完全不重录。
 * 用普通 volatile 变量而不是 Compose 状态：它是「读取判据」，不需要触发重组，
 * 也不该在绘制期写 Compose 状态。
 */
object XunjiSceneTick {
    @Volatile
    var value: Float = 0f
}

@Composable
fun XunjiPage(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = Color.Transparent,
    /**
     * 内容滚动刻度（绘制期读取；**变了才重录**采样层）。
     *
     * 各页传 `{ xunjiScrollTick(listState) }`（或 ScrollState 版本）即可。
     * 静止时不重录 —— 这是性能关键：以前 alwaysRecord 每帧重录整页，
     * 实测掉到 7~10 fps。
     */
    recordProgress: (() -> Float)? = null,
    /**
     * 内容本身的信号（绘制期读取）：**不滚动但内容变了**的页面要传。
     *
     * 比如编辑器打字、待办勾选 —— 这类变化不会让 [recordProgress] 变，
     * 不传的话玻璃会定格在旧画面上。
     * 要求：便宜（每帧都会读一次），比如各种 `length / size / count` 的加权和。
     */
    extraRecordSignal: (() -> Float)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    // 每页一层：只录内容，不含顶栏
    val screenBackdrop = rememberLayerBackdrop()
    val lastProgress = remember { mutableFloatStateOf(Float.NaN) }
    val lastExtra = remember { mutableFloatStateOf(Float.NaN) }
    val progressState = rememberUpdatedState(recordProgress)
    val extraState = rememberUpdatedState(extraRecordSignal)
    // mustRecord 只建一次：在 draw 阶段读这两个信号，任何一个变了才让采样层重录
    val mustRecord: () -> Boolean = remember {
        {
            val read = progressState.value
            val readExtra = extraState.value
            if (read == null && readExtra == null) {
                // 没给任何判据 → 只能每帧录（安全但费；正常页面都会给）
                true
            } else {
                val v = read?.invoke() ?: 0f
                val e = readExtra?.invoke() ?: 0f
                val changed = v != lastProgress.floatValue || e != lastExtra.floatValue
                lastProgress.floatValue = v
                lastExtra.floatValue = e
                // 顺手告诉外层页面层「内容动了」，它才知道要不要跟着重录
                if (changed) XunjiSceneTick.value = v + e
                changed
            }
        }
    }

    CompositionLocalProvider(LocalScreenBackdrop provides screenBackdrop) {
        Scaffold(
            modifier = modifier,
            containerColor = containerColor,
            topBar = topBar,
            bottomBar = bottomBar,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // 只在这个内容层里录一张，且**只在进度变化时重录**（mustRecord）。
                    // 这一层里没有任何玻璃件，所以重录也不会形成自我引用。
                    .layerBackdrop(screenBackdrop, mustRecord = mustRecord),
            ) {
                content(padding)
            }
        }
    }
}
