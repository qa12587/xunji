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
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.AppSettings
import com.xunji.note.data.BackupManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

private const val DAY_MS = 24 * 60 * 60 * 1000L

/**
 * 定时备份：在设定的时间点自动把笔记传到 WebDAV（坚果云）。
 *
 * 用 AlarmManager 定一个闹钟，到点由 [AutoBackupReceiver] 干活，干完自己排下一次；
 * 频率（每天 / 每 3 天 / 每周）靠「下一次 = 上次 + N 天」保证。
 */
object AutoBackupScheduler {
    const val CHANNEL_ID = "xunji_backup"
    private const val REQUEST_CODE = 0x5A0100

    /** 备份间隔天数：0 = 每天，1 = 每 3 天，2 = 每周。 */
    fun intervalDays(settings: AppSettings): Int = when (settings.autoBackupInterval) {
        1 -> 3
        2 -> 7
        else -> 1
    }

    fun intervalLabel(index: Int): String = when (index) {
        1 -> "每 3 天"
        2 -> "每周"
        else -> "每天"
    }

    /** 下一次该备份的时刻。 */
    fun nextTriggerAt(settings: AppSettings, from: Long = System.currentTimeMillis()): Long {
        val days = intervalDays(settings)
        val calendar = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, settings.autoBackupHour.coerceIn(0, 23))
            set(Calendar.MINUTE, settings.autoBackupMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var at = calendar.timeInMillis
        if (at <= from) at += days * DAY_MS
        val last = settings.lastBackupAt
        if (last > 0) {
            val earliestNext = last + days * DAY_MS
            while (at < earliestNext) at += days * DAY_MS
        }
        return at
    }

    fun canRun(settings: AppSettings): Boolean =
        settings.autoBackup && settings.webdavServer.isNotBlank() &&
            settings.webdavUser.isNotBlank() && settings.webdavPassword.isNotBlank()

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.cancel(pending(context, 0L))
    }

    /** 按当前设置排下一次；关了或账号不全就取消。 */
    fun schedule(context: Context, settings: AppSettings, from: Long = System.currentTimeMillis()) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        if (!canRun(settings)) {
            alarm.cancel(pending(context, 0L))
            return
        }
        val at = nextTriggerAt(settings, from)
        val pi = pending(context, at)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }.onFailure {
            alarm.set(AlarmManager.RTC_WAKEUP, at, pi)
        }
        AppLog.debug("备份", "定时备份已排期：${formatTime(settings)}（${intervalLabel(settings.autoBackupInterval)}）")
    }

    fun formatTime(settings: AppSettings): String =
        "%02d:%02d".format(
            settings.autoBackupHour.coerceIn(0, 23),
            settings.autoBackupMinute.coerceIn(0, 59),
        )

    fun formatAt(at: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = at }
        return "%d-%02d-%02d %02d:%02d".format(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH),
            c.get(Calendar.HOUR_OF_DAY),
            c.get(Calendar.MINUTE),
        )
    }

    private fun pending(context: Context, at: Long): PendingIntent {
        val intent = Intent(context, AutoBackupReceiver::class.java).apply {
            if (at > 0) putExtra("at", at)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
    }
}

/** 到点：跑一次备份，然后排下一次。 */
class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = AppGraph.repo
                val settings = repo.settings.value
                if (!AutoBackupScheduler.canRun(settings)) {
                    AutoBackupScheduler.cancel(appContext)
                    return@launch
                }
                AppLog.info("备份", "定时备份开始")
                val text = BackupManager(appContext, repo).backupNow(settings)
                AppLog.info("备份", "定时备份：$text")
                notifyResult(appContext, text)
            } catch (t: Throwable) {
                AppLog.warn("备份", "定时备份失败：${t.message}")
                notifyResult(appContext, "定时备份失败：${t.message ?: "未知错误"}")
            } finally {
                runCatching {
                    AutoBackupScheduler.schedule(appContext, AppGraph.repo.settings.value)
                }
                result.finish()
            }
        }
    }

    private fun notifyResult(context: Context, text: String) {
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getActivity(context, 0x5A0101, open, flags)
        val notification = NotificationCompat.Builder(context, AutoBackupScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("寻记 · 定时备份")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(0x5A0101, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(AutoBackupScheduler.CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                AutoBackupScheduler.CHANNEL_ID,
                "定时备份",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "定时备份的结果通知" },
        )
    }
}
