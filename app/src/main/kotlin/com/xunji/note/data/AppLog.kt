package com.xunji.note.data

import android.content.Context
import android.content.SharedPreferences
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.xunji.note.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 日志分类（对齐云音乐那套：每类可单独开关）。 */
enum class LogType(val label: String) {
    APP("应用"),
    CRASH("崩溃"),
    NOTE("笔记"),
    EDIT("编辑"),
    BACKUP("备份"),
    REMINDER("提醒"),
    SEARCH("搜索"),
    PERF("性能"),
}

/** 日志级别。 */
enum class LogLevel(val label: String) {
    DEBUG("调试"),
    INFO("信息"),
    WARN("警告"),
    ERROR("错误"),
}

data class LogEntry(
    val time: Long,
    val level: LogLevel,
    val type: LogType,
    val tag: String,
    val message: String,
    val detail: String? = null,
) {
    /** 文件里的一条记录：首行 + 缩进的 detail 行（读回时能还原堆栈）。 */
    fun record(): String = buildString {
        append(plain)
        detail?.lines()?.forEach { line -> append("\n    ").append(line) }
    }

    val plain: String
        get() = buildString {
            append(FMT.format(Date(time)))
            append(" | ").append(level.name).append(" | ").append(type.label)
            append(" | ").append(tag).append(" | ").append(message)
            detail?.let { append("\n").append(it) }
        }

    /** 估算占用（日志裁剪用，避免每次都拼整条字符串）。 */
    val size: Int get() = 32 + tag.length + message.length + (detail?.length ?: 0)

    /** 警告及以上算「问题日志」。 */
    val isProblem: Boolean get() = level == LogLevel.WARN || level == LogLevel.ERROR

    companion object {
        val FMT: SimpleDateFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)
    }
}

/** 供旧调用点继续用的日志标签（tag → 分类）。 */
fun logTypeOf(tag: String): LogType = when (tag) {
    "笔记" -> LogType.NOTE
    "编辑", "拖动" -> LogType.EDIT
    "备份", "同步" -> LogType.BACKUP
    "提醒" -> LogType.REMINDER
    "搜索" -> LogType.SEARCH
    "帧率", "性能" -> LogType.PERF
    "崩溃" -> LogType.CRASH
    else -> LogType.APP
}

/**
 * 运行日志。
 *
 * 三处出口，对齐云音乐那套做法：
 * 1. 内存环形缓冲 —— 日志页实时读，按字节预算有界（不会因为跑久了把内存吃满）
 * 2. 文件 —— files/log.txt 追加写，超过上限裁到最近若干条；
 * 3. 系统 logcat —— 统一 tag 前缀，`adb logcat --uid` 也能捞到。
 *
 * 另有：分类开关（掩码持久化）、崩溃报告落盘（内部 + 外部副本各一份，保留最近 10 份）、
 * 写入前脱敏。
 */
object AppLog {
    private const val FILE_NAME = "log.txt"
    private const val CRASH_DIR = "crash_logs"

    /** 崩溃报告在 Download 下的子目录名。 */
    private const val DOWNLOAD_CRASH_DIR = "xunji-crash"

    /** Download 里最多留几份崩溃报告（与内部保留数分开，那个是 MAX_CRASH_FILES）。 */
    private const val MAX_DOWNLOAD_CRASHES = 5
    private const val PREFS = "app_log_control"
    private const val PREFS_PREFIX = "type_"
    private const val LOGCAT_TAG = "Xunji"

    /** 内存缓冲上限：条数 + 字节预算（两条都超才裁）。 */
    private const val MAX_ENTRIES = 500
    private const val MAX_BYTES = 512 * 1024

    /** 文件上限：超过就裁到最近 MAX_ENTRIES 条。 */
    private const val FILE_MAX_BYTES = 512 * 1024

