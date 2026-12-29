package com.xunji.note.data

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * 启动自愈 + 崩溃熔断。
 *
 * 判据只有一个：**上一次启用过界面的启动，有没有走完首帧**。
 *
 * - 启动一开始就写下「正在启动」标记（**同步落盘**，`commit()` 而不是 `apply()`：
 *   如果接下来在原生层 abort，异步写盘很可能还没刷下去，标记就丢了 → 下次又白崩一次）；
 * - 走到首帧（MainActivity 的 setContent 走完）才清掉它；
 * - 下次启动若发现标记还在，说明上次是崩在启动路上 → 进材质安全模式；
 * - 另外记一个连续崩溃次数：Java 层每崩一次 +1，正常启动清零；
 *   连续 ≥ 2 次就认定「这台机器扛不住新材质」，自动降级。
 *
 * ⚠️ 2026-12-19 修：判据必须区分「这次进程起来到底有没有界面」。
 * `markBooting` 是在 Application.onCreate 里写的，而**广播启动的进程**
 * （提醒闹钟 ReminderReceiver、定时备份 AutoBackupReceiver、桌面小组件
 * XunjiWidgetProvider / XunjiNoteWidgetProvider）也走一遍 Application，
 * 但它们**永远不会开界面、更不会有首帧**；这类进程用完就被系统回收，标记就留下来了 ——
 * 下次用户正常打开 App，却被判成「上次启动没走完首帧」，整套材质（玻璃 / 模糊）被无故关掉。
 * 所以这里多记一个「本进程有没有拉起过 Activity」，并且在读标记时结合
 * 「上次走到（stage）」判断：只有「真的拉起过界面」或「死在 Application 里」
 * 才算崩溃，纯后台进程的启动不再污染判据。
 *
 * ⚠️⚠️ 2026-12-20 修（**这一段最容易再踩，改这里的代码前先读完**）：
 * 读「上一次现场」必须发生在**写任何 [stage] 之前**。
 * 原来 `XunjiApplication.onCreate` 第一件事就是 `stage("Application.onCreate 开始")`，
 * 而 [previousRunWasCrash] 要看的 `stage != STAGE_APP_READY` 恰恰是「上一次留下的 stage」——
 * 结果读到的永远是自己刚刚写下去的那个值，判据恒为 true，
 * 于是上面那条「后台进程不算崩」**从加上那天起就没生效过**：
 * 小组件 / 提醒 / 备份拉起的进程被回收后留下标记，下次开 App 就记成一次「启动失败」，
 * 连着两次还会把材质误降级（2026-12-20 的 4 份报告全是这么来的）。
 * 现在统一由 [readPrevious] 一次性把现场读成 [Previous]，后续只用这份快照；
 * 报告里那句「上次走到」也从快照里带出去（[pendingCrashReport] 的 `previousStage`），
 * 不再现场重读 —— 那读到的还是本轮自己的值，等于没写。
 *
 * 解除方式：在外观页手动选一次「应用材质效果」（走 [com.xunji.note.ui.material.GlassSafety.leaveSafeMode]）。
 */
object StartupGuard {

    private const val PREFS = "xunji_startup"
    private const val KEY_BOOTING = "booting"
    private const val KEY_CRASHES = "crash_streak"
    private const val KEY_STAGE = "last_stage"
    /** 本次进程有没有拉起过界面（MainActivity.onCreate 里置 true）。 */
    private const val KEY_UI_STARTED = "ui_started"
    /** 待写的「启动失败报告」原因（首帧之后再落盘，见 [pendingCrashReport]）。 */
    private const val KEY_PENDING_REPORT = "pending_report"
    /** 待写报告里那份「上一次走到哪一步」（**上一次的**，不是本轮的）。 */
    private const val KEY_PENDING_STAGE = "pending_stage"
    /**
     * 「正在做着色器探测」标记（首帧之后置上、探测完摘掉）。
     *
     * 为什么要单开一个而不是继续用 [KEY_BOOTING]：
     * 原来标记一直握到「探测完成」才清，于是**首帧之后**的任何死法
     * （被系统回收、后台被杀、用户划掉）都被算成「启动没走完首帧」——
     * 2026-12-20 04:18 那次就是这么被算进去的（已过首帧、已探测、之后才死）。
     * 拆开以后：
     *  · [KEY_BOOTING] 管「打不开」——首帧到了就清；
     *  · 本标记管「探测把进程整死」——只在探测那几百毫秒内握着。
     */
    private const val KEY_PROBING = "probing"
    /** 探测把进程整死过几次（持久；给「安全模式自愈」当额度用）。 */
    private const val KEY_PROBE_CRASHES = "probe_crashes"

    /** Application.onCreate 完整跑完时记下的那一步，用来区分「死在 Application 里」和「正常起完的后台进程」。 */
    const val STAGE_APP_READY = "Application.onCreate 完成"

