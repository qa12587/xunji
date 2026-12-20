package com.xunji.note.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.xunji.note.data.AppLog

/**
 * 桌面小组件的入口；真正的绘制在 [XunjiWidget]。
 *
 * ⚠️ 这里的日志是**排查启动问题用的**（2026-12-20）：
 * 小组件刷新是「广播启动进程」的一种 —— 它走一遍 XunjiApplication.onCreate
 * （日志里就是一条「启动 v1.0」），却永远不会开界面、更不会有首帧；
 * 活儿干完（几百毫秒）进程就被系统回收，留给下次启动一个「启动标记没清」的假现场。
 * 所以每次刷新都记一行：下次看到「启动 v1.0 → 应用就绪 → 小组件刷新」却没有界面，
 * 就知道那是无害的后台进程，不是崩溃。updatePeriodMillis=30 分钟，量不大。
 */
class XunjiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AppLog.debug("小组件", "待办总览刷新 ${ids.size} 个")
        XunjiWidget.update(context)
    }

    override fun onEnabled(context: Context) {
        AppLog.debug("小组件", "待办总览刚被添加到桌面")
        XunjiWidget.update(context)
    }
}
