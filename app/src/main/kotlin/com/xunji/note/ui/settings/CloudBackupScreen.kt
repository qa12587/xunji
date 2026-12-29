package com.xunji.note.ui.settings

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.BackupManager
import com.xunji.note.data.RemoteFile
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiTimePickerDialog
import com.xunji.note.util.AutoBackupScheduler
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.components.subtitleOf
import com.xunji.note.ui.nav.Navigator
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

private fun sizeText(files: List<File>): String = String.format(
    java.util.Locale.US,
    "%.1f MB",
    files.sumOf { it.length() } / 1048576.0,
)

@Composable
fun CloudBackupScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val notes by repo.notes.collectAsState()
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup = remember { BackupManager(context, repo) }
    // 备份时间：用应用自己风格的滚轮（系统那个是 Material 青色的，不搭）
    var showBackupTimePicker by remember { mutableStateOf(false) }

    // 应用密码是否明文显示（默认遮住）
    var showPassword by remember { mutableStateOf(false) }
    var showBackupPassword by remember { mutableStateOf(false) }

    // 从本地文件恢复：选一份导出的备份 JSON，合并进当前数据（已有 id 的不会被覆盖）
    val pickLocalBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // 先落到临时文件（zip 需要按文件解包）
                    val name = runCatching {
                        context.contentResolver
                            .query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    }.getOrNull() ?: "backup.zip"
                    val tmp = File(context.cacheDir, "restore-" + System.currentTimeMillis() + "-" + name)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { out -> input.copyTo(out) }
                    }
                    val text = backup.restoreFromFile(
                        tmp,
                        overwrite = false,
                        passphrase = settings.backupPassphrase,
                    )
                    runCatching { tmp.delete() }
                    text
                }.getOrElse { "恢复失败：${it.message ?: it.javaClass.simpleName}" }
            }
            AppLog.add("备份", result)
            showSnackbar(result)
        }
    }

    val imageFiles = File(context.filesDir, "xunji/images").listFiles()?.filter { it.isFile }.orEmpty()
    val fontFiles = File(context.filesDir, "xunji/fonts").listFiles()?.filter { it.isFile }.orEmpty()

    var testResult by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var backing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var backups by remember { mutableStateOf<List<RemoteFile>>(emptyList()) }
    var loadingList by remember { mutableStateOf(false) }
    var restoreTarget by remember { mutableStateOf<RemoteFile?>(null) }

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
                    title = "云备份",
                    subtitle = subtitleOf(settings, "WebDAV · 应用密码"),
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
            SmallTitle("账号")
            SettingsCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    TextField(
                        value = settings.webdavServer,
                        onValueChange = { v -> repo.updateSettings { it.copy(webdavServer = v) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = "服务器地址",
                    )
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        value = settings.webdavUser,
                        onValueChange = { v -> repo.updateSettings { it.copy(webdavUser = v) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = "账号",
                    )
                    Spacer(Modifier.height(12.dp))
                    // 应用密码：默认用圆点遮住，右侧给一颗「显示 / 隐藏」按钮 ——
                    // 它是要在坚果云单独生成的凭据，摆成明文不太合适。
                    TextField(
                        value = settings.webdavPassword,
                        onValueChange = { v -> repo.updateSettings { it.copy(webdavPassword = v) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = "应用密码",
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                            ) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        MiuixIcons.Symbol.Show.toImageVector()
                                    } else {
                                        MiuixIcons.Symbol.Hide.toImageVector()
                                    },
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    modifier = Modifier.size(20.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        value = settings.webdavFolder,
                        onValueChange = { v -> repo.updateSettings { it.copy(webdavFolder = v) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = "云端文件夹",
                    )
                    Spacer(Modifier.height(8.dp))
                    // 这行是说明，归小字提示管（设置与页面里的说明）
                    val passwordHint = smallHint(
                        settings,
                        "坚果云「安全选项 → 添加应用」里生成；别用登录密码",
                    )
                    if (passwordHint != null) {
                        Text(
                            text = passwordHint,
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            testing = true
                            scope.launch {
                                val client = com.xunji.note.data.WebDavClient(
                                    settings.webdavServer,
                                    settings.webdavUser,
                                    settings.webdavPassword,
                                )
                                testResult = client.testConnection()
                                testing = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            // 背景改成卡片白（与卡片同色）；靠主色文字 + 细描边保持"是个按钮"
                            color = MiuixTheme.colorScheme.surfaceVariant,
                            contentColor = MiuixTheme.colorScheme.primary,
                        ),
                        // 与输入框内容对齐：输入框内容有 16dp 内距，按钮也缩进同样的量
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .border(
                                width = 1.dp,
                                color = MiuixTheme.colorScheme.outline,
                                shape = RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Text(
                            text = if (testing) "正在连接…" else "测试连接",
                            style = MiuixTheme.textStyles.button,
                        )
                    }
                    if (testResult.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = testResult,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }

            SmallTitle("备份内容")
            SettingsCard {
                SwitchPreference(
                    checked = settings.backupIncludeNotes,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(backupIncludeNotes = it) } },
                    title = "笔记与文件夹",
                    // 条数是「数据」，不跟小字开关走
                    summary = "${notes.count { !it.isDeleted }} 条笔记",
                )
                SwitchPreference(
                    checked = settings.backupIncludeImages,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(backupIncludeImages = it) } },
                    title = "图片附件",
                    summary = "${imageFiles.size} 张 · ${sizeText(imageFiles)}",
                )
                SwitchPreference(
                    checked = settings.backupIncludeFonts,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(backupIncludeFonts = it) } },
                    title = "自定义字体",
                    summary = "${fontFiles.size} 个 · ${sizeText(fontFiles)}",
                )
                SwitchPreference(
                    checked = settings.backupIncludeSettings,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(backupIncludeSettings = it) } },
                    title = "设置",
                    summary = smallHint(settings, "外观、底栏、图标等设置"),
                )

                // —— 备份加密（2026-12-24）——
                // 不明文上传：以前的 zip 里是 notes.json / settings.json，谁拿到都能直接读。
                SwitchPreference(
                    checked = settings.backupEncrypt,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(backupEncrypt = it) } },
                    title = "备份加密",
                    summary = if (settings.backupEncrypt) {
                        // 这是「状态」不是「说明」——开着的时候必须看得见，不受小字开关管
                        if (settings.backupPassphrase.isBlank()) "还没设密码，备份会中止" else "上传的是加密包（.zip.enc）"
                    } else {
                        smallHint(settings, "上传前用密码加密，云端看不到内容")
                    },
                )
                if (settings.backupEncrypt) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        TextField(
                            value = settings.backupPassphrase,
                            onValueChange = { v -> repo.updateSettings { it.copy(backupPassphrase = v) } },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = "备份密码",
                            visualTransformation = if (showBackupPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showBackupPassword = !showBackupPassword },
                                    backgroundColor = Color.Transparent,
                                    minWidth = 40.dp,
                                    minHeight = 40.dp,
                                ) {
                                    Icon(
                                        imageVector = if (showBackupPassword) {
                                            MiuixIcons.Symbol.Show.toImageVector()
                                        } else {
                                            MiuixIcons.Symbol.Hide.toImageVector()
                                        },
                                        contentDescription = if (showBackupPassword) "隐藏密码" else "显示密码",
                                        modifier = Modifier.size(20.dp),
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        // ⚠️ 这句必须说清楚：没有任何找回途径，忘了就真的解不开。
                        Text(
                            text = "密码只存在本机，**忘了就解不回来**（没有找回入口）；" +
                                "恢复备份时要填同一串密码。",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            }

            SmallTitle("备份")
            SettingsCard {
                BasicComponent(
                    title = if (exporting) "正在导出…" else "导出备份到本机",
                    summary = smallHint(settings, "把完整备份包存到 Download/xunji-backup/，不上云也能留档"),
                    startAction = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    onClick = {
                        if (!exporting) {
                            exporting = true
                            scope.launch {
                                val result = backup.exportBackupToDownloads(settings)
                                exporting = false
                                showSnackbar(result)
                            }
                        }
                    },
                )
                BasicComponent(
                    title = if (backing) "正在备份…" else "立即备份到坚果云",
                    summary = if (settings.lastBackupAt > 0) settings.lastBackupResult else smallHint(settings, "按上方选择打包"),
                    startAction = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.UploadCloud.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    onClick = {
                        if (!backing) {
                            backing = true
                            scope.launch {
                                val result = backup.backupNow(settings)
                                backing = false
                                showSnackbar(result)
                            }
                        }
                    },
                )
                BasicComponent(
                    title = if (loadingList) "正在获取…" else "查看云端备份",
                    summary = if (backups.isEmpty()) smallHint(settings, "拉取云端列表") else "${backups.size} 份备份",
                    startAction = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    onClick = {
                        loadingList = true
                        scope.launch {
                            backups = backup.listBackups(settings)
                            loadingList = false
                            if (backups.isEmpty()) showSnackbar("云端暂无备份，或账号信息不正确")
                        }
                    },
                )
            }
            SmallTitle("定时备份")
            SettingsCard {
                SwitchPreference(
                    checked = settings.autoBackup,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(autoBackup = on) }
                        val now = repo.settings.value
                        if (on) {
                            AutoBackupScheduler.schedule(context, now)
                            if (!AutoBackupScheduler.canRun(now)) {
                                showSnackbar("先填好坚果云账号，定时备份才生效")
                            } else {
                                showSnackbar("已开启定时备份：" + AutoBackupScheduler.formatAt(
                                    AutoBackupScheduler.nextTriggerAt(now),
                                ))
                            }
                        } else {
                            AutoBackupScheduler.cancel(context)
                            showSnackbar("已关闭定时备份")
                        }
                    },
                    title = "定时备份",
                    summary = smallHint(
                        settings,
                        if (!settings.autoBackup) {
                            "已关闭"
                        } else if (!AutoBackupScheduler.canRun(settings)) {
                            "缺少坚果云账号"
                        } else {
                            AutoBackupScheduler.intervalLabel(settings.autoBackupInterval) +
                                " " + AutoBackupScheduler.formatTime(settings) +
                                " 自动备份（下次：" +
                                AutoBackupScheduler.formatAt(AutoBackupScheduler.nextTriggerAt(settings)) + "）"
                        },
                    ),
                )
                OverlayDropdownPreference(
                    items = listOf("每天", "每 3 天", "每周"),
                    selectedIndex = settings.autoBackupInterval.coerceIn(0, 2),
                    title = "备份频率",
                    onSelectedIndexChange = { index ->
                        repo.updateSettings { s -> s.copy(autoBackupInterval = index) }
                        AutoBackupScheduler.schedule(context, repo.settings.value)
                    },
                )
                ArrowPreference(
                    title = "备份时间",
                    summary = AutoBackupScheduler.formatTime(settings),
                    onClick = { showBackupTimePicker = true },
                )
            }

            SettingsCard {
                ArrowPreference(
                    title = "从本地文件恢复",
                    summary = smallHint(settings, "选 zip 或 JSON"),
                    onClick = {
                        pickLocalBackup.launch(
                            arrayOf(
                                "application/zip",
                                "application/json",
                                "text/plain",
                                "application/octet-stream",
                            ),
                        )
                    },
                )
            }

            if (backups.isNotEmpty()) {
                SmallTitle("云端备份文件")
                SettingsCard {
                    backups.forEach { file ->
                        BasicComponent(
                            title = file.name,
                            summary = "${file.size / 1024} KB · ${file.lastModified}",
                            startAction = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            onClick = { restoreTarget = file },
                        )
                    }
                }
            }
            Spacer(Modifier.height(120.dp))
        }

        val target = restoreTarget
        XunjiTimePickerDialog(
            show = showBackupTimePicker,
            initialHour = settings.autoBackupHour,
            initialMinute = settings.autoBackupMinute,
            onDismiss = { showBackupTimePicker = false },
            onConfirm = { hour, minute ->
                showBackupTimePicker = false
                repo.updateSettings { s -> s.copy(autoBackupHour = hour, autoBackupMinute = minute) }
                AutoBackupScheduler.schedule(context, repo.settings.value)
                showSnackbar("备份时间已设为 %02d:%02d".format(hour, minute))
            },
        )

        XunjiDialog(
            show = target != null,
            title = "恢复这份备份？",
            summary = target?.name,
            onDismissRequest = { restoreTarget = null },
        ) {
            Column {
                Text(
                    text = "合并：只补云端新增和更新的。\n覆盖：用云端整体替换本机。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val t = target
                            restoreTarget = null
                            if (t != null) {
                                scope.launch { showSnackbar(backup.restore(settings, t, overwrite = false)) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = "合并恢复", style = MiuixTheme.textStyles.button)
                    }
                    Button(
                        onClick = {
                            val t = target
                            restoreTarget = null
                            if (t != null) {
                                scope.launch { showSnackbar(backup.restore(settings, t, overwrite = true)) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.error,
                            contentColor = MiuixTheme.colorScheme.onError,
                        ),
                    ) {
                        Text(text = "覆盖恢复", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
