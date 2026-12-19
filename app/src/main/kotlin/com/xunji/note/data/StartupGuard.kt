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
 * （提醒闹钟 ReminderReceiver、定时备份 AutoBackupReceiver）也走一遍 Application，
 * 但它们**永远不会开界面、更不会有首帧**；这类进程用完就被系统回收，标记就留下来了 ——
 * 下次用户正常打开 App，却被判成「上次启动没走完首帧」，整套材质（玻璃 / 模糊）被无故关掉。
 * 所以这里多记一个「本进程有没有拉起过 Activity」，并且在读标记时结合
 * 「上次走到（[lastStage]）」判断：只有「真的拉起过界面」或「死在 Application 里」
 * 才算崩溃，纯后台进程的启动不再污染判据。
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

    /** Application.onCreate 完整跑完时记下的那一步，用来区分「死在 Application 里」和「正常起完的后台进程」。 */
    const val STAGE_APP_READY = "Application.onCreate 完成"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 上次的着色器探测有没有把进程整死（标记还在 = 探测没走完）。 */
    fun lastProbeCrashed(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_PROBING, false) }.getOrDefault(false)

    /** 首帧出来、准备探测：置上「探测中」标记（同步落盘）。 */
    fun markProbing(context: Context) {
        runCatching { prefs(context).edit().putBoolean(KEY_PROBING, true).commit() }
    }

    /** 上次启动是不是「真的崩了」（详见类注释里的判据）。 */
    fun lastBootCrashed(context: Context): Boolean = runCatching {
        val p = prefs(context)
        if (!p.getBoolean(KEY_BOOTING, false)) return false
        val uiStarted = p.getBoolean(KEY_UI_STARTED, false)
        val stage = p.getString(KEY_STAGE, "无") ?: "无"
        // 拉起过界面却没走到首帧 → 真崩；
        // 没拉过界面，但流程还没走完 Application → 也是死在了启动路上，算崩；
        // 没拉过界面、Application 已经完整跑完 → 广播（提醒 / 备份）起来的后台进程用完被回收，不算崩。
        uiStarted || stage != STAGE_APP_READY
    }.getOrDefault(false)

    /**
     * 记下当前走到哪一步（同步落盘）。
     *
     * 原生崩溃不会留任何 Java 痕迹，只能靠这个「最后一步」反推死在哪 ——
     * 下次启动读出来写进报告与日志。
     */
    fun stage(context: Context, name: String) {
        runCatching { prefs(context).edit().putString(KEY_STAGE, name).commit() }
    }

    /** 上次启动走到的最后一步。 */
    fun lastStage(context: Context): String =
        runCatching { prefs(context).getString(KEY_STAGE, "无") ?: "无" }.getOrDefault("无")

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
     */
    fun pendingCrashReport(context: Context, reason: String) {
        runCatching {
            prefs(context).edit().putString(KEY_PENDING_REPORT, reason).commit()
        }
    }

    /** 取出待写报告的原因（同时清掉，保证只写一次）。 */
    fun takePendingCrashReport(context: Context): String? = runCatching {
        val reason = prefs(context).getString(KEY_PENDING_REPORT, null)
        if (reason != null) prefs(context).edit().remove(KEY_PENDING_REPORT).commit()
        reason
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
