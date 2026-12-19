package com.xunji.note.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ConfirmButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    cancelText: String = "取消",
) {
    val haptics = LocalXunjiHaptics.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = {
                haptics.tap()
                onCancel()
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.secondaryVariant,
                contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
            ),
        ) {
            Text(text = cancelText, style = MiuixTheme.textStyles.button)
        }
        Button(
            onClick = {
                // 删除类的确认：给「拒绝」语义的手感，比普通轻点更重
                haptics.reject()
                onConfirm()
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.error,
                contentColor = MiuixTheme.colorScheme.onError,
            ),
        ) {
            Text(text = confirmText, style = MiuixTheme.textStyles.button)
        }
    }
}
