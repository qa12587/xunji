package com.xunji.note.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
/**
 * 日期（同年）：**要带时分**（2026-12-24 用户：「另外看看日期」）。
 *
 * ⚠️ 原来只有 `MM-dd`，于是「今天 / 昨天」那一档显示 `20:22`、再往前就只剩 `12-24`
 * —— 同一个列表里，近的带点、远的没点，看着就像「日期显示不全」。
 * 现在统一到「月-日 时:分」，四档的信息量就一致了。
 */
private val dayFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
private val yearFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
private val fullFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

private fun isSameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

/** 列表里用的友好时间：今天 12:30 / 昨天 12:30 / 12-01 / 2025-12-01 */
fun formatFriendly(ts: Long): String {
    if (ts <= 0L) return ""
    val now = System.currentTimeMillis()
    val yesterday = now - 24 * 60 * 60 * 1000
    return when {
        isSameDay(ts, now) -> "今天 " + timeFormat.format(Date(ts))
        isSameDay(ts, yesterday) -> "昨天 " + timeFormat.format(Date(ts))
        Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.YEAR) ==
            Calendar.getInstance().get(Calendar.YEAR) -> dayFormat.format(Date(ts))
        else -> yearFormat.format(Date(ts))
    }
}

fun formatFull(ts: Long): String = if (ts <= 0L) "" else fullFormat.format(Date(ts))


private val chineseDateTimeFormat = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.getDefault())

/** 中文日期时间，如「2026年12月16日 02:15」。 */
fun formatChineseDateTime(ts: Long): String =
    if (ts <= 0L) "" else chineseDateTimeFormat.format(Date(ts))

/** 分组标题：今天 / 昨天 / 12 月 15 日 / 2025 年 12 月 */
fun formatGroupTitle(ts: Long): String {
    if (ts <= 0L) return "更早"
    val now = System.currentTimeMillis()
    val yesterday = now - 24 * 60 * 60 * 1000
    if (isSameDay(ts, now)) return "今天"
    if (isSameDay(ts, yesterday)) return "昨天"
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val nowCal = Calendar.getInstance()
    return if (cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) {
        "${cal.get(Calendar.MONTH) + 1} 月 ${cal.get(Calendar.DAY_OF_MONTH)} 日"
    } else {
        "${cal.get(Calendar.YEAR)} 年 ${cal.get(Calendar.MONTH) + 1} 月"
    }
}

fun formatFileStamp(ts: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(ts))

