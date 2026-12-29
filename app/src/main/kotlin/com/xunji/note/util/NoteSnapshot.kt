package com.xunji.note.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppLog
import com.xunji.note.data.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * **把笔记画成一张长图，存进系统相册**（2026-12-23 重写为**自绘**）。
 *
 * ── 为什么不再用 WebView（血泪） ───────────────────────────────────────────
 * 原实现是「造个 WebView、把 HTML 渲进它、再 `draw(Canvas)` 取图」。实测两件事：
 *  ① 硬件加速下 WebView 的内容画在渲染线程的硬件图层上，软件画布**永远拿到空白**
 *     （诊断实证：页面高度算得对 2967px，blank 却为 true）；
 *  ② 改成 `LAYER_TYPE_SOFTWARE` 强制软件层之后，**App 直接闪退**，
 *     且**没有任何 Java 崩溃记录**（AppLog 装了 UncaughtExceptionHandler，
 *     Java 崩必留文件）⇒ 是 native 崩 —— Skia 在软件层光栅化整页时分配失败会直接 abort。
 * 结论：**用 WebView 截长图这条路在真机上不可靠**，放弃。
 *
 * ── 现在的做法：自己排版、自己画 ────────────────────────────────────────
 * 寻记的正文本来就是 Compose 文本；这里用 `TextMeasurer` 逐块量高、逐块 `drawText`，
 * 画在一块普通位图上。全程是「量文本 + 画文本」，没有 WebView、没有硬件图层，
 * 内存只跟位图大小有关 ⇒ **不会崩**。
 *
 * 每块的处理（对照编辑器里的观感）：
 *  · 标题 `#..###`  → 放大加粗，上方留白
 *  · 普通段落       → 正文样式（行距跟着笔记设置）
 *  · 列表 `- ` / `1. ` → 前面画一个小圆点／序号
 *  · 引用 `> `      → 左侧一条竖线 + 次要色
 *  · 围栏代码块     → 灰底 + 等宽字体
 *  · 表格 `|...|`   → **画成真网格**（列等分，与编辑器里那张同一套口径）
 *  · 待办清单       → 画勾选框
 *  · 附件           → 文字提示张数（图/录音不进长图）
 */
object NoteSnapshot {

    /** 输出宽度（dp）。340dp ≈ 1105px（本机 3.25 密度），分享出去清晰、文件又不大。 */
    private const val WIDTH_DP = 340

    /** 四周留白（dp）。 */
    private const val PAD_DP = 22

