package com.xunji.note

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.xunji.note.data.PendingIntake
import com.xunji.note.util.PrivateSession
import com.xunji.note.data.StartupGuard
import com.xunji.note.ui.XunjiApp
import androidx.compose.runtime.LaunchedEffect
import com.xunji.note.data.AppLog
import com.xunji.note.ui.material.GlassSafety

/**
 * 主界面。
 *
 * ⚠️ 继承 **FragmentActivity** 是必须的：`androidx.biometric` 的 BiometricPrompt
 * 宿主只能是 FragmentActivity（指纹 / 人脸弹窗靠它内部的 Fragment 承载）。
 *
 * 曾经踩过的坑（2026-12-17 崩溃日志确诊）：
 *  - `androidx.biometric` 1.2.0-alpha05 默认拖的是 **androidx.fragment 1.2.5**；
 *  - 那个老版本的 FragmentActivity 会拦请求码：`checkForValidRequestCode` 只允许低 16 位，
 *    且 `onActivityResult` / `onRequestPermissionsResult` 遇到 16 位以上的码会按 `>>16`
 *    当成「Fragment 的请求」去查表，查不到就直接 return（不调 super）；
 *  - 而 `androidx.activity` 1.13 给 `rememberLauncherForActivityResult` 分配的是
 *    `Random.nextInt(2147418112) + 65536` 这种 16 位以上的大随机码。
 *  → 结果：相册 / 文件选择器 / 权限申请一启动就抛
 *    `IllegalArgumentException: Can only use lower 16 bits for requestCode` 闪退。
 *
 * 解决办法：在 build.gradle.kts 里把 **androidx.fragment 升到 1.8.9**（显式依赖，覆盖传递来的 1.2.5）。
 * 新版 FragmentActivity 已经删掉了 16 位校验，onActivityResult / onRequestPermissionsResult
 * 都只调 super，大请求码可以正常走完并回到 androidx.activity 的注册表。
 * 所以这里不需要任何额外处理，保持最普通的 FragmentActivity 即可。
 */
class MainActivity : FragmentActivity() {

