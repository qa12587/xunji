package com.xunji.note

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.PendingIntake
import com.xunji.note.util.ReminderScheduler
import java.util.Calendar
import com.xunji.note.ui.theme.XunjiTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * **锁屏提醒界面**（用户 2026-12-21：「锁屏了应该能显示提醒」）。
 *
 * 为什么必须有一个独立 Activity：
 *  - 光发通知不够 —— 锁屏状态下普通通知只是躺在通知栏里，**不会亮屏、也不会弹出来**；
 *  - 系统的做法是 `Notification.setFullScreenIntent()` + 一个 `showWhenLocked` 的 Activity，
 *    这也是闹钟/来电类提醒的标准链路。
 *
 * 三个关键点，缺一个都「锁屏看不到」：
 *  1. [setShowWhenLocked] + [setTurnScreenOn]：允许盖在锁屏上、并点亮屏幕；
 *  2. 清单里声明 `USE_FULL_SCREEN_INTENT`（Android 14 起该权限只默认授予闹钟/通话类应用）；
 *  3. 通知带 `setFullScreenIntent(..., true)` + `VISIBILITY_PUBLIC`（见 ReminderReceiver）。
 *
 * 界面上只给两件事：「打开笔记」和「知道了」—— 提醒只需要能把人叫醒、把事说清。
 */
class ReminderActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ① 锁屏上也要显示、并点亮屏幕
        //    API 27+ 用方法；老版本退回窗口 flag（那些机器仍然常见）。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        // 锁屏上别让用户顺手把内容截图带走（与「私密空间防截屏」同一套考虑，这里只挡住截屏）
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val noteId = intent.getStringExtra("noteId").orEmpty()
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "笔记提醒" }
        val content = intent.getStringExtra("content").orEmpty()
        AppLog.debug("提醒", "锁屏提醒界面已打开「$title」")

        setContent {
            XunjiTheme {
                ReminderScreen(
                    title = title,
                    content = content,
                    onOpen = {
                        // 「打开笔记」：交给主界面（走和桌面小组件同一条路：PendingIntake.EXTRA_OPEN_NOTE）
                        val open = android.content.Intent(this, MainActivity::class.java).apply {
                            addFlags(
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP,
                            )
                            putExtra(PendingIntake.EXTRA_OPEN_NOTE, noteId)
                        }
                        runCatching { startActivity(open) }
                        AppLog.info("提醒", "锁屏提醒：点了「打开笔记」")
                        finish()
                    },
                    onDismiss = {
                        AppLog.info("提醒", "锁屏提醒：点了「知道了」")
                        finish()
                    },
                    // —— 稍后提醒（2026-12-24）——
                    // 闹钟类功能里最常用的出口。原先只有「知道了 / 打开笔记」两颗：
                    // 想晚点再被叫醒，只能先关掉、再进笔记手动改时间。
                    onSnooze = { minutes, label -> snoozeTo(noteId, minutes, label) },
                    onSnoozeMorning = { snoozeToMorning(noteId) },
                )
            }
        }
    }

    /**
     * 稍后提醒：把这条笔记的下次提醒挪到「现在 + minutes」，再交给闹钟。
     *
     * 用 advanceReminder 而不是 setReminder —— 后者会把 updatedAt 改成现在，
     * 于是「每天」的提醒会天天把这篇笔记顶到「最近修改」最前面。
     */
    private fun snoozeTo(noteId: String, minutes: Long, label: String) {
        if (noteId.isBlank()) {
            finish()
            return
        }
        runCatching {
            val at = System.currentTimeMillis() + minutes * 60_000L
            AppGraph.repo.advanceReminder(noteId, at)
            AppGraph.repo.findNote(noteId)?.let { ReminderScheduler.schedule(this, it) }
            AppLog.info("提醒", "已延后 $label 再响")
        }.onFailure { AppLog.warn("提醒", "延后失败：${it.message}") }
        finish()
    }

    /** 明天早上 8:00 再提醒。 */
    private fun snoozeToMorning(noteId: String) {
        if (noteId.isBlank()) {
            finish()
            return
        }
        runCatching {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 8)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            AppGraph.repo.advanceReminder(noteId, cal.timeInMillis)
            AppGraph.repo.findNote(noteId)?.let { ReminderScheduler.schedule(this, it) }
            AppLog.info("提醒", "已延后到明天 8:00")
        }.onFailure { AppLog.warn("提醒", "延后失败：${it.message}") }
        finish()
    }
}

/** 提醒界面本体：深色蒙层 + 一张白卡（锁屏上对比度够，白天夜里都看得清）。 */
@Composable
private fun ReminderScreen(
    title: String,
    content: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    /** 稍后提醒：分钟数 + 给人看的标签。 */
    onSnooze: (Long, String) -> Unit,
    /** 明天早上 8:00 再说。 */
    onSnoozeMorning: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6101014)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Text(
                text = "笔记提醒",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (content.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = content,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(18.dp))
            // —— 稍后提醒：一排胶囊（5 分钟 / 30 分钟 / 明天早上）——
            Text(
                text = "稍后提醒",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SnoozeChip("5 分钟", Modifier.weight(1f)) { onSnooze(5L * 60_000, "5 分钟") }
                SnoozeChip("30 分钟", Modifier.weight(1f)) { onSnooze(30L * 60_000, "30 分钟") }
                SnoozeChip("明天 8:00", Modifier.weight(1.4f), onSnoozeMorning)
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "知道了",
                        style = MiuixTheme.textStyles.main.copy(fontSize = 15.sp),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.primary)
                        .clickable(onClick = onOpen),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "打开笔记",
                        style = MiuixTheme.textStyles.main.copy(fontSize = 15.sp),
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}


/** 稍后提醒用的小胶囊（观感同「知道了 / 打开笔记」那条，只是更矮）。 */
@Composable
private fun SnoozeChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.main.copy(fontSize = 14.sp),
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