    /**
     * 把这条笔记画成长图存进相册。
     *
     * @param fontFamilyResolver Compose 的字体解析器（调用方用 `LocalFontFamilyResolver.current` 传）
     * @param density 调用方的 LocalDensity
     * @return 存进相册的文件名；失败返回 null（细节看 `Download/xunji-diag/`）。
     */
    suspend fun saveNoteImage(
        context: Context,
        title: String,
        content: String,
        todos: List<TodoItem>,
        tags: List<String>,
        isTodo: Boolean,
        imageCount: Int,
        audioCount: Int,
        dark: Boolean,
        fontFamily: FontFamily,
        bodySizeSp: Float,
        lineHeightScale: Float,
        alignIndex: Int,
        markerColor: Color,
        quoteColor: Color,
        dimColor: Color,
        fontFamilyResolver: androidx.compose.ui.text.font.FontFamily.Resolver,
        density: Density,
    ): String? = withContext(Dispatchers.Main) {
        // ★ 必须主线程（2026-12-23 定的根因）：
        //   `TextMeasurer` 与字体解析器**不是线程安全的**，之前跑在 Dispatchers.Default 上，
        //   于是「块数（行数）一多就 native 崩」——而且没有 Java 堆栈可查。
        //   代价是排版会占主线程，所以下面配了 yield()：先让提示画出来，再逐页让出。
        yield()
        // 导出链路的诊断记录：只在**失败或分步**时落盘（见下面的 dumpDiag），
        // 不再逐行写探针 —— 每条都 fsync，导出 200 行的笔记就是两百次落盘。
        val log = StringBuilder()
        try {
            val w = (WIDTH_DP * density.density).toInt().coerceAtLeast(320)
            val pad = (PAD_DP * density.density).toInt()
            val contentW = (w - pad * 2).coerceAtLeast(64)
            val measurer = TextMeasurer(
                defaultFontFamilyResolver = fontFamilyResolver,
                defaultDensity = density,
                defaultLayoutDirection = LayoutDirection.Ltr,
            )

            val ink = if (dark) android.graphics.Color.parseColor("#E8E8EC") else
                android.graphics.Color.parseColor("#1A1A1E")
            val paper = if (dark) android.graphics.Color.parseColor("#121216") else
                android.graphics.Color.parseColor("#FFFFFF")
            val textColor = Color(ink)
            val lineColor = Color(if (dark) 0xFF3A3A44.toInt() else 0xFFE2E2E8.toInt())
            val codeBg = Color(if (dark) 0xFF26262E.toInt() else 0xFFF5F5F8.toInt())
            val headBg = Color(if (dark) 0xFF27272E.toInt() else 0xFFF7F7FA.toInt())

            val bodyStyle = TextStyle(
                fontSize = bodySizeSp.sp,
                lineHeight = (bodySizeSp * lineHeightScale.coerceAtLeast(1f)).sp,
                fontFamily = fontFamily,
                color = textColor,
                textAlign = when (alignIndex) {
                    1 -> androidx.compose.ui.text.style.TextAlign.Center
                    2 -> androidx.compose.ui.text.style.TextAlign.End
                    else -> androidx.compose.ui.text.style.TextAlign.Start
                },
            )
            val monoStyle = bodyStyle.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = (bodySizeSp * 0.94f).sp,
            )

            // ── 先把要画的东西排成「块」 ────────────────────────────────────
            val blocks = buildBlocks(
                measurer = measurer,
                title = title,
                content = content,
                todos = todos,
                isTodo = isTodo,
                tags = tags,
                imageCount = imageCount,
                audioCount = audioCount,
                bodyStyle = bodyStyle,
                monoStyle = monoStyle,
                contentW = contentW,
                markerColor = markerColor,
                quoteColor = quoteColor,
                dimColor = dimColor,
                codeBg = codeBg,
                density = density.density,
            )

            val footGap = density.density * 14f
            val footer = measurer.measure(
                AnnotatedString("由「寻记」生成 · " + formatFileStamp()),
                style = bodyStyle.copy(fontSize = (bodySizeSp * 0.8f).sp, color = dimColor),
                constraints = Constraints(maxWidth = contentW),
            )

            // ⚠️ **位图预算**（2026-12-23）：位图像素分配在 **native 堆**，
            //    分配失败是 native abort —— Java 的 try/catch 和 UncaughtExceptionHandler
            //    都拦不住（这正是「字数太长就闪退、却一个崩溃文件都没有」的原因）。
            //    旧实现把高度上限写成 24000px：1105×24000×4 ≈ 106MB，必崩。
            //    现在按「可用堆的 1/8」动态算，超出就**分页**（多存几张），内容不丢。
            // ⚠️ 本 App **没有开 largeHeap**（manifest 里没有），堆就是普通大小，
            //    所以上限不能按大堆估：32MB 预算 + 单页最高 9000px（9000×1105×4 ≈ 40MB），
            //    再大就容易在 `Bitmap.createBitmap` 上抛 OutOfMemoryError。
            val budgetBytes = (Runtime.getRuntime().maxMemory() / 8)
                .coerceAtMost(32L * 1024 * 1024)          // 再宽也不超过 32MB
                .coerceAtLeast(6L * 1024 * 1024)          // 小堆机器也留 6MB 可用
            val maxPageH = ((budgetBytes / 4) / w).toInt().coerceIn(1200, 9000)
            val usableH = (maxPageH - pad * 2 - (footGap + footer.size.height).toInt())
                .coerceAtLeast(600)

            // 极端长的笔记：块数封顶，避免把主线程拖到 ANR（每块都是文本布局，代价不低）
            val cappedBlocks = if (blocks.size > 1500) {
                log.append("⚠️ 块数 ${blocks.size} 超出上限 1500，只画前 1500 块\n")
                blocks.take(1500)
            } else {
                blocks
            }

            // 按块切页（边界落在块与块之间，图里不会半行断开）
            val pages = ArrayList<MutableList<Block>>()
            var cur = ArrayList<Block>()
            var curH = 0f
            cappedBlocks.forEach { b ->
                if (curH + b.height > usableH && cur.isNotEmpty()) {
                    pages += cur
                    cur = ArrayList()
                    curH = 0f
                }
                cur += b
                curH += b.height
            }
            if (cur.isNotEmpty()) pages += cur
            if (pages.isEmpty()) pages += ArrayList<Block>()

            log.append("宽=").append(w).append("px 内容宽=").append(contentW)
                .append("px 块数=").append(blocks.size)
                .append(" 每页限高=").append(maxPageH)
                .append("px 共 ").append(pages.size).append(" 页\n")
            // 分步诊断：排版已完成，先落一次盘。万一下面某页崩了，也能看到「排版是好的」。
            AppLog.dumpDiag("snapshot", log.toString())

            val names = ArrayList<String>()
            pages.forEachIndexed { idx, page ->
                var pageH = pad.toFloat()
                page.forEach { pageH += it.height }
                val totalH = (pageH + footGap + footer.size.height + pad).toInt()
                    .coerceAtMost(maxPageH)
                log.append("  第").append(idx + 1).append("页 高=").append(totalH).append("px\n")

                // ★ 单页分配失败**只跳过这一页**，别让整次导出白干：
                //   createBitmap 在内存不够时抛 OutOfMemoryError（Error，不是 Exception），
                //   这里单独兜住它，其余页照常出图。
                val bmp = runCatching {
                    Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
                }.onFailure {
                    log.append("  第").append(idx + 1).append("页位图分配失败（")
                        .append(it.javaClass.simpleName).append("），已跳过\n")
                }.getOrNull() ?: return@forEachIndexed
                bmp.eraseColor(paper)
                val canvas = androidx.compose.ui.graphics.Canvas(bmp.asImageBitmap())
                var cursor = pad.toFloat()
                CanvasDrawScope().draw(
                    density = density,
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = canvas,
                    size = Size(w.toFloat(), totalH.toFloat()),
                ) {
                    page.forEach { b ->
                        b.draw(this, pad.toFloat(), cursor)
                        cursor += b.height
                    }
                    // 页脚：多页时写出页码，免得几张图分不清先后
                    val footText = if (pages.size > 1) {
                        "由「寻记」生成 · " + formatFileStamp() + " · 第 ${idx + 1}/${pages.size} 页"
                    } else {
                        "由「寻记」生成 · " + formatFileStamp()
                    }
                    val lay = measurer.measure(
                        AnnotatedString(footText),
                        style = bodyStyle.copy(fontSize = (bodySizeSp * 0.8f).sp, color = dimColor),
                        constraints = Constraints(maxWidth = contentW),
                    )
                    drawText(lay, topLeft = Offset(pad.toFloat(), cursor + footGap))
                }
                val suffix = if (pages.size > 1) "-第${idx + 1}页" else ""
                val nm = runCatching {
                    insertToGallery(context, bmp, title.ifBlank { "未命名笔记" } + suffix)
                }.onFailure { log.append("  写相册异常：").append(it).append('\n') }.getOrNull()
                if (nm != null) names += nm
                bmp.recycle()
                // 逐页让出主线程：避免长时间独占导致界面卡死/ANR；
                // 同时把进度落盘，崩了也能看出卡在第几页。
                log.append("  已出第 ").append(idx + 1).append(" 页\n")
                AppLog.dumpDiag("snapshot", log.toString())
                yield()
            }

            log.append(
                if (names.isEmpty()) {
                    "结果：写相册失败\n"
                } else {
                    "结果：已存相册 ${names.size} 张（${names.joinToString()}）\n"
                },
            )
            AppLog.dumpDiag("snapshot", log.toString())
            names.firstOrNull()?.let { first ->
                if (names.size == 1) first else "$first 等 ${names.size} 张"
            }
        } catch (e: Throwable) {
            // 自绘这条路不该出异常；真出了也要留证据（这是纯 Java 异常，抓得到）
            log.append("绘制异常：").append(e).append('\n')
            AppLog.warn("长图", "绘制失败：${e.message}")
            AppLog.dumpDiag("snapshot", log.toString())
            null
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // 块模型：每个块知道「自己多高」和「把自己画在哪」
    // ────────────────────────────────────────────────────────────────────────

    /** 一个可绘制的块。 */
    private interface Block {
        val height: Float
        fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, x: Float, y: Float)
    }

