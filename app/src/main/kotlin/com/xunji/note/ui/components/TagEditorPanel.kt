package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.width

/**
 * 打标签的输入区 + 已选标签 + 可复用标签（编辑器的单条、多选的批量都用它）。
 *
 * 为什么不用 Miuix 的 `TextField`：它自带浮动标题与自己的圆角背景，套进 [SettingsCard]
 * 以后是「卡片里再嵌一层卡片」，底部还会互相压住，看着糊成一团（2026-12-18 用户反馈）。
 * 这里改成和全应用其它输入框一致的写法：一行「浅灰输入区 + 主题色添加按钮」。
 *
 * @param input 输入框内容（由调用方持有）
 * @param existingTags 当前对象已有的标签（点一下移除）
 * @param usedTags 别处用过的标签（点一下加进来）
 * @param onApply 把一批新标签加进去
 * @param onRemove 移除一个标签
 * @param hint 顶部小字说明（多选批量时用来写「将应用到 N 条笔记」）
 * @param existingTitle 「已有标签」那一节的标题
 * @param emptyHint 一个标签都没有时的提示
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorPanel(
    input: String,
    onInputChange: (String) -> Unit,
    existingTags: List<String>,
    usedTags: List<String>,
    onApply: (List<String>) -> Unit,
    onRemove: (String) -> Unit,
    hint: String? = null,
    existingTitle: String = "这条笔记的标签",
    /** 空态提示；**默认不显示任何提示**（用户要求：不要提示文字）。 */
    emptyHint: String? = null,
) {
    val haptics = LocalXunjiHaptics.current
    val accent = MiuixTheme.colorScheme.primary
    val canAdd = input.isNotBlank()

    fun commit() {
        val parts = parseTagInput(input)
        if (parts.isEmpty()) return
        haptics.tap()
        onApply(parts)
        onInputChange("")
    }

    Column {
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
        }

        // —— 输入行：一个浅灰输入区 + 一颗主题色「添加」——
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = "输入标签名",
                            style = MiuixTheme.textStyles.main,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = onInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MiuixTheme.textStyles.main.copy(
                            color = MiuixTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit() }),
                    )
                }

                Spacer(Modifier.width(10.dp))

                // 「添加」：有内容才亮起来，空的时候是灰底灰字、点不动
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            if (canAdd) {
                                accent
                            } else {
                                MiuixTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        .clickable(enabled = canAdd) { commit() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "添加",
                        style = MiuixTheme.textStyles.main,
                        color = if (canAdd) {
                            MiuixTheme.colorScheme.onPrimary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
            }
        }

        // —— 已有的标签：点一下移除 ——
        Spacer(Modifier.height(10.dp))
        SmallTitle(existingTitle)
        if (existingTags.isEmpty()) {
            // 没标签就什么都不显示（用户明确要求不要提示文字）
            if (!emptyHint.isNullOrBlank()) {
                Text(
                    text = emptyHint,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp),
                )
            }
        } else {
            SettingsCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        existingTags.forEach { tag ->
                            TagChip(
                                text = "#$tag",
                                highlighted = true,
                                onClick = {
                                    haptics.tap()
                                    onRemove(tag)
                                },
                            )
                        }
                    }
                }
            }
        }

        // —— 别处用过的标签：点一下加进来（省得重复敲）——
        if (usedTags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SmallTitle("用过的标签")
            SettingsCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        usedTags.forEach { tag ->
                            val already = tag in existingTags
                            TagChip(
                                text = "#$tag",
                                highlighted = already,
                                onClick = {
                                    haptics.tap()
                                    if (already) onRemove(tag) else onApply(listOf(tag))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 解析输入框内容：支持一次输入多个（空格 / 全角空格 / 逗号 / 分号分隔），
 * 自动去掉 `#` 前缀与首尾空白，并去重。
 */
fun parseTagInput(raw: String): List<String> = raw
    .split(' ', '\u3000', ',', '，', ';', '；')
    .map { it.trim().removePrefix("#").trim() }
    .filter { it.isNotEmpty() }
    .distinct()
