package com.xunji.note.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.xunji.note.data.AppLog
import java.io.File

/**
 * 录音器（笔记本里的「录音附件」用）。
 *
 * 只做一件事：把麦克风录到一个临时文件里，交给上层搬进笔记附件。
 * 用 MediaRecorder（系统自带，不需要第三方库），输出 AAC(m4a)：
 * 体积小、各机型都支持播放。
 *
 * 注意：
 *  · 需要 RECORD_AUDIO 权限（调用方负责申请）；
 *  · 同时只能有一路录音 —— 上层用一个布尔状态挡住重复开始。
 */
class AudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var target: File? = null
    private var startedAt = 0L

    val isRecording: Boolean get() = recorder != null

    /** 开始录；返回输出文件（失败返回 null）。 */
    fun start(): File? {
        if (recorder != null) return target
        val dir = File(context.cacheDir, "audio").apply { if (!exists()) mkdirs() }
        val file = File(dir, "rec-${System.currentTimeMillis()}.m4a")
        return runCatching {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            // 44.1kHz / 96kbps：人声够清晰，体积也不会太夸张
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            target = file
            startedAt = System.currentTimeMillis()
            AppLog.info("录音", "开始录音 → ${file.name}")
            file
        }.getOrElse {
            AppLog.warn("录音", "开始失败：${it.javaClass.simpleName} ${it.message}")
            runCatching { recorder?.release() }
            recorder = null
            target = null
            null
        }
    }

    /** 停止并返回录音文件（没在录返回 null）。 */
    fun stop(): File? {
        val r = recorder ?: return null
        val file = target
        recorder = null
        target = null
        return runCatching {
            r.stop()
            r.release()
            val seconds = (System.currentTimeMillis() - startedAt) / 1000
            AppLog.info("录音", "停止录音，时长约 ${seconds}s → ${file?.name}")
            file?.takeIf { it.exists() && it.length() > 0 }
        }.getOrElse {
            AppLog.warn("录音", "停止失败：${it.javaClass.simpleName} ${it.message}")
            runCatching { r.release() }
            file?.delete()
            null
        }
    }

    /** 放弃这次录音（比如权限被拒、用户取消）。 */
    fun cancel() {
        val r = recorder ?: return
        recorder = null
        runCatching {
            r.stop()
            r.release()
        }
        target?.delete()
        target = null
    }
}

/** 录音时长上限（保险丝：万一用户忘了停，别把存储录满）。 */
const val MAX_RECORD_MS = 10 * 60 * 1000L