    private const val MAX_CRASH_FILES = 10

    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)
    private val fullFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)

    /** 崩溃报告文件名里的时间戳（文件名不能带冒号）。 */
    /** 崩溃探针的文件名（放应用外部目录，逐行 fsync，崩了也不丢）。 */
    private const val TRACE_FILE = "trace.txt"

    private val STAMP_FORMAT = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.CHINA)

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    private val _enabledMask = MutableStateFlow(0)
    val enabledMask: StateFlow<Int> = _enabledMask.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var logFile: File? = null

    private fun allEnabledMask(): Int = LogType.entries.fold(0) { acc, t -> acc or (1 shl t.ordinal) }

    fun install(context: Context) {
        val app = context.applicationContext
        appContext = app
        logFile = File(app.filesDir, FILE_NAME)

        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        var mask = allEnabledMask()
        LogType.entries.forEach { type ->
            if (!p.getBoolean(PREFS_PREFIX + type.name, true)) mask = mask and (1 shl type.ordinal).inv()
        }
        _enabledMask.value = mask

        // 读回上次的日志尾巴（含崩溃堆栈），重开 App 还能看到历史
        _entries.value = runCatching {
            val f = logFile ?: return@runCatching emptyList()
            if (!f.exists()) return@runCatching emptyList()
            parseLogText(f.readText()).takeLast(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    fun isTypeEnabled(type: LogType): Boolean = (_enabledMask.value and (1 shl type.ordinal)) != 0

    fun setTypeEnabled(type: LogType, enabled: Boolean) {
        val bit = 1 shl type.ordinal
        _enabledMask.value = if (enabled) _enabledMask.value or bit else _enabledMask.value and bit.inv()
        prefs?.edit()?.putBoolean(PREFS_PREFIX + type.name, enabled)?.apply()
    }

    fun setAllEnabled(enabled: Boolean) {
        _enabledMask.value = if (enabled) allEnabledMask() else 0
        prefs?.edit()?.apply {
            LogType.entries.forEach { putBoolean(PREFS_PREFIX + it.name, enabled) }
        }?.apply()
    }

    fun enabledCount(): Int = LogType.entries.count { isTypeEnabled(it) }

    // ---------- 写入 ----------

    /** 兼容旧调用：tag 决定分类，级别信息。 */
    fun add(tag: String, message: String) = log(LogLevel.INFO, logTypeOf(tag), tag, message)

    fun debug(tag: String, message: String, type: LogType = logTypeOf(tag)) =
        log(LogLevel.DEBUG, type, tag, message)

    fun info(tag: String, message: String, type: LogType = logTypeOf(tag)) =
        log(LogLevel.INFO, type, tag, message)

    fun warn(tag: String, message: String, error: Throwable? = null, type: LogType = logTypeOf(tag)) =
        log(LogLevel.WARN, type, tag, message, error?.stackTraceToString())

    fun error(tag: String, message: String, error: Throwable? = null, type: LogType = logTypeOf(tag)) =
        log(LogLevel.ERROR, type, tag, message, error?.stackTraceToString())

    fun log(
        level: LogLevel,
        type: LogType,
        tag: String,
        message: String,
        detail: String? = null,
    ) {
        // 崩溃类永远记（不然用户报的问题自己先被开关吃掉）
        if (type != LogType.CRASH && !isTypeEnabled(type)) return

        val entry = LogEntry(
            time = System.currentTimeMillis(),
            level = level,
            type = type,
            tag = tag,
            message = redact(message),
            detail = detail?.let(::redact),
        )

        _entries.value = bounded(_entries.value + entry)

        // logcat：统一前缀，方便 adb / 分享出去后别人也能搜
        runCatching {
            val line = "${entry.tag} ${entry.message}"
            when (level) {
                LogLevel.DEBUG -> Log.d(LOGCAT_TAG, line)
                LogLevel.INFO -> Log.i(LOGCAT_TAG, line)
                LogLevel.WARN -> Log.w(LOGCAT_TAG, line)
                LogLevel.ERROR -> Log.e(LOGCAT_TAG, line)
            }
        }

        runCatching {
            val f = logFile ?: return@runCatching
            f.appendText(entry.record() + "\n\n")
            if (f.length() > FILE_MAX_BYTES) {
                // 裁剪按「记录块」保留最近 MAX_ENTRIES 条（块之间是空行）
                val blocks = f.readText().split("\n\n").filter { it.isNotBlank() }
                f.writeText(blocks.takeLast(MAX_ENTRIES).joinToString("\n\n", postfix = "\n\n"))
            }
        }
    }

    /**
     * 清空日志：内存 + log.txt + **崩溃报告文件**（内部与外部副本都删）。
     *
     * @return 一并删掉的崩溃报告份数
     */
    fun clear(): Int {
        _entries.value = emptyList()
        runCatching { logFile?.writeText("") }
        var removed = 0
        val app = appContext
        if (app != null) {
            removed += deleteCrashFiles(File(app.filesDir, CRASH_DIR))
            app.getExternalFilesDir(null)?.let { removed += deleteCrashFiles(File(it, CRASH_DIR)) }
        }
        // 清空后不再写任何"清空日志"记录——列表就是干净的（提示条已经反馈过了）
        return removed
    }

    private fun deleteCrashFiles(dir: File): Int {
        if (!dir.exists()) return 0
        val files = dir.listFiles { f: File -> f.isFile && f.name.startsWith("crash-") } ?: return 0
        var count = 0
        files.forEach { if (runCatching { it.delete() }.getOrDefault(false)) count++ }
        return count
    }

    /** 完整文本（导出 / 分享用）。 */
    fun exportText(): String = buildString {
        append("寻记 · 运行日志\n")
        append("导出时间：").append(fullFmt.format(Date())).append("\n")
        append("应用版本：").append(BuildConfig.VERSION_NAME).append("\n")
        append("设备：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
        append("（Android ").append(Build.VERSION.RELEASE).append("）\n\n")
        _entries.value.reversed().forEach { append(it.plain).append('\n') }
    }

    // ---------- 崩溃 ----------

    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { recordCrash(thread.name, throwable) }
            // 记一次连续崩溃：下次启动若发现「没走完首帧」或「连崩两次」，
            // 会自动进材质安全模式（同步落盘，崩在这一行之后也不丢）
            appContext?.let { ctx -> runCatching { StartupGuard.noteCrash(ctx) } }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** 崩溃报告：设备/版本/线程/异常/堆栈/内存 + 近期日志尾巴，内部与外部各留一份。 */
    fun recordCrash(threadName: String, throwable: Throwable) {
        log(
            level = LogLevel.ERROR,
            type = LogType.CRASH,
            tag = "崩溃/$threadName",
            message = throwable.message ?: throwable.javaClass.name,
            detail = throwable.stackTraceToString(),
        )

        val app = appContext ?: return
        val report = buildString {
            appendLine("=== 寻记 崩溃报告 ===")
            appendLine("时间: ${fullFmt.format(Date())}")
            appendLine("应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("包名: ${app.packageName}")
            appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("崩溃线程: $threadName")
            appendLine("异常类型: ${throwable.javaClass.name}")
            appendLine("异常信息: ${throwable.message ?: "无"}")
            appendLine()
            appendLine("=== 异常堆栈 ===")
            appendLine(throwable.stackTraceToString())
            appendLine("=== 内存 ===")
            val runtime = Runtime.getRuntime()
            appendLine("Java 堆: ${(runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024}MB / ${runtime.maxMemory() / 1024 / 1024}MB")
            appendLine("Native 堆: ${android.os.Debug.getNativeHeapAllocatedSize() / 1024 / 1024}MB")
            appendLine()
            appendLine("=== 近期运行日志（末 60 条）===")
            _entries.value.takeLast(60).reversed().forEach { appendLine(it.plain) }
        }
        val safe = redact(report)
        val stamp = System.currentTimeMillis()

        val internalDir = File(app.filesDir, CRASH_DIR).apply { mkdirs() }
        writeRotated(File(internalDir, "crash-$stamp.log"), safe)

        // 外部副本：应用内打不开时（启动就崩），文件管理器里也能拿到
        runCatching {
            val external = app.getExternalFilesDir(null) ?: return@runCatching
            val dir = File(external, CRASH_DIR).apply { mkdirs() }
            writeRotated(File(dir, "crash-$stamp.log"), safe)
        }

        // 公共 Download 再放一份：Android/data 在部分 ROM 的文件管理器里进不去，
        // 而 Download 人人都能打开 —— 崩溃时用户不需要任何操作，日志就已经躺在那儿了。
        runCatching { writeCrashToDownloads(app, safe) }
    }

    /**
     * 把崩溃报告写进公共 Download 目录（走 MediaStore，无需存储权限）。
     *
     * 只保留最近 [MAX_CRASH_FILES] 份：每次崩溃都写，不清会越堆越多。
     */
    private fun writeCrashToDownloads(context: android.content.Context, text: String) {
        // 2026-12-21（应急取证）：除了 Download，**再写一份到应用自己的外部目录**
        // `/storage/emulated/0/Android/data/com.xunji.note/files/crash/`。
        // 为什么：Download 那份走 MediaStore，写入失败（或被用户的文件管理器移走）就查不到了；
        // 而外部目录这份是普通文件写入，更稳，也让「帮忙排查的人」能直接读到。
        runCatching {
            val dir = java.io.File(context.getExternalFilesDir(null), "crash")
            if (dir.exists() || dir.mkdirs()) {
                val f = java.io.File(dir, "crash-${System.currentTimeMillis()}.txt")
                f.writeText(text)
                // 只留最近 5 份
                dir.listFiles()?.sortedByDescending { it.lastModified() }
                    ?.drop(5)?.forEach { it.delete() }
            }
        }
        val name = "xunji-crash-" + STAMP_FORMAT.format(Date()) + ".txt"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/" + DOWNLOAD_CRASH_DIR,
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        pruneDownloadCrashes(resolver)
    }

    // ──────────────────────────────────────────────────────────────────────
    // 关于「逐行探针」（2026-12-23 加、2026-12-24 撤）：
    // 排查「长文本一进编辑器就闪退」时，这里曾有一套写 `Download/xunji-trace/` 的落盘探针
    // （native abort 没有 Java 堆栈，只能靠「崩溃点 = 文件最后一行」定位）。
    // 真因已定案并修掉（采样层没裁边界 → 录制缓冲随正文长度涨 → 采样方建纹理时 native 分配失败，
    // 见 XunjiPage / XunjiApp 的 clipToBounds 注释），探针随之撤除 ——
    // 它每写一行都要 fsync，正常使用时纯属白耗。
    // 需要再看崩溃现场时，请走 [dumpDiag]（低频、只在导出等关键路径调用）。
    // ──────────────────────────────────────────────────────────────────────

    /**
     * **写一份诊断到 `Download/xunji-diag/`**（2026-12-22）。
     *
     * 用途：导出长图 / 导出 HTML·PDF 这类「点了没反应」的功能，出问题时需要留下证据 ——
     * 应用内部的 log.txt 读不到（权限），所以把关键中间值直接写到公共目录。
     * 只保留最近 20 份，不会越堆越多。
     */
    fun dumpDiag(name: String, text: String) {
        val app = appContext ?: return
        runCatching {
            val dir = File(app.getExternalFilesDir(null), "diag")
            if (dir.exists() || dir.mkdirs()) {
                File(dir, "$name-${System.currentTimeMillis()}.txt").writeText(text)
                dir.listFiles()?.sortedByDescending { it.lastModified() }
                    ?.drop(20)?.forEach { it.delete() }
            }
        }
        runCatching {
            val fileName = "xunji-diag-" + name + "-" + STAMP_FORMAT.format(Date()) + ".txt"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/xunji-diag",
                )
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching
            resolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }
    }

    /**
     * **临时诊断（2026-12-22）**：把一段文本写到 `Download/xunji-table/` 与应用的
     * `files/table/`，用于给「排表数值」取证 —— 内部 log.txt 读不到，这样最省事。
     */
    fun dumpTableDiag(text: String) {
        val app = appContext ?: return
        runCatching {
            val dir = File(app.getExternalFilesDir(null), "table")
            if (dir.exists() || dir.mkdirs()) {
                File(dir, "table-${System.currentTimeMillis()}.txt").writeText(text)
                dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
            }
        }
        runCatching {
            val name = "xunji-table-" + STAMP_FORMAT.format(Date()) + ".txt"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/xunji-table",
                )
            }
            val resolver = app.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching
            resolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }
    }

    /** 清掉 Download 里旧的崩溃报告，只留最近几份。 */
    private fun pruneDownloadCrashes(resolver: android.content.ContentResolver) {
        runCatching {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATE_ADDED,
            )
            val selection = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?"
            val args = arrayOf(Environment.DIRECTORY_DOWNLOADS + "/" + DOWNLOAD_CRASH_DIR + "%")
            val rows = mutableListOf<Pair<Long, Long>>()
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    rows += cursor.getLong(0) to cursor.getLong(1)
                }
            }
            if (rows.size <= MAX_DOWNLOAD_CRASHES) return@runCatching
            rows.sortedBy { it.second }.dropLast(MAX_DOWNLOAD_CRASHES).forEach { (id, _) ->
                runCatching {
                    resolver.delete(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        MediaStore.MediaColumns._ID + "=?",
                        arrayOf(id.toString()),
                    )
                }
            }
        }
    }

    /**
     * 「上次启动没走完首帧」的补记。
     *
     * 为什么要单独有这一条：**原生崩溃（AGSL / GPU 驱动 abort）不会走 Java 的
     * 未捕获异常处理器**，常规崩溃报告根本不会生成。只有靠启动时留下的标记，
     * 在下次启动才发现「上一次没能启动完」，把这条线索落到 Download 里。
     */
    /**
     * 首帧之后把「启动失败报告」落盘（原因由 [StartupGuard.takePendingCrashReport] 取出）。
     *
     * 和 [noteStartupFailure] 的区别只有一个：**这个是在启动跑通之后才调的**，
     * 所以那次 MediaStore 写入不会再卡在 Application.onCreate 的关键路径上。
     */
    fun writePendingStartupFailure(context: Context) {
        val pending = StartupGuard.takePendingCrashReport(context) ?: return
        noteStartupFailure(context, pending.reason, pending.previousStage)
    }

    /**
     * [previousStage] 必须是**上一次**进程留下的那一步（由 [StartupGuard.Previous] 快照带出来）。
     *
     * ⚠️ 别在这里现读 `StartupGuard.lastStage()` —— 那读到的是**本轮**自己的 stage。
     * 历史上就是这么串台的：报告里写着「上次走到: MainActivity.onCreate」，
     * 可那次根本没创建过界面（2026-12-20 才发现，同时抓到「后台进程判据被顺序 bug 废掉」）。
     */
    fun noteStartupFailure(context: Context, detail: String, previousStage: String = "无") {
        runCatching {
            val text = buildString {
                appendLine("=== 寻记 启动失败记录 ===")
                appendLine("时间: ${fullFmt.format(Date())}")
                appendLine("应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("包名: ${context.packageName}")
                appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                appendLine("系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                appendLine("判定: $detail")
                appendLine("上次走到: $previousStage")
                appendLine()
                appendLine("说明: 上一次启动没有走到首帧就结束了。看上面「判定」分两种：")
                appendLine("  · 「界面已创建但没走到首帧」= 真的卡在打开界面这一步；")
                appendLine("  · 「界面都没创建、死在 Application.onCreate 里」= 进程在 Application 阶段就没了。")
                appendLine("没有 Java 堆栈时，通常是原生层（着色器 / GPU 驱动）abort，")
                appendLine("也可能是进程被外部结束（装新包 / 被系统回收 / 后台被杀）—— 单独一次多为后者。")
                appendLine("对照日志里的两行锚点：")
                appendLine("  · 只有「启动 v1.0」= 死在 Application.onCreate 里；")
                appendLine("  · 「启动 v1.0」+「应用就绪」却没有「界面创建」= 后台进程（提醒 / 备份 / 小组件）。")
                appendLine()
                appendLine("=== 近期运行日志（末 80 条）===")
                _entries.value.takeLast(80).reversed().forEach { appendLine(it.plain) }
            }
            writeCrashToDownloads(context, redact(text))
        }
    }

    fun crashFiles(context: Context): List<File> {
        val dir = File(context.applicationContext.filesDir, CRASH_DIR)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f: File -> f.isFile && f.name.startsWith("crash-") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun readCrash(file: File): String = runCatching { file.readText() }.getOrDefault("读取失败")

    // ---------- 内部工具 ----------

    private fun writeRotated(file: File, text: String) {
        runCatching {
            file.writeText(text)
            val dir = file.parentFile ?: return@runCatching
            val existing = dir.listFiles { f: File -> f.isFile && f.name.startsWith("crash-") } ?: emptyArray()
            if (existing.size > MAX_CRASH_FILES) {
                existing.sortedBy { it.lastModified() }
                    .take(existing.size - MAX_CRASH_FILES)
                    .forEach { it.delete() }
            }
        }
    }

    private fun bounded(list: List<LogEntry>): List<LogEntry> {
        var current = if (list.size > MAX_ENTRIES) list.takeLast(MAX_ENTRIES) else list
        // 用长度估算代替 it.plain（每次都拼字符串+格式化时间，写日志时会变成热点）
        while (current.size > 1 && current.sumOf { it.size } > MAX_BYTES) {
            current = current.drop(1)
        }
        return current
    }

    /** 解析日志文件（记录块之间空行分隔；块内缩进行是 detail/堆栈）。 */
    fun parseLogText(text: String): List<LogEntry> =
        text.split("\n\n")
            .filter { it.isNotBlank() }
            .mapNotNull(::parseBlock)

    private fun parseBlock(block: String): LogEntry? {
        val lines = block.trimEnd().lines()
        val head = lines.firstOrNull() ?: return null
        val parts = head.split(" | ")
        if (parts.size < 5) return null
        val level = LogLevel.entries.firstOrNull { it.name == parts[1] } ?: LogLevel.INFO
        val type = LogType.entries.firstOrNull { it.label == parts[2] } ?: LogType.APP
        val time = runCatching { fmt.parse(parts[0])?.time }.getOrNull() ?: System.currentTimeMillis()
        val detail = lines.drop(1)
            .map { it.removePrefix("    ") }
            .joinToString("\n")
            .takeIf { it.isNotBlank() }
        return LogEntry(
            time = time,
            level = level,
            type = type,
            tag = parts[3],
            message = parts.drop(4).joinToString(" | "),
            detail = detail,
        )
    }

    /** 脱敏：邮箱、密码、token 一类不进日志。 */
    fun redact(text: String): String {
        var out = text
        out = EMAIL_RE.replace(out) { m -> m.value.replaceRange(1, m.value.indexOf('@'), "***") }
        out = SECRET_RE.replace(out) { m -> "${m.groupValues[1]}=***" }
        return out
    }

    private val EMAIL_RE = Regex("(?<=[A-Za-z0-9._%+-])[A-Za-z0-9._%+-](?=@[A-Za-z0-9.-]+)")
    private val SECRET_RE =
        Regex("(password|passwd|pwd|token|secret|authorization|应用密码|密码)\\s*[=:]\\s*[^,\\s]+", RegexOption.IGNORE_CASE)
}