    /**
     * 从外面进来的活：系统「分享」过来的文本、桌面快捷方式请求的新建。
     *
     * 只把内容放进 [PendingIntake]，真正的「建笔记 + 跳编辑器」由 XunjiApp 完成
     * （它才拿得到导航与仓库）。
     */
    private fun handleIntake(intent: Intent?) {
        // 诊断：把收到的 Intent 三要素记下来。
        // 为什么值得记：用户反馈「用别的软件打开 PDF，寻记没反应」时，
        // 光看结果分不清是「系统的打开方式里压根没有寻记（过滤器没匹配上）」
        // 还是「寻记收到了但导入失败」。有了这条日志，下次报告里一眼就能分辨。
        runCatching {
            AppLog.debug(
                "打开",
                "收到 Intent：action=${intent?.action ?: "无"}｜type=${intent?.type ?: "无"}" +
                    "｜data=${intent?.data?.scheme ?: "无"}｜stream=${intent?.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM) != null}",
            )
        }
        // 桌面小组件点进来：不管 action 是什么，先看有没有「要打开的笔记」
        intent?.getStringExtra(PendingIntake.EXTRA_OPEN_NOTE)?.takeIf { it.isNotBlank() }?.let { noteId ->
            PendingIntake.offerOpenNote(noteId)
            AppLog.info("小组件", "请求打开笔记")
        }
        when (intent?.action) {
            // 别的软件里点 PDF →「打开方式 → 寻记」/ 或把 PDF 分享给寻记。
            // 这时把 PDF **导入到应用里**再打开阅读器（不是当文本读！那个坑在 2026-12-19 修过：
            // 当时把 application/octet-stream 也声明成可打开，结果任何二进制都被当文本导入、生成空笔记）。
            Intent.ACTION_VIEW -> {
                val data = intent.data
                if (data != null) {
                    PendingIntake.offerPdf(data.toString())
                    AppLog.info("PDF", "收到外部打开请求（type=${intent.type ?: "未知"}）")
                }
            }

            Intent.ACTION_SEND -> {
                // PDF 分享进来：走 EXTRA_STREAM（Uri），和文本分开处理
                if (intent.type == "application/pdf") {
                    val uri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
                    if (uri != null) {
                        PendingIntake.offerPdf(uri.toString())
                        AppLog.info("PDF", "收到分享的 PDF")
                        intent.action = null
                        return
                    }
                }
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    PendingIntake.offerShare(text)
                    AppLog.info("分享", "收到外部分享的文本（${text.length} 字）")
                }
            }

            PendingIntake.ACTION_NEW_NOTE -> {
                PendingIntake.offerShortcut(0)
                AppLog.info("快捷方式", "请求：新建笔记")
            }

            PendingIntake.ACTION_NEW_TODO -> {
                PendingIntake.offerShortcut(1)
                AppLog.info("快捷方式", "请求：新建待办")
            }

            else -> return
        }
        // 处理完就把「动作」摘掉：这样即使这个 Activity 之后被重建，
        // 手里这份 Intent 也已经是死的，不会再被当成一次新分享处理一遍。
        intent.action = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntake(intent)
    }

    /**
     * 切后台（或被系统盖住）就立刻把私密空间重新上锁。
     *
     * 放这里而不是 Compose 里：ON_STOP 一定会来，不依赖组合是否还活着 ——
     * 别人拿走手机按一下 Home 再回来，看到的就是密码页，而不是刚才那条笔记。
     */
    override fun onStop() {
        super.onStop()
        if (PrivateSession.unlocked) {
            PrivateSession.lock()
            AppLog.info("私密", "切后台，已自动上锁")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 记下「这次启动是有界面的」：StartupGuard 靠它区分
        // 「真崩了」和「广播（提醒 / 备份）拉起来的后台进程」，免得把后者误判成崩溃。
        StartupGuard.noteActivityStart(this)
        StartupGuard.stage(this, "MainActivity.onCreate")
        // 启动日志的第二根锚点（第一根是 Application 的「应用就绪」）：
        // 「启动 v1.0」→「应用就绪」→「界面创建」→「开始组合主界面」，
        // 缺哪一根，上次就死在哪一段。排查启动问题不用再猜。
        AppLog.debug("应用", "界面创建（MainActivity.onCreate）")
        // 只在「真的是因为外面递进来而启动」时处理一次：
        // savedInstanceState != null 说明这次是**重建**（进程被杀后由系统按原 Intent 恢复、
        // 或配置变化等），手上那个 Intent 还是当初分享进来的那一份 ——
        // 再去处理一遍就会白白多建一条一模一样的笔记。
        if (savedInstanceState == null) {
            handleIntake(intent)
        }
        setContent {
            XunjiApp()
            // 首帧已经画出来了，从这里才开始做「着色器探测」。
            //
            // 顺序是刻意的：探测成功 → 才摘掉启动标记。
            // 于是这个标记的含义变成「上一次有没有完整活过探测」——
            // 探测若把进程整死（AGSL 在部分 ROM/驱动上是原生层 abort，try/catch 拦不住），
            // 标记就留着了，下次启动自动进材质安全模式，绝不会卡在「一开就闪退」。
            LaunchedEffect(Unit) {
                // 首帧已经画出来，从这里才开始做「着色器探测」。
                //
                // 顺序是刻意的：探测成功 → 才摘掉启动标记。
                // 于是标记的含义变成「上一次有没有完整活过探测」——
                // 探测若把进程整死（AGSL 在部分 ROM/驱动上是原生 abort，try/catch 拦不住），
                // 标记就留着了，下次启动自动进材质安全模式，绝不会卡在「一开就闪退」。
                AppLog.debug("材质", "开始着色器探测（首帧已出）")
                // 首帧已经出来了 → 「打不开」这个判据可以摘掉了；
                // 接下来只握一个「探测中」标记（探测把进程整死才算异常）
                StartupGuard.firstFrameReached(this@MainActivity)
                StartupGuard.markProbing(this@MainActivity)
                runCatching { GlassSafety.probe() }
                AppLog.debug(
                    "材质",
                    "探测完成：玻璃=${GlassSafety.glassOk}｜渐进=${GlassSafety.progressiveOk}" +
                        "｜透镜=${GlassSafety.lensOk}｜COUI=${GlassSafety.couiOk}",
                )
                // —— 安全模式自愈（必须在 markBooted **之前**做，理由见下）——
                // 安全模式只该挡「紧跟着的那一次启动」。它这次能完整跑到这里（首帧 + 探测
                // 那段已过），说明机器并不是真扛不住 —— 那就当场把沉浸还回来，
                // 而不是让用户自己去外观页点一次（他根本不知道入口在哪）。
                // 额度（[StartupGuard.autoRestoreAllowed]）：探测真把进程整死过 2 次就停手，
                // 保持纯色、只留外观页那个手动入口，免得一台真坏的机器反复崩。
                if (GlassSafety.safeMode) {
                    if (StartupGuard.autoRestoreAllowed(this@MainActivity)) {
                        AppLog.info("材质", "安全模式自愈：重新开启材质并探测")
                        // ⚠️ 自愈也要重新探测 —— 先把「探测中」标记**重新握上**：
                        //    万一这台机器是真扛不住（AGSL 在原生层 abort，try/catch 拦不住），
                        //    这次死亡必须被算进自愈额度里；否则每次启动都会再试一次，
                        //    变成「反复崩」而不是「试两次就收手」。
                        StartupGuard.markProbing(this@MainActivity)
                        GlassSafety.retryProbe("安全模式自愈")
                    } else {
                        AppLog.warn(
                            "材质",
                            "安全模式自愈额度已用完（探测连着把进程整死过），" +
                                "保持纯色；要恢复去「外观与主题 → 应用材质效果」手动选一次",
                        )
                    }
                }
                // 自愈那次探测也活过来了，才算「本次启动完整」—— 于是摘掉所有标记、
                // 清零连续失败计数（下次启动不会再进安全模式）。
                StartupGuard.markBooted(this@MainActivity)
                AppLog.debug("材质", "启动标记已清除（本次启动完整）")
                // 首帧已经出来了：上次那次启动异常的报告现在才写（不会再卡住启动）
                runCatching { AppLog.writePendingStartupFailure(this@MainActivity) }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

}
