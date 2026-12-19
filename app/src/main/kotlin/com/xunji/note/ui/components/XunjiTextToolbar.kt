package com.xunji.note.ui.components

import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/**
 * 屏蔽**系统自带的文字选择浮条**（剪切 / 复制 / 粘贴 / 全选 / 朗读 那一排）。
 *
 * 为什么要屏蔽：寻记编辑器自己有划词浮层，系统那条又浮在选区上方，两个一起冒出来
 * 既挡正文又功能重复（用户两次截图反馈的就是系统那条）。
 *
 * ⚠️ 两个坑（2026-12-19 连踩两次，别再退回旧写法）：
 *
 *  1. **这条浮条不只有一条通路。** Compose 1.13 里同时存在
 *      · 老的 `LocalTextToolbar`（`BasicTextField` 读它，字节码里能看到 `getLocalTextToolbar`），
 *      · 以及**新的一套**：`LocalTextContextMenuToolbarProvider` / `LocalTextContextMenuDropdownProvider`
 *        （类型是 `TextContextMenuProvider`，`showTextContextMenu(dataProvider)`）。
 *     只接管老的那个，浮条照样出来 —— 三个必须一起接管。
 *
 *  2. **不能「有选区才换成一个不弹的实例」。** `BasicTextField` 会把取到的实例缓存住
 *     （`Composer.consume(LocalTextToolbar)` → `rememberedValue`），换实例的时机晚于它取值的时机，
 *     它手里还是旧的那个。正确做法：**从头到尾只提供同一个代理实例**，
 *     要不要屏蔽由它在「浮条要弹出来的那一刻」读状态决定（状态用 `rememberUpdatedState` 包着）。
 *
 * 调用方传 [blocked]：为真 = 吞掉系统浮条。
 * 目前用法是「有选区才吞」—— 没选区（只有光标）时留着系统的「粘贴」当入口。
 */
@Composable
fun SystemTextToolbarHidden(blocked: () -> Boolean, content: @Composable () -> Unit) {
    // 注意：这三个 current 必须在 provides 之前取（provides 之后就取到我们自己了）
    val platformToolbar = LocalTextToolbar.current
    val platformToolbarProvider = LocalTextContextMenuToolbarProvider.current
    val platformDropdownProvider = LocalTextContextMenuDropdownProvider.current

    val toolbarState = rememberUpdatedState(platformToolbar)
    val toolbarProviderState = rememberUpdatedState(platformToolbarProvider)
    val dropdownProviderState = rememberUpdatedState(platformDropdownProvider)
    val blockedState = rememberUpdatedState(blocked)

    // —— ① 老的 TextToolbar：单实例代理 ——
    val proxyToolbar = remember {
        object : TextToolbar {
            private fun isBlocked(): Boolean = blockedState.value.invoke()

            // 这一版 Compose（1.13）里 TextToolbar 有两个 showMenu 重载：
            // 4 参那个是抽象成员，5 参（多 onAutofillRequested）有默认实现 —— 两个都实现，稳。
            @Suppress("DEPRECATION")
            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
            ) {
                if (isBlocked()) return
                toolbarState.value.showMenu(
                    rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested,
                )
            }

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
                onAutofillRequested: (() -> Unit)?,
            ) {
                if (isBlocked()) return
                toolbarState.value.showMenu(
                    rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested,
                    onAutofillRequested,
                )
            }

            override fun hide() {
                toolbarState.value.hide()
            }

            override val status: TextToolbarStatus
                get() = if (isBlocked()) TextToolbarStatus.Hidden else toolbarState.value.status
        }
    }

    // —— ②③ 新的一套上下文菜单 provider：同样单实例代理 ——
    val proxyToolbarProvider = remember {
        DelegatingTextContextMenuProvider(
            // 这两个 Local 都是可空类型（默认 null）；rememberUpdatedState 包一层保证读到最新
            delegate = { toolbarProviderState.value },
            blocked = { blockedState.value.invoke() },
        )
    }
    val proxyDropdownProvider = remember {
        DelegatingTextContextMenuProvider(
            delegate = { dropdownProviderState.value },
            blocked = { blockedState.value.invoke() },
        )
    }

    CompositionLocalProvider(
        LocalTextToolbar provides proxyToolbar,
        LocalTextContextMenuToolbarProvider provides proxyToolbarProvider,
        LocalTextContextMenuDropdownProvider provides proxyDropdownProvider,
    ) {
        content()
    }
}

/** 一个只在「没被屏蔽」时把调用转给真正 provider 的壳（实例固定，判定在调用那一刻做）。 */
private class DelegatingTextContextMenuProvider(
    // 这两个 CompositionLocal 本身就是「可空」的（默认 null = 平台没提供），所以 delegate 也可空
    private val delegate: () -> TextContextMenuProvider?,
    private val blocked: () -> Boolean,
) : TextContextMenuProvider {
    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
        if (blocked()) return
        delegate()?.showTextContextMenu(dataProvider)
    }
}
