package com.xunji.note.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** 桌面小组件的入口；真正的绘制在 [XunjiWidget]。 */
class XunjiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        XunjiWidget.update(context)
    }

    override fun onEnabled(context: Context) {
        XunjiWidget.update(context)
    }
}
