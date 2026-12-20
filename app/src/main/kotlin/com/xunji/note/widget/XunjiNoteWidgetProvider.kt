package com.xunji.note.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.xunji.note.data.AppLog

/**
 * 桌面小组件「最新笔记」的入口；真正的绘制在 [XunjiWidget]。
 *
 * ⚠️ 同 [XunjiWidgetProvider]：这里的每次刷新都记一行，用来区分
 * 「广播拉起的无害后台进程」和「真的启动崩溃」。
 */
class XunjiNoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AppLog.debug("小组件", "最新笔记刷新 ${ids.size} 个")
        XunjiWidget.update(context)
    }

    override fun onEnabled(context: Context) {
        AppLog.debug("小组件", "最新笔记刚被添加到桌面")
        XunjiWidget.update(context)
    }
}
