package com.xunji.note.util

import android.content.ClipboardManager
import android.content.Context

/**
 * 剪贴板速记的帮手：读当前剪贴板文本，并记住「哪条已经问过用户了」。
 *
 * 记住是有必要的：不记的话每次回到 App 都会为同一条内容再弹一次询问。
 * 只存内容的 hashCode（不是原文），够判断是不是同一条，也不会把内容留在偏好里。
 *
 * 注意：Android 10 起后台读剪贴板受限，所以只在 App 在前台时才读（调用点是 XunjiApp 组合后）。
 */
object ClipboardWatch {

    private const val PREFS = "xunji_clip"
    private const val KEY_LAST = "last_handled"

    /** 读当前剪贴板文本；为空或读不到返回 null。 */
    fun read(context: Context): String? = runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = manager?.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** 这条内容是不是已经问过用户了。 */
    fun alreadyHandled(context: Context, text: String): Boolean = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_LAST, null) == key(text)
    }.getOrDefault(false)

    /** 记下这条内容已经处理过（无论用户选存还是不存）。 */
    fun markHandled(context: Context, text: String) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST, key(text))
                .apply()
        }
    }

    private fun key(text: String): String = "${text.length}:${text.hashCode()}"
}
