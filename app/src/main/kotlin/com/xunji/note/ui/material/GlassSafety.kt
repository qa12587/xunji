package com.xunji.note.ui.material

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.platform.isRenderEffectSupported
import com.haooz.softglass.platform.isRuntimeShaderSupported
import com.xunji.note.data.AppLog

/**
 * 玻璃材质的**保底闸门**。
 *
 * 自定义 AGSL 着色器在不同 ROM / GPU 驱动上并非都能编译。失败会抛异常，
 * 而它发生在绘制第一帧里 —— 表现就是「一进页面就闪退」。这里两道防线：
 *
 *  1. **首帧之后试编译**（[probe]）：把三份 shader 逐份编译一遍，哪份过不了就关掉对应效果；
 *     探测通过才清除启动标记（标记语义 = 「上一次有没有完整活过探测」）。
 *     放在首帧后是刻意的：万一探测真把进程带走，用户至少已经看到界面，
 *     下次启动也会因为标记还在而自动进安全模式 —— 不会卡在无限闪退。
 *  2. **绘制期守卫**（[guardedEffects]）：绘制期抛 Java 异常时就地降级为纯色，而不是崩进程。
 *
 * 未探测完成前一律按「不可用」处理（[capable]），所以首屏永远只用纯色 / 渐变，必定画得出来。
 */
object GlassSafety {

    /** 玻璃本体（SoftGlass 实时着色器）能不能用。 */
    @Volatile
    var glassOk: Boolean = true
        private set

    /** 顶栏「默认样式」渐进模糊（AGSL 双 pass）能不能用。 */
    @Volatile
    var progressiveOk: Boolean = true
        private set

    /** 顶栏「COUI 样式」（RenderEffect 上的两遍高斯）能不能用。 */
    @Volatile
    var couiOk: Boolean = true
        private set

    /** 液态滑块的透镜折射能不能用。 */
    @Volatile
    var lensOk: Boolean = true
        private set

    /** 绘制期炸过：一旦非空，整套材质强制关闭，只保留纯色。 */
    @Volatile
    var lastFailure: Throwable? = null
        private set

    /** 上次启动没走完首帧 → 这次直接用纯色。 */
    @Volatile
    var safeMode: Boolean = false
        private set

    /** 探测流程是否已经跑完；**没跑完之前一律当不可用**。 */
    @Volatile
    var probed: Boolean = false
        private set

    /** 供组合订阅：值变了就重组（降级要真实生效）。 */
    var revision: Int by mutableIntStateOf(0)
        private set

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    private fun canCompile(source: String): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runCatching {
            RuntimeShader(source)
            true
        }.getOrElse { false }

    /**
     * 首帧画完之后调用：逐份试编译，失败就关掉对应效果。
     *
     * ⚠️ 这个函数会**同步编译 5 份 AGSL**（玻璃体 / 渐进模糊 ×2 / 透镜），几百毫秒量级 ——
     *    只该在启动时（首帧后）调一次。用户交互路径请走 [retryProbe]（它会跳过或挪后台）。
     */
    fun probe() {
        if (probed) return
        probed = true
        runProbe()
        bump()
    }

    /** 探测主体（不含 [probed] 的占用与 [bump]）—— 便于挪到后台线程执行。 */
    private fun runProbe() {
        if (safeMode) {
            closeAll()
            AppLog.warn("材质", "安全模式：跳过着色器探测，材质保持关闭")
            return
        }
        if (!isRuntimeShaderSupported()) {
            glassOk = false
            progressiveOk = false
            couiOk = isRenderEffectSupported()
            lensOk = false
            AppLog.warn("材质", "本机不支持运行时着色器（AGSL），柔光/液态已关闭，退到磨砂或纯色")
            return
        }
        glassOk = canCompile(SOFT_GLASS_LIVE_SHADER)
        progressiveOk = canCompile(PROGRESSIVE_BLUR_SHADER) &&
            canCompile(PROGRESSIVE_DENOISE_SHADER)
        lensOk = canCompile(LIQUID_LENS_SHADER)
        couiOk = isRenderEffectSupported()
        AppLog.debug(
            "材质",
            "着色器探测：玻璃=" + (if (glassOk) "可用" else "不可用") +
                "｜渐进模糊=" + (if (progressiveOk) "可用" else "不可用") +
                "｜透镜=" + (if (lensOk) "可用" else "不可用") +
                "｜COUI=" + (if (couiOk) "可用" else "不可用"),
        )
    }

