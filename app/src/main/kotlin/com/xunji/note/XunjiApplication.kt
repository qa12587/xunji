package com.xunji.note

import android.app.Application
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.StartupGuard
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.util.ReminderScheduler

class XunjiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // ⚠️ 第一件事：把**上一次**进程留下的现场读走。
        // 必须写在任何 stage 之前 —— stage 一被覆盖，就再也查不出上一轮死在哪一步了
        // （2026-12-20 就是这么发现「后台进程不算崩」那条判据一直没生效的，见 StartupGuard 类注释）
        val prev = StartupGuard.readPrevious(this)
        StartupGuard.stage(this, "Application.onCreate 开始")
        AppGraph.init(this)
        AppLog.install(this)
        AppLog.installCrashHandler()
        AppLog.info("应用", "启动 v${BuildConfig.VERSION_NAME}")

        // ⚠️ 「刚装过包」这一种必须**先排除**（2026-12-24 定案，根因见
        //    Download/xunji-crash 里那几份 21:23 / 23:21 的报告）：
        //    装新包时系统会**杀掉正在运行的进程**，启动标记必然留下来 ——
        //    下次打开 App 就被判成「上次没走完首帧」，连着两次还会把材质降成纯色模式
        //    （用户看到的是「装完包一打开，玻璃没了」），同时白写一份「启动失败」报告。
        //    用户如果频繁装包试用，这条会一路把误判攒到「连续 2 次」。
        //
        //    判据用**包的最后更新时间**：刚更新过包 ⇒ 这次读到的旧标记是装包杀进程留下的，
        //    不是崩溃。（开机重启留下的标记由 [com.xunji.note.util.ReminderScheduler.BootReceiver] 清。）
        val justUpdated = runCatching {
            val info = packageManager.getPackageInfo(packageName, 0)
            System.currentTimeMillis() - info.lastUpdateTime < JUST_UPDATED_GRACE_MS
        }.getOrDefault(false)
        if (justUpdated && prev.booting) {
            AppLog.debug("材质", "刚装过包：上次的启动标记是装包杀进程留下的，不算启动异常")
            // 顺手清掉标记与计数：后面的 crashStreak 判断与报告都不该再拿它说事
            StartupGuard.markBooted(this)
        }

        // —— 材质保底。三个顺序点都不能动，动一个兜底就失效 ——
        // 1) 先读「上次是否走完首帧」，再立刻把标记写下去（同步落盘）。
        //    必须写在任何可能崩溃的代码之前：原生层 abort 时，异步写盘根本来不及落。
        // 「打不开」（首帧都没到）或「探测把进程整死」——两种都算一次启动异常
        val lastCrashed = !justUpdated &&
            (StartupGuard.previousRunWasCrash(prev) || prev.probing)
        // 「探测把进程整死」是唯一算得上「这台机器真的扛不住着色器」的信号：
        // 单独记一笔，给安全模式的自愈当额度（整死过两次就不再三番五次去试了）。
        // 刚装过包时那次「探测中」也多半是装包杀进程，不该扣这份额度。
        if (!justUpdated && prev.probing) StartupGuard.noteProbeCrash(this)
        // 提醒 / 备份 / 小组件拉起的后台进程，干完活被系统回收 —— 这是本机最常见的
        // 「疑似启动失败」来源，但**不是崩溃**：留一行日志就走，不计数、也不写报告。
        if (StartupGuard.previousRunWasBackground(prev)) {
            AppLog.debug("材质", "上次是后台进程启动（走到 ${prev.stage}）后回收，不算启动异常")
        }
        if (lastCrashed) {
            // 上次「打不开」或「探测时被整死」：计入连续失败（不是「立即降级」，见下面第 2 步）
            StartupGuard.bumpFailureStreak(this)
        }
        val crashStreak = StartupGuard.crashStreak(this)
        StartupGuard.markBooting(this)
        StartupGuard.stage(this, "启动标记已写")
        // 2) **连着两次**没走完（或连着两次 Java 崩溃）才进安全模式。
        //
        // 为什么不是「一次就关材质」（2026-12-19 17:48 日志确诊）：
        // 这类「没走完首帧」的记录**大多是误判** —— 装新包时系统会杀掉正在跑的进程，
        // 启动标记就留着了；下次打开就被当成「上次崩了」，材质被无辜关掉，
        // 用户还得手动去外观页重新选一次材质。而真正的原生 abort 几乎必然**连着**发生，
        // 所以改成「连两次才降级」既能挡住误判，又抓得住真崩溃。
        if (lastCrashed) {
            // 「上次走到」一律取 [prev] 这份快照。别在这儿现读 —— 那读到的是本轮自己的值。
            val where = if (prev.uiStarted) {
                "界面已创建但没走到首帧"
            } else {
                "界面都没创建、死在 Application.onCreate 里"
            }
            val reason = if (prev.probing) {
                "上次在着色器探测时被整死"
            } else {
                "上次启动没走完首帧（$where；上次走到：${prev.stage}）"
            }
            // 报告照旧记原因，但**首帧之后**才落盘（见 StartupGuard.pendingCrashReport）
            StartupGuard.pendingCrashReport(
                this,
                reason + "｜已连续 $crashStreak 次" +
                    (if (crashStreak >= 2) "，进入安全模式" else "，未达两次，材质保持"),
                prev.stage,
            )
        } else {
            // 本轮没异常：顺手清掉上一轮没来得及落盘的待写报告，
            // 免得下次首帧把一份过期原因写进 Download（报告里的「上次走到」也就不会串台）。
            StartupGuard.clearPendingCrashReport(this)
        }
        if (crashStreak >= 2) {
            val reason = when {
                lastCrashed && crashStreak >= 2 ->
                    "连续 $crashStreak 次启动异常（上次走到：${prev.stage}）"
                else -> "连续崩溃 $crashStreak 次"
            }
            StartupGuard.stage(this, "准备进入安全模式")
            GlassSafety.enterSafeMode(reason)
            StartupGuard.stage(this, "已进入安全模式")
        }
        // 3) 这里不做任何着色器探测：材质只用标准模糊，不需要编译自定义着色器
        //    （自定义 AGSL 会让部分机型在原生层直接崩溃，详见 GlassSafety 的说明）。
        // 提醒：建通知通道，并把还没到点的提醒重新排一遍（重启后也能恢复）
        StartupGuard.stage(this, "提醒调度开始")
        ReminderScheduler.ensureChannel(this)
        rescheduleAllReminders()
        StartupGuard.stage(this, "Application.onCreate 完成")
        // 给日志留一个明确锚点：「启动 v1.0」之后看不到这一行 = 上次是**死在 Application 里**；
        // 看得到却没有「界面创建」= 后台进程（提醒 / 备份 / 小组件）跑完被回收。
        // 以后排查启动问题，就靠这两行的有无 + 报告里的「上次走到」。
        AppLog.debug("应用", "应用就绪（Application.onCreate 完成）")
    }

    companion object {
        /**
         * 「刚更新过包」的宽限期。
         *
         * 这段时间内读到的旧启动标记一律算作「装包时被杀」留下的，不判启动异常。
         * 5 分钟足够覆盖「装完包立刻打开」这个最常见动作，又不会把真正的启动崩溃
         * 一直挡在外面（真崩溃是**连着**发生的，通常就在几秒内）。
         */
        private const val JUST_UPDATED_GRACE_MS = 5 * 60 * 1000L
    }

    /** 重开 App 时把未来还没到点的提醒重新交给系统闹钟。 */
    private fun rescheduleAllReminders() {
        runCatching { ReminderScheduler.rescheduleAll(this) }
    }
}
