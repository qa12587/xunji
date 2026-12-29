package com.xunji.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xunji.note.util.TableAlign
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 表格编辑器（全屏）。
 *
 * 交互对照 memo-notes（cndichengyu/memo-notes）的 `TableEditor`：
 *  · 全屏弹层；顶栏 **左「删除表格」· 中「表格」· 右「完成」**（删除类放最左，符合本项目惯例）；
 *  · 每格单独编辑；**首行当表头**（加粗 + 深一档底色）；
 *  · 底栏四颗：**添加行 / 添加列 / 删除行 / 删除列**（后两颗只在还删得动时出现）；
 *  · 格子有边框、整张表圆角裁切；**横竖都能滚**（列多了不挤）。
 *
 * 比 memo-notes 多的两处：
 *  ① **逐列对齐**（左/中/右，循环切换）—— 写回到 Markdown 分隔行的 `:---` / `:---:` / `---:`；
 *  ② 返回键按「完成」处理，不丢改动；颜色全走 MiuixTheme，跟随深色模式。
 *
 * ⚠️ 对齐按钮行和表格**必须在同一个 horizontalScroll 容器里** ——
 * 两个独立的横向可滚区域各滚各的，列一多按钮就和下面的格子错位。
 */
@Composable
fun TableEditorDialog(
    initial: List<List<String>>,
    initialAligns: List<TableAlign>,
    onDismiss: () -> Unit,
    /** 完成（或返回键）：交出编辑后的单元格与列对齐，由调用方写回正文。 */
    onDone: (List<List<String>>, List<TableAlign>) -> Unit,
    /** 「删除表格」：把整张表从正文里摘掉（调用方执行，然后关掉弹层）。 */
    onDeleteTable: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = LocalXunjiHaptics.current

    val rows = remember(initial) {
        mutableStateListOf<List<String>>().apply { addAll(initial) }
    }
    var cols by remember(initial) {
        mutableIntStateOf((initial.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1))
    }
    var aligns by remember(initial) {
        mutableStateOf(initialAligns.toList())
    }

    // 底部留白：取「导航条 inset」与 32dp 的较大值。
    // 实测本机（手势导航）上报的 inset 是 0 ⇒ 原来那排按钮底边离屏幕只剩 10dp，
    // 已经压在手势区里了（用户要求「往上抬一些」）。给个下限就不会再贴边。
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barBottom = maxOf(navBottom, 32.dp)

    // 格子宽度：**按可用宽度自适应**（不再写死 120dp）。
    // 写死时三列 360dp 会被父容器压到 336dp（实测），右边留一条缝、看着「表格没撑满」。
    // 现在按「屏宽 − 左右 16dp 内距 − 边框」平摊给每列。
    val screenDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    // ⚠️ 按「正文那边」的口径算：屏宽 − 左右各 22dp（正文的文字内距）。
    // 用户给了两张对比图：「里面的表格」92% 宽、「外面的表格」只有 78% —— 要求两边一样大。
    // 只让正文变宽做不到「一样」：正文的表格是**文字**，必须从正文左内距 22dp 开始，
    // 最宽只能到 371.8dp（88%）；编辑器是全屏弹层、能到 92%。
    // 所以反过来把**编辑器**收到同一个宽度（349.8dp、左右各 22dp）——
    // 这样两张表从同一个 22dp 起、同一个 371.8dp 止，**肉眼完全一致**。
    // ⚠️ 这里**不能**再设 72dp 下限（2026-12-22 对着参考仓库复核后去掉）：
    //    正文那张表的每列宽恒等于「整表宽 ÷ 列数」，如果这里给列宽设了下限，
    //    列数一多（≥5 列：349.8 / 5 = 70dp < 72dp）编辑器这张就被撑到比正文那张宽 ——
    //    正是用户反复报的「里面和外面不一样大」。列多了宁可窄一点，也要和外面同宽。
    val cellW = ((screenDp - 44f) / cols).dp
    val cellMinH = 46.dp

    /** 取某一列的对齐（越界兜底为「左」）。 */
    fun alignAt(c: Int): TableAlign = aligns.getOrElse(c) { TableAlign.Left }

    /** 补齐 aligns 到 [cols] 列。 */
    fun ensureAligns() {
        if (aligns.size < cols) aligns = aligns + List(cols - aligns.size) { TableAlign.Left }
    }

    /** 写一格（不够长就先补齐这一行的列数）。 */
    fun setCell(r: Int, c: Int, v: String) {
        if (r !in rows.indices) return
        val row = rows[r].toMutableList()
        while (row.size < cols) row.add("")
        if (c in row.indices) row[c] = v
        rows[r] = row
    }

    fun addRow() {
        rows.add(List(cols) { "" })
        haptics.tap()
    }

    fun addCol() {
        cols += 1
        for (i in rows.indices) rows[i] = rows[i] + ""
        ensureAligns()
        haptics.tap()
    }

    fun removeRow() {
        if (rows.size <= 1) return
        rows.removeAt(rows.lastIndex)
        haptics.tap()
    }

    fun removeCol() {
        if (cols <= 1) return
        cols -= 1
        for (i in rows.indices) rows[i] = rows[i].take(cols)
        ensureAligns()
        haptics.tap()
    }

    /** 循环切换某一列的对齐：左 → 中 → 右 → 左。 */
    fun cycleAlign(c: Int) {
        ensureAligns()
        val next = when (alignAt(c)) {
            TableAlign.Left -> TableAlign.Center
            TableAlign.Center -> TableAlign.Right
            TableAlign.Right -> TableAlign.Left
        }
        aligns = aligns.toMutableList().also { if (c in it.indices) it[c] = next }
        haptics.toggle(true)
    }

    fun finish() {
        ensureAligns()
        onDone(rows.map { r -> (0 until cols).map { r.getOrElse(it) { "" } } }, aligns.take(cols))
    }

    Dialog(
        // 返回键/点外面 → 按「完成」处理，不丢改动（memo-notes 也是这个行为）
        onDismissRequest = { finish() },
        // decorFitsSystemWindows = false：背景才能铺到状态栏区域（顶栏已用 statusBarsPadding 让位）
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp)
                .background(cs.background)
                .statusBarsPadding()
                // 导航条的让位交给底部那排按钮的 barBottom（maxOf(inset, 32dp)），
                // 这里不再叠一次，否则两处相加会偏高。
                .imePadding(),
        ) {
            // —— 顶栏：删除表格（最左）· 表格 · 完成 ——
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.reject()
                        onDeleteTable()
                    },
                    backgroundColor = Color.Transparent,
                    minWidth = 40.dp,
                    minHeight = 40.dp,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                        contentDescription = "删除表格",
                        tint = cs.error,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(text = "表格", style = MiuixTheme.textStyles.title4)
                Spacer(Modifier.weight(1f))
                TablePill(text = "完成", primary = true) { finish() }
            }

            // —— 表格本体：横竖都能滚（对齐按钮行与表格在**同一个**横向容器里）——
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    // 左右内距与正文的 22dp 对齐（见上面 cellW 的说明）
                    .padding(horizontal = 22.dp, vertical = 8.dp),
            ) {
                // 对齐按钮行：每列一颗，点一下循环「左 → 中 → 右」
                Row {
                    for (c in 0 until cols) {
                        Box(
                            modifier = Modifier
                                .width(cellW)
                                .height(28.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { cycleAlign(c) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when (alignAt(c)) {
                                    TableAlign.Left -> "居左"
                                    TableAlign.Center -> "居中"
                                    TableAlign.Right -> "居右"
                                },
                                style = MiuixTheme.textStyles.footnote1,
                                color = cs.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, cs.outline, RoundedCornerShape(12.dp)),
                ) {
                    rows.forEachIndexed { r, row ->
                        Row {
                            for (c in 0 until cols) {
                                val v = row.getOrElse(c) { "" }
                                val header = r == 0
                                Box(
                                    modifier = Modifier
                                        .width(cellW)
                                        .heightIn(min = cellMinH)
                                        .background(
                                            if (header) cs.surfaceContainerHigh else cs.surfaceContainer,
                                        )
                                        .border(0.5.dp, cs.outline)
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                ) {
                                    if (v.isEmpty()) {
                                        Text(
                                            text = if (header) "表头" else "",
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = cs.onSurfaceVariantSummary,
                                        )
                                    }
                                    BasicTextField(
                                        value = v,
                                        onValueChange = { setCell(r, c, it) },
                                        textStyle = TextStyle(
                                            fontSize = 15.sp,
                                            color = cs.onSurface,
                                            fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
                                            textAlign = when (alignAt(c)) {
                                                TableAlign.Left -> TextAlign.Start
                                                TableAlign.Center -> TextAlign.Center
                                                TableAlign.Right -> TextAlign.End
                                            },
                                        ),
                                        cursorBrush = SolidColor(cs.primary),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // —— 底栏四颗：增删行列 ——
            // ⚠️ 不能用 horizontalScroll（用户反馈「两边的距离改成一样」）：
            // 横向滚动容器把内容**左对齐**，内容比容器窄时富余的空白全堆在右边
            // ⇒ 左边 16dp、右边 16dp+富余，看着就是「左贴、右空」。
            // 改成逐项居中（spacedBy 的第二个参数是对齐方式）：两边留白自然相等。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // 与表格、与正文同一口径的 22dp（整页左右边距一致）
                    .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = barBottom),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                TablePill(text = "添加行") { addRow() }
                TablePill(text = "添加列") { addCol() }
                if (rows.size > 1) TablePill(text = "删除行") { removeRow() }
                if (cols > 1) TablePill(text = "删除列") { removeCol() }
            }
        }
    }
}

/** 表格编辑器里的胶囊按钮（底栏那几颗；主按钮用主题色）。 */
@Composable
private fun TablePill(
    text: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MiuixTheme.colorScheme
    val haptics = LocalXunjiHaptics.current
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (primary) cs.primary else cs.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.tap()
                onClick()
            }
            // 左右内距 18 → 13dp：用户要求「按钮短点」
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.main,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = if (primary) cs.onPrimary else cs.onSurface,
        )
    }
}
