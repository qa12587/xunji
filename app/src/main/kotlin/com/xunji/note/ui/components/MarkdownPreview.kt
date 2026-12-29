package com.xunji.note.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

/**
 * 卡片预览最多取多少个字符。
 *
 * ⚠️ **必须截断**（2026-12-23 定案）：预览原先直接给整篇正文，而 Skia 的段落布局
 * 对超长文本有硬限制 —— 一篇几万字的笔记光靠列表卡片就能把 native 内存撑爆
 * （native abort，没有 Java 堆栈，所以「闪退却查不到原因」）。
 * 2026-12-24：200 → 300 → **400**。卡片上要显示的**行数**变多了（网格 7 行、列表 6 行），
 * 而正文里还有 Markdown 标记与空行要占字符位；200 字在某些内容下会先被截断，
 * 导致最后一行显示不满。300 仍然很安全（Skia 那边怕的是几万字的超长段落）。
 *
 * 这里统一声明一次，卡片 / 网格 / 画廊 / 版本历史都用它，别再各写一份。
 */
const val PREVIEW_TAKE = 400

/** 待加的行内样式（先拼文本、最后统一 addStyle，省得边拼边开 builder）。 */
private data class PreviewSpan(val start: Int, val end: Int, val style: SpanStyle)

/**
 * 把 Markdown 正文渲染成**卡片预览**用的 [AnnotatedString]。
 *
 * 为什么另起一份而不是复用编辑器那套 [com.xunji.note.ui.editor.applyMarkdownStyles]：
 * 编辑器要的是「**标记留着、只是染色淡化**」（用户还在编辑，删掉标记就没法改语法了），
 * 而卡片预览要的是「**标记消失、只留排版效果**」—— 列表里摊着 `**` 和 `#` 很难看。
 * 两者的目标相反，硬合成一个函数会两头不讨好。
 *
 * 认的语法（够用就行，不做完整解析器）：
 *  · 行首 `# `…`###### ` —— 去掉井号，整行加粗放大
 *  · 行首 `> `        —— 去掉尖括号，整行次要色 + 斜体
 *  · 行首 `- ` `* ` `+ ` —— 换成 `· `
 *  · 行内 `**粗**` `__粗__` `*斜*` `~~删~~` `~下划线~` `==高亮==` `` `等宽` ``
 *  · ``` 围栏行整行丢掉（代码内容照常显示，只是不再画那两条线）
 *  · 表格行 `|` 原样保留
 *
 * @param raw 原始正文（内部按 [PREVIEW_TAKE] 截断）
 * @param highlight 搜索关键词（命中的部分涂底色；空串表示不涂）
 */
fun markdownPreview(
    raw: String,
    markerColor: Color,
    dimColor: Color,
    baseFontSizeSp: Float = 14f,
    highlight: String = "",
): AnnotatedString {
    val src = raw.take(PREVIEW_TAKE)
    val sb = StringBuilder()
    val spans = ArrayList<PreviewSpan>()
    val marks = inlineMarks(markerColor, dimColor)

    // 围栏行整行丢掉；其余行逐行渲染
    val lines = src.split('\n').filterNot { it.trimStart().startsWith("```") }
    lines.forEachIndexed { index, line ->
        val t = line.trimStart()
        // ⚠️ **空行不再占位置**（2026-12-24 用户：「外面这个内容要显示多一些」）。
        //    卡片预览只有几行，正文里那段空行（段落之间的分隔）会白白吃掉一整行 ——
        //    截图里「待买」那张卡中间空着的那行就是这么来的。
        //    预览要的是「尽量多看几眼内容」，段落之间少一行不影响识别。
        //    （所以这里不 append '\n'，连续空行也自然被折成一个。）
        if (t.isEmpty()) return@forEachIndexed
        if (sb.isNotEmpty()) sb.append('\n')
        when {

            // 表格行：原样（卡片太窄，画网格反而更乱）
            t.startsWith("|") -> appendInline(sb, spans, t, marks)

            else -> {
                val hashes = t.takeWhile { it == '#' }.length
                if (hashes in 1..6 && t.length > hashes && t[hashes] == ' ') {
                    val start = sb.length
                    appendInline(sb, spans, t.substring(hashes + 1), marks)
                    spans += PreviewSpan(
                        start,
                        sb.length,
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            fontSize = (baseFontSizeSp * 1.12f).sp,
                        ),
                    )
                } else if (t.startsWith("> ") || t == ">") {
                    val start = sb.length
                    appendInline(sb, spans, if (t.length > 2) t.substring(2) else "", marks)
                    spans += PreviewSpan(
                        start,
                        sb.length,
                        SpanStyle(color = dimColor, fontStyle = FontStyle.Italic),
                    )
                } else if (t.startsWith("- ") || t.startsWith("* ") || t.startsWith("+ ")) {
                    sb.append("· ")
                    appendInline(sb, spans, t.substring(2), marks)
                } else {
                    appendInline(sb, spans, t, marks)
                }
            }
        }
    }

    val text = sb.toString()
    return buildAnnotatedString {
        append(text)
        spans.forEach {
            addStyle(
                it.style,
                it.start.coerceIn(0, text.length),
                it.end.coerceIn(0, text.length),
            )
        }
        if (highlight.isNotBlank() && text.isNotEmpty()) {
            var index = text.indexOf(highlight, 0, ignoreCase = true)
            while (index >= 0) {
                val end = (index + highlight.length).coerceAtMost(text.length)
                if (index < end) addStyle(SpanStyle(background = markerColor), index, end)
                val next = index + highlight.length
                if (next <= index) break
                index = text.indexOf(highlight, next, ignoreCase = true)
            }
        }
    }
}

/** 行内标记（**按顺序：长标记必须排在短标记前面**，否则 `**粗**` 会被单个 `*` 抢先匹配）。 */
private fun inlineMarks(markerColor: Color, dimColor: Color): List<Pair<String, SpanStyle>> = listOf(
    "**" to SpanStyle(fontWeight = FontWeight.Bold),
    "__" to SpanStyle(fontWeight = FontWeight.Bold),
    "~~" to SpanStyle(textDecoration = TextDecoration.LineThrough, color = dimColor),
    "==" to SpanStyle(background = markerColor.copy(alpha = 0.35f)),
    "`" to SpanStyle(fontFamily = FontFamily.Monospace),
    "*" to SpanStyle(fontStyle = FontStyle.Italic),
    "~" to SpanStyle(textDecoration = TextDecoration.Underline),
)

/**
 * 把 [text] 里成对的行内标记**去掉**、内容追加到 [sb]，并记录要加的样式。
 *
 * 「成对」判定与编辑器那套一致：找不到配对、配对为空都按普通字符处理
 * （宁可原样显示，也别把整段搞乱）。
 */
private fun appendInline(
    sb: StringBuilder,
    spans: MutableList<PreviewSpan>,
    text: String,
    marks: List<Pair<String, SpanStyle>>,
) {
    var i = 0
    while (i < text.length) {
        val hit = marks.firstOrNull { (mark, _) ->
            text.startsWith(mark, i) && text.indexOf(mark, i + mark.length) > i + mark.length
        }
        if (hit == null) {
            sb.append(text[i])
            i++
        } else {
            val mark = hit.first
            val style = hit.second
            val contentStart = i + mark.length
            val contentEnd = text.indexOf(mark, contentStart)
            spans += PreviewSpan(
                start = sb.length,
                end = sb.length + (contentEnd - contentStart),
                style = style,
            )
            sb.append(text, contentStart, contentEnd)
            i = contentEnd + mark.length
        }
    }
}
