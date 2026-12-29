package com.xunji.note.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar

/**
 * 日期 / 时间选择器（小米那套滚轮）。
 *
 * 为什么自己做：系统只有 Material 风格的 `DatePickerDialog`（青色的头 + 日历），和全应用的
 * Miuix 观感完全不搭；而 MIUI 自己的选择器（`miui.app.DatePickerDialog`）是系统私有类，
 * 第三方应用引用不到（framework.jar 里根本没有）。所以用 Miuix 的 [NumberPicker]
 * ——它本来就是照着 MIUI 滚轮做的——拼一个，颜色、圆角、字体都跟着应用主题走。
 */

private fun daysInMonth(year: Int, month: Int): Int {
    val c = Calendar.getInstance()
    c.set(Calendar.YEAR, year)
    c.set(Calendar.MONTH, month - 1)
    c.set(Calendar.DAY_OF_MONTH, 1)
    return c.getActualMaximum(Calendar.DAY_OF_MONTH)
}

/** 一个滚轮 + 右侧单位。 */
@Composable
private fun Wheel(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    unit: String,
    modifier: Modifier = Modifier,
    wrapAround: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        NumberPicker(
            value = value,
            onValueChange = { next ->
                // 滚轮每过一格给一次刻度感（小米选择器那种）
                haptics.step()
                onValueChange(next)
            },
            range = range,
            wrapAround = wrapAround,
            modifier = Modifier.weight(1f),
            visibleItemCount = 5,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = unit,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(6.dp))
    }
}

/** 选日期：年 / 月 / 日 三个滚轮。 */
@Composable
fun XunjiDatePickerDialog(
    show: Boolean,
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int, day: Int) -> Unit,
    /**
     * 标题下方的**附加操作行**（可选）。
     *
     * 用来放「取消提醒」这类「和当前这个对象有关、但不属于确定/取消」的动作 ——
     * 放在这里而不是菜单里，是因为它只在**已经有提醒**时才有意义
     * （2026-12-21 用户：菜单里不该常驻一条「取消提醒」）。
     */
    extraAction: (@Composable () -> Unit)? = null,
) {
    val init = remember { Calendar.getInstance().apply { timeInMillis = initialMillis } }
    var year by remember(show) { mutableIntStateOf(init.get(Calendar.YEAR)) }
    var month by remember(show) { mutableIntStateOf(init.get(Calendar.MONTH) + 1) }
    var day by remember(show) { mutableIntStateOf(init.get(Calendar.DAY_OF_MONTH)) }
    val thisYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    // 月份 / 年份变了以后，把「日」夹回当月范围内（比如 1月31日 → 2月28日）
    LaunchedEffect(year, month) {
        val max = daysInMonth(year, month)
        if (day > max) day = max
    }

    XunjiDialog(
        show = show,
        title = "选择日期",
        onDismissRequest = onDismiss,
        insideMargin = DpSize(24.dp, 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 附加操作（比如「取消提醒」）放在滚轮上方：只在有提醒时才被传进来
            extraAction?.let {
                it()
                Spacer(Modifier.height(6.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Wheel(
                    value = year,
                    onValueChange = { year = it },
                    range = thisYear..(thisYear + 10),
                    unit = "年",
                    modifier = Modifier.weight(1.3f),
                )
                Wheel(
                    value = month,
                    onValueChange = { month = it },
                    range = 1..12,
                    unit = "月",
                    wrapAround = true,
                    modifier = Modifier.weight(1f),
                )
                Wheel(
                    value = day,
                    onValueChange = { day = it },
                    range = 1..daysInMonth(year, month),
                    unit = "日",
                    wrapAround = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(4.dp))
            ConfirmButtons(
                confirmText = "下一步",
                cancelText = "取消",
                onConfirm = { onConfirm(year, month, day) },
                onCancel = onDismiss,
            )
        }
    }
}

/** 选时间：时 / 分 两个滚轮。 */
@Composable
fun XunjiTimePickerDialog(
    show: Boolean,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    /**
     * 滚轮上方的**附加内容**（可选）。编辑器用它摆「重复方式」那一排：
     * 重复是「确定」之前最后要定的一件事，放在这里是顺手的。
     */
    extraContent: (@Composable () -> Unit)? = null,
) {
    var hour by remember(show) { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember(show) { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    XunjiDialog(
        show = show,
        title = "选择时间",
        onDismissRequest = onDismiss,
        insideMargin = DpSize(24.dp, 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            extraContent?.let {
                it()
                Spacer(Modifier.height(10.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Wheel(
                    value = hour,
                    onValueChange = { hour = it },
                    range = 0..23,
                    unit = "时",
                    wrapAround = true,
                    modifier = Modifier.weight(1f),
                )
                Wheel(
                    value = minute,
                    onValueChange = { minute = it },
                    range = 0..59,
                    unit = "分",
                    wrapAround = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(4.dp))
            ConfirmButtons(
                confirmText = "确定",
                cancelText = "取消",
                onConfirm = { onConfirm(hour, minute) },
                onCancel = onDismiss,
            )
        }
    }
}
