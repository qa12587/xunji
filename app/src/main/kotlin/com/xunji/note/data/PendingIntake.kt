package com.xunji.note.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/**
 * 「外面进来的活」暂存处：系统分享过来的文本、桌面快捷方式请求的新建。
 *
 * 为什么要有这一层：Intent 是在 MainActivity 里收到的，而真正要建笔记、跳编辑器的是
 * XunjiApp（它才拿得到导航与仓库）。于是 MainActivity 只负责把内容放进来，XunjiApp 消费掉。
 *
 * ⚠️ 两个必须防住的坑（2026-12-19 用户报「分享一次却多出两三条同样的笔记」）：
 *  1. **同一份内容被投递两次**：分享面板点两下、或系统把同一个 Intent 再投一次
 *     （Activity 重建 / 进程被杀后按原 Intent 恢复），都会让「收到分享」发生两次，
 *     于是一条正文建出两条笔记。这里按内容做短时间去重（[DEDUPE_WINDOW_MS]）。
 *  2. **同一份内容被两个消费者拿到**：Compose 状态是**进程级**的，只要同时存在两个界面实例
 *     （Activity 重建过程中的新旧两个、或多实例），两边都会读到同一个待办并各建一条笔记。
 *     所以**载荷不进 Compose 状态**：放普通字段 + [lock]，用「读走并清空」保证原子，
 *     谁来消费都只有一个人拿得到。
 *
 * 一句话：Compose 状态只用来「敲门」（[revision] 变化触发 XunjiApp 里的消费协程），
 * 真正的载荷走原子取走（[takeShare] / [takeShortcut]）。
 */
object PendingIntake {

    const val ACTION_NEW_NOTE = "com.xunji.note.action.NEW_NOTE"

    /** 桌面小组件点某条笔记时带进来的 extra（值为笔记 id） */
    const val EXTRA_OPEN_NOTE = "com.xunji.note.extra.OPEN_NOTE"
    const val ACTION_NEW_TODO = "com.xunji.note.action.NEW_TODO"

    /** 同一条内容在这个时间窗内再投递一次，就当成重复，直接丢掉 */
    private const val DEDUPE_WINDOW_MS = 4_000L

    /** 门铃：每收下一件「新活」就 +1；XunjiApp 拿它当 LaunchedEffect 的 key */
    var revision by mutableLongStateOf(0L)
        private set

    private val lock = Any()
    private var pendingText: String? = null
    private var pendingKind: Int? = null
    private var pendingOpenNote: String? = null
    private var pendingPdf: String? = null

    /** 上一次收下的分享正文与时间，只用来去重 */
    private var lastText: String? = null
    private var lastTextAt = 0L

    /**
     * 收到外部分享的正文。
     *
     * 同一个字符串在 [DEDUPE_WINDOW_MS] 内再送来一次，就当成「同一次分享被投递了两遍」丢掉
     * （日志里记一条，方便以后查到底是谁投了两次）。
     */
    fun offerShare(text: String) {
        var duplicated = false
        synchronized(lock) {
            val now = System.currentTimeMillis()
            if (text == lastText && now - lastTextAt < DEDUPE_WINDOW_MS) {
                duplicated = true
            } else {
                lastText = text
                lastTextAt = now
                pendingText = text
                revision++
            }
        }
        if (duplicated) {
            AppLog.info("分享", "同一条内容重复投递，已忽略（${text.length} 字）")
        }
    }

    /** 快捷方式请求新建：0 = 文本笔记，1 = 待办清单。 */
    fun offerShortcut(kind: Int) {
        synchronized(lock) {
            pendingKind = kind
            revision++
        }
    }

    /** 原子取走待处理的分享正文：同一次投递只会有一个消费者拿到，其余拿到 null。 */
    fun takeShare(): String? = synchronized(lock) {
        val text = pendingText
        pendingText = null
        text
    }

    /**
     * 收到外部递进来的 **PDF**（别的软件「打开方式 → 寻记」、或把 PDF 分享给寻记）。
     *
     * 只存 Uri 字符串、**不在这里读内容** —— 读文件是 IO，放在消费端（XunjiApp）的协程里做，
     * 免得卡住收到 Intent 的主线程。
     */
    fun offerPdf(uri: String) {
        synchronized(lock) {
            pendingPdf = uri
            revision++
        }
    }

    /** 原子取走待处理的 PDF Uri。 */
    fun takePdf(): String? = synchronized(lock) {
        val u = pendingPdf
        pendingPdf = null
        u
    }

    /** 原子取走待处理的快捷方式请求。 */
    fun takeShortcut(): Int? = synchronized(lock) {
        val kind = pendingKind
        pendingKind = null
        kind
    }

    /** 桌面小组件请求打开某条笔记（点小组件进来）。 */
    fun offerOpenNote(noteId: String) {
        synchronized(lock) {
            pendingOpenNote = noteId
            revision++
        }
    }

    /** 原子取走待打开的笔记 id。 */
    fun takeOpenNote(): String? = synchronized(lock) {
        val id = pendingOpenNote
        pendingOpenNote = null
        id
    }
}
