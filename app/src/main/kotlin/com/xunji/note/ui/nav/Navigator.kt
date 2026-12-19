package com.xunji.note.ui.nav

import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey

/** 极简导航封装：底部标签用 replace，详情页用 push。 */
class Navigator(val backStack: NavBackStack) {

    fun push(route: NavKey) {
        if (backStack.lastOrNull() == route) return
        backStack.add(route)
    }

    fun replace(route: NavKey) {
        when {
            backStack.isEmpty() -> backStack.add(route)
            backStack.size == 1 -> backStack[0] = route
            else -> {
                backStack.removeAt(backStack.lastIndex)
                backStack.add(route)
            }
        }
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    fun current(): NavKey? = backStack.lastOrNull()
}
