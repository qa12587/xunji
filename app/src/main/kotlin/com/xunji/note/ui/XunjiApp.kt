package com.xunji.note.ui

import com.xunji.note.ui.components.XunjiSnackbarHost
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.util.PdfStore
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.util.AutoBackupScheduler
import com.xunji.note.data.BackupManager
import com.xunji.note.ui.about.AboutScreen
import com.xunji.note.ui.components.AmbientBackground
import com.xunji.note.ui.components.LocalBottomBarHeight
import com.xunji.note.ui.components.LocalBlurFrozen
import com.xunji.note.ui.components.LocalPageBackdrop
import com.xunji.note.ui.components.LocalMultiSelectActive
import com.xunji.note.ui.components.LocalOverlayActive
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.xunji.note.ui.components.XunjiBottomBar
import com.xunji.note.ui.components.rememberXunjiHaptics
import com.xunji.note.ui.components.visibleBarItems
import com.xunji.note.ui.editor.EditorScreen
import com.xunji.note.ui.folders.FolderNotesScreen
import com.xunji.note.ui.folders.FoldersScreen
import com.xunji.note.ui.home.NotesScreen
import com.xunji.note.ui.home.StarredScreen
import com.xunji.note.ui.home.TodosScreen
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.ui.private.PrivateNotesScreen
import com.xunji.note.ui.search.SearchScreen
import com.xunji.note.ui.settings.AppearanceScreen
import com.xunji.note.ui.settings.CloudBackupScreen
import com.xunji.note.ui.settings.ListSettingsScreen
import com.xunji.note.ui.settings.LogsScreen
import com.xunji.note.ui.settings.MiscScreen
import com.xunji.note.ui.settings.NotePrefsScreen
import com.xunji.note.ui.timeline.TimelineScreen
import com.xunji.note.ui.settings.PrivateLockScreen
import com.xunji.note.ui.settings.SettingsScreen
import com.xunji.note.ui.settings.StatsScreen
import com.xunji.note.ui.tags.TagNotesScreen
import com.xunji.note.ui.history.NoteHistoryScreen
import com.xunji.note.ui.pdf.PdfListScreen
import com.xunji.note.ui.pdf.PdfReaderScreen
import com.xunji.note.ui.tags.TagsManageScreen
import com.xunji.note.ui.tags.TagsScreen
import com.xunji.note.ui.theme.XunjiTheme
import com.xunji.note.ui.trash.TrashScreen
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiSceneTick
import com.xunji.note.data.NoteKind
import com.xunji.note.data.PendingIntake
import com.xunji.note.data.StartupGuard
import com.xunji.note.util.TodoNotification
import com.xunji.note.widget.XunjiWidget
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.util.ClipboardWatch
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 每个页面自带一层氛围背景：这样页面切换转场时不会互相透出内容。 */
@Composable
private fun ScreenBackground(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(modifier = Modifier.matchParentSize())
        content()
    }
}

/** 导航栈存档用的 Json。与 miuix 内部那份同口径（忽略未知字段），自己存自己读。 */
private val navBackStackJson = Json { ignoreUnknownKeys = true }

