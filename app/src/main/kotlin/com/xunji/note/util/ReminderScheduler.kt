package com.xunji.note.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.xunji.note.MainActivity
import com.xunji.note.R
import com.xunji.note.data.AppLog
import com.xunji.note.data.Note

/**
 * 笔记提醒（抄小米笔记的「提醒时间 / 取消提醒」）。
 *
 * 用 AlarmManager 定一个精确闹钟，到点由 [ReminderReceiver] 弹通知；
 * 点通知直接回到 App。重开 App 时会把未来的提醒重新排一遍（系统重启后也会）。
 */
object ReminderScheduler {
    const val CHANNEL_ID = "xunji_reminder"
    private const val REQUEST_BASE = 0x5A0000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "笔记提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "到点提醒你查看这条笔记" },
        )
    }

    fun schedule(context: Context, note: Note) {
        val at = note.reminderAt
        if (at <= System.currentTimeMillis()) return
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("noteId", note.id)
            putExtra("title", note.displayTitle)
            putExtra("content", note.preview.take(120))
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_BASE + note.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
        }
        AppLog.add("提醒", "已设定提醒「${note.displayTitle}」")
    }

    fun cancel(context: Context, noteId: String) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_BASE + noteId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarm.cancel(pending)
    }
}

/** 闹钟到点：弹一条通知。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getStringExtra("noteId").orEmpty()
        val title = intent.getStringExtra("title").orEmpty()
        val content = intent.getStringExtra("content").orEmpty()

        // 排查启动问题用：闹钟也是「广播拉起进程」的一种，会留下一条「启动 v1.0」但不含界面。
        AppLog.debug("提醒", "闹钟到点「${title.ifBlank { "未命名" }}」")

        ReminderScheduler.ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("noteId", noteId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getActivity(context, noteId.hashCode(), open, flags)

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            // 用单色矢量图标：自适应图标当通知小图标在部分 ROM 上会出问题
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (title.isBlank()) "笔记提醒" else title)
            .setContentText(content.ifBlank { "点一下打开这条笔记" })
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(noteId.hashCode(), notification)
        } catch (_: SecurityException) {
            // 没给通知权限就算了，静默跳过
        }
    }
}
