package com.xunji.note.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.xunji.note.MainActivity
import com.xunji.note.R
import com.xunji.note.data.AppLog
import com.xunji.note.data.AppSettings
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind

/**
 * 待办常驻通知。
 *
 * 开着的时候，通知栏常驻一条「还有 N 项待办」，点它直接进寻记；
 * 所有待办都清空了这条通知自己消失 —— 不用手动关。
 *
 * 不做后台轮询：每次笔记或设置变化时由界面侧调一次 [refresh]（见 XunjiApp）。
 * 这样既省电，也不会出现「通知里是旧数据」的情况。
 */
object TodoNotification {

    private const val CHANNEL_ID = "xunji_todo"
    private const val NOTIFICATION_ID = 8841

    /** 通知栏里最多列几项（再多就折叠成「等 N 项」） */
    private const val MAX_LINES = 4

    /** 所有待办笔记里还没勾掉的事项。 */
    fun pendingTodos(notes: List<Note>): List<Pair<String, String>> =
        notes.asSequence()
            .filter { !it.isDeleted && !it.archived && it.kind == NoteKind.Todo }
            .flatMap { note ->
                note.todos.asSequence()
                    .filter { !it.done && it.text.isNotBlank() }
                    .map { (note.title.ifBlank { "待办清单" }) to it.text.trim() }
            }
            .toList()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "待办提醒",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "常驻显示还没做完的待办事项"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    /** 按当前设置与数据刷新（或撤掉）这条常驻通知。 */
    fun refresh(context: Context, settings: AppSettings, notes: List<Note>) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!settings.todoNotification) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // 没给通知权限就没法常驻，静默跳过（设置页那个开关会引导用户授权）
            return
        }
        val pending = pendingTodos(notes)
        if (pending.isEmpty()) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        ensureChannel(context)

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val shown = pending.take(MAX_LINES)
        val body = buildString {
            shown.forEachIndexed { index, (note, text) ->
                if (index > 0) append('\n')
                append("☐ ").append(text)
            }
            if (pending.size > shown.size) {
                append("\n…等 ").append(pending.size).append(" 项")
            }
        }

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notify_todo)
            .setContentTitle("还有 ${pending.size} 项待办没做完")
            .setContentText(shown.firstOrNull()?.second ?: body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(openApp)
            .build()

        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onFailure { AppLog.warn("通知", "待办常驻通知发送失败：${it.message}") }
    }

    /** 设置里关掉这个开关时调用，把已发出去的通知撤掉。 */
    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
