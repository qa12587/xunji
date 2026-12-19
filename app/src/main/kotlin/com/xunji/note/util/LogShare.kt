package com.xunji.note.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.xunji.note.data.AppLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把运行日志写成文件并交给系统分享面板（微信 / QQ / 邮件随便发）。
 *
 * 用 FileProvider 提供 content:// 权限（cacheDir/logs 下），FileProvider 在 Manifest 里声明。
 */
fun shareLog(context: Context): Boolean {
    if (AppLog.entries.value.isEmpty()) return false
    val text = AppLog.exportText()
    val dir = File(context.cacheDir, "logs").apply { mkdirs() }
    val file = File(dir, "xunji-log-${System.currentTimeMillis()}.txt")
    file.writeText(text)

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "寻记运行日志")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "分享日志").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}