    /** 进入安全模式：完全不用玻璃与模糊。 */
    fun enterSafeMode(reason: String) {
        safeMode = true
        probed = true
        closeAll()
        bump()
        AppLog.warn("材质", "进入安全模式（纯色模式）：$reason")
    }

    /**
     * 用户手动选了材质档 = 明确表态要再试一次：清掉降级状态并重新探测。
     *
     * @param reason 记进日志的来由（「用户手动选择」/「安全模式自愈」），排查时要能区分。
     */
    fun retryProbe(reason: String = "用户手动选择", async: Boolean = false) {
        // ⚠️ **2026-12-24 修「切换材质档卡顿」**（就是这里）：
        //    原先它无条件 `probed = false` 再 `probe()`，而 probe() 是**同步编译 5 份 AGSL** ——
        //    于是用户在外观页每点一下档位（比如切到「柔光玻璃」），主线程被占住几百毫秒，
        //    整页卡一下。而「玻璃 / 渐进 / 透镜 / COUI 能不能用」是**机器能力**，跟选哪一档无关，
        //    没有降级记录时一次都用不着重探。
        if (probed && lastFailure == null && !safeMode) {
            AppLog.info("材质", "已重新启用材质（$reason）：能力未变，跳过重探")
            return
        }
        safeMode = false
        lastFailure = null
        probed = false
        AppLog.info("材质", "已重新启用材质（$reason）")
        if (!async) {
            // 启动路径（安全模式自愈）走这条：必须同步 —— 后面的启动标记要看探测结果
            probe()
            return
        }
        // 真需要重探（从降级 / 安全模式恢复）：编译挪到后台线程，完成后再回主线程通知重组
        probed = true
        probeExecutor.execute {
            runCatching { runProbe() }
                .onFailure { AppLog.warn("材质", "着色器探测异常：${it.message}") }
            mainHandler.post { bump() }
        }
    }

    /** 探测用的后台线程：AGSL 编译是纯 CPU 的事，放这儿做，主线程不卡。 */
    private val probeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "xunji-shader-probe").apply { isDaemon = true }
    }

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * 退出安全模式，但**不**立刻重新探测（材质会在稍后自己回来）。
     *
     * 用途：安全模式只该挡「紧跟着的那一次启动」。那一次能完整跑完（首帧 + 关掉材质的
     * 那次探测），就说明机器不是真的扛不住 —— 下次启动就该把沉浸还回来，
     * 而不是让用户自己去外观页点一次（用户根本不知道入口在哪）。
     */
    fun leaveSafeMode() {
        if (!safeMode) return
        safeMode = false
        bump()
        AppLog.info("材质", "已退出安全模式（本次启动完整跑完）")
    }

    /** 绘制期炸了一次：降级，而不是崩。 */
    fun trip(where: String, t: Throwable) {
        if (lastFailure != null) return
        lastFailure = t
        closeAll()
        bump()
        AppLog.error("材质", "绘制异常已就地降级（$where）：${t.javaClass.name} ${t.message}")
    }

    private fun closeAll() {
        glassOk = false
        progressiveOk = false
        couiOk = false
        lensOk = false
    }

    private fun bump() {
        revision++
    }

    /** 玻璃本体（柔光 / 液态）是否可用。 */
    fun glassCapable(): Boolean = probed && glassOk && lastFailure == null && !safeMode

    /** 磨砂档（只需要标准模糊）是否可用。 */
    fun frostedCapable(): Boolean = probed && isRenderEffectSupported() && lastFailure == null && !safeMode

    /** 顶栏「默认样式」是否可用。 */
    fun progressiveCapable(): Boolean = probed && progressiveOk && lastFailure == null && !safeMode

    /** 顶栏「COUI 样式」是否可用。 */
    fun couiCapable(): Boolean = probed && couiOk && lastFailure == null && !safeMode

    /** 液态透镜是否可用。 */
    fun lensCapable(): Boolean = probed && lensOk && lastFailure == null && !safeMode
}

/**
 * 把一段效果链包成「炸了就降级、绝不崩进程」。
 */
internal fun guardedEffects(
    where: String,
    block: GlassEffectScope.() -> Unit,
): GlassEffectScope.() -> Unit = {
    if (GlassSafety.lastFailure == null) {
        try {
            block()
        } catch (t: Throwable) {
            GlassSafety.trip(where, t)
        }
    }
}
