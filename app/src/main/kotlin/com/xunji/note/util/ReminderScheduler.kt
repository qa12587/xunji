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
import com.xunji.note.data.Note
import com.xunji.note.data.PendingIntake
import com.xunji.note.data.StartupGuard
import com.xunji.note.data.ReminderRepeat
import java.util.Calendar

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
        // ⚠️ 不再「已存在就 return」：渠道建好之后是可以在系统设置里被改的，
        // 而新增的 lockscreenVisibility 只有重新 create 才会写进去（同名渠道会被更新）。
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "笔记提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "到点提醒你查看这条笔记"
                // 锁屏上要能看到内容（用户 2026-12-21：「锁屏了应该能显示提醒」）
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                enableLights(true)
            },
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

    /**
     * 算出**下一次该响的时间**（严格晚于 [now]）。
     *
     * @param base 基准时刻（用户选的那个时间点）
     * @param repeat [ReminderRepeat] 的值
     * @return 未来的时刻；0 = 没有下一次（不重复且已经过去）
     */
    fun nextOccurrence(base: Long, repeat: Int, now: Long): Long {
        if (base <= 0L) return 0L
        when (ReminderRepeat.normalize(repeat)) {
            ReminderRepeat.ONCE -> return if (base > now) base else 0L

            ReminderRepeat.DAILY, ReminderRepeat.WEEKLY -> {
                val stepDays = if (repeat == ReminderRepeat.WEEKLY) 7 else 1
                // 先按天数粗算要跳过多少次，再**从 base 整体平移**：
                // 逐次累加在跨夏令时/月末时会把钟点漂掉。
                var n = (((now - base) / (stepDays * 86_400_000L)) + 1).coerceAtLeast(0L)
                var t = shift(base, Calendar.DAY_OF_MONTH, (n * stepDays).toInt())
                var guard = 0
                while (t <= now && guard < 1000) {
                    n++
                    t = shift(base, Calendar.DAY_OF_MONTH, (n * stepDays).toInt())
                    guard++
                }
                return if (t > now) t else 0L
            }

            else -> {
                // 每月 / 每年：**始终从 base 整体平移 k 个单位**。
                // ⚠️ 不能逐次累加：1 月 31 日先加一个月会被夹到 2 月 28 日，
                //    再加一个月就成了 3 月 28 日 —— 每过一个短月，日期就往回漂。
                val unit = if (repeat == ReminderRepeat.MONTHLY) Calendar.MONTH else Calendar.YEAR
                var k = 1
                var t = base
                while (t <= now && k <= 1000) {
                    t = shift(base, unit, k)
                    k++
                }
                return if (t > now) t else 0L
            }
        }
    }

    /** 从 [base] 整体平移 [amount] 个 [field]（不是从「上一次算出来的时间」再平移）。 */
    private fun shift(base: Long, field: Int, amount: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = base }
        cal.add(field, amount)
        return cal.timeInMillis
    }

    /**
     * 通知被系统关掉了吗？
     *
     * 闹钟照样会响、[ReminderReceiver] 也会跑，但用户**什么都看不到**（13+ 的通知权限被拒、
     * 或用户在系统设置里关了寻记的通知）。这种情况必须告诉用户，否则又是一句「提醒无效」。
     */
    fun notificationsBlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return true
        }
        return !NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * 把所有**还没到点**的提醒重新交给系统闹钟。
     *
     * 两个时机必须调：① 应用启动（[com.xunji.note.XunjiApplication]）；
     * ② **开机完成 / 应用被更新**（[BootReceiver]）—— 系统的闹钟在重启后会清空，
     * 不重排的话「设了提醒、然后手机重启过」就再也不会响（2026-12-21 补上这一环）。
     */
    fun rescheduleAll(context: Context) {
        val now = System.currentTimeMillis()
        var advanced = 0
        val pending = AppGraph.repo.notes.value
            .filter { it.reminderAt > 0L }
            .mapNotNull { note ->
                // 还没到点的：照旧排上
                if (note.reminderAt > now) return@mapNotNull note
                // 已经过去的：不重复的就不用管了；重复的必须**往前推到下一个未来时刻** ——
                // 否则它永远停在过去，下次开机 / 下次打开 App 都不会再响。
                if (ReminderRepeat.normalize(note.reminderRepeat) == ReminderRepeat.ONCE) {
                    return@mapNotNull null
                }
                val next = nextOccurrence(note.reminderAt, note.reminderRepeat, now)
                if (next <= 0L) return@mapNotNull null
                AppGraph.repo.advanceReminder(note.id, next)
                advanced++
                note.copy(reminderAt = next)
            }
        pending.forEach { schedule(context, it) }
        if (pending.isNotEmpty()) {
            AppLog.info(
                "提醒",
                "重排 ${pending.size} 条未来提醒" +
                    if (advanced > 0) "（其中 $advanced 条是已错过的重复提醒，已推到下一次）" else "",
            )
        }
    }
}

