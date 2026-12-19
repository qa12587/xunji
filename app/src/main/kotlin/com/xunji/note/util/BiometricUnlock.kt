package com.xunji.note.util

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * 指纹 / 人脸解锁。
 *
 * 走 androidx.biometric：它会按 ROM 情况选「指纹 / 人脸」，比自己写 android.hardware.biometrics
 * 兼容性好（国产 ROM 差异很大）。
 *
 * 注意：`androidx.biometric` 的 `BiometricPrompt` 宿主必须是 **FragmentActivity**，
 * 所以 MainActivity 必须继承 FragmentActivity（见 MainActivity 里对请求码的绕过处理）。
 */
object BiometricUnlock {

    /** 生物识别（指纹 / 人脸）本身是否可用。 */
    fun isAvailable(context: Context): Boolean =
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /** 生物识别或设备凭据（锁屏密码 / 图案）任一可用即可。 */
    fun isAnyAvailable(context: Context): Boolean =
        BiometricManager.from(context)
            .canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            ) == BiometricManager.BIOMETRIC_SUCCESS

    /** 从任意 Context 里找出宿主 Activity（Compose 里拿到的是被包装过的 Context）。 */
    fun findActivity(context: Context): FragmentActivity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is FragmentActivity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    /**
     * 弹出系统解锁提示。
     *
     * 坑（会直接闪退）：androidx.biometric 不允许「同时允许设备凭据 + 自己设取消按钮」，
     * 两者一起设会在 authenticate() 抛 IllegalArgumentException。所以分两条路走：
     *  - 有生物识别：只允许 BIOMETRIC_WEAK，取消按钮写「使用密码」；
     *    连续识别失败 [maxAttempts] 次就主动收掉，交由调用方改走密码输入。
     *  - 只能走设备凭据：允许 BIOMETRIC_WEAK | DEVICE_CREDENTIAL，且「不设」取消按钮。
     *
     * @return 是否成功发起（false = 没弹起来，例如找不到当前页面）
     */
    fun prompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeText: String = "使用密码",
        maxAttempts: Int = 3,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        val hasBiometric = isAvailable(activity)
        val executor = ContextCompat.getMainExecutor(activity)

        var failed = 0
        var finished = false
        val promptRef = arrayOfNulls<BiometricPrompt>(1)

        fun finish(ok: Boolean) {
            if (finished) return
            finished = true
            onResult(ok)
        }

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                finish(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                finish(false)
            }

            override fun onAuthenticationFailed() {
                // 单次识别失败（手指没放好等）：系统提示会继续等，这里只计数
                failed++
                if (failed >= maxAttempts) {
                    runCatching { promptRef[0]?.cancelAuthentication() }
                    finish(false)
                }
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        promptRef[0] = prompt

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (hasBiometric) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            builder.setNegativeButtonText(negativeText)
        } else {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
        }

        return runCatching { prompt.authenticate(builder.build()) }
            .fold(onSuccess = { true }, onFailure = { false })
    }
}
