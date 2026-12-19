package com.xunji.note.ui.private

import top.yukonga.miuix.kmp.basic.ButtonDefaults
import com.xunji.note.util.BiometricUnlock
import androidx.compose.ui.platform.LocalContext
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.Button
import com.xunji.note.util.PrivateLock
import com.xunji.note.util.PrivateSession
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.data.AppLog
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.ui.components.LocalMultiSelectActive
import com.xunji.note.ui.components.NoteCard
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FingerprintFacePassword
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/**
 * 私密空间：从主页下拉进入的**独立页面**。
 *
 * 列出「设为私密（归档）」的笔记；点开进编辑器；长按多选后可「移出私密」或「删除」。
 */
@Composable
fun PrivateNotesScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val settings by repo.settings.collectAsState()

    val privateNotes = remember(notes) {
        notes.filter { it.archived && !it.isDeleted }.sortedByDescending { it.updatedAt }
    }

    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }

    // 进入验证：设了密码且启用验证时，先过门禁。
    //
    // 解锁状态放在进程级的 PrivateSession（不是 remember）：
    //  · 切后台由 MainActivity.onStop 自动上锁；
    //  · 退出这个页面时（下面 DisposableEffect）也上锁，下次进来重新验证。
    val lockNeeded = settings.privateLockEnabled &&
        settings.privateLockSalt.isNotBlank() &&
        settings.privateLockHash.isNotBlank()
    val unlocked = PrivateSession.unlocked
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var showForgotConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(lockNeeded) { if (!lockNeeded) PrivateSession.unlock() }

    // 离开私密空间就上锁（含返回到别的页面、以及被系统回收）
    DisposableEffect(Unit) {
        onDispose { PrivateSession.lock() }
    }

    // 指纹/人脸：开关打开且设备可用时，进入页面自动弹一次系统提示
    val context = LocalContext.current
    val biometricUsable = remember(context) { BiometricUnlock.isAvailable(context) }
    val biometricOn = settings.privateLockBiometric && biometricUsable
    var biometricPrompted by remember { mutableStateOf(false) }
    // 小米做法：进私密空间先直接上指纹，连续 3 次失败（或点「使用密码」）才显示密码输入框
    var passwordMode by remember { mutableStateOf(!biometricOn) }
    val askBiometric: () -> Unit = {
        if (lockNeeded && !unlocked && biometricUsable) {
            val activity = BiometricUnlock.findActivity(context)
            if (activity == null) {
                passwordMode = true
                showSnackbar("指纹解锁不可用，请用密码")
            } else {
                val started = BiometricUnlock.prompt(
                    activity = activity,
                    title = "私密空间",
                    subtitle = subtitleOf(settings, "验证身份后查看"),
                    maxAttempts = 3,
                    onResult = { ok ->
                        if (ok) {
                            PrivateSession.unlock()
                            input = ""
                            error = ""
                            AppLog.info("私密", "私密空间指纹解锁成功")
                        } else {
                            passwordMode = true
                            AppLog.info("私密", "指纹解锁失败，改用密码")
                        }
                    },
                )
                if (!started) passwordMode = true
            }
        }
    }
    LaunchedEffect(lockNeeded, biometricOn, unlocked) {
        if (lockNeeded && biometricOn && !unlocked && !biometricPrompted) {
            biometricPrompted = true
            askBiometric()
        }
    }

    val listState = rememberLazyListState()
    val blurProgress = rememberBlurProgress(listState)
    val multiSelectActive = LocalMultiSelectActive.current
    LaunchedEffect(selection.isEmpty()) { multiSelectActive.value = selection.isNotEmpty() }
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }

    XunjiPage(
        recordProgress = { xunjiScrollTick(listState) },
        containerColor = Color.Transparent,
        topBar = {
            XunjiTopBarBandHost(
                enabled = settings.progressiveBlur,
                progress = { blurProgress.value },
            ) {
                if (selection.isEmpty()) {
                    SmallTopAppBar(
                        color = Color.Transparent,
                        title = "私密空间",
                        // 一键立即锁定：把解锁状态清掉，页面马上回到密码门禁
                        actions = {
                            if (unlocked && lockNeeded) {
                                IconButton(
                                    onClick = {
                                        PrivateSession.lock()
                                        input = ""
                                        error = ""
                                        biometricPrompted = false
                                        passwordMode = !biometricOn
                                        AppLog.info("私密", "已立即上锁")
                                        showSnackbar("已锁定")
                                    },
                                    backgroundColor = Color.Transparent,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Lock.toImageVector(),
                                        contentDescription = "立即锁定",
                                        tint = MiuixTheme.colorScheme.primary,
                                    )
                                }
                            }
                        },
                        subtitle = subtitleOf(
                            settings,
                            if (privateNotes.isEmpty()) "还没有私密笔记" else "共 ${privateNotes.size} 条",
                        ),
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
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 8.dp, end = 8.dp, top = 6.dp),
                    ) {
                        IconButton(
                            onClick = { selection = emptySet() },
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                                contentDescription = "退出多选",
                            )
                        }
                        Text(
                            text = "已选 ${selection.size} 项",
                            style = MiuixTheme.textStyles.main,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        IconButton(
                            onClick = { selection = privateNotes.map { it.id }.toSet() },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Lock.toImageVector(),
                                contentDescription = "全选",
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (selection.isNotEmpty()) {
                PrivateActionBar(
                    onRemovePrivate = {
                        selection.forEach { repo.setArchived(it, false) }
                        showSnackbar("已移出私密 ${selection.size} 条")
                        selection = emptySet()
                    },
                    onDelete = {
                        val count = selection.size
                        selection.forEach { repo.deleteNote(it) }
                        showSnackbar(
                            if (settings.useTrash) "已移到回收站 $count 条" else "已删除 $count 条",
                        )
                        selection = emptySet()
                    },
                )
            }
        },
    ) { padding ->
        if (!unlocked) {
            PrivateLockGate(
                password = input,
                onPasswordChange = {
                    input = it
                    error = ""
                },
                error = error,
                onUnlock = {
                    if (PrivateLock.verify(input, settings.privateLockSalt, settings.privateLockHash)) {
                        PrivateSession.unlock()
                        input = ""
                        error = ""
                        AppLog.info("私密", "私密空间已解锁")
                    } else {
                        error = "密码不对"
                        AppLog.warn("私密", "私密空间密码校验失败")
                    }
                },
                onForgot = { showForgotConfirm = true },
                biometricAvailable = biometricOn,
                passwordMode = passwordMode,
                onBiometric = askBiometric,
                onUsePassword = { passwordMode = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
            )
            return@XunjiPage
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 12.dp),
        ) {
            if (privateNotes.isEmpty()) {
                item(key = "empty") {
                    // 空态也做成卡片（和列表项同一套宽窄与风格）
                    SettingsCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Lock.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "这里还没有笔记",
                                style = MiuixTheme.textStyles.main,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "在主页长按笔记 → 设为私密，就会收进这里",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                items(items = privateNotes, key = { it.id }) { note ->
                    NoteCard(
                        note = note,
                        settings = settings,
                        selected = note.id in selection,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (selection.isEmpty()) nav.push(Route.Editor(note.id))
                            else selection = if (note.id in selection) selection - note.id else selection + note.id
                        },
                        onLongClick = { selection = selection + note.id },
                    )
                }
            }
            item { Spacer(Modifier.height(170.dp)) }
        }

        // 忘记密码：没法反推，只能移除密码重新设置；确认后直接进入
        XunjiDialog(
            show = showForgotConfirm,
            title = "忘记密码？",
            summary = "密码只存了加密结果、无法找回。移除密码后即可进入，之后可以在设置里重新设一个。",
            onDismissRequest = { showForgotConfirm = false },
        ) {
            ConfirmButtons(
                confirmText = "移除并进入",
                onConfirm = {
                    AppGraph.repo.updateSettings { s ->
                        s.copy(privateLockSalt = "", privateLockHash = "", privateLockEnabled = false)
                    }
                    AppLog.info("私密", "已移除私密空间密码（忘记密码流程）")
                    showForgotConfirm = false
                    PrivateSession.unlock()
                    showSnackbar("已移除私密空间密码")
                },
                onCancel = { showForgotConfirm = false },
            )
        }
    }
}

@Composable
private fun PrivateActionBar(
    onRemovePrivate: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PrivateAction(
            icon = MiuixIcons.Symbol.Delete.toImageVector(),
            label = "删除",
            modifier = Modifier.weight(1f),
            onClick = onDelete,
        )
        PrivateAction(
            icon = MiuixIcons.Symbol.Unlock.toImageVector(),
            label = "移出私密",
            modifier = Modifier.weight(1f),
            onClick = onRemovePrivate,
        )
    }
}

