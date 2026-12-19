package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 标签胶囊（小米那种一排排的 chip）。
 *
 * @param text 标签文字（带 # 前缀）
 * @param count 该标签下的笔记数，null 时不显示
 * @param highlighted 是否用主题色淡底强调
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    /** 长按回调（标签管理用它弹「重命名 / 删除」）。 */
    onLongClick: (() -> Unit)? = null,
) {
    val accent = MiuixTheme.colorScheme.primary
    val background = if (highlighted) accent.copy(alpha = 0.14f) else MiuixTheme.colorScheme.surfaceContainerHigh
    val textColor = if (highlighted) accent else MiuixTheme.colorScheme.onSurface

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.main,
            color = textColor,
        )
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$count",
                style = MiuixTheme.textStyles.footnote1,
                color = if (highlighted) accent.copy(alpha = 0.75f) else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