/**
 * 开机 / 应用更新后重排提醒与自动备份。
 *
 * 为什么要它：AlarmManager 的闹钟**不跨重启**。以前只有「打开 App」时才会重排
 * （[com.xunji.note.XunjiApplication] 里那一段），于是「设了提醒 → 重启过手机 → 到点没动静」，
 * 在用户看来就是提醒功能失效。这里接系统的 BOOT_COMPLETED / MY_PACKAGE_REPLACED 补上。
 *
 * 进程由系统拉起时会先跑 Application.onCreate（AppGraph / AppLog 都已就绪），
 * 所以这里可以直接用 AppGraph.repo。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        AppLog.info("提醒", "开机/更新广播（${intent.action}）：重排提醒与自动备份")
        // ⚠️ 顺手清掉「正在启动」标记并把连续失败计数清零（2026-12-24）：
        //    开机重启同样会杀掉进程、把启动标记留下来；不清的话，下次打开 App 会被判成
        //    「上次没走完首帧」，连着两次还会把材质降成纯色。
        //    （装包那条路由 XunjiApplication 用「包的最后更新时间」拦；这里管开机重启。）
        runCatching { StartupGuard.markBooted(context) }
        runCatching { StartupGuard.stage(context, "开机/更新广播") }
        runCatching { ReminderScheduler.ensureChannel(context) }
        runCatching { ReminderScheduler.rescheduleAll(context) }
        runCatching { AutoBackupScheduler.schedule(context, AppGraph.repo.settings.value) }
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
            // ⚠️ key 必须是 [PendingIntake.EXTRA_OPEN_NOTE]（2026-12-21 修）。
            // 这里原来写的是 "noteId"，而 MainActivity 读的是
            // `PendingIntake.EXTRA_OPEN_NOTE`（= "com.xunji.note.extra.OPEN_NOTE"）——
            // 两个字符串对不上，于是**点提醒通知只会打开 App 主页，不会进那条笔记**。
            putExtra(PendingIntake.EXTRA_OPEN_NOTE, noteId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getActivity(context, noteId.hashCode(), open, flags)

        // —— 锁屏也要「跳出来」：fullScreenIntent 指向 ReminderActivity ——
        // 只发普通通知的话，锁屏状态下它只是躺在通知栏里，不亮屏、也不弹出来；
        // 系统给闹钟/来电的标准做法就是 fullScreenIntent + 一个 showWhenLocked 的界面。
        val fullScreenIntent = Intent(context, com.xunji.note.ReminderActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("noteId", noteId)
            putExtra("title", title)
            putExtra("content", content)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            // 请求码和「点通知打开 App」那个错开，否则两个 PendingIntent 会互相覆盖
            noteId.hashCode() xor 0x7F00,
            fullScreenIntent,
            flags,
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            // 用单色矢量图标：自适应图标当通知小图标在部分 ROM 上会出问题
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (title.isBlank()) "笔记提醒" else title)
            .setContentText(content.ifBlank { "点一下打开这条笔记" })
            .setAutoCancel(true)
            .setContentIntent(pending)
            // ★ 锁屏可见 + 亮屏弹出（用户：「锁屏了应该能显示提醒」）
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPending, true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(noteId.hashCode(), notification)
            // 成不成功要能查：锁屏不显示时，先看这条日志——是压根没发出去，
            // 还是发出去了但被系统拦了（通知权限 / 免打扰 / 锁屏通知被关）。
            AppLog.info(
                "提醒",
                "通知已发出：noteId=$noteId｜通知权限=" +
                    (if (ReminderScheduler.notificationsBlocked(context)) "被关闭" else "允许") +
                    "｜全屏亮屏=已请求",
            )
        } catch (e: SecurityException) {
            // 没给通知权限就算了，静默跳过
            AppLog.warn("提醒", "通知被系统拒绝（SecurityException）：${e.message}")
        }

        // —— 重复提醒：响过之后把「下一次」排上 ——
        // 不做这一步的话，「每天」的提醒只会响一次，用户看来就是「设了重复也没用」。
        // 顺手把笔记里的 reminderAt 推到下一次（advanceReminder **不动 updatedAt**），
        // 于是界面上「还有没有生效的提醒」的判断跟着自动更新。
        runCatching {
            val note = AppGraph.repo.findNote(noteId) ?: return@runCatching
            if (ReminderRepeat.normalize(note.reminderRepeat) == ReminderRepeat.ONCE) return@runCatching
            val next = ReminderScheduler.nextOccurrence(
                note.reminderAt,
                note.reminderRepeat,
                System.currentTimeMillis(),
            )
            if (next <= 0L) return@runCatching
            AppGraph.repo.advanceReminder(noteId, next)
            ReminderScheduler.schedule(context, note.copy(reminderAt = next))
            AppLog.info(
                "提醒",
                "重复提醒「${note.displayTitle}」已排下一次：${formatFull(next)}",
            )
        }.onFailure { AppLog.warn("提醒", "重复提醒排下一次失败：${it.message}") }
    }
}