    /**
     * 上一次进程留下的现场快照。
     *
     * ⚠️ **必须在写任何 [stage] 之前用 [readPrevious] 读出来**：
     * stage 一旦被本轮覆盖，就再也查不出上一轮死在哪一步了。
     */
    data class Previous(
        /** 上次的「正在启动」标记有没有留下来（= 上次没走到该走到的那一步）。 */
        val booting: Boolean,
        /** 上次那个进程有没有拉起过界面。 */
        val uiStarted: Boolean,
        /** 上次最后走到哪一步。 */
        val stage: String,
        /** 上次是不是死在着色器探测里。 */
        val probing: Boolean,
    )

    /** 待落盘的启动失败报告（原因 + 真实的上次 stage）。 */
    data class PendingReport(val reason: String, val previousStage: String)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 读上一次进程留下的现场。⚠️ **务必在 [stage] 之前调用**（原因见类注释）。 */
    fun readPrevious(context: Context): Previous = runCatching {
        val p = prefs(context)
        Previous(
            booting = p.getBoolean(KEY_BOOTING, false),
            uiStarted = p.getBoolean(KEY_UI_STARTED, false),
            stage = p.getString(KEY_STAGE, "无") ?: "无",
            probing = p.getBoolean(KEY_PROBING, false),
        )
    }.getOrDefault(Previous(false, false, "无", false))

    /** 上次是不是「真的崩了」（判据见类注释）。 */
    fun previousRunWasCrash(prev: Previous): Boolean {
        if (!prev.booting) return false
        // 拉起过界面却没走到首帧 → 真崩；
        // 没拉过界面、但流程还没走完 Application → 也是死在了启动路上，算崩；
        // 没拉过界面、Application 已经完整跑完 → 广播（提醒 / 备份 / 小组件）起来的
        // 后台进程用完被回收，不算崩。
        return prev.uiStarted || prev.stage != STAGE_APP_READY
    }

    /**
     * 上次那次「没走完」是不是纯后台进程留下的（提醒 / 备份 / 小组件起完活儿被系统回收）。
     *
     * 这类是**无害**记录：只该留一行日志，不该计数、更不该写「启动失败报告」。
     * 为什么要单独判断一次而不是直接靠 [previousRunWasCrash] 返回 false：
     * 日志里要能一眼看出「哦，是后台进程」，不然下次还得从头推一遍。
     */
    fun previousRunWasBackground(prev: Previous): Boolean =
        prev.booting && !prev.uiStarted && prev.stage == STAGE_APP_READY

    /** 连续崩溃次数（Java 层）。 */
    fun crashStreak(context: Context): Int =
        runCatching { prefs(context).getInt(KEY_CRASHES, 0) }.getOrDefault(0)

