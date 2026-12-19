package com.xunji.note.util

import android.content.Context

/**
 * 搜索历史（最近搜过的词）。
 *
 * 只存本地偏好，最多 10 条，新的排最前、重复的提上来。
 * 不做「每条带时间」这种复杂结构 —— 搜索历史够用就行。
 */
object SearchHistory {

    private const val PREFS = "xunji_search"
    private const val KEY = "recent"
    private const val SEP = "\u0001"
    private const val MAX = 10

    fun load(context: Context): List<String> = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?.split(SEP)
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }.getOrDefault(emptyList())

    /** 记一条，返回更新后的列表（方便界面直接用返回值刷新状态）。 */
    fun remember(context: Context, word: String): List<String> {
        val w = word.trim()
        if (w.isEmpty()) return load(context)
        val next = (listOf(w) + load(context).filterNot { it.equals(w, ignoreCase = true) })
            .take(MAX)
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY, next.joinToString(SEP))
                .apply()
        }
        return next
    }

    fun clear(context: Context) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY)
                .apply()
        }
    }
}
