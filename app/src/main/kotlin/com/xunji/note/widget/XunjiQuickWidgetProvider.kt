package com.xunji.note.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.xunji.note.MainActivity
import com.xunji.note.R
import com.xunji.note.data.AppLog
import com.xunji.note.data.PendingIntake

/**
 * 两个「快速新建」桌面小部件（对齐小米笔记的「新建笔记 / 新建待办」小部件）：
 *  · [XunjiNewNoteWidgetProvider]：点一下直接进「新建笔记」
 *  · [XunjiNewTodoWidgetProvider]：点一下直接进「新建待办」
 *
 * 复用已有的快捷方式动作（[PendingIntake.ACTION_NEW_NOTE] / [ACTION_NEW_TODO]），
 * 它们已经在 `MainActivity.handleIntake` 里处理了，所以这里只负责摆一个可点的方块。
 */
private fun update(
    context: Context,
    manager: AppWidgetManager,
    ids: IntArray,
    todo: Boolean,
) {
    val action = if (todo) PendingIntake.ACTION_NEW_TODO else PendingIntake.ACTION_NEW_NOTE
    val label = if (todo) "新建待办" else "新建笔记"
    ids.forEach { id ->
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        // requestCode 用 id，免得两个小部件的 PendingIntent 互相顶掉
        val pi = PendingIntent.getActivity(
            context,
            id + if (todo) 10000 else 20000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val views = RemoteViews(context.packageName, R.layout.widget_xunji_new).apply {
            setTextViewText(R.id.new_widget_label, label)
            setImageViewResource(
                R.id.new_widget_icon,
                if (todo) R.drawable.ic_shortcut_todo else R.drawable.ic_shortcut_note,
            )
            setOnClickPendingIntent(R.id.new_widget_root, pi)
        }
        manager.updateAppWidget(id, views)
    }
    AppLog.debug("小组件", "快速新建（$label）已刷新 ${ids.size} 个")
}

/** 桌面小部件：新建笔记。 */
class XunjiNewNoteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        update(context, manager, ids, todo = false)
}

/** 桌面小部件：新建待办。 */
class XunjiNewTodoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        update(context, manager, ids, todo = true)
}
