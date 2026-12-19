package com.xunji.note.ui.components

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/**
 * 笔记里的一条录音。
 *
 * 只有一个播放/暂停键 + 一条进度 + 已播时长；点右侧垃圾桶删除。
 * 播放用 [MediaPlayer]，读的是应用私有目录里的文件，不需要任何权限。
 */
@Composable
fun NoteAudioRow(
    file: File,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalXunjiHaptics.current
    var player by remember(file.name) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(file.name) { mutableStateOf(false) }
    var durationMs by remember(file.name) { mutableIntStateOf(0) }
    var positionMs by remember(file.name) { mutableIntStateOf(0) }

    // 播放中每 200ms 刷新一次进度（不引入定时器，用协程）
    // key 只放 playing：durationMs 在循环里会被更新，放进去会让协程反复重启（进度条抖）
    LaunchedEffect(playing) {
        while (playing) {
            player?.let { p ->
                runCatching {
                    positionMs = p.currentPosition
                    val total = p.duration
                    if (total > 0) durationMs = total
                }
            }
            delay(200)
        }
    }

    DisposableEffect(file.name) {
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
            playing = false
        }
    }

    fun toggle() {
        val existing = player
        if (existing == null) {
            val created = MediaPlayer()
            runCatching {
                created.setDataSource(file.absolutePath)
                created.prepare()
                created.setOnCompletionListener {
                    playing = false
                    positionMs = 0
                    runCatching { it.seekTo(0) }
                }
                created.start()
                player = created
                durationMs = created.duration.coerceAtLeast(0)
                playing = true
            }.onFailure {
                runCatching { created.release() }
            }
        } else if (playing) {
            runCatching { existing.pause() }
            playing = false
        } else {
            runCatching { existing.start() }
            playing = true
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardMetrics.CornerRadius))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primary)
                .clickable {
                    haptics.tap()
                    toggle()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = (if (playing) MiuixIcons.Symbol.Pause else MiuixIcons.Symbol.Play)
                    .toImageVector(),
                contentDescription = if (playing) "暂停" else "播放",
                modifier = Modifier.size(20.dp),
                tint = MiuixTheme.colorScheme.onPrimary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "录音",
                style = MiuixTheme.textStyles.main,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            // 进度条：只画已播比例，不做拖动（录音够短，拖动的收益有限）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MiuixTheme.colorScheme.surfaceVariant),
            ) {
                val fraction = if (durationMs > 0) {
                    (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MiuixTheme.colorScheme.primary),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatMs(positionMs)} / ${formatMs(durationMs)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (onDelete != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                contentDescription = "删除录音",
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        haptics.tap()
                        runCatching {
                            player?.stop()
                            player?.release()
                        }
                        player = null
                        playing = false
                        onDelete()
                    }
                    .padding(8.dp),
                tint = MiuixTheme.colorScheme.error,
            )
        }
    }
}

/** 毫秒 → "0:07" 这种时长。 */
fun formatMs(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
