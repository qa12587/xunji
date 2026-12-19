package com.xunji.note.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.xunji.note.data.AppSettings

/**
 * 「小字提示」的分处开关。
 *
 * 一个总开关不够用：有人想让设置页干净、但顶栏标题下面的状态还想留着；
 * 也有人反过来。所以拆成三处，各自能关（总开关关掉时三处一起不显示）。
 */
const val SMALL_TEXT_SETTINGS = 0   // 设置页 / 各页面里那些说明性的第二行
const val SMALL_TEXT_TOP_BAR = 1    // 页面顶栏标题下方那行
const val SMALL_TEXT_MENU = 2       // 菜单 / 面板里的当前值（网格视图、创建时间…）

/** 三处的名字，设置页直接用这个列表长开关。 */
val smallTextSpotLabels = listOf("设置与页面里的说明", "顶栏标题下方", "菜单与面板的当前值")

/**
 * 当前生效的小字策略（由 XunjiTheme 下发）。
 *
 * 组件内部直接读它 —— 调用方忘了传 settings 也不会漏（历史上就漏过一整轮）。
 */
data class SmallTextPolicy(
    val enabled: Boolean,
    val hiddenSpots: Set<Int>,
) {
    fun hides(spot: Int): Boolean = enabled && spot in hiddenSpots

    companion object {
        /** 开关全关时的默认：什么都不藏。 */
        val None = SmallTextPolicy(false, emptySet())
    }
}

val LocalSmallTextPolicy = compositionLocalOf { SmallTextPolicy.None }

/** 这处小字是不是被藏了（给组件内部用）。 */
fun AppSettings.hidesSmallText(spot: Int): Boolean =
    hideSmallText && spot in hiddenSmallTextSpots

/**
 * 顶栏标题下方的小字。
 *
 * 被藏时返回空字符串——Miuix 的 TopAppBar 在 subtitle 为空时不渲染那一行，
 * 于是标题会更贴顶、界面更干净。
 */
fun subtitleOf(settings: AppSettings, text: String): String =
    if (settings.hidesSmallText(SMALL_TEXT_TOP_BAR)) "" else text

/**
 * 设置项／说明性的小字（Miuix 里各类组件的 summary）。
 *
 * 被藏时返回 null——这些组件的 summary 为 null 时整行不渲染。
 */
fun smallHint(settings: AppSettings, text: String?): String? =
    if (settings.hidesSmallText(SMALL_TEXT_SETTINGS) || text.isNullOrBlank()) null else text

/** 菜单 / 面板里“当前值”那种小字。 */
fun menuHint(settings: AppSettings, text: String?): String? =
    if (settings.hidesSmallText(SMALL_TEXT_MENU) || text.isNullOrBlank()) null else text