@Composable
fun XunjiApp() {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    // —— 材质安全模式：必须让用户看见、并且一键能恢复 ——
    // 日志里的症状：连续两次启动异常 → 材质被关 → 界面变成纯色，
    // 而恢复入口只在「外观与主题 → 应用材质效果」里，用户根本不知道。
    // 所以启动时若处于安全模式，弹一次说明 + 提供「恢复材质」。
    var showSafeModeNotice by remember { mutableStateOf(GlassSafety.safeMode) }

    val showSnackbar: (String) -> Unit = remember(scope) {
        { message ->
            // 提示时长缩短：默认 Short 是 4 秒，这里统一 1.8 秒
            scope.launch { snackbar.showSnackbar(message, duration = SnackbarDuration.Custom(1800L)) }
        }
    }

    // 打开应用时把「定时备份」重新排一次（重装 / 重启后也能继续）
    LaunchedEffect(Unit) {
        AutoBackupScheduler.schedule(context, AppGraph.repo.settings.value)
    }

    // 打开应用时的自动备份兜底（超过 12 小时未备份才触发）
    LaunchedEffect(Unit) {
        val current = AppGraph.repo.settings.value
        if (current.autoBackup &&
            current.webdavUser.isNotBlank() &&
            current.webdavPassword.isNotBlank() &&
            System.currentTimeMillis() - current.lastBackupAt > 12 * 60 * 60 * 1000L
        ) {
            val result = BackupManager(context, AppGraph.repo).backupNow(current)
            showSnackbar("自动备份：$result")
        }
    }

    AppLog.debug("应用", "开始组合主界面")
    XunjiTheme(
        colorMode = settings.colorMode,
        keyColorIndex = settings.keyColorIndex,
        fontScale = settings.fontScale,
        appMaterial = settings.appMaterial,
        progressiveBlurStyle = settings.progressiveBlurStyle,
        hideSmallText = settings.hideSmallText,
        hiddenSmallTextSpots = settings.hiddenSmallTextSpots,
    ) {
        // 导航栈：**自己接一个带兜底的 saver**，不用 miuix 的 rememberNavBackStack。
        // 为什么（2026-12-20 去掉「思维导图」时想到的）：它内部的 restore 是裸的
        // `decodeFromString`（没有 try/catch），而 Route 是**封闭多态层级** ——
        // 只要「曾经存进过状态的某个路由后来被删掉」（比如这次的 Mindmap），
        // 进程/任务被恢复时解码就会抛 SerializationException，**直接崩在启动上**。
        // 这里解码失败就退回首页：最坏是「回到首页」，而不是打不开。
        val backStack = run {
            val listSerializer = remember { serializer<List<Route>>() }
            val saver = remember(listSerializer) {
                Saver<NavBackStack, String>(
                    save = { stack ->
                        @Suppress("UNCHECKED_CAST")
                        navBackStackJson.encodeToString(listSerializer, stack.toList() as List<Route>)
                    },
                    restore = { encoded ->
                        // 先取成 List<NavKey>，两个分支类型一致；最后统一 toMutableStateList()
                        val decoded: List<NavKey>? = runCatching {
                            @Suppress("UNCHECKED_CAST")
                            navBackStackJson.decodeFromString(listSerializer, encoded) as List<NavKey>
                        }.getOrElse { e ->
                            AppLog.warn("导航", "恢复导航栈失败（路由可能已下线），回到首页：${e.message}")
                            null
                        }
                        (decoded ?: listOf<Route>(Route.Notes)).toMutableStateList()
                    },
                )
            }
            rememberSaveable(saver = saver) {
                val seed: List<NavKey> = listOf<Route>(Route.Notes)
                seed.toMutableStateList()
            }
        }
        val nav = remember(backStack) { Navigator(backStack) }
        // 页面内容作为背景采样源（SoftGlass 采样层）：顶栏渐进模糊、底栏玻璃、卡片玻璃都采它
        // 场景层（底栏 / 弹层 / 卡片采样它）同样降到一半分辨率：观感不变、内存省 3/4
        val backdrop = rememberLayerBackdrop(recordScale = 0.5f)
        val current = backStack.lastOrNull() as? Route ?: Route.Notes
        // 给绘制期的重录判据用：绘制期不能直接读 backStack
        val currentRouteState = rememberUpdatedState(current)
        val shownBarItems = visibleBarItems(settings.navBarOrder, settings.navBarHidden)
        // 液态档底栏的滑块位置：分页器的连续进度（已换算成「可见标签」序号），供滑块跟手跟页
        val tabFraction = remember { mutableFloatStateOf(0f) }
        val barIndexOfTab = remember(shownBarItems) {
            tabRoutes.map { route -> shownBarItems.indexOfFirst { it.route::class == route::class } }
        }

        val haptics = rememberXunjiHaptics(settings.hapticEnabled)
        // 页面层（底栏 / 弹层 / 卡片采它）的重录判据：页面滚动刻度变了、或换了页面才重录。
        // 以前是 alwaysRecord（每帧把整页重录一遍），静止时也在烧 GPU，实测掉到 7~10 fps。
        val sceneProbe = remember { FloatArray(2) }
        val sceneMustRecord: () -> Boolean = remember {
            {
                val tick = XunjiSceneTick.value
                val routeKey = currentRouteState.value::class.simpleName.hashCode().toFloat()
                val changed = tick != sceneProbe[0] || routeKey != sceneProbe[1]
                sceneProbe[0] = tick
                sceneProbe[1] = routeKey
                changed
            }
        }
        val multiSelectActive = remember { mutableStateOf(false) }
        // 底层弹层（待办快速添加面板等）打开时，底栏也要让位
        val overlayActive = remember { mutableStateOf(false) }
        // 底栏分页是否正在滑动（用于冻结顶栏模糊，减少切换时的重算）
        val pagerScrollState = remember { mutableStateOf(false) }
        // 切页/滑动期间冻结模糊（底栏 backdrop 采样与各页顶栏模糊带的重算都在那几帧里）
        val blurFrozen = remember { mutableStateOf(false) }
        // 切 / 回底栏页面统一走这里：先把栈弹到只剩一项，再 replace，
        // 否则栈里会出现两个 Notes，nav 会抛 Duplicate contentKey 崩溃
        val switchTab: (Route) -> Unit = { route ->
            while (backStack.size > 1) nav.pop()
            nav.replace(route)
        }
        // —— 外面进来的活：系统分享过来的文本 / 桌面快捷方式请求的新建 ——
        // 用 LaunchedEffect(值) 而不是 LaunchedEffect(Unit)：App 在前台时又收到一次
        // 分享也能立刻响应：PendingIntake 的 revision 是 Compose 状态，变了就触发这里。
        //
        // 这里刻意**不**拿状态里那个字符串当 key，也不从状态里读正文：
        //  · key 用 revision（每次投递 +1）→ 同一条内容被投递两次也只会各触发一次；
        //  · 正文用 takeShare() 原子取走 → 万一同时有两个界面实例在读这个门铃，
        //    也只有先到的那个能拿到正文，另一个拿到 null，不会建出两条笔记。
        val intakeRevision = PendingIntake.revision
        LaunchedEffect(intakeRevision) {
            val text = PendingIntake.takeShare()
            if (text != null) {
                val note = repo.createNote(NoteKind.Text, content = text)
                // 分享进来的这段文字往往同时还在剪贴板里，
                // 标记一下免得剪贴板速记又弹一次、把同一条内容再存一遍。
                ClipboardWatch.markHandled(context, text)
                AppLog.info("分享", "已把分享内容存为新笔记")
                switchTab(Route.Notes)
                nav.push(Route.Editor(note.id))
                return@LaunchedEffect
            }
            // 外部递进来的 PDF：导入应用里再开阅读器（导入是 IO，放协程）
            val pdfUri = PendingIntake.takePdf()
            if (pdfUri != null) {
                val f = withContext(Dispatchers.IO) {
                    runCatching { PdfStore.import(context, android.net.Uri.parse(pdfUri)) }.getOrNull()
                }
                if (f != null) {
                    switchTab(Route.Notes)
                    nav.push(Route.PdfReader(f.name))
                } else {
                    showSnackbar("这不是 PDF，或者文件太大（上限 200MB）")
                }
                return@LaunchedEffect
            }
            val open = PendingIntake.takeOpenNote()
            if (open != null) {
                if (repo.findNote(open) != null) {
                    switchTab(Route.Notes)
                    nav.push(Route.Editor(open))
                }
                return@LaunchedEffect
            }
            val kind = PendingIntake.takeShortcut() ?: return@LaunchedEffect
            val note = repo.createNote(if (kind == 1) NoteKind.Todo else NoteKind.Text)
            switchTab(Route.Notes)
            nav.push(Route.Editor(note.id))
        }

        // —— 剪贴板速记 ——
        // 打开 App 时看一眼剪贴板：有内容、且这条没问过，就问一句要不要存成笔记。
        // 只读一次（延迟一会儿等首帧稳定），不在每次切页都读，免得反复打扰。
        var clipCandidate by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(700)
            val clip = ClipboardWatch.read(context)
            if (!clip.isNullOrBlank() && !ClipboardWatch.alreadyHandled(context, clip)) {
                clipCandidate = clip
            }
        }

        if (showSafeModeNotice) {
            XunjiDialog(
                show = true,
                title = "上次启动异常，材质已临时关闭",
                summary = "为免再崩，这次先用纯色界面（更稳）。" +
                    "如果你是手动重启、或系统把后台杀了，可以直接恢复。",
                onDismissRequest = { showSafeModeNotice = false },
            ) {
                ConfirmButtons(
                    confirmText = "恢复材质",
                    cancelText = "先这样",
                    onConfirm = {
                        GlassSafety.retryProbe("安全模式提示里点恢复", async = true)
                        // 用户明确要求再试一次：把自愈额度还回去
                        StartupGuard.resetProbeCrash(context)
                        AppLog.info("材质", "用户在安全模式提示里点了「恢复材质」")
                        showSafeModeNotice = false
                        showSnackbar("已恢复材质")
                    },
                    onCancel = {
                        AppLog.info("材质", "用户在安全模式提示里选择「先这样」")
                        showSafeModeNotice = false
                    },
                )
            }
        }

        val clipText = clipCandidate
        XunjiDialog(
            show = clipText != null,
            title = "存进寻记？",
            summary = clipText?.let { if (it.length > 80) it.take(80) + "…" else it },
            onDismissRequest = {
                clipText?.let { ClipboardWatch.markHandled(context, it) }
                clipCandidate = null
            },
        ) {
            ConfirmButtons(
                confirmText = "存为笔记",
                cancelText = "不用",
                onConfirm = {
                    val text = clipText
                    if (text != null) {
                        ClipboardWatch.markHandled(context, text)
                        clipCandidate = null
                        val note = repo.createNote(NoteKind.Text, content = text)
                        AppLog.info("剪贴板", "已存为新笔记")
                        switchTab(Route.Notes)
                        nav.push(Route.Editor(note.id))
                    }
                },
                onCancel = {
                    clipText?.let { ClipboardWatch.markHandled(context, it) }
                    clipCandidate = null
                },
            )
        }

        // —— 私密空间防截屏 ——
        // 在私密空间（含未解锁的密码页）期间给窗口加 FLAG_SECURE：
        // 系统截图 / 录屏 / 最近任务缩略图都拍不到内容；离开这两页立刻撤掉，
        // 免得影响用户正常截图。
        val activity = remember(context) { com.xunji.note.util.BiometricUnlock.findActivity(context) }
        // 开关在「设置 → 综合功能 → 私密空间密码 → 防截屏」里
        val secureScreen = settings.privateSecureScreen &&
            (current is Route.Private || current is Route.PrivateLock)
        LaunchedEffect(secureScreen, activity) {
            val window = activity?.window ?: return@LaunchedEffect
            if (secureScreen) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        DisposableEffect(activity) {
            onDispose {
                activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        // —— 回收站自动清理 ——
        // 启动时补一次（不做常驻定时任务：为一个清理动作养一个后台服务不值当）。
        // 次数很少，只记条数，不刷屏。
        LaunchedEffect(Unit) {
            repo.purgeExpiredTrash()
        }

        // —— 待办常驻通知 + 桌面小组件 ——
        // 数据一变（新建/勾选/删除待办，或改了开关）就跟着刷一遍：
        // 通知里永远是最新的待办，小组件同理；通知本身不做后台轮询，省电。
        val allNotes by repo.notes.collectAsState()
        LaunchedEffect(allNotes, settings.todoNotification) {
            TodoNotification.refresh(context, settings, allNotes)
            XunjiWidget.update(context)
        }

        val showBottomBar = !multiSelectActive.value && !overlayActive.value &&
            shownBarItems.isNotEmpty() && (
            current is Route.Notes ||
                current is Route.Todos ||
                current is Route.Starred ||
                current is Route.Tags ||
                current is Route.Settings
            )

        // 底栏占位高度：悬浮时胶囊更矮但带外边距，普通时是满宽一条
        // 底栏本身变高（56 → 60）后，这里的分页内容占位同步加 4
        val barHeight = when {
            !showBottomBar -> 0.dp
            settings.navBarFloating -> 78.dp
            else -> 66.dp
        }

        // 分页拖动/切页窗口内冻结模糊强度：那几帧两个页面同时在组合，模糊别再逐帧重算
        val pagerScrolling = isTabRoute(current) && pagerScrollState.value
        // 切页后头几帧也别重算模糊（页面落定再放开）
        val switchFrozen = isTabRoute(current) && blurFrozen.value
        LaunchedEffect(current) {
            kotlinx.coroutines.delay(180)
            blurFrozen.value = false
        }

        CompositionLocalProvider(
            LocalBlurFrozen provides (pagerScrolling || switchFrozen),
            LocalBottomBarHeight provides barHeight,
            LocalMultiSelectActive provides multiSelectActive,
            LocalOverlayActive provides overlayActive,
            LocalPageBackdrop provides backdrop,
            LocalXunjiHaptics provides haptics,
        ) {
            // 外层 Scaffold：**只当弹层宿主**用。
            // Miuix 的 OverlayDialog / OverlayBottomSheet 默认 renderInRootScaffold = true，
            // 它们会挂到「最外层 Scaffold」上；应用原本没有外层 Scaffold，于是弹层落进当前页面的
            // Scaffold 里，而悬浮底栏是在下面这个 Box 里后画的 → 底栏盖住弹层的按钮（确认删除那个 bug）。
            // 这里补一层透明 Scaffold，弹层由它承载（在 Scaffold 内部最后绘制，自然压过底栏）。
            // contentWindowInsets 传 0：外层不消费任何窗口 insets，页面自己的状态栏/导航栏避让不受影响。
            Scaffold(
                // ⚠️ 这里必须给**不透明**底色（而不是 Transparent）：
                // 传 Transparent 时，状态栏那一整条露不出任何实体色 ——
                // 实测截图里那里是一条 RGB(97,97,97) 的灰带（页面是 242,242,244），
                // 也就是用户说的「状态栏没沉浸」。铺上页面底色后，状态栏区域与页面同色。
                containerColor = MiuixTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (isTabRoute(current)) {
                    // 底栏四个页面放在横向 Pager 上：手指左右滑就换页，
                    // 底栏点击与滑动两边互相同步（滑动结束才 replace 路由，避免打架）
                    val pagerState = rememberPagerState(
                        initialPage = tabRouteIndex(current).coerceAtLeast(0),
                    ) { tabRoutes.size }
                    // 把"正在分页滑动"暴露给上面的 CompositionLocal（供模糊冻结）
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.isScrollInProgress }
                            .collect { scrolled ->
                                pagerScrollState.value = scrolled
                                if (scrolled) blurFrozen.value = true
                            }
                    }
                    // 把分页器的连续位置换算成「可见标签」序号，喂给液态档滑块
                    LaunchedEffect(pagerState, barIndexOfTab) {
                        snapshotFlow {
                            pagerState.currentPage to pagerState.currentPageOffsetFraction
                        }.collect { (page, offset) ->
                            val index = page.coerceIn(0, tabRoutes.lastIndex)
                            val from = barIndexOfTab[index].toFloat()
                            val to = barIndexOfTab[(index + 1).coerceAtMost(tabRoutes.lastIndex)].toFloat()
                            val shift = offset.coerceIn(-1f, 1f)
                            tabFraction.value = when {
                                from < 0f && to < 0f -> tabFraction.value
                                from < 0f -> to
                                to < 0f -> from
                                else -> from + (to - from) * shift
                            }
                        }
                    }
                    LaunchedEffect(current) {
                        val idx = tabRouteIndex(current)
                        // 瞬时切页（不要 animateScrollToPage）：动画会滚过中间几页，
                        // 每页都要组合 + 逐帧绘制（都带模糊背景/顶栏模糊带）→ 卡顿。手指滑不受影响。
pagerState.scrollToPage(idx)
                    }
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.settledPage }.collect { page ->
                            if (page != tabRouteIndex(current)) switchTab(tabRoutes[page])
                        }
                    }
                    HorizontalPager(
                        state = pagerState,
                        // 采样层挂在分页容器上：四页共用一个采样源，底栏与顶栏才有东西可采
                        modifier = Modifier
                            .fillMaxSize()
                            // ⚠️ 先裁到节点边界再录（同 XunjiPage / 编辑器正文层的处理）：
                            //    页面内部的滚动容器会把子内容按整篇高度画出来，
                            //    不裁的话这一层的缓冲高会跟着正文长度涨，
                            //    采样它的底栏 / 弹层一采样就要为巨图建纹理 → native 崩。
                            .clipToBounds()
                            // 这一层是给「底栏 / 弹层 / 卡片」采样的页面层（它们在层外，不会采到自己）。
                            // 只在与滚动刻度/页面变化时才重录（见 sceneMustRecord）。
                            // 注意：顶栏那条模糊带不在这一层里 —— 它采的是 XunjiPage 逐页提供的更内层。
                            .layerBackdrop(backdrop, mustRecord = sceneMustRecord),
                    ) { page ->
                        ScreenBackground {
                            when (page) {
                                0 -> NotesScreen(nav, snackbar, showSnackbar)
                                1 -> TodosScreen(nav, snackbar, showSnackbar)
                                2 -> StarredScreen(nav, snackbar)
                                3 -> SettingsScreen(nav, snackbar, showSnackbar)
                                else -> TagsScreen(nav, showSnackbar)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            // 同上：先裁到节点边界再录（内容层的缓冲高不能跟着正文长度涨）
                            .clipToBounds()
                            // 同上：只在页面动了才重录
                            .layerBackdrop(backdrop, mustRecord = sceneMustRecord),
                    ) {
                        NavDisplay(
                            backStack = backStack,
                            onBack = { nav.pop() },
                        ) {
                            entry<Route.Notes> { ScreenBackground { NotesScreen(nav, snackbar, showSnackbar) } }
                            entry<Route.Todos> { ScreenBackground { TodosScreen(nav, snackbar, showSnackbar) } }
                            entry<Route.Starred> { ScreenBackground { StarredScreen(nav, snackbar) } }
                            entry<Route.Settings> { ScreenBackground { SettingsScreen(nav, snackbar, showSnackbar) } }
                            entry<Route.Trash> { ScreenBackground { TrashScreen(nav, showSnackbar) } }
                            entry<Route.Search> { ScreenBackground { SearchScreen(nav, showSnackbar) } }
                            entry<Route.CloudBackup> { ScreenBackground { CloudBackupScreen(nav, showSnackbar) } }
                            entry<Route.Appearance> { ScreenBackground { AppearanceScreen(nav, showSnackbar) } }
                        entry<Route.NotePrefs> { ScreenBackground { NotePrefsScreen(nav, showSnackbar) } }
                        entry<Route.Timeline> { ScreenBackground { TimelineScreen(nav) } }
                            entry<Route.ListSettings> { ScreenBackground { ListSettingsScreen(nav) } }
                        entry<Route.Misc> { ScreenBackground { MiscScreen(nav, showSnackbar) } }
                        entry<Route.Stats> { ScreenBackground { StatsScreen(nav) } }
                        entry<Route.Logs> { ScreenBackground { LogsScreen(nav, showSnackbar) } }
                        entry<Route.Private> { ScreenBackground { PrivateNotesScreen(nav, showSnackbar) } }
                        entry<Route.PrivateLock> { ScreenBackground { PrivateLockScreen(nav, showSnackbar) } }
                            // 关于页自带流光背景，不再叠一层
                            entry<Route.About> { AboutScreen(nav) }
                            entry<Route.Tags> { ScreenBackground { TagsScreen(nav, showSnackbar) } }
                            entry<Route.TagsManage> { ScreenBackground { TagsManageScreen(nav, showSnackbar) } }
                            entry<Route.TagNotes> { route ->
                                ScreenBackground { TagNotesScreen(route.tag, nav) }
                            }
                            entry<Route.Folders> { ScreenBackground { FoldersScreen(nav, showSnackbar) } }
                            entry<Route.FolderNotes> { route ->
                                ScreenBackground { FolderNotesScreen(route.folderId, nav) }
                            }
                            entry<Route.Editor> { route ->
                                ScreenBackground { EditorScreen(route.noteId, nav, showSnackbar) }
                            }
                            entry<Route.NoteHistory> { route ->
                                ScreenBackground { NoteHistoryScreen(route.noteId, nav, showSnackbar) }
                            }
                            entry<Route.PdfList> {
                                ScreenBackground { PdfListScreen(nav, showSnackbar) }
                            }
                            entry<Route.PdfReader> { route ->
                                PdfReaderScreen(route.name, nav)
                            }
                        }

                    }

                }

                if (showBottomBar) {
                    // 用一层显式包裹保证底栏一定贴底（避免依赖内部组件透传 align 的 parent data）
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        XunjiBottomBar(
                            current = current,
                            floating = settings.navBarFloating,
                            material = settings.appMaterial,
                            backdrop = backdrop,
                            liveTabFraction = { tabFraction.value },
                            sliderBounce = settings.liquidSliderBounce,
                            order = settings.navBarOrder,
                            hidden = settings.navBarHidden,
                            onSelect = { switchTab(it) },
                        )
                    }
                }

                // 全局提示条：浮在底栏之上，并按底栏高度避让
                XunjiSnackbarHost(snackbar)
            }
            }
        }

        // 系统返回手势 / 返回键：底栏其它页 → 回「笔记」主页；已经在主页就不再退出 App
        // （深层页面仍然逐层返回）
        // 返回手势 / 返回键：
        // - 底栏其它页（待办/收藏/我的）→ 回「笔记」主页
        // - 深层页面（编辑器、设置子页等）→ 逐层返回
        // - 已经在主页 → 什么都不做，留在主页（不再退出 App）
        // - 正在多选 → 交给页面自己处理（先退出多选），所以这里不接管
        // 主页（笔记）不接管返回 → 交给系统默认行为，也就是退出 App
        val isHome = current::class == Route.Notes::class
        BackHandler(enabled = !isHome && !multiSelectActive.value) {
            when {
                isTabRoute(current) -> switchTab(Route.Notes)
                backStack.size > 1 -> nav.pop()
                else -> Unit
            }
        }
    }
}

/** 底栏那四个可以左右滑动切换的页面。 */
private val tabRoutes: List<Route> = listOf(
    Route.Notes, Route.Todos, Route.Starred, Route.Settings,
    // 标签也做成一个底栏页（与前面几个同构：同一套 Pager 与导航）
    Route.Tags,
)

private fun tabRouteIndex(route: Route): Int =
    tabRoutes.indexOfFirst { it::class == route::class }

private fun isTabRoute(route: Route): Boolean = tabRouteIndex(route) >= 0