    private class Gap(override val height: Float) : Block {
        override fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, x: Float, y: Float) = Unit
    }

    private class TextBlock(
        private val layout: TextLayoutResult,
        private val topPad: Float = 0f,
        private val bottomPad: Float = 0f,
        private val bg: Color? = null,
        private val bgPadH: Float = 0f,
        private val bgPadV: Float = 0f,
        private val quoteBar: Boolean = false,
        private val quoteColor: Color = Color.Unspecified,
    ) : Block {
        override val height: Float = layout.size.height + topPad + bottomPad +
            (if (bg != null) bgPadV * 2 else 0f)

        override fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, x: Float, y: Float) {
            val yy = y + topPad
            if (bg != null) {
                scope.drawRect(
                    color = bg,
                    topLeft = Offset(x, yy),
                    size = Size(scope.size.width - x * 2, layout.size.height + bgPadV * 2),
                )
            }
            if (quoteBar) {
                scope.drawRect(
                    color = quoteColor,
                    topLeft = Offset(x, yy + 2f),
                    size = Size(3f, layout.size.height - 4f),
                )
                scope.drawText(layout, topLeft = Offset(x + 14f, yy + bgPadV))
            } else {
                scope.drawText(layout, topLeft = Offset(x + bgPadH, yy + bgPadV))
            }
        }
    }

    /** 表格块：按列等分画网格 + 单元格文字（与编辑器里那张同一个口径）。 */
    private class TableBlock(
        private val cells: List<List<String>>,
        private val aligns: List<TableAlign>,
        private val layouts: List<List<TextLayoutResult>>,
        private val rowH: Float,
        private val headH: Float,
        private val inkColor: Color,
        private val headBg: Color,
        private val lineColor: Color,
        private val densityHint: Float,
    ) : Block {
        override val height: Float = headH + rowH * (layouts.size - 1).coerceAtLeast(0)

        override fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, x: Float, y: Float) {
            val cols = cells.maxOfOrNull { it.size } ?: 1
            val totalW = scope.size.width - x * 2
            val colW = totalW / cols
            // 表头底色
            scope.drawRect(headBg, Offset(x, y), Size(totalW, headH))
            // 竖线
            for (c in 0..cols) {
                val xx = x + colW * c
                scope.drawLine(lineColor, Offset(xx, y), Offset(xx, y + height), strokeWidth = 1.5f * densityHint)
            }
            // 横线
            var yy = y
            scope.drawLine(lineColor, Offset(x, yy), Offset(x + totalW, yy), strokeWidth = 1.5f * densityHint)
            layouts.forEachIndexed { r, _ ->
                val cellH = if (r == 0) headH else rowH
                yy += cellH
                scope.drawLine(lineColor, Offset(x, yy), Offset(x + totalW, yy), strokeWidth = 1.5f * densityHint)
            }
            // 单元格文字（垂直居中）
            layouts.forEachIndexed { r, row ->
                val cellH = if (r == 0) headH else rowH
                val rowTop = y + (if (r == 0) 0f else headH + rowH * (r - 1))
                row.forEachIndexed { c, lay ->
                    val tw = lay.size.width.toFloat()
                    val th = lay.size.height.toFloat()
                    val cellLeft = x + colW * c
                    val tx = when (aligns.getOrElse(c) { TableAlign.Left }) {
                        TableAlign.Left -> cellLeft + 10f * (densityHint)
                        TableAlign.Center -> cellLeft + (colW - tw) / 2f
                        TableAlign.Right -> cellLeft + colW - 10f * (densityHint) - tw
                    }
                    scope.drawText(lay, topLeft = Offset(tx, rowTop + (cellH - th) / 2f))
                }
            }
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // 排版：把 Markdown 文本切成块
    // ────────────────────────────────────────────────────────────────────────

    private fun buildBlocks(
        measurer: TextMeasurer,
        title: String,
        content: String,
        todos: List<TodoItem>,
        isTodo: Boolean,
        tags: List<String>,
        imageCount: Int,
        audioCount: Int,
        bodyStyle: TextStyle,
        monoStyle: TextStyle,
        contentW: Int,
        markerColor: Color,
        quoteColor: Color,
        dimColor: Color,
        codeBg: Color,
        density: Float,
    ): List<Block> {
        // 所有留白都按 dp 换算（直接写 px 的话，在低密度屏上会窄得看不见）
        val dp = density
        val out = ArrayList<Block>()
        fun m(text: String, style: TextStyle = bodyStyle, w: Int = contentW): TextLayoutResult =
            measurer.measure(AnnotatedString(text), style = style, constraints = Constraints(maxWidth = w))

        // ① 笔记标题（大字号、加粗）
        val safeTitle = title.ifBlank { "未命名笔记" }
        out += TextBlock(
            m(safeTitle, bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * 1.5f).sp, fontWeight = FontWeight.Bold)),
            bottomPad = 18f * dp,
        )

        // ② 正文 / 待办
        if (isTodo) {
            todos.forEach { item ->
                out += TextBlock(
                    m((if (item.done) "☑  " else "☐  ") + item.text),
                    bottomPad = 8f * dp,
                )
            }
        } else {
            val lines = content.replace("\r\n", "\n").split('\n')
            var i = 0
            while (i < lines.size) {
                val raw = lines[i]
                val line = raw.trimEnd()
                val t = line.trim()
                when {
                    // —— 围栏代码块 ——
                    t.startsWith("```") || t.startsWith("~~~") -> {
                        val fence = if (t.startsWith("```")) "```" else "~~~"
                        var j = i + 1
                        val code = StringBuilder()
                        while (j < lines.size && !lines[j].trimStart().startsWith(fence)) {
                            code.append(lines[j]).append('\n'); j++
                        }
                        out += TextBlock(
                            m(code.toString().trimEnd('\n'), monoStyle),
                            topPad = 6f * dp, bottomPad = 6f * dp,
                            bg = codeBg,
                            bgPadV = 10f * dp, bgPadH = 10f * dp,
                        )
                        i = if (j < lines.size) j + 1 else lines.size
                        continue
                    }
                    // —— 表格 ——
                    t.startsWith("|") -> {
                        var j = i
                        val rows = ArrayList<List<String>>()
                        var aligns: List<TableAlign> = emptyList()
                        while (j < lines.size && lines[j].trimStart().startsWith("|")) {
                            val cells = t2cells(lines[j])
                            if (isDividerRow(lines[j])) {
                                aligns = divAligns(lines[j])
                            } else {
                                rows += cells
                            }
                            j++
                        }
                        if (rows.isNotEmpty()) {
                            val cols = rows.maxOfOrNull { it.size } ?: 1
                            val colW = ((contentW - 0) / cols).coerceAtLeast(24)
                            val cellPads = 20f * dp
                            val layouts = rows.mapIndexed { r, row ->
                                (0 until cols).map { c ->
                                    val txt = row.getOrElse(c) { "" }
                                    val st = if (r == 0) {
                                        bodyStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = (bodyStyle.fontSize.value * 0.94f).sp)
                                    } else {
                                        bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * 0.94f).sp)
                                    }
                                    measurer.measure(
                                        AnnotatedString(txt.ifEmpty { " " }),
                                        style = st,
                                        constraints = Constraints(maxWidth = (colW - cellPads).toInt().coerceAtLeast(16)),
                                    )
                                }
                            }
                            val maxCellH = layouts.flatten().maxOf { it.size.height.toFloat() }
                            val headH = layouts.first().maxOf { it.size.height.toFloat() } + 22f * dp
                            val rowH = maxCellH + 22f * dp
                            out += TextBlock(m(" "), topPad = 8f * dp, bottomPad = 0f) // 上方留白
                            out += TableBlock(
                                cells = rows, aligns = aligns, layouts = layouts,
                                rowH = rowH, headH = headH,
                                inkColor = bodyStyle.color,
                                headBg = if (bodyStyle.color.luminance() > 0.5f) {
                                    Color(0x14000000)
                                } else {
                                    Color(0x1AFFFFFF)
                                },
                                lineColor = if (bodyStyle.color.luminance() > 0.5f) {
                                    Color(0x33000000)
                                } else {
                                    Color(0x33FFFFFF)
                                },
                                densityHint = dp,
                            )
                            out += TextBlock(m(" "), topPad = 0f, bottomPad = 8f * dp)
                        }
                        i = j
                        continue
                    }
                    // —— 标题行 ——
                    t.startsWith("#") -> {
                        val hashes = t.takeWhile { it == '#' }.length
                        val txt = t.drop(hashes).trim()
                        val scale = when (hashes) {
                            1 -> 1.35f; 2 -> 1.2f; else -> 1.08f
                        }
                        out += TextBlock(
                            m(txt, bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * scale).sp, fontWeight = FontWeight.Bold)),
                            topPad = 16f * dp, bottomPad = 8f * dp,
                        )
                    }
                    // —— 引用 ——
                    t.startsWith(">") -> {
                        out += TextBlock(
                            m(t.drop(1).trim().ifEmpty { " " }, bodyStyle.copy(color = quoteColor)),
                            quoteBar = true, quoteColor = quoteColor, bottomPad = 8f * dp,
                        )
                    }
                    // —— 列表 ——
                    t.startsWith("- ") || t.startsWith("* ") || t.startsWith("+ ") -> {
                        out += TextBlock(m("·  " + t.drop(2)), bottomPad = 6f * dp)
                    }
                    Regex("^\\d+[.、]\\s").containsMatchIn(t) -> {
                        out += TextBlock(m(t), bottomPad = 6f * dp)
                    }
                    t.isEmpty() -> out += Gap(bodyStyle.lineHeight.value * 0.6f * dp)
                    else -> out += TextBlock(m(line), bottomPad = 10f * dp)
                }
                i++
            }
        }

        // ③ 附件提示
        if (imageCount > 0) {
            out += TextBlock(
                m("（另含 $imageCount 张图片，未包含在本图里）", bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * 0.85f).sp, color = dimColor)),
                topPad = 8f * dp,
            )
        }
        if (audioCount > 0) {
            out += TextBlock(
                m("（另含 $audioCount 段录音，未包含在本图里）", bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * 0.85f).sp, color = dimColor)),
                topPad = 4f * dp,
            )
        }
        // ④ 标签
        if (tags.isNotEmpty()) {
            out += TextBlock(
                m(tags.joinToString("  ") { "#$it" }, bodyStyle.copy(fontSize = (bodyStyle.fontSize.value * 0.9f).sp, color = markerColor)),
                topPad = 14f * dp,
            )
        }
        return out
    }

    /** 把一行 `| a | b |` 切成单元格。 */
    private fun t2cells(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|")) s = s.dropLast(1)
        return s.split('|').map { it.trim() }
    }

    /** 是不是 `| --- | :--: |` 那条分隔行。 */
    private fun isDividerRow(line: String): Boolean {
        val cells = t2cells(line)
        return cells.isNotEmpty() && cells.all { c ->
            c.isNotEmpty() && c.all { it == '-' || it == ':' || it == ' ' }
        }
    }

    private fun divAligns(line: String): List<TableAlign> = t2cells(line).map { c ->
        val t = c.trim()
        when {
            t.startsWith(":") && t.endsWith(":") -> TableAlign.Center
            t.endsWith(":") -> TableAlign.Right
            else -> TableAlign.Left
        }
    }

    /**
     * 把位图写进**相册**；相册那条路失败就**退回 Download**。
     *
     * @return 带位置的描述（如 `Pictures/寻记/xxx.png` 或 `Download/xunji-长图/xxx.png`），失败 null。
     *
     * ⚠️ 为什么要这么绕（2026-12-23 真机踩坑）：
     *    Android 10+ 写相册要用 `IS_PENDING`：先标 pending、写完再更新一次清掉。
     *    但这一步会**静默失败**（不抛异常、返回 0 行），条目就一直 pending，
     *    MediaProvider 随后把它**当垃圾清掉** —— 用户看到的现象正是
     *    「提示已存相册，相册里却没有」（实机里那文件被改名成 `.trashed-…`）。
     *    所以：明确主存储卷 + 写完**校验**（update 行数、文件大小），不过就退回 Download。
     */
    private fun insertToGallery(context: Context, bmp: Bitmap, base: String): String? {
        val name = safeFileBase(base) + "-" + System.currentTimeMillis() % 100000 + ".png"
        // ① 相册
        val inGallery = runCatching {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // 明确指定**主存储卷**：EXTERNAL_CONTENT_URI 在某些 ROM 上会落到别的卷，
                // 导致随后的 update / query 对不上号。
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/寻记")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: error("insert 返回 null")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) error("compress 失败")
            } ?: error("打开输出流失败")
            // ② 清 pending，并**校验真的清掉了**
            val cleared = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null, null,
                )
            } else {
                1
            }
            // ③ 再查一次大小：条目不 pending 且大小 > 0 才算真的落地
            val size = querySize(resolver, uri)
            if (cleared <= 0 || size <= 0L) error("pending 未清干净（cleared=$cleared size=$size）")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            "Pictures/寻记/$name"
        }.onFailure {
            AppLog.warn("长图", "写相册失败，改存 Download：${it.message}")
        }.getOrNull()
        if (inGallery != null) {
            AppLog.info("长图", "已存进相册：$inGallery")
            return inGallery
        }

        // ④ 退回 Download（走 MediaStore.Downloads，和导出 HTML/PDF 同一条路）
        val ok = runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/xunji-长图",
                )
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("insert 返回 null")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) error("compress 失败")
            } ?: error("打开输出流失败")
            "Download/xunji-长图/$name"
        }.getOrNull()
        if (ok != null) AppLog.info("长图", "已存到 $ok")
        return ok
    }

    /** 查某个 MediaStore 条目的大小（拿不到就当 0）。 */
    private fun querySize(
        resolver: android.content.ContentResolver,
        uri: android.net.Uri,
    ): Long = runCatching {
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    /** 文件名里去掉不能用的字符。 */
    private fun safeFileBase(s: String): String =
        s.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").take(40).ifBlank { "未命名笔记" }
}
