package com.xunji.note.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle

/**
 * 关键词高亮（搜索结果用）。
 *
 * 把命中的每一段涂上底色 —— 光列出结果不告诉用户"为什么这条被搜出来"，
 * 命中在正文深处时还得自己找，涂色后一眼就看到。
 *
 * 不区分大小写；用一个固定的底色（主题色淡底），不改文字颜色 ——
 * 卡片原本的文字色/字重保持原样，不会因为高亮而看起来像另一种内容。
 */
fun highlightText(
    text: String,
    query: String,
    background: Color,
): AnnotatedString {
    if (query.isBlank() || text.isEmpty()) return AnnotatedString(text)
    val builder = AnnotatedString.Builder(text)
    var index = text.indexOf(query, 0, ignoreCase = true)
    while (index >= 0) {
        val end = (index + query.length).coerceAtMost(text.length)
        if (index < end) builder.addStyle(SpanStyle(background = background), index, end)
        val next = index + query.length
        if (next <= index) break
        index = text.indexOf(query, next, ignoreCase = true)
    }
    return builder.toAnnotatedString()
}