@Composable
private fun PrivateAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.main,
            color = MiuixTheme.colorScheme.onSurface,
        )

    }
}


/** 私密空间门禁：输密码解锁；底部给「忘记密码」入口。 */
@Composable
private fun PrivateLockGate(
    password: String,
    onPasswordChange: (String) -> Unit,
    error: String,
    onUnlock: () -> Unit,
    onForgot: () -> Unit,
    biometricAvailable: Boolean,
    passwordMode: Boolean,
    onBiometric: () -> Unit,
    onUsePassword: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 能上指纹时先只给指纹（对齐小米）：失败 3 次或点「使用密码」才切到密码输入
    val biometricFirst = biometricAvailable && !passwordMode
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (biometricFirst) {
                    MiuixIcons.Symbol.FingerprintFacePassword.toImageVector()
                } else {
                    MiuixIcons.Symbol.Lock.toImageVector()
                },
                contentDescription = null,
                modifier = Modifier.size(34.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "私密空间",
            style = MiuixTheme.textStyles.title3,
            color = MiuixTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (biometricFirst) "指纹 / 人脸验证" else "需要验证才能查看",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )

        Spacer(Modifier.height(22.dp))
        if (biometricFirst) {
            Button(
                onClick = onBiometric,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "用指纹 / 人脸解锁", style = MiuixTheme.textStyles.button)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "使用密码",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onUsePassword)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        } else {
            TextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = "密码",
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onUnlock() }),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = error,
                style = MiuixTheme.textStyles.footnote1,
                color = if (error.isBlank()) Color.Transparent else MiuixTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            if (biometricAvailable) {
                Button(
                    onClick = onBiometric,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "用指纹 / 人脸解锁", style = MiuixTheme.textStyles.button)
                }
                Spacer(Modifier.height(10.dp))
            }
            Button(
                onClick = onUnlock,
                modifier = Modifier.fillMaxWidth(),
                colors = if (biometricAvailable) {
                    ButtonDefaults.buttonColors(
                        color = MiuixTheme.colorScheme.surfaceVariant,
                        contentColor = MiuixTheme.colorScheme.primary,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(text = "用密码解锁", style = MiuixTheme.textStyles.button)
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "忘记密码",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onForgot)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(80.dp))
    }
}
