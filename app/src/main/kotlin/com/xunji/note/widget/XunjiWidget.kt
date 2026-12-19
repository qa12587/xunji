package com.xunji.note.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.xunji.note.MainActivity
import com.xunji.note.R
import com.xunji.note.data.AppGraph
import com.xunji.note.data.PendingIntake
import com.xunji.note.util.formatFriendly
import com.xunji.note.util.TodoNotification

/**
 * 桌面小组件：把「还没做完的待办」摆到桌面上。
 *
 * 用 RemoteViews（不是 Compose）—— 桌面小组件只能这么写。
 * 条目用 4 个固定 TextView（widget_row1..4），按实际条数显隐，
 * 这样不用远程动态加子 View，稳。
 */
object XunjiWidget {

    private const val MAX_ROWS = 4

    /** 通知桌面把两个寻记小组件都重画一遍（没有小组件时对应的那部分直接跳过）。 */
    fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return

        val todoIds = manager.getAppWidgetIds(ComponentName(context, XunjiWidgetProvider::class.java))
        if (todoIds.isNotEmpty()) {
            build(context)?.let { views ->
                todoIds.forEach { id -> runCatching { manager.updateAppWidget(id, views) } }
            }
        }

        val noteIds = manager.getAppWidgetIds(
            ComponentName(context, XunjiNoteWidgetProvider::class.java),
        )
        if (noteIds.isNotEmpty()) {
            buildLatest(context)?.let { views ->
                noteIds.forEach { id -> runCatching { manager.updateAppWidget(id, views) } }
            }
        }
    }

    private fun build(context: Context): RemoteViews? {
        val repo = runCatching { AppGraph.repo }.getOrNull() ?: return null
        val notes = repo.notes.value
        val views = RemoteViews(context.packageName, R.layout.widget_xunji)

        val pending = TodoNotification.pendingTodos(notes)
        val shown = pending.take(MAX_ROWS)

        views.setTextViewText(
            R.id.widget_title,
            if (pending.isEmpty()) "寻记" else "还有 ${pending.size} 项待办",
        )
        views.setViewVisibility(R.id.widget_empty, if (pending.isEmpty()) View.VISIBLE else View.GONE)

        val rowIds = listOf(R.id.widget_row1, R.id.widget_row2, R.id.widget_row3, R.id.widget_row4)
        rowIds.forEachIndexed { index, id ->
            val item = shown.getOrNull(index)
            if (item == null) {
                views.setViewVisibility(id, View.GONE)
            } else {
                views.setViewVisibility(id, View.VISIBLE)
                views.setTextViewText(id, "☐  ${item.second}")
            }
        }

        val openApp = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setOnClickPendingIntent(R.id.widget_title, openApp)
        views.setOnClickPendingIntent(R.id.widget_empty, openApp)
        return views
    }
}

/**
 * 第二个小组件：最近改过的那条笔记。
 *
 * 点它直接进那条笔记的编辑器 —— 靠 Intent extra 带笔记 id 进去
 * （MainActivity 读 extra → PendingIntake.offerOpenNote → XunjiApp 跳转）。
 * requestCode 用 id 的 hashCode，保证不同笔记的 PendingIntent 不会互相顶掉。
 */
private fun buildLatest(context: Context): RemoteViews? {
    val repo = runCatching { AppGraph.repo }.getOrNull() ?: return null
    val latest = repo.notes.value
        .filter { !it.isDeleted && !it.archived }
        .maxByOrNull { it.updatedAt }

    val views = RemoteViews(context.packageName, R.layout.widget_xunji_note)
    views.setTextViewText(
        R.id.note_widget_title,
        latest?.displayTitle ?: "还没有笔记",
    )
    views.setTextViewText(
        R.id.note_widget_body,
        latest?.preview?.replace("\n", " ")?.take(120).orEmpty(),
    )
    views.setTextViewText(
        R.id.note_widget_time,
        latest?.let { "改动于 " + formatFriendly(it.updatedAt) }.orEmpty(),
    )

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        latest?.let { putExtra(PendingIntake.EXTRA_OPEN_NOTE, it.id) }
    }
    val pending = PendingIntent.getActivity(
        context,
        latest?.id?.hashCode() ?: 2,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.note_widget_root, pending)
    views.setOnClickPendingIntent(R.id.note_widget_title, pending)
    return views
}