    /**
     * 打上「正在启动」标记。**同步落盘**，并且要在任何可能崩溃的代码之前调用。
     */
    fun markBooting(context: Context) {
        runCatching {
            prefs(context).edit()
                .putBoolean(KEY_BOOTING, true)
                // 新一轮启动：界面还没起来过，先记成 false
                .putBoolean(KEY_UI_STARTED, false)
                .commit()
        }
        // 兜底：万一首帧回调因为别的原因没跑到，8 秒后也自动摘掉标记，
        // 免得把一次正常的慢启动误判成崩溃。
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching {
                if (prefs(context).getBoolean(KEY_BOOTING, false)) markBooted(context)
            }
        }, 8000)
    }

    /** MainActivity 起来了（说明这次启动是有界面的）。 */
    fun noteActivityStart(context: Context) {
        runCatching { prefs(context).edit().putBoolean(KEY_UI_STARTED, true).commit() }
    }

    /**
     * 首帧到了（但着色器探测还没做）。
     *
     * 只摘「打不开」那个标记 —— 这一刻起，后面再死（被系统回收、后台被杀、用户划掉）
     * 都不该算成「启动异常」，更不该因此关掉用户的材质。
     * 探测期由 [markProbing] 单独负责。
     */
    fun firstFrameReached(context: Context) {
        runCatching { prefs(context).edit().putBoolean(KEY_BOOTING, false).commit() }
    }

    /** 首帧已经出来了：清标记 + 清零连续崩溃计数。 */
    fun markBooted(context: Context) {
        runCatching {
            prefs(context).edit()
                .putBoolean(KEY_BOOTING, false)
                .putBoolean(KEY_PROBING, false)
                .putInt(KEY_CRASHES, 0)
                .commit()
        }
    }

    /** 已进入探测：置上「探测中」标记（同步落盘）。 */
    fun markProbing(context: Context) {
        runCatching { prefs(context).edit().putBoolean(KEY_PROBING, true).commit() }
    }

    /**
     * 记下当前走到哪一步（同步落盘）。
     *
     * 原生崩溃不会留任何 Java 痕迹，只能靠这个「最后一步」反推死在哪 ——
     * 下次启动读出来写进报告与日志。
     */
    fun stage(context: Context, name: String) {
        runCatching { prefs(context).edit().putString(KEY_STAGE, name).commit() }
    }

    /**
     * 记下「这次启动异常、需要在首帧后写一份报告」。
     *
     * ⚠️ 为什么不在写标记的那会儿直接写报告（2026-09-19 日志确诊）：
     * 写报告要过 MediaStore（ContentResolver + 落盘），而这一步正好卡在
     * Application.onCreate 的最早期。真机上出现过「进安全模式的那个分支直接把
     * 启动卡死」的连环崩溃（09:07 死 → 09:14 死 → 09:24 才活），
     * 崩溃报告里只留下「上次走到：启动标记已写」—— 正好覆盖这一段。
     * 所以这里只把「原因」存进 prefs（一次同步小写入），
     * 真正的文件写到首帧之后再做（[AppLog.writePendingStartupFailure]）。
     *
     * [previousStage] 必须传**上一次**留下的 stage（来自 [Previous]）：
     * 这里若现场重读，读到的是本轮自己的值，报告里那句「上次走到」就永远对不上。
     */
    fun pendingCrashReport(context: Context, reason: String, previousStage: String) {
        runCatching {
            prefs(context).edit()
                .putString(KEY_PENDING_REPORT, reason)
                .putString(KEY_PENDING_STAGE, previousStage)
                .commit()
        }
    }

    /** 本轮没有异常：清掉上一轮可能没来得及落盘的待写报告，免得下次首帧写出一份过期原因。 */
    fun clearPendingCrashReport(context: Context) {
        runCatching {
            prefs(context).edit()
                .remove(KEY_PENDING_REPORT)
                .remove(KEY_PENDING_STAGE)
                .commit()
        }
    }

    /** 取出待写报告（同时清掉，保证只写一次）。 */
    fun takePendingCrashReport(context: Context): PendingReport? = runCatching {
        val p = prefs(context)
        val reason = p.getString(KEY_PENDING_REPORT, null) ?: return@runCatching null
        val stage = p.getString(KEY_PENDING_STAGE, "无") ?: "无"
        p.edit().remove(KEY_PENDING_REPORT).remove(KEY_PENDING_STAGE).commit()
        PendingReport(reason, stage)
    }.getOrNull()

    /**
     * 记一次「启动没走完首帧」。
     *
     * 2026-12-19 17:48 日志确诊：这类记录**大多是误判**，不是原生崩溃 ——
     * 例如「安装新包」时系统会杀掉正在运行的进程，启动标记就留下来了；
     * 下次打开就被判成「上次崩了」。所以**单次不再直接关材质**（见 XunjiApplication），
     * 而是并进连续失败计数：只有**连着两次**才降级为安全模式 ——
     * 真崩溃（原生 abort）几乎必然连着发生，偶尔一次被杀不会连着来。
     */
    fun bumpFailureStreak(context: Context) {
        runCatching {
            val next = crashStreak(context) + 1
            prefs(context).edit().putInt(KEY_CRASHES, next).commit()
        }
    }

    /**
     * 探测把进程整死过几次（持久）。
     *
     * 只给「安全模式自愈」当额度用：整死过 2 次就说明这台机器真的扛不住那套着色器，
     * 停手、纯色到底，只留外观页那个手动入口；反之（一次都没整死过）就大胆自愈 ——
     * 那些「进入安全模式」绝大多数是误判，不该让用户一直用不上沉浸。
     */
    fun probeCrash(context: Context): Int =
        runCatching { prefs(context).getInt(KEY_PROBE_CRASHES, 0) }.getOrDefault(0)

    /** 还能不能自愈：整死过 2 次就停手。 */
    fun autoRestoreAllowed(context: Context): Boolean = probeCrash(context) < 2

    /** 记一次「探测把进程整死」（靠上一轮留下的 probing 标记判断）。 */
    fun noteProbeCrash(context: Context) {
        runCatching {
            prefs(context).edit().putInt(KEY_PROBE_CRASHES, probeCrash(context) + 1).commit()
        }
    }

    /** 用户主动恢复材质 = 明确要求再试一次：把额度还给他。 */
    fun resetProbeCrash(context: Context) {
        runCatching { prefs(context).edit().putInt(KEY_PROBE_CRASHES, 0).commit() }
    }

    /**
     * Java 层崩溃时调用（由 [AppLog.installCrashHandler] 挂上）：
     * 记一次连续崩溃。**同步落盘**。
     */
    fun noteCrash(context: Context) {
        runCatching {
            val next = crashStreak(context) + 1
            prefs(context).edit()
                .putInt(KEY_CRASHES, next)
                .putBoolean(KEY_BOOTING, true)
                .commit()
        }
    }
}
