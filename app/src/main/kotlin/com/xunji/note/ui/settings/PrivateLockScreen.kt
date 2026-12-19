package com.xunji.note.ui.settings

import com.xunji.note.util.BiometricUnlock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.util.PrivateLock
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/** 私密空间密码管理：开启/关闭验证、设置/修改/移除密码。 */
@Composable
fun PrivateLockScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)
    val hasPassword = settings.privateLockSalt.isNotBlank() && settings.privateLockHash.isNotBlank()

    var showSetDialog by remember { mutableStateOf(false) }
    var showOldDialog by remember { mutableStateOf(false) }
    // 旧密码弹窗的用途：true = 移除密码，false = 修改密码
    var removeIntent by remember { mutableStateOf(false) }
    var oldPassword by remember { mutableStateOf("") }
    var oldError by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var setError by remember { mutableStateOf("") }

    fun applyPassword(password: String) {
        val salt = PrivateLock.newSalt()
        repo.updateSettings { s ->
            s.copy(
                privateLockSalt = salt,
                privateLockHash = PrivateLock.derive(password, salt),
                privateLockEnabled = true,
            )
        }
        AppLog.info("私密", "已设置私密空间密码")
    }

    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                SmallTopAppBar(
                    color = Color.Transparent,
                    title = "私密空间密码",
                    subtitle = subtitleOf(settings, if (hasPassword) "已设置" else "未设置"),
                    navigationIcon = {
                        IconButton(
                            onClick = { nav.pop() },
                            backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = "返回",
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = padding.calculateTopPadding()),
        ) {
            Spacer(Modifier.height(8.dp))

            SmallTitle("验证")
            SettingsCard {
                SwitchPreference(
                    checked = hasPassword && settings.privateLockEnabled,
                    onCheckedChange = { on ->
                        if (!hasPassword) {
                            // 还没密码：先去设一个（开关本身不生效，避免"开了却没密码"）
                            showSetDialog = true
                        } else {
                            repo.updateSettings { s -> s.copy(privateLockEnabled = on) }
                            AppLog.info("私密", if (on) "已开启进入验证" else "已关闭进入验证")
                        }
                    },
                    title = "进入私密空间需要验证",
                    summary = smallHint(settings, if (hasPassword) "打开后进入私密空间要先验证" else "先设置一个密码"),
                )
            }

            if (hasPassword) {
                SmallTitle("防截屏")
                SettingsCard {
                    SwitchPreference(
                        checked = settings.privateSecureScreen,
                        onCheckedChange = { on ->
                            repo.updateSettings { s -> s.copy(privateSecureScreen = on) }
                            AppLog.info("私密", if (on) "防截屏：已开启" else "防截屏：已关闭")
                        },
                        title = "私密空间防截屏",
                        summary = smallHint(
                            settings,
                            "看私密笔记时禁止截图与录屏；代价是最近任务里的寻记卡片会显示为空白",
                        ),
                    )
                }

                SmallTitle("解锁方式")
                SettingsCard {
                    val context = LocalContext.current
                    val usable = remember(context) { BiometricUnlock.isAvailable(context) }
                    SwitchPreference(
                        checked = usable && settings.privateLockBiometric,
                        onCheckedChange = { on ->
                            repo.updateSettings { s -> s.copy(privateLockBiometric = on) }
                            AppLog.info("私密", if (on) "已开启指纹解锁" else "已关闭指纹解锁")
                        },
                        title = "允许用指纹 / 人脸解锁",
                        summary = smallHint(settings, if (usable) "进入私密空间时可走系统验证" else "本机不支持指纹 / 人脸"),
                        enabled = usable,
                    )
                }
            }

            SmallTitle("密码")
            SettingsCard {
                BasicComponent(
                    title = if (hasPassword) "修改密码" else "设置密码",
                    startAction = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Lock.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    },
                    onClick = {
                        newPassword = ""
                        confirmPassword = ""
                        setError = ""
                        if (hasPassword) {
                            oldPassword = ""
                            oldError = ""
                            removeIntent = false
                            showOldDialog = true
                        } else {
                            showSetDialog = true
                        }
                    },
                )
                if (hasPassword) {
                    BasicComponent(
                        title = "移除密码",
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Unlock.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 12.dp),
                                tint = MiuixTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            oldPassword = ""
                            oldError = ""
                            removeIntent = true
                            showOldDialog = true
                        },
                    )
                }
            }

            if (!hasPassword) {
                Text(
                    text = "提示：设置密码后，进入「私密空间」需要输入密码；密码只保存加密结果，忘了只能移除重设。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }

            Spacer(Modifier.height(140.dp))
        }

        // 校验当前密码（修改 / 移除前置）
        XunjiDialog(
            show = showOldDialog,
            title = "请输入当前密码",
            onDismissRequest = { showOldDialog = false },
        ) {
            Column {
                TextField(
                    value = oldPassword,
                    onValueChange = {
                        oldPassword = it
                        oldError = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "当前密码",
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (oldError.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = oldError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                ConfirmButtons(
                    confirmText = "确定",
                    cancelText = "取消",
                    onConfirm = {
                        val ok = PrivateLock.verify(
                            oldPassword,
                            settings.privateLockSalt,
                            settings.privateLockHash,
                        )
                        if (!ok) {
                            oldError = "密码不对"
                        } else if (removeIntent) {
                            repo.updateSettings { s ->
                                s.copy(
                                    privateLockSalt = "",
                                    privateLockHash = "",
                                    privateLockEnabled = false,
                                )
                            }
                            AppLog.info("私密", "已移除私密空间密码")
                            showSnackbar("已移除私密空间密码")
                            showOldDialog = false
                        } else {
                            // 修改密码：校验通过后打开新密码弹窗
                            showOldDialog = false
                            newPassword = ""
                            confirmPassword = ""
                            setError = ""
                            showSetDialog = true
                        }
                    },
                    onCancel = { showOldDialog = false },
                )
            }
        }

        // 设置 / 修改密码
        XunjiDialog(
            show = showSetDialog,
            title = if (hasPassword) "修改密码" else "设置密码",
            onDismissRequest = { showSetDialog = false },
        ) {
            Column {
                TextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        setError = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "新密码（至少 4 位）",
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(10.dp))
                TextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        setError = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "再输一次",
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (setError.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = setError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                ConfirmButtons(
                    confirmText = "保存",
                    cancelText = "取消",
                    onConfirm = {
                        when {
                            newPassword.length < 4 -> setError = "密码至少 4 位"
                            newPassword != confirmPassword -> setError = "两次输入不一致"
                            else -> {
                                applyPassword(newPassword)
                                showSetDialog = false
                                newPassword = ""
                                confirmPassword = ""
                                showSnackbar("已设置私密空间密码")
                            }
                        }
                    },
                    onCancel = { showSetDialog = false },
                )
            }
        }
    }
}
