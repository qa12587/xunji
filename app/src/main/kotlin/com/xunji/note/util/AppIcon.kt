package com.xunji.note.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.xunji.note.data.AppLog

/**
 * 应用图标切换。
 *
 * Android 只能靠 `activity-alias` 提供多套图标：这里每个别名一套 launcher 入口，
 * 同一时刻**只允许一个处于 enabled**，切到哪个，桌面就显示哪套图标。
 *
 * 注意：切换后系统刷新桌面通常要几秒；部分桌面需要重启才会重排，这属于系统行为。
 */
enum class AppIconVariant(val suffix: String, val label: String) {
    /** 经典蓝（历史默认）。 */
    Blue(".LauncherBlue", "经典蓝"),

    /** 琥珀橙（参照小米笔记那套）。 */
    Amber(".LauncherAmber", "琥珀橙"),
}

object AppIcon {

    private fun component(context: Context, variant: AppIconVariant): ComponentName =
        ComponentName(context.packageName, context.packageName + variant.suffix)

    /** 当前生效的那套（读组件状态；未设置过时按默认蓝算）。 */
    fun current(context: Context): AppIconVariant {
        val pm = context.packageManager
        AppIconVariant.entries.forEach { variant ->
            val state = pm.getComponentEnabledSetting(component(context, variant))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return variant
        }
        return AppIconVariant.Blue
    }

    /**
     * 切到 [variant]：先开目标、再关其它的（中间会有极短的重叠，但避免出现"一个都不开"导致图标消失）。
     *
     * @return 是否真的发生了切换
     */
    fun apply(context: Context, variant: AppIconVariant): Boolean {
        val pm = context.packageManager
        if (current(context) == variant) return false
        val flags = PackageManager.DONT_KILL_APP
        runCatching {
            pm.setComponentEnabledSetting(
                component(context, variant),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                flags,
            )
        }.onFailure {
            AppLog.error("图标", "启用 ${variant.label} 失败", it)
            return false
        }
        AppIconVariant.entries.filter { it != variant }.forEach { other ->
            runCatching {
                pm.setComponentEnabledSetting(
                    component(context, other),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    flags,
                )
            }.onFailure { AppLog.warn("图标", "停用 ${other.label} 失败", it) }
        }
        AppLog.info("图标", "应用图标切换为「${variant.label}」")
        return true
    }
}
