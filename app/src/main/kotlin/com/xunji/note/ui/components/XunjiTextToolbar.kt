package com.xunji.note.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/**
 * 一个「什么都不做」的 [TextToolbar] —— 用来屏蔽**系统自带的文字选择浮条**
 * （剪切 / 复制 / 粘贴 / 全选 / 朗读 / 更多那一排）。
 *
 * 为什么要屏蔽：寻记编辑器自己有划词浮层（贴底那排：复制·剪切·全选·格式·待办·朗读·分享·删除），
 * 系统那条又浮在选区上方，两个一起冒出来既挡正文又功能重复（用户截图反馈的就是系统那条）。
 *
 * 落地方式：`BasicTextField` 弹浮条时会调 `showMenu(rect, …)`，这里直接吞掉；
 * `hide()` 也照常（没有可关的）。注意它只影响**包在里面**的输入框。
 */
private val NoSystemTextToolbar: TextToolbar = object : TextToolbar {
    // 这一版 Compose（1.13）里 TextToolbar 有两个 showMenu 重载：
    // 带 onAutofillRequested 的那个有默认实现，不带的那个是抽象成员 —— 两个都实现，稳。
    @Suppress("DEPRECATION")
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?,
    ) = Unit

    override fun hide() = Unit

    override val status: TextToolbarStatus
        get() = TextToolbarStatus.Hidden
}

/**
 * 把包在里面的输入框的**系统文字选择浮条**换成「不弹」。
 *
 * [hidden] 为 false 时保持系统原样 —— 这个开关很关键：
 *   · **有选区**时寻记自己的划词浮层已经浮上来了 → 屏蔽系统那条（就是这个函数的主要用途）；
 *   · **只有光标**（没选字）时我们那排不会出现 → 必须留着系统浮条，
 *     否则「长按光标 → 粘贴」这条唯一的路就没入口了。
 */
@Composable
fun SystemTextToolbarHidden(hidden: Boolean, content: @Composable () -> Unit) {
    // 注意：LocalTextToolbar.current 要在 provides 外面取（取到的是平台那套）
    val platform = LocalTextToolbar.current
    CompositionLocalProvider(
        LocalTextToolbar provides if (hidden) NoSystemTextToolbar else platform,
    ) {
        content()
    }
}
