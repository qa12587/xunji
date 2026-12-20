package com.xunji.note.ui.editor

import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Undo
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.unit.DpSize
import android.os.Build
import com.xunji.note.util.NoteShare
import com.xunji.note.util.formatFull
import top.yukonga.miuix.kmp.icon.symbol.AlarmMuted
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import com.xunji.note.util.ReminderScheduler
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleBackground
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.xunji.note.ui.components.LocalPageBackdrop
import com.xunji.note.ui.material.LocalXunjiMaterialLevel
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.material.xunjiGlass
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.data.AppSettings
import com.xunji.note.data.Note
import com.xunji.note.data.NoteKind
import com.xunji.note.data.TodoItem
import com.xunji.note.ui.components.ConfirmButtons
import com.xunji.note.ui.components.XunjiDatePickerDialog
import com.xunji.note.ui.components.XunjiTimePickerDialog
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.EmptyHint
import com.xunji.note.ui.components.XunjiHandwriteIcon
import com.xunji.note.ui.components.SystemTextToolbarHidden
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.ToggleOrderItem
import com.xunji.note.ui.components.applyOrderSubset
import com.xunji.note.ui.components.moveWithinGroup
import com.xunji.note.ui.components.NoteImage
import com.xunji.note.ui.components.XunjiMenuRow
import com.xunji.note.ui.components.XunjiPopupMenu
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.nav.Route
import com.xunji.note.ui.noteColor
import com.xunji.note.util.formatChineseDateTime
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Cut
import top.yukonga.miuix.kmp.icon.symbol.PasteEditPoint
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Read
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Menu
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.icon.symbol.QuickNotes
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Unpin
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Remove1
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.icon.symbol.Unstar
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiDialog
import com.xunji.note.util.AudioRecorder
import com.xunji.note.util.TableAlign
import com.xunji.note.util.TableRowSpan
import com.xunji.note.util.tableMarkOffsets
import com.xunji.note.util.tableRowSpans
import com.xunji.note.util.allTableRanges
import com.xunji.note.util.defaultTable
import com.xunji.note.util.findTableAt
import com.xunji.note.util.renderTable
import com.xunji.note.util.reflowTables
import com.xunji.note.util.MAX_RECORD_MS
import com.xunji.note.ui.components.NoteAudioRow
import com.xunji.note.ui.components.DrawingBoardDialog
import com.xunji.note.ui.components.TableEditorDialog
import androidx.core.content.ContextCompat
import androidx.compose.foundation.shape.CircleShape
import com.xunji.note.ui.components.formatMs
import com.xunji.note.ui.components.XunjiBar
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiBarSurface
import com.xunji.note.ui.components.xunjiScrollTick
import com.xunji.note.ui.components.SMALL_TEXT_SETTINGS
import com.xunji.note.ui.components.hidesSmallText
import com.xunji.note.ui.components.smallHint
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import com.xunji.note.ui.components.TagChip
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import com.xunji.note.ui.components.TagEditorPanel
import androidx.compose.runtime.DisposableEffect

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    noteId: String,
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val notes by repo.notes.collectAsState()
    val folders by repo.folders.collectAsState()
    val settings by repo.settings.collectAsState()
    val note = notes.firstOrNull { it.id == noteId }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (note == null) {
        Scaffold(containerColor = Color.Transparent) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyHint("这条笔记不存在或已被删除", emoji = "🗑️")
            }
        }
        return
    }

    // 退出这条笔记时，如果它是「点 + 新建、且一个字都没写」的草稿，直接丢掉，
    // 不在列表里留一条「无标题」。写过了就正常保留（判定见 NoteRepository.discardBlankDraft）。
    DisposableEffect(noteId) {
        onDispose { repo.discardBlankDraft(noteId) }
    }

    var title by remember(noteId) { mutableStateOf(note.title) }
    // 正文存成 TextFieldValue（不是纯 String）：划词浮层要读「选区」，
    // 纯 String 里没有光标/选区，浮层就没得依据。
    // 状态本身也留着（contentValueState）：横滑选行的手势要直接改选区。
    /**
     * 表格的目标宽度（单位：一个半角字符 = 1）。
     * 必须**放在最前面** —— 下面播种正文时就要用它重排表格。
     */
    val cfgWidthDp = LocalConfiguration.current.screenWidthDp
    val tableTargetUnits = remember(cfgWidthDp, note.bodySizeIndex) {
        // 0.62 是**实测校准**值：本机默认档（17sp）下 1 个单位渲染 10.55dp = 0.62em。
        // 默认档算出 33 个单位 ≈ 348dp，与正文内容宽（349.8dp）几乎相等 ——
        // 也就是**和表格编辑器里那张一样大**（用户要求「外面的表格改成和里面的一样大」）。
        val unitDp = (17f * bodySizeOf(note.bodySizeIndex) * 0.62f).coerceAtLeast(4f)
        ((cfgWidthDp - 44f) / unitDp).toInt().coerceIn(16, 72)
    }
    /**
     * 正文状态。**播种时就把表格重排到当前宽度**：
     *
     * 表格的补宽空格是**写在正文文本里**的（插入/编辑那一刻算一次），
     * 所以老笔记里的表格还停留在当初那串空格（用户那张只有约 55% 宽）。
     * 之前我把它放在后面的 `LaunchedEffect` 里做 —— 那依赖效果的执行顺序，不可靠；
     * 改成**播种时就算好**，打开笔记一定是最新宽度。
     *
     * 重排只增删空格：单元格内容与对齐信息都不动（见 util/TableText.kt 的 reflowTables）。
     */
    val contentValueState = remember(noteId) {
        mutableStateOf(TextFieldValue(reflowTables(note.content, tableTargetUnits)))
    }
    var contentValue by contentValueState
    val content = contentValue.text
    // 正文的 TextLayoutResult：行号 ↔ 字符偏移的唯一依据，横滑选行要用
    val bodyTextLayout = remember(noteId) { mutableStateOf<TextLayoutResult?>(null) }
    val bodyFocus = remember(noteId) { FocusRequester() }
    val bodyFocused = remember(noteId) { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    var todos by remember(noteId) { mutableStateOf(note.todos) }
    var showSheet by remember { mutableStateOf(false) }
    var showFolderSheet by remember { mutableStateOf(false) }
    // 分享笔记（小米那套）单独成一层
    var showShareSheet by remember { mutableStateOf(false) }
    // 底栏上哪颗「分组」按钮正开着（插入 / 导出）—— 开着就在按钮上方弹小菜单
    var openGroup by remember { mutableStateOf<String?>(null) }
    // 标签面板
    var showTagSheet by remember { mutableStateOf(false) }
    var tagInput by remember { mutableStateOf("") }
    // 提醒时间：两步选（先日期、再时间），用应用自己风格的滚轮（系统那个是 Material 青色的，不搭）
    // 键盘是否弹出：顶栏据此显示「撤销/重做/完成」还是「分享/更多」（对齐小米笔记）
    val imeDensity = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeVisible = imeInsets.getBottom(imeDensity) > 0

    var reminderStep by remember(noteId) { mutableIntStateOf(0) }
    var reminderYear by remember(noteId) { mutableIntStateOf(0) }
    var reminderMonth by remember(noteId) { mutableIntStateOf(1) }
    var reminderDay by remember(noteId) { mutableIntStateOf(1) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var savedAt by remember { mutableStateOf(0L) }
    // 待办编辑：正在编辑的那一行（决定要不要露出右侧的 ×）、以及刚新增待聚焦的行
    var focusedTodoId by remember(noteId) { mutableStateOf<String?>(null) }
    var pendingFocusTodoId by remember(noteId) { mutableStateOf<String?>(null) }
    // 顶栏（返回 / 更多）的渐进式模糊：跟着正文滚动进度走
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)
    // 顶栏（撤销/重做/完成/分享/更多）与底栏（样式/置顶/图片）按钮的触感
    val haptics = LocalXunjiHaptics.current
    // 底部悬浮工具栏是页面内容的一部分（画在正文之后、但仍在页面内容层里面），
    // 所以它不能采「本页内容层」，否则又变成自我引用 —— 这里单独给正文录一层。
    val bodyBackdrop = rememberLayerBackdrop()
    // 正文层的重录判据探针（同 EditorScreen 的其它状态一样，只在绘制期读写）
    val bodyRecordProbe = remember { FloatArray(1) }

    // —— 划词浮层（本地那排）用到的状态 ——
    // 浮层的「格式」排是否展开
    var formatMode by remember(noteId) { mutableStateOf(false) }
    /** 格式排里的「更多」二级排是否展开（方案A）。 */
    var formatMoreMode by remember(noteId) { mutableStateOf(false) }
    // 划词按钮的连点防抖时间戳（见浮层里的说明）
    var lastBarActionAt by remember(noteId) { mutableLongStateOf(0L) }
    // —— 查找与替换 ——
    var showFind by remember(noteId) { mutableStateOf(false) }
    var findQuery by remember(noteId) { mutableStateOf("") }
    var replaceQuery by remember(noteId) { mutableStateOf("") }
    var findCursor by remember(noteId) { mutableIntStateOf(0) }
    var showReplaceRow by remember(noteId) { mutableStateOf(false) }
    /**
     * 正在编辑的表格：null = 没开。
     * `range` 是它在正文里的位置（–1 表示「还没插进正文」，即新建的那张）——
     * 完成后按这个区间替换，光标落在表格之后。
     */
    var editingTable by remember(noteId) {
        mutableStateOf<Triple<List<List<String>>, IntRange, List<TableAlign>>?>(null)
    }
    // 朗读中（图标在「朗读 / 暂停」之间切）
    var speaking by remember(noteId) { mutableStateOf(false) }
    val ttsRef = remember(noteId) { mutableStateOf<TextToSpeech?>(null) }
    // 引擎初始化状态：初始化是**异步**的，点朗读之前它可能还没好。
    // 以前这里不回话（只说「还没准备好」），下面补上明确的状态与日志。
    var ttsInitStatus by remember(noteId) { mutableIntStateOf(-1) }
    var ttsInitDone by remember(noteId) { mutableStateOf(false) }
    // 这台机器到底能不能朗读（没有引擎 / 没有中文语音包时给用户明确指引）
    // 2026-12-19 17:48 日志确诊：默认引擎=null、中文可用性=-2 → 本机没装任何 TTS 引擎，
    // 这不是应用的 bug，但得让用户知道去哪儿装。
    var ttsUnusable by remember(noteId) { mutableStateOf(false) }
    var showTtsHelp by remember(noteId) { mutableStateOf(false) }
    // 初始化回调里要拿到引擎：回调是异步的，用这个兜底持有（不依赖赋值顺序）
    val ttsHolder = remember(noteId) { arrayOfNulls<TextToSpeech>(1) }

    // 进编辑器就把语音引擎备好：第一次点「朗读」不用干等初始化
    DisposableEffect(noteId) {
        val engine = TextToSpeech(context) { status ->
            val e = ttsRef.value ?: ttsHolder[0]
            ttsInitStatus = status
            ttsInitDone = true
            if (status != TextToSpeech.SUCCESS || e == null) {
                AppLog.warn(
                    "朗读",
                    "语音引擎初始化失败：status=$status（0=成功），引擎=${if (e == null) "null" else "有"}",
                )
                return@TextToSpeech
            }
            // 进度回调：读完 / 出错都要把「朗读中」复位，否则图标会卡在暂停
            e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    AppLog.debug("朗读", "开始朗读（$utteranceId）")
                }
                override fun onDone(utteranceId: String?) {
                    scope.launch { speaking = false }
                    AppLog.debug("朗读", "朗读结束（$utteranceId）")
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    scope.launch { speaking = false }
                    AppLog.warn("朗读", "朗读出错（$utteranceId）")
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    scope.launch { speaking = false }
                    AppLog.warn("朗读", "朗读出错 code=$errorCode（$utteranceId）")
                }
            })
            // 没有任何引擎（defaultEngine == null）说明本机压根没装 TTS 服务
            if (e.defaultEngine == null) {
                ttsUnusable = true
                AppLog.warn("朗读", "本机没有任何可用的语音引擎（defaultEngine=null）")
            }
            // 先按中文设；设不上就退回系统默认语言，并把两项结果都记下来
            val zh = e.setLanguage(Locale.SIMPLIFIED_CHINESE)
            AppLog.info(
                "朗读",
                "引擎就绪：默认引擎=${e.defaultEngine}｜引擎数=${e.engines?.size ?: 0}" +
                    "｜中文可用性=$zh（2=完全可用 1=仅语言 0=仅语言区 -1=缺数据 -2=不支持）",
            )
            if (zh == TextToSpeech.LANG_MISSING_DATA || zh == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallback = e.setLanguage(Locale.getDefault())
                ttsUnusable = true
                AppLog.warn(
                    "朗读",
                    "中文语音包不可用（$zh），已退回系统默认语言（结果=$fallback）",
                )
            } else {
                ttsUnusable = false
            }
        }
        ttsHolder[0] = engine
        ttsRef.value = engine
        onDispose {
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
            ttsHolder[0] = null
            ttsRef.value = null
            speaking = false
        }
    }

    // —— 撤销 / 重做（对齐小米笔记编辑器工具栏里的「撤销 / 重做」）——
    // 以「标题+正文+清单」为一份快照，输入停顿 600ms 记一次；撤销/重做就是在这串快照里前后移动。
    val undoStack = remember(noteId) { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember(noteId) { mutableStateListOf<EditorSnapshot>() }
    var lastSnapshot by remember(noteId) { mutableStateOf(EditorSnapshot(note.title, note.content, note.todos)) }
    var applyingHistory by remember(noteId) { mutableStateOf(false) }
    val canUndo = undoStack.isNotEmpty()
    val canRedo = redoStack.isNotEmpty()

    fun applySnapshot(snapshot: EditorSnapshot) {
        applyingHistory = true
        title = snapshot.title
        contentValue = TextFieldValue(snapshot.content, TextRange(snapshot.content.length))
        todos = snapshot.todos
    }

    LaunchedEffect(noteId, title, content, todos) {
        if (applyingHistory) {
            applyingHistory = false
            return@LaunchedEffect
        }
        delay(600)
        val current = EditorSnapshot(title, content, todos)
        if (current != lastSnapshot) {
            undoStack.add(lastSnapshot)
            if (undoStack.size > 120) undoStack.removeAt(0)
            redoStack.clear()
            lastSnapshot = current
        }
    }

    LaunchedEffect(noteId, title, content, todos) {
        delay(400)
        // 先看一眼「改之前」和「现在」有没有差 —— 有差才是真改动，
        // 真改动才值得记一条历史版本（打开笔记什么都没干不该产生版本）。
        val before = repo.findNote(noteId)
        val changed = before != null &&
            (before.title != title || before.content != content || before.todos != todos)
        repo.updateNote(noteId) { it.copy(title = title, content = content, todos = todos) }
        savedAt = System.currentTimeMillis()
        if (changed) repo.maybePushRevision(noteId)
    }

    // —— 「划词浮层跟随选区」的坐标探针 ——
    // 原来直接用「正文框内部的坐标」当整页坐标，于是浮层跑到页面最顶上、
    // 压在状态栏下面还被裁掉（用户截图）。改成**统一用窗口坐标**：
    //   浮层在页 Box 里的位置 = 正文框窗口 Y + 选区在框内的 Y − 页 Box 窗口 Y
    // 这样不依赖任何 padding 假设，滚动时也能跟住。
    var fieldTopInWindow by remember(noteId) { mutableFloatStateOf(0f) }
    var pageTopInWindow by remember(noteId) { mutableFloatStateOf(0f) }
    var pageHeightPx by remember(noteId) { mutableFloatStateOf(0f) }

    // —— 手绘板 ——
    var showDrawing by remember(noteId) { mutableStateOf(false) }
    // 画完把位图写进图片附件：复用现有图片链路，备份与导出都会跟着走
    fun saveDrawing(bitmap: android.graphics.Bitmap) {
        scope.launch {
            val name = "draw-${System.currentTimeMillis()}.png"
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = java.io.ByteArrayOutputStream().use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                        out.toByteArray()
                    }
                    repo.writeImageFile(name, bytes)
                }.getOrDefault(false)
            }
            bitmap.recycle()
            if (ok) {
                repo.addImageToNote(noteId, name)
                showSnackbar("手绘已插入")
            } else {
                showSnackbar("手绘保存失败")
            }
        }
    }

    // —— 录音附件 ——
    // 录音器：MediaRecorder 封装，录到 cache 再搬进笔记附件（见 util/AudioRecorder.kt）
    val recorder = remember(noteId) { AudioRecorder(context) }
    var recording by remember(noteId) { mutableStateOf(false) }
    var recordSeconds by remember(noteId) { mutableIntStateOf(0) }

    fun startRecording() {
        val file = recorder.start()
        if (file == null) {
            showSnackbar("录音没能启动（可能是麦克风被占用）")
            return
        }
        recording = true
    }

    fun stopRecordingAndAttach() {
        if (!recording) return
        recording = false
        val seconds = recordSeconds
        val file = recorder.stop()
        if (file == null) {
            showSnackbar("录音失败")
            return
        }
        scope.launch {
            val name = withContext(Dispatchers.IO) { repo.importAudio(file) }
            file.delete()
            if (name != null) {
                repo.addAudioToNote(noteId, name)
                showSnackbar("录音已保存（${seconds}s）")
            } else {
                showSnackbar("录音保存失败")
            }
        }
    }

    // 录音权限：只在用户第一次点「录音」时才申请（不在进编辑器时打扰）
    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            showSnackbar("没有麦克风权限，录不了音")
        }
    }

    // 离开这条笔记时把录音器收干净：正在录就直接丢弃（不然麦克风一直被占着、
    // 临时文件也留在 cache 里 —— 这是扫代码时发现的真 bug）
    DisposableEffect(noteId) {
        onDispose { recorder.cancel() }
    }

    // 录音计时；同时兼「超时保险丝」：到上限自动停下并保存
    LaunchedEffect(recording) {
        recordSeconds = 0
        while (recording) {
            delay(1000)
            recordSeconds += 1
            if (recordSeconds * 1000L >= MAX_RECORD_MS) {
                stopRecordingAndAttach()
            }
        }
    }

    // —— 正文的 Markdown 渲染 ——
    // 正文仍然存纯文本（`**粗**`、`## 标题`、`- 列表`…），只是**画的时候**把标记变成样式：
    // 加粗真的变粗、`## ` 之后变大变粗、标记符号本身缩小淡化、`~~删~~` 加删除线……
    // 好处是存储格式一点没动（Markdown 导出/导入照旧），但看着像富文本。
    val markdownRendering = settings.markdownRendering

    // —— 正文里的链接 ——
    // 把正文里所有 http(s) 链接的位置算出来（正文一变就重算）：
    //  · 用来把它们画成主题色 + 下划线（照着链接的样子画，让人知道可以点）
    //  · 点中链接时直接在外部打开（不消费事件，光标定位照常工作）
    val linkRanges = remember(content) { httpLinkRanges(content) }
    // 表格渲染：把标记藏掉的偏移集合 + 画网格用的行信息（都是内容的纯函数，remember 住）
    val tableMarks = remember(content) { tableMarkOffsets(content) }
    val tableSpans = remember(content) { tableRowSpans(content) }
    // 正文里所有表格的区间：点它任意一处就进表格编辑器（对齐 memo-notes 的「点按表格卡片」）
    val tableRanges = remember(content) { allTableRanges(content) }
    /**
     * 目标宽度变了（转屏、改字号）时再重排一次。
     * 首次进入由上面的**播种**负责，所以这里只要「变了才做」。
     */
    LaunchedEffect(noteId, tableTargetUnits) {
        if (tableTargetUnits <= 0) return@LaunchedEffect
        val reflowed = reflowTables(content, tableTargetUnits)
        if (reflowed != content) {
            contentValue = TextFieldValue(reflowed, TextRange(0))
            AppLog.debug("表格", "宽度变化后重排正文表格（目标 $tableTargetUnits 单位）")
        }
    }

    /** 点正文某处：落在表格里就开编辑器。返回是否命中。 */
    fun openTableAt(offset: Int): Boolean {
        val t = findTableAt(content, offset) ?: return false
        editingTable = Triple(t.cells, t.start until t.end, t.aligns)
        return true
    }
    fun openLink(url: String) {
        val ok = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
        if (!ok) showSnackbar("这台机器上没有能打开链接的应用")
        AppLog.info("编辑器", if (ok) "打开链接 $url" else "打开链接失败 $url")
    }

    // —— 查找与替换 ——
    // 匹配表放在这里算：正文参数在下面（BasicTextField）要用它做高亮，
    // 所以必须先于那些使用点声明；内容或关键词一变就重算，不在每帧算。
    val findMatches = remember(content, findQuery) {
        if (findQuery.isEmpty()) emptyList() else {
            val out = mutableListOf<IntRange>()
            var from = content.indexOf(findQuery)
            while (from >= 0) {
                out.add(from until (from + findQuery.length))
                val next = from + findQuery.length
                if (next <= from) break
                from = content.indexOf(findQuery, next)
            }
            out
        }
    }

    // 提醒要用通知，Android 13+ 需要先申请通知权限
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // —— 拍照插入 ——
    // 用系统相机（Intent 委派，不需要 CAMERA 权限）：先建一个临时文件，
    // 通过 FileProvider 给它一个 content:// 地址交给相机；拍完把文件导进笔记附件。
    val cameraFile = remember(noteId) { mutableStateOf<java.io.File?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = cameraFile.value
        cameraFile.value = null
        if (!ok || file == null || !file.exists()) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    file.inputStream().use { input -> repo.importImage(input, "jpg") }
                }.getOrNull()
            }
            file.delete()
            if (name != null) {
                repo.addImageToNote(noteId, name)
                showSnackbar("已拍下并插入")
            } else {
                showSnackbar("照片导入失败")
            }
        }
    }

    fun launchCamera() {
        val dir = java.io.File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }
        val file = java.io.File(dir, "photo-${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
        }.getOrNull()
        if (uri == null) {
            showSnackbar("无法准备拍照临时文件")
            return
        }
        cameraFile.value = file
        takePicture.launch(uri)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            repo.importImage(input, context.contentResolver.getType(uri))
                        }
                    }.getOrNull()
                }
                if (name != null) {
                    repo.addImageToNote(noteId, name)
                    showSnackbar("已添加图片")
                } else {
                    showSnackbar("图片导入失败")
                }
            }
        }
    }

    /**
     * 切换浮层面板 —— **同一时刻只允许一个开着**。
     *
     * 为什么要有这个统一入口：原来各处都是「先关 A 再开 B」（两句赋值），
     * 两个标志位在同一帧翻转、关闭动画还没走完 B 就升起来了，
     * 录屏里就出现过「笔记操作」与「底栏按钮」两层同框、底部互相压着。
     * 全部走这里之后，「第二个漏关的」这种状态就不可能存在。
     *
     * 注：「底栏按钮」「笔记操作项」两个配置面板 2026-12-20 已挪到
     * 「设置 → 外观与主题」里，所以这里不再有对应的标志位。
     */
    // ══════════════════════════════════════════════════════════
    //  「样式」面板里那几组动作（段落样式 / 字符格式 / 列表与缩进）
    //
    //  ⚠️ 为什么必须放在这一层：编辑器浮层那套同名助手（wrapSelection 等）是在
    //    **更里层的作用域**里声明的，Kotlin 的局部函数只在自己的块内可见 ——
    //    「样式」底部弹层在这个作用域里根本看不到它们。
    //    这里直接从 contentValue 取值，**逻辑与浮层那份保持一致**（改动时两处都要动）。
    // ══════════════════════════════════════════════════════════

    /** 当前选区（已夹进正文长度）。 */
    fun panelRange(): Pair<Int, Int> {
        val t = contentValue.text
        return contentValue.selection.min.coerceIn(0, t.length) to
            contentValue.selection.max.coerceIn(0, t.length)
    }

    /** 把「选区所在的那几行」交出来（含起止下标），供逐行处理。 */
    fun panelLineBlock(): Triple<String, Int, Int> {
        val t = contentValue.text
        val (a0, b0) = panelRange()
        var a = a0
        while (a > 0 && t[a - 1] != '\n') a--
        var b = b0
        while (b < t.length && t[b] != '\n') b++
        return Triple(t.substring(a, b), a, b)
    }

    /** 行内包一层标记；再点一次同样的标记就取消（**粗** → 粗）。 */
    fun panelWrapMark(mark: String) {
        val t = contentValue.text
        val (a, b) = panelRange()
        val sel = t.substring(a, b)
        val removing = sel.length >= mark.length * 2 && sel.startsWith(mark) && sel.endsWith(mark)
        val wrapped = if (removing) sel.substring(mark.length, sel.length - mark.length) else mark + sel + mark
        val next = t.substring(0, a) + wrapped + t.substring(b)
        contentValue = TextFieldValue(next, TextRange(a, (a + wrapped.length).coerceIn(0, next.length)))
    }

    /** 给选中的每一行加行首前缀；整块都已带前缀时则去掉（开关式）。 */
    fun panelPrefixLines(prefix: String) {
        val (block, a, b) = panelLineBlock()
        val lines = block.split('\n')
        val all = lines.isNotEmpty() && lines.all { it.startsWith(prefix) }
        val out = if (all) {
            lines.joinToString("\n") { it.removePrefix(prefix) }
        } else {
            lines.joinToString("\n") { if (it.startsWith(prefix)) it else prefix + it }
        }
        val t = contentValue.text
        val next = t.substring(0, a) + out + t.substring(b)
        contentValue = TextFieldValue(next, TextRange(a, (a + out.length).coerceIn(0, next.length)))
    }

    /** 有序列表：按行号写 1. 2. 3.（比每行都写 1. 好看，导出也是真 <ol>）。 */
    fun panelOrderedList() {
        val (block, a, b) = panelLineBlock()
        val lines = block.split('\n')
        val re = Regex("^\\d+[.、] ")
        val all = lines.isNotEmpty() && lines.all { re.containsMatchIn(it) }
        val out = if (all) {
            lines.joinToString("\n") { it.replaceFirst(re, "") }
        } else {
            lines.toList().mapIndexed { i, line -> "${i + 1}. " + line.replaceFirst(re, "") }.joinToString("\n")
        }
        val t = contentValue.text
        val next = t.substring(0, a) + out + t.substring(b)
        contentValue = TextFieldValue(next, TextRange(a, (a + out.length).coerceIn(0, next.length)))
    }

    /** 缩进 / 减少缩进：行首两格（Markdown 里也正好是「嵌套」的意思）。 */
    fun panelIndent(out: Boolean) {
        val (block, a, b) = panelLineBlock()
        val lines = block.split('\n')
        val out2 = lines.joinToString("\n") { line ->
            if (line.isBlank()) line
            else if (out) line.removePrefix("  ")
            else "  " + line
        }
        val t = contentValue.text
        val next = t.substring(0, a) + out2 + t.substring(b)
        contentValue = TextFieldValue(next, TextRange(a, (a + out2.length).coerceIn(0, next.length)))
    }

    /**
     * 段落样式（对照 memo-notes 的 5 档：正文 / 标题 / 小标题 / 副标题 / 等宽）。
     *
     * 全部映射到**标准 Markdown**，导出 HTML / PDF / Markdown 依旧正确：
     *   0 正文   → 无标记
     *   1 标题   → `# `
     *   2 小标题 → `## `
     *   3 副标题 → `### `
     *   4 等宽   → 包一层 ``` 围栏（代码块；导出是 <pre><code>）
     * 作用范围 = 光标所在的整行（选了多行就整块）。
     */
    fun setParagraphStyle(level: Int) {
        val (block, a, b) = panelLineBlock()
        val lines = block.split('\n')
        val out = if (level == 4) {
            // 等宽：包围栏；已经是围栏就脱掉（再点一次 = 取消）
            val fenced = lines.firstOrNull()?.trimStart()?.startsWith("```") == true
            val inner = if (fenced) lines.drop(1).dropLast(1) else lines
            if (fenced) inner.joinToString("\n")
            else (listOf("```") + inner + listOf("```")).joinToString("\n")
        } else {
            lines.joinToString("\n") { line ->
                val body = line.trimStart('#').trimStart(' ')
                when {
                    body.isBlank() -> line
                    level == 0 -> body
                    else -> "#".repeat(level) + " " + body
                }
            }
        }
        val t = contentValue.text
        val next = t.substring(0, a) + out + t.substring(b)
        contentValue = TextFieldValue(next, TextRange(a, (a + out.length).coerceIn(0, next.length)))
    }

    /** 当前光标所在段的段落样式档位（给「样式」面板高亮用）。 */
    fun currentParagraphStyle(): Int {
        val (block, _, _) = panelLineBlock()
        val line = block.split('\n').firstOrNull().orEmpty()
        if (line.trimStart().startsWith("```")) return 4
        val h = line.takeWhile { it == '#' }.length
        return when (h) {
            1 -> 1
            2 -> 2
            in 3..6 -> 3
            else -> 0
        }
    }

    /**
     * 把表格编辑结果写回正文。
     *
     * [range] 为空区间（first == last）时表示「还没插进正文」→ 在这里插入；
     * 否则替换掉原来那段（原来没有 `|---|` 分隔行的话会被补上，不然 Markdown 不成表）。
     */
    fun applyTableEdit(
        range: IntRange,
        cells: List<List<String>>,
        aligns: List<TableAlign> = emptyList(),
    ) {
        if (cells.isEmpty()) return
        val text = renderTable(cells, aligns, targetUnits = tableTargetUnits)
        val from = range.first.coerceIn(0, content.length)
        val to = (range.last + 1).coerceIn(from, content.length)
        val needNl = from > 0 && content.getOrNull(from - 1) != '\n'
        val prefix = if (needNl) "\n" else ""
        val next = content.substring(0, from) + prefix + text + content.substring(to)
        // 光标落在**表格最后一行末尾**（不是表格后面那行）：
        // 这样「插入表格 → 完成」之后，光标仍在表内 —— 那颗按钮会显示「编辑表格」，
        // 立刻再点就能继续改（落在下一空行的话，同一颗按钮会显示成「插入表格」，很割裂）。
        val caret = (from + prefix.length + text.length - 1).coerceIn(from, next.length)
        contentValue = TextFieldValue(next, TextRange(caret))
    }

    fun openSheet(which: String?) {
        showSheet = which == "menu"
        showFolderSheet = which == "folder"
        showTagSheet = which == "tag"
        showStyleSheet = which == "style"
    }

    // 打开任一浮层面板时，把正文的选区收起来。
    // 为什么：选中文字后系统会在选区两端画「文字选择手柄」（顶平底尖的水滴，一左一右），
    // 它是画在覆盖层上的 —— 面板弹起来时那对手柄会浮在面板上方（用户截图里那两个蓝水滴）。
    // 面板里的操作都不吃选区，所以收起它没有副作用。
    val anySheetOpen = showSheet || showFolderSheet || showTagSheet || showStyleSheet
    LaunchedEffect(anySheetOpen) {
        if (anySheetOpen) {
            // ① 收起选区：选中文字时系统会在选区两端画**选择手柄**（两个蓝水滴），
            //    面板是玻璃材质 → 会透出来。收成光标后那两个就没了。
            val v = contentValueState.value
            if (!v.selection.collapsed) {
                contentValueState.value = v.copy(selection = TextRange(v.selection.max))
            }
            // ② 还必须**把焦点也撤掉**：输入框只要有焦点，即使选区收成了光标，
            //    系统照样会画一个**光标手柄**（一个蓝水滴）—— 上一版只做①，
            //    用户看到「少了一个但还剩一个」就是这个原因。
            runCatching { bodyFocus.freeFocus() }
        }
    }

    val customFonts by repo.fonts.collectAsState()
    val bodyFontFamily = rememberNoteFontFamily(
        fontIndex = note.fontIndex,
        customFonts = customFonts,
        fontFile = { name -> repo.fontFile(name) },
    )
    // 编辑器整页底色：
    //  · 没选颜色的笔记 → 用「主页非卡片那种」页面底色（浅 #F2F2F5 / 深 #121216），
    //    别再用纯白 —— 白得跟卡片一样，整页像一张纸；
    //  · 选了颜色的笔记 → 仍然用它自己的颜色（那是用户特意挑的）。
    val pageBackground = if (note.colorIndex <= 0) {
        MiuixTheme.colorScheme.background
    } else {
        noteColor(note.colorIndex)
    }
    val placeholderColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f)
    val bodyStyle = noteBodyTextStyle(note, bodyFontFamily).copy(color = MiuixTheme.colorScheme.onBackground)
    val metaText = buildString {
        append(formatChineseDateTime(note.createdAt))
        append(" ｜ ")
        if (note.kind == NoteKind.Todo) append("${todos.size} 项") else append("${content.length}字")
    }

    // ══════════════════════════════════════════════════════════
    //  操作项：标题 / 小字 / 图标 / 「已生效」高亮 / 真正干活
    //
    //  这是**唯一**一份实现 —— 「笔记操作」面板和编辑器底栏都调它。
    //  放在这里是因为下面两处渲染都要用（Kotlin 局部函数得先声明后使用）。
    //  id 名单见文件末尾的 editorActionIds。
    // ══════════════════════════════════════════════════════════

    /** 有的标题随当前状态变（收藏 / 删除 / 转换 / 移动都会变）。 */
    fun actionLabel(id: String): String = when (id) {
        "star" -> if (note.starred) "取消收藏" else "加入收藏"
        "table" -> if (findTableAt(content, contentValue.selection.max) != null) "编辑表格" else "插入表格"
        "draw" -> "手绘涂鸦"
        "record" -> "录音"
        "camera" -> "拍照插入图片"
        "find" -> "查找与替换"
        "history" -> "版本历史"
        "pdf" -> "导出为 PDF"
        "html" -> "导出为 HTML"
        "duplicate" -> "复制笔记"
        "delete" -> if (settings.useTrash) "移到回收站" else "删除笔记"
        "todo" -> if (note.kind == NoteKind.Todo) "转为文本笔记" else "转待办清单"
        "reminder" -> "设置提醒"
        "calendar" -> "添加到日历"
        "unreminder" -> "取消提醒"
        "folder" -> repo.folderName(note.folderId)
            ?.let { "移动到（当前：$it）" } ?: "移动到"
        "tag" -> "标签"
        "style" -> "样式"
        "pin" -> if (note.pinned) "取消置顶" else "置顶"
        "image" -> "图片"
        else -> id
    }

    /** 第二行小字；没有就不摆（空串也当没有）。 */
    fun actionSummary(id: String): String? = when (id) {
        "record" -> if (note.audios.isEmpty()) null else "已有 ${note.audios.size} 段录音"
        "history" -> "共 ${repo.revisionCount(noteId)} 个版本"
        "tag" -> note.tags.take(4).joinToString("  ") { "#$it" }.ifBlank { null }
        else -> null
    }

    fun actionIcon(id: String): ImageVector = when (id) {
        "star" -> (if (note.starred) MiuixIcons.Symbol.Unstar else MiuixIcons.Symbol.Starred)
            .toImageVector()
        "table" -> MiuixIcons.Symbol.ListView.toImageVector()
        "draw" -> XunjiHandwriteIcon
        "record" -> MiuixIcons.Symbol.Mic.toImageVector()
        "camera" -> MiuixIcons.Symbol.Photos.toImageVector()
        "find" -> MiuixIcons.Symbol.Search.toImageVector()
        "history" -> MiuixIcons.Symbol.Undo.toImageVector()
        "pdf", "html" -> MiuixIcons.Symbol.Download.toImageVector()
        "duplicate" -> MiuixIcons.Symbol.Copy.toImageVector()
        "delete" -> MiuixIcons.Symbol.Delete.toImageVector()
        "todo" -> (if (note.kind == NoteKind.Todo) MiuixIcons.Symbol.Notes else MiuixIcons.Symbol.Tasks)
            .toImageVector()
        "reminder" -> MiuixIcons.Symbol.Alarm.toImageVector()
        "calendar" -> MiuixIcons.Symbol.Schedule.toImageVector()
        "unreminder" -> MiuixIcons.Symbol.AlarmMuted.toImageVector()
        "folder" -> MiuixIcons.Symbol.Folder.toImageVector()
        "tag" -> MiuixIcons.Symbol.Bookmark.toImageVector()
        "style" -> MiuixIcons.Symbol.EditSubtitle.toImageVector()
        "pin" -> (if (note.pinned) MiuixIcons.Symbol.Unpin else MiuixIcons.Symbol.Pin)
            .toImageVector()
        "image" -> MiuixIcons.Symbol.Photos.toImageVector()
        else -> MiuixIcons.Symbol.More.toImageVector()
    }

    /** 处于「已生效」状态的用主题色点一下（和底栏那几颗同一套观感）。 */
    fun actionActive(id: String): Boolean = when (id) {
        "star" -> note.starred
        "pin" -> note.pinned
        "tag" -> note.tags.isNotEmpty()
        "reminder" -> note.reminderAt > 0
        "record" -> recording
        else -> false
    }

    /** 干活。面板点一下、底栏点一下，走的都是这里。 */
    fun runAction(id: String) {
        when (id) {
            "star" -> {
                haptics.toggle(!note.starred)
                repo.setStarred(noteId, !note.starred)
            }

            // 表格：光标在表里 → 编辑它；不在表里 → 新建一张（都进全屏表格编辑器）。
            // 编辑结果写回正文的 Markdown，所以导出 HTML / 查找替换 / 备份全都不受影响。
            "table" -> {
                val at = contentValue.selection.max.coerceIn(0, content.length)
                val existing = findTableAt(content, at)
                if (existing != null) {
                    editingTable = Triple(existing.cells, existing.start until existing.end, existing.aligns)
                } else {
                    // 需要换行的话先补一个（别把表格塞进上一行文字里）
                    val needNl = at > 0 && content.getOrNull(at - 1) != '\n'
                    val anchor = if (needNl) at + 1 else at
                    editingTable = Triple(defaultTable(), anchor until anchor, emptyList())
                }
            }

            "draw" -> showDrawing = true

            // 录音权限按需申请：授权了就直接录，没授权就弹系统申请框
            "record" -> {
                if (ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.RECORD_AUDIO,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    startRecording()
                } else {
                    recordPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }
            }

            "camera" -> launchCamera()

            "find" -> {
                // 录音中底部已经被录音条占着了，再开查找会两条叠一起
                if (recording) {
                    showSnackbar("正在录音，先停止再查找")
                    return
                }
                findQuery = ""
                replaceQuery = ""
                findCursor = 0
                showFind = true
            }

            "history" -> nav.push(Route.NoteHistory(noteId))

            "pdf" -> {
                val name = NoteShare.exportPdf(
                    context = context,
                    title = title,
                    content = content,
                    todos = todos,
                    isTodo = note.kind == NoteKind.Todo,
                )
                // 导出完顺口报一下存到了哪，省得用户去翻文件夹找
                showSnackbar(
                    if (name != null) "已导出到 Download/xunji-pdf/$name" else "导出失败",
                )
            }

            "html" -> {
                val name = NoteShare.exportHtml(
                    context = context,
                    title = title,
                    content = content,
                    todos = todos,
                    tags = note.tags,
                    isTodo = note.kind == NoteKind.Todo,
                    imageCount = note.images.size,
                )
                showSnackbar(
                    if (name != null) "已导出到 Download/xunji-html/$name" else "导出失败",
                )
            }

            "duplicate" -> {
                val newId = repo.duplicate(noteId)
                if (newId != null) {
                    showSnackbar("已创建副本")
                    nav.push(Route.Editor(newId))
                }
            }

            "delete" -> {
                repo.deleteNote(noteId)
                showSnackbar(if (settings.useTrash) "已移到回收站" else "已删除")
                nav.pop()
            }

            // 正文按行与待办项互转（对齐小米的「创建待办」）
            "todo" -> {
                if (note.kind == NoteKind.Todo) {
                    val joined = todos.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
                    contentValue = TextFieldValue(joined, TextRange(joined.length))
                    todos = emptyList()
                    repo.updateNote(noteId) {
                        it.copy(kind = NoteKind.Text, content = joined, todos = emptyList())
                    }
                    showSnackbar("已转为文本笔记")
                } else {
                    val lines = content.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val newTodos = if (lines.isEmpty()) {
                        if (todos.isEmpty()) {
                            listOf(TodoItem(id = java.util.UUID.randomUUID().toString()))
                        } else {
                            todos
                        }
                    } else {
                        lines.map { TodoItem(id = java.util.UUID.randomUUID().toString(), text = it) }
                    }
                    todos = newTodos
                    contentValue = TextFieldValue("")
                    repo.updateNote(noteId) {
                        it.copy(kind = NoteKind.Todo, todos = newTodos, content = "")
                    }
                    showSnackbar("已转为待办清单")
                }
            }

            "reminder" -> {
                ensureNotifPermission()
                // 默认给「一小时后」（已有未过期的提醒就沿用）
                val base = if (note.reminderAt > System.currentTimeMillis()) {
                    note.reminderAt
                } else {
                    System.currentTimeMillis() + 60 * 60 * 1000L
                }
                val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
                reminderYear = c.get(java.util.Calendar.YEAR)
                reminderMonth = c.get(java.util.Calendar.MONTH) + 1
                reminderDay = c.get(java.util.Calendar.DAY_OF_MONTH)
                reminderStep = 1
            }

            "unreminder" -> {
                repo.setReminder(noteId, 0L)
                ReminderScheduler.cancel(context, noteId)
                showSnackbar("已取消提醒")
            }

            // 添加到日历：交给系统日历的「新建日程」界面（ACTION_INSERT，不需要日历权限）。
            // 带上标题 / 正文摘要 / 起始时间（有提醒就用提醒时间，否则明天此刻、一小时时长）。
            "calendar" -> {
                val start = if (note.reminderAt > System.currentTimeMillis()) {
                    note.reminderAt
                } else {
                    System.currentTimeMillis() + 24 * 60 * 60 * 1000L
                }
                val body = buildString {
                    val t2 = title.ifBlank { "未命名笔记" }
                    append(t2).append("\n\n")
                    append(content.take(2000))
                }
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    setData(android.provider.CalendarContract.Events.CONTENT_URI)
                    putExtra(android.provider.CalendarContract.Events.TITLE, title.ifBlank { "未命名笔记" })
                    putExtra(android.provider.CalendarContract.Events.DESCRIPTION, body)
                    putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                    putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, start + 60 * 60 * 1000L)
                }
                val ok = runCatching { context.startActivity(intent) }.isSuccess
                AppLog.info("笔记", if (ok) "已打开系统日历新建日程" else "打开系统日历失败")
                showSnackbar(if (ok) "已在日历里创建日程" else "这台手机没有可用的日历应用")
            }

            "folder" -> openSheet("folder")

            "tag" -> {
                tagInput = ""
                openSheet("tag")
            }

            "style" -> openSheet("style")

            "pin" -> {
                haptics.toggle(!note.pinned)
                repo.setPinned(noteId, !note.pinned)
                showSnackbar(if (note.pinned) "已取消置顶" else "已置顶")
            }

            "image" -> pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }



    XunjiPage(
        recordProgress = { xunjiScrollTick(scrollState) },
        // 打字不会滚动，但顶栏糊带里的内容会变 —— 用「标题/正文/清单」的长度当信号
        extraRecordSignal = {
            title.length * 1_000f + content.length * 10f + todos.size * 1_000_000f
        },
        // 铺**不透明**底色（而不是 Transparent）：
        // 状态栏区域要有实体底色才叫沉浸 —— 实测传 Transparent 时那里是一条灰带。
        // 底色用编辑器自己的页面色（没选颜色时＝页面底色，选了颜色时＝那个颜色）。
        containerColor = pageBackground,
    ) { padding ->
        // 笔记底色铺满整个页面（含状态栏区域与屏幕底部，四周不留灰边）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                // 记录页 Box 在窗口里的位置与高度：给「跟随选区」换算浮层落点用
                .onGloballyPositioned { coords ->
                    pageTopInWindow = coords.localToWindow(Offset.Zero).y
                    pageHeightPx = coords.size.height.toFloat()
                },
        ) {
            // 正文单独录一层：工具栏采样它（工具栏在这层之外，不会采到自己）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // 只在「滚动或内容长度变了」时重录：打字时该重录，静止时不重录（省 GPU）
                    .layerBackdrop(
                        bodyBackdrop,
                        mustRecord = {
                            val signal = xunjiScrollTick(scrollState) +
                                title.length * 1_000f + content.length * 10f
                            if (signal != bodyRecordProbe[0]) {
                                bodyRecordProbe[0] = signal
                                true
                            } else {
                                false
                            }
                        },
                    ),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    // 顶部让开状态栏 + 悬浮返回栏；左右是书写留白
                    .padding(
                        start = 22.dp,
                        end = 22.dp,
                        top = padding.calculateTopPadding() + if (showFind && !recording) {
                            // 查找条占着顶栏：让位从 56dp 提到它实际的高度
                            // （收起时约 68dp；展开「替换」那行会高出一截）
                            if (showReplaceRow) 116.dp else 68.dp
                        } else {
                            // 平时：状态栏 + 悬浮返回栏（56dp）
                            56.dp
                        },
                    ),
            ) {

                Box(modifier = Modifier.fillMaxWidth()) {
                Column {
                // —— 标题 ——
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box {
                            inner()
                            if (title.isEmpty()) {
                                Text(
                                    text = "未命名笔记",
                                    style = TextStyle(
                                        fontSize = 30.sp,
                                        lineHeight = 38.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = placeholderColor,
                                    ),
                                )
                            }
                        }
                    },
                )

                Spacer(Modifier.height(8.dp))

                // —— 时间 ｜ 字数 ——
                // 「时间 ｜ 字数」是页面里的说明小字，归第 0 处（和设置页那些同一类）
                if (!settings.hidesSmallText(SMALL_TEXT_SETTINGS)) {
                    Text(
                        text = metaText,
                        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 14.sp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                Spacer(Modifier.height(if (note.kind == NoteKind.Todo) 14.dp else 22.dp))

                if (note.kind == NoteKind.Todo) {
                    // 照小米笔记的待办行：固定宽度的勾选框列 + 无边框纯文本，行里不摆删除按钮。
                    // 删除入口只在「正在编辑的那一行」右侧出现一个 ×，默认界面保持干净。
                    todos.forEach { item ->
                        val rowFocus = remember(item.id) { FocusRequester() }
                        TodoRow(
                            item = item,
                            bodyStyle = bodyStyle,
                            placeholderColor = placeholderColor,
                            focused = focusedTodoId == item.id,
                            requestFocus = pendingFocusTodoId == item.id,
                            focusRequester = rowFocus,
                            onFocusChanged = { hasFocus ->
                                if (hasFocus) {
                                    focusedTodoId = item.id
                                } else if (focusedTodoId == item.id) {
                                    focusedTodoId = null
                                }
                            },
                            onFocusHandled = {
                                if (pendingFocusTodoId == item.id) pendingFocusTodoId = null
                            },
                            onToggle = { done ->
                                todos = todos.map { if (it.id == item.id) it.copy(done = done) else it }
                            },
                            onTextChange = { text ->
                                todos = todos.map { if (it.id == item.id) it.copy(text = text) else it }
                            },
                            onDelete = {
                                todos = todos.filterNot { it.id == item.id }
                                if (focusedTodoId == item.id) focusedTodoId = null
                            },
                        )
                    }

                    // 添加清单项：与待办文本左对齐（勾选框列宽 22 + 间距 12）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val newItem = TodoItem(id = java.util.UUID.randomUUID().toString())
                                todos = todos + newItem
                                pendingFocusTodoId = newItem.id
                            }
                            .padding(top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 「+」对齐勾选框那一列，文字对齐待办文本（都是 22 + 12 的栅格）
                        Box(
                            modifier = Modifier.size(22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                                contentDescription = "添加清单项",
                                modifier = Modifier.size(17.dp),
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "添加清单项",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                } else {

                    // —— 正文（跟随该笔记的样式设置） ——
                    // 有选区时屏蔽系统自带的文字选择浮条（剪切/复制/粘贴/全选/朗读）——
                    // 寻记自己的划词浮层已经浮上来了，系统那条再冒出来会挡正文（用户反馈）。
                    // 只有光标（没选中）时不屏蔽 —— 那种情况我们那排不出现，得留着系统的「粘贴」。
                    // （这里就地读选区，不用外层的 hasSelection —— 那个变量在这个作用域里还看不到）
                    // 传的是 lambda：屏蔽与否在「浮条要弹出来的那一刻」才判读，
                    // 因为 BasicTextField 会把 toolbar 实例缓存住，换实例来不及（见组件里的说明）。
                    SystemTextToolbarHidden(blocked = { !contentValueState.value.selection.collapsed }) {
                        BasicTextField(
                            value = contentValue,
                            onValueChange = { contentValue = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 300.dp)
                                // 横滑选行：在一行文字上左右滑动 → 整行被选中（继续上下拖 → 逐行扩展），
                                // 选区一出来，底下的划词浮层就自动浮上来（和一加笔记同一个交互）。
                                .then(
                                    // 档位在「笔记与提醒 → 笔记编辑器」里：关 / 一行 / 整段
                                    if (settings.swipeLineSelectMode > 0) {
                                        Modifier.xunjiSwipeLineSelect(
                                            textState = contentValueState,
                                            layoutState = bodyTextLayout,
                                            // 2 = 整段（选中到空行为止），1 = 只选一行
                                            wholeParagraph = settings.swipeLineSelectMode == 2,
                                            onBegin = {
                                                haptics.dragStart()
                                                if (!bodyFocused.value) {
                                                    // 没焦点时 Compose 不画选区高亮，所以要先要焦点；
                                                    // 但这是「选行」不是「打字」，弹键盘很吵 —— 随后把它收回去。
                                                    bodyFocus.requestFocus()
                                                    scope.launch {
                                                        delay(80)
                                                        keyboard?.hide()
                                                    }
                                                }
                                                // 降噪：这个手势一次会话能触发几十次，以前用 INFO 会把
                                                // 真正有用的记录挤出去（上次日志 1/8 行都是它）。改成 DEBUG。
                                                AppLog.debug("划词", "横滑选行")
                                            },
                                            onLineStep = { haptics.step() },
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                // 点正文里的链接 → 外部打开。刻意**不消费**事件：
                                // 光标定位、长按选词、横滑选行都照常，我们只额外看一眼点的是不是链接。
                                .pointerInput(linkRanges to tableRanges) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var moved = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            if ((change.position - down.position).getDistance() >
                                                viewConfiguration.touchSlop
                                            ) {
                                                moved = true
                                            }
                                        }
                                        // 只有原地一下才算点击（拖动、选词都不算）
                                        if (!moved) {
                                            val layout = bodyTextLayout.value
                                            if (layout != null) {
                                                val offset = layout.getOffsetForPosition(down.position)
                                                // 表格优先：点表格任意处 → 进表格编辑器；
                                                // 不在表里才看是不是链接（表格里点链接的诉求很低，
                                                // 而「点表格进编辑器」是明确要的交互）
                                                if (!openTableAt(offset)) {
                                                    linkRanges.firstOrNull { offset in it }?.let { range ->
                                                        openLink(content.substring(range.first, range.last + 1))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                .focusRequester(bodyFocus)
                                .onFocusChanged { bodyFocused.value = it.isFocused }
                                // 正文框在窗口里的位置：滚动时会重新回调，所以永远是最新的
                                .onGloballyPositioned { coords ->
                                    fieldTopInWindow = coords.localToWindow(Offset.Zero).y
                                },
                            // onTextLayout 是 BasicTextField 的参数，不是 Modifier 的扩展
                            onTextLayout = { bodyTextLayout.value = it },
                            // 三层样式叠一起（都只改「怎么画」，不改文本、不动选区偏移）：
                            //  1) Markdown 标记（可关）  2) 正文链接（主题色 + 下划线）  3) 查找命中底色
                            visualTransformation = if (
                                markdownRendering ||
                                linkRanges.isNotEmpty() ||
                                (showFind && findQuery.isNotEmpty())
                            ) {
                                MatchHighlightTransformation(
                                    ranges = if (showFind) findMatches else emptyList(),
                                    activeIndex = findCursor,
                                    normalColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.20f),
                                    activeColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    linkRanges = linkRanges,
                                    linkColor = MiuixTheme.colorScheme.primary,
                                    tableMarks = tableMarks,
                                    markdown = markdownRendering,
                                    markerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    quoteColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    dimColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                                    baseFontSizeSp = bodyStyle.fontSize.value,
                                )
                            } else {
                                VisualTransformation.None
                            },
                            textStyle = bodyStyle,
                            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                Box {
                                    // 表格网格（画在文字**下面**）：
                                    // 颜色必须在组合期取好 —— Canvas 的 lambda 是绘制作用域，读不了 CompositionLocal。
                                    if (tableSpans.isNotEmpty()) {
                                        val gridLine = MiuixTheme.colorScheme.outline.copy(alpha = 0.75f)
                                        val gridHead = MiuixTheme.colorScheme.surfaceContainerHigh
                                        val stroke = with(LocalDensity.current) { 1.dp.toPx() }
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            drawTableGrid(
                                                blocks = tableSpans,
                                                layout = bodyTextLayout.value,
                                                headerFill = gridHead,
                                                lineColor = gridLine,
                                                strokePx = stroke,
                                            )
                                        }
                                    }
                                    inner()
                                    if (content.isEmpty()) {
                                        Text(
                                            text = "开始书写",
                                            style = bodyStyle.copy(color = placeholderColor),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }

                // —— 录音附件 ——
                if (note.audios.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        note.audios.forEach { name ->
                            NoteAudioRow(
                                file = repo.audioFile(name),
                                onDelete = {
                                    repo.removeAudioFromNote(noteId, name)
                                    showSnackbar("已删除录音")
                                },
                            )
                        }
                    }
                }

                // —— 已插入的图片 ——
                if (note.images.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    note.images.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { name ->
                                NoteImage(
                                    file = repo.imageFile(name),
                                    modifier = Modifier.weight(1f).aspectRatio(1f),
                                    onClick = { previewImage = name },
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                }
                }

                // 给底部悬浮工具栏 + 键盘留出空间
                Spacer(Modifier.height(150.dp))
            }
            }

            // —— 底部悬浮工具栏：可按「右上角 更多 → 底栏按钮」隐藏 / 排序 ——
            // imePadding 让它在键盘弹出时浮在键盘上面
            // 兜底：万一设置的隐藏项把底栏清空了，回落到默认那排，不要让悬浮底栏凭空消失
            // —— 划词浮层：选中文字后贴底浮起来的那排（对齐一加笔记的用法） ——
            // 位置和底部工具栏同一处：键盘收起时贴屏幕底部，键盘弹出时浮在键盘上方；
            // 选中期间它顶掉底部工具栏，选完（点一下空白收起选区）工具栏再回来。
            val editingText = contentValue.text
            val rawSelection = contentValue.selection
            val selStart = rawSelection.min.coerceIn(0, editingText.length)
            val selEnd = rawSelection.max.coerceIn(0, editingText.length)
            val selectedText = editingText.substring(selStart, selEnd)
            val hasSelection = selEnd > selStart
            // 选区一没就退出「格式」排，免得下次选中还停在上一次的状态
            LaunchedEffect(hasSelection) {
                if (!hasSelection) {
                    formatMode = false
                    formatMoreMode = false
                }
            }

            fun replaceSelectionAt(start: Int, end: Int, replacement: String) {
                contentValue = TextFieldValue(
                    editingText.substring(0, start) + replacement + editingText.substring(end),
                    TextRange(start, start + replacement.length),
                )
            }
            // 行内包裹：再点一次同样的格式就取消（**粗** → 粗）
            fun wrapSelection(mark: String) {
                val removing = selectedText.length >= mark.length * 2 &&
                    selectedText.startsWith(mark) &&
                    selectedText.endsWith(mark)
                val wrapped = if (removing) {
                    selectedText.substring(mark.length, selectedText.length - mark.length)
                } else {
                    mark + selectedText + mark
                }
                contentValue = TextFieldValue(
                    editingText.substring(0, selStart) + wrapped + editingText.substring(selEnd),
                    TextRange(selStart, selStart + wrapped.length),
                )
                // 使用内容检测：把「改之前 → 改之后」原样记下来，
                // 生效没生效、有没有误伤别的地方，看日志一眼就能定。
                AppLog.info(
                    "划词",
                    "行内格式 ${markName(mark)} ${if (removing) "取消" else "加上"}" +
                        "｜选区 $selStart..$selEnd｜「${brief(selectedText)}」→「${brief(wrapped)}」",
                )
            }
            // 整行格式：把选区覆盖到的每一行整体加/去前缀
            fun prefixSelectionLines(prefix: String) {
                var start = selStart
                while (start > 0 && editingText[start - 1] != '\n') start--
                var end = selEnd
                while (end < editingText.length && editingText[end] != '\n') end++
                val lines = editingText.substring(start, end).split('\n')
                val allPrefixed = lines.all { it.startsWith(prefix) }
                val block = lines.joinToString("\n") { line ->
                    when {
                        allPrefixed -> line.removePrefix(prefix)
                        line.isBlank() -> line
                        line.startsWith(prefix) -> line
                        else -> prefix + line
                    }
                }
                contentValue = TextFieldValue(
                    editingText.substring(0, start) + block + editingText.substring(end),
                    TextRange(start, start + block.length),
                )
                // 使用内容检测：这次动了几行、每行原来是啥、变成啥，逐行记清楚。
                // 尤其「加去混用」的情况（有的行已经有前缀、有的没有）会标出来。
                val before = lines
                val after = block.split("\n")
                val mismatched = before.size != after.size
                AppLog.info(
                    "划词",
                    "整行格式 ${prefixName(prefix)} ${if (allPrefixed) "整体取消" else "整体加上"}" +
                        "｜行 $start..$end｜共 ${before.size} 行" +
                        (if (mismatched) "⚠️行数对不上" else "") +
                        "｜" + before.zip(after).joinToString(" ／ ") { (a, b) ->
                            if (a == b) "「${brief(a)}」未变" else "「${brief(a)}」→「${brief(b)}」"
                        },
                )
            }
            // —— 富文本补全（对齐小米 editor_action_*）——
            // 全部都是「往纯文本里写 Markdown 标记」，编辑器里即时渲染、导出时转成真样式。
            /** 选中行整体加前缀（已有前缀的行不动）——与 prefixSelectionLines 同一套思路，但可指定序号。 */
            fun prefixLinesWith(prefixes: List<String>) {
                var start = selStart
                while (start > 0 && editingText[start - 1] != '\n') start--
                var end = selEnd
                while (end < editingText.length && editingText[end] != '\n') end++
                val lines = editingText.substring(start, end).split('\n')
                val block = lines.mapIndexed { i, line ->
                    val p = prefixes.getOrElse(i) { prefixes.last() }
                    if (line.isBlank()) line else p + line
                }.joinToString("\n")
                contentValue = TextFieldValue(
                    editingText.substring(0, start) + block + editingText.substring(end),
                    TextRange(start, start + block.length),
                )
            }
            /** 有序列表：按行号写 1. 2. 3.（比每行都写 1. 好看，导出也是真 <ol>）。 */
            fun orderedListSelection() = prefixLinesWith((1..50).map { "$it. " })
            /** 标题：在「无 / # / ## / ###」之间循环（小米是 H1·H2·H3 三个按钮）。 */
            fun cycleHeading() {
                var start = selStart
                while (start > 0 && editingText[start - 1] != '\n') start--
                var end = selEnd
                while (end < editingText.length && editingText[end] != '\n') end++
                val block = editingText.substring(start, end)
                val lines = block.split('\n')
                val cur = lines.firstOrNull()?.takeWhile { it == '#' }?.length ?: 0
                val level = when (cur) { 0 -> 1; 1 -> 2; 2 -> 3; else -> 0 }
                val out = lines.joinToString("\n") { line ->
                    val body = line.trimStart('#').trimStart(' ')
                    when {
                        body.isBlank() -> line
                        level == 0 -> body
                        else -> "#".repeat(level) + " " + body
                    }
                }
                contentValue = TextFieldValue(
                    editingText.substring(0, start) + out + editingText.substring(end),
                    TextRange(start, start + out.length),
                )
            }
            /** 缩进 / 减少缩进：行首两格（Markdown 里也正好是「嵌套」的意思）。 */
            fun indentSelection(out: Boolean) {
                var start = selStart
                while (start > 0 && editingText[start - 1] != '\n') start--
                var end = selEnd
                while (end < editingText.length && editingText[end] != '\n') end++
                val lines = editingText.substring(start, end).split('\n')
                val block = lines.joinToString("\n") { line ->
                    when {
                        line.isBlank() -> line
                        out -> line.removePrefix("  ").removePrefix("\t")
                        else -> "  " + line
                    }
                }
                contentValue = TextFieldValue(
                    editingText.substring(0, start) + block + editingText.substring(end),
                    TextRange(start, start + block.length),
                )
            }
            /** 分隔线：单独占一行插进去。 */
            fun insertHorizontalRule() {
                val at = contentValue.selection.max.coerceIn(0, editingText.length)
                val needNlBefore = at > 0 && editingText.getOrNull(at - 1) != '\n'
                val prefix = if (needNlBefore) "\n" else ""
                val rule = "---\n"
                val next = editingText.substring(0, at) + prefix + rule + editingText.substring(at)
                contentValue = TextFieldValue(next, TextRange(at + prefix.length + rule.length))
            }
            /** 链接：`[文字](地址)`，光标落在地址开头，直接粘就行。 */
            fun insertLink() {
                val label = selectedText.ifBlank { "链接" }
                val insert = "[$label](https://)"
                val next = editingText.substring(0, selStart) + insert + editingText.substring(selEnd)
                val urlStart = selStart + label.length + 3   // "[label](双击 
                contentValue = TextFieldValue(next, TextRange(urlStart, urlStart + 8))
                AppLog.info("划词", "插入链接「${brief(label)}」")
            }

            fun copySelectionToClipboard() {
                val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                manager?.setPrimaryClip(ClipData.newPlainText("寻记", selectedText))
            }
            /** 粘贴：把剪贴板文本插进选区（有选区就替换掉），光标落在插入内容之后。 */
            fun pasteFromClipboard() {
                val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val text = manager?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.text?.toString()
                if (text.isNullOrEmpty()) {
                    showSnackbar("剪贴板是空的")
                    return
                }
                replaceSelectionAt(selStart, selEnd, text)
                AppLog.info("划词", "粘贴 ${text.length} 字｜替换 $selStart..$selEnd")
            }
            /**
             * 摘录（对齐小米的「摘录」）：把选中的这段另存成一条**独立笔记**，
             * 标题取首行、正文是原文，末尾附来源（来自哪条笔记 + 时间），
             * 以后再回看能知道这段话的出处。
             */
            fun selectionToExcerpt() {
                val body = selectedText.trim()
                if (body.isBlank()) return
                val firstLine = body.lineSequence().firstOrNull()?.trim().orEmpty()
                val noteTitle = firstLine.take(24).ifBlank { "摘录" }
                val from = title.ifBlank { "未命名笔记" }
                val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                    .format(java.util.Date())
                val now = System.currentTimeMillis()
                val created = repo.createNote(
                    kind = NoteKind.Text,
                    title = noteTitle,
                    content = body + "\n\n—— 摘录自《$from》 $stamp",
                )
                AppLog.info("摘录", "摘录 ${body.length} 字｜来自《$from》")
                // 顺手打个「摘录」标签，方便以后在标签页里集中回看
                repo.setTags(created.id, created.tags + "摘录")
                showSnackbar("已摘录成新笔记")
            }

            // 选中内容 → 另存一张待办清单（原笔记不动，免得手一滑把正文删了）
            fun selectionToTodoList() {
                val lines = selectedText.split('\n')
                    .map { it.trim().removePrefix("-").removePrefix("*").removePrefix(">").trim() }
                    .map { it.replace(Regex("^\\d+[.、]\\s*"), "").trim() }
                    .filter { it.isNotBlank() }
                if (lines.isEmpty()) return
                // 去重：同样的内容已经有一张待办清单了就不再建第二张
                // （防抖只能拦住「手抖连点」，隔一会儿又点一次同样内容也该拦住）。
                val existing = repo.notes.value.firstOrNull { n ->
                    !n.isDeleted && n.kind == NoteKind.Todo &&
                        n.todos.map { it.text.trim() } == lines
                }
                if (existing != null) {
                    AppLog.info("划词", "已有同样的待办清单，不再重复建（${lines.size} 项）")
                    showSnackbar("已有一张一样的待办清单，没有重复建")
                    return
                }
                val now = System.currentTimeMillis()
                repo.upsert(
                    Note(
                        id = java.util.UUID.randomUUID().toString(),
                        kind = NoteKind.Todo,
                        todos = lines.map {
                            TodoItem(id = java.util.UUID.randomUUID().toString(), text = it)
                        },
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                showSnackbar("已生成待办清单（${lines.size} 项）")
            }
            fun speakSelection() {
                val engine = ttsRef.value
                if (speaking) {
                    engine?.stop()
                    speaking = false
                    AppLog.info("朗读", "已停止")
                    return
                }
                if (engine == null || !ttsInitDone) {
                    // 说清楚到底卡在哪：初始化还没回来 vs 初始化失败
                    AppLog.warn(
                        "朗读",
                        if (engine == null) {
                            "点朗读时引擎还没创建好"
                        } else {
                            "点朗读时引擎初始化未完成（status=$ttsInitStatus，0=成功）"
                        },
                    )
                    showSnackbar(
                        if (engine == null) "语音引擎还在初始化，请稍后再点" else "语音引擎初始化失败（$ttsInitStatus）",
                    )
                    return
                }
                // 再确认一次中文可用性（有的机型初始化那一刻语言没设上）
                val zh = engine.isLanguageAvailable(Locale.SIMPLIFIED_CHINESE)
                if (zh < 0) {
                    engine.setLanguage(Locale.getDefault())
                }
                val code = engine.speak(
                    selectedText,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "xunji-selection",
                )
                AppLog.info(
                    "朗读",
                    "朗读 ${selectedText.length} 字：speak 返回=$code（0=提交成功）" +
                        "｜中文可用性=$zh｜默认引擎=${engine.defaultEngine}",
                )
                if (code == TextToSpeech.ERROR || ttsUnusable) {
                    // 引擎明确拒绝 / 本机没有可用引擎 → 给一条能真正解决问题的引导
                    AppLog.warn("朗读", "朗读失败，弹出「没有语音引擎」指引")
                    showTtsHelp = true
                } else {
                    speaking = true
                }
            }

            // 录音中：底部浮出一条「正在录音 + 时长 + 停止」，把其它浮层让开
            if (recording) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                        .height(XunjiBar.height)
                        .xunjiBarSurface(bodyBackdrop)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.error),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "正在录音 ${formatMs(recordSeconds * 1000)}",
                        style = MiuixTheme.textStyles.main,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "停止",
                        style = MiuixTheme.textStyles.main,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.tap()
                                stopRecordingAndAttach()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (hasSelection && !showFind && !recording) {
                // —— 浮层位置 ——
                // 贴底档：跟底部工具栏同一处（默认）。
                // 跟随档：算出「选中那段文字顶部」在内容里的坐标，绘制期再减去滚动差值 →
                //   滚动时浮层跟着选区一起走（不能用 Popup：它挂在窗口上，
                //   滚动正文时那条浮层会原地不动）。
                val followSelection = settings.selectionBarFollowSelection
                // 选区在**正文框内部**的上下边（这两个值不随滚动变化）
                val selTopInField = remember(selStart, selEnd, bodyTextLayout.value) {
                    val layout = bodyTextLayout.value
                    val offset = selStart.coerceIn(0, layout?.layoutInput?.text?.length ?: 0)
                    if (layout == null || layout.layoutInput.text.isEmpty()) {
                        null
                    } else {
                        runCatching { layout.getBoundingBox(offset).top }.getOrNull()
                    }
                }
                val selBottomInField = remember(selStart, selEnd, bodyTextLayout.value) {
                    val layout = bodyTextLayout.value
                    val offset = selEnd.coerceIn(0, layout?.layoutInput?.text?.length ?: 0)
                    if (layout == null || layout.layoutInput.text.isEmpty()) {
                        null
                    } else {
                        runCatching { layout.getBoundingBox(maxOf(offset - 1, 0)).bottom }.getOrNull()
                    }
                }
                // 浮层自身高度、页高、可放范围（都换成 px，避免 dp/px 混算）
                // 用浮层自己的高度（比主底栏小一号），否则「上方放不下就翻到下方」会算错
                val barHeightPx = with(LocalDensity.current) { XunjiBar.selectionHeight.toPx() }
                val marginPx = with(LocalDensity.current) { 8.dp.toPx() }
                val statusBarPx = padding.calculateTopPadding().value * LocalDensity.current.density
                Row(
                    modifier = Modifier
                        // ⚠️ 浮层的落点只在这里决定，**align 必须跟着分支走**：
                        //    Box 的子项只认一个 alignment（parentData），把 align(TopStart) 写在外面、
                        //    贴底档又在里面写 align(BottomCenter)，**外层那个会赢** →
                        //    贴底档的浮层被钉在屏幕最顶上（2026-12-19 实测：面板正好落在 y=0..194px，
                        //    高 195px = 60dp、左右各 6dp，就是这一条）。别再拆成「外面一个 + 里面一个」。
                        .then(
                            if (followSelection && selTopInField != null && pageHeightPx > 0f) {
                                // 跟随选区：贴顶当基准，再按选区位置偏移
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                    // 选区在**页内**的上下边：窗口坐标相减
                                    val topY = fieldTopInWindow + selTopInField - pageTopInWindow
                                    val bottomY = fieldTopInWindow + (selBottomInField ?: selTopInField) -
                                        pageTopInWindow
                                    val minY = statusBarPx + marginPx
                                    val maxY = (pageHeightPx - barHeightPx - marginPx).coerceAtLeast(minY)
                                    // 优先放在选区上方；上方塞不下就翻到选区下方（避免压住状态栏或超出屏）
                                    val y = if (topY - barHeightPx - marginPx >= minY) {
                                        topY - barHeightPx - marginPx
                                    } else {
                                        bottomY + marginPx
                                    }.coerceIn(minY, maxY)
                                    IntOffset(0, y.roundToInt())
                                }
                            } else {
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .imePadding()
                                    .navigationBarsPadding()
                                    .padding(bottom = 12.dp)
                            },
                        )
                        .padding(horizontal = 6.dp)
                        // 材质跟主底栏走；尺寸走「划词浮层小一号」那套（见 XunjiBar）——
                        // 它飘在正文上方，按主底栏 60dp 做出来会宽到占屏 94%，太占地方。
                        .height(XunjiBar.selectionHeight)
                        .xunjiBarSurface(bodyBackdrop, corner = XunjiBar.selectionCorner),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 「返回」**固定在左端、不参与滚动**：
                    // 格式排有十几颗按钮，要退出得一路滑到最右 —— 太别扭。
                    if (formatMode) {
                        SelectionBarButton(
                            id = "back",
                            speaking = speaking,
                            textOnly = true,
                            onClick = { formatMode = false },
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    // 格式排一行放不下 —— 套一层可横向滚动的 Row
                    // （主排只有几颗，滚不动也看不出区别）
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    // 「格式」那一排是临时换出来的（点返回就收），不参与显示隐藏配置；
                    // 主排按设置里的顺序与隐藏项渲染，全被藏了则回落到默认那排。
                    val barIds = if (formatMode) {
                        if (formatMoreMode) formatMoreBarIds else formatBarIds
                    } else {
                        selectionBarFullOrder(settings)
                            .filter { it !in settings.selectionBarHidden }
                            .ifEmpty { selectionBarIds }
                    }
                    barIds.forEach { barId ->
                        SelectionBarButton(
                            id = barId,
                            speaking = speaking,
                            textOnly = formatMode,
                            onClick = {
                                // —— 连点防抖 ——
                                // 划词浮层的按钮大多「执行一次就有副作用」：待办会新建一张清单、
                                // 剪切/删除会改正文。手指抖一下连点两下，就会建出两张一样的清单。
                                // 所以同一次选中里，800ms 内再点同一个按钮直接忽略。
                                val now = System.currentTimeMillis()
                                if (now - lastBarActionAt < BAR_ACTION_COOLDOWN_MS) {
                                    AppLog.info(
                                        "划词",
                                        "忽略连点（${selectionBarLabel(barId)}，距上次 " +
                                            "${now - lastBarActionAt}ms）",
                                    )
                                    return@SelectionBarButton
                                }
                                lastBarActionAt = now

                                // 使用内容检测：每次点划词浮层都留一条「点了什么 + 动了哪一段」，
                                // 生效没生效、有没有误用别的功能，翻日志就能对上。
                                // 逐条记的（含改动前后）由各分支自己补，这里只记「谁、在哪」。
                                if (barId != "format" && barId != "back") {
                                    AppLog.info(
                                        "划词",
                                        "${selectionBarLabel(barId)}｜选中 $selStart..$selEnd" +
                                            "（${selectedText.length} 字）",
                                    )
                                }
                                when (barId) {
                                    "copy" -> {
                                        copySelectionToClipboard()
                                        contentValue = contentValue.copy(selection = TextRange(selEnd))
                                        showSnackbar("已复制")
                                    }
                                    "cut" -> {
                                        copySelectionToClipboard()
                                        replaceSelectionAt(selStart, selEnd, "")
                                        showSnackbar("已剪切")
                                    }
                                    "paste" -> pasteFromClipboard()
                                    "selectAll" -> contentValue = contentValue.copy(selection = TextRange(0, editingText.length))
                                    "format" -> {
                                        formatMode = true
                                        // 进格式排先照一张相：选中的原文、行数、光标位置，
                                        // 后面每次点格式都跟这条对得上，能判断有没有「选错地方」。
                                        val lines = selectedText.split('\n')
                                        AppLog.info(
                                            "划词",
                                            "打开格式排｜选区 $selStart..$selEnd｜${lines.size} 行" +
                                                "｜原文「${brief(selectedText)}」",
                                        )
                                    }
                                    "excerpt" -> selectionToExcerpt()
                                    "todo" -> selectionToTodoList()
                                    "speak" -> speakSelection()
                                    "share" -> {
                                        NoteShare.shareText(context, title.ifBlank { "未命名笔记" }, selectedText)
                                        contentValue = contentValue.copy(selection = TextRange(selEnd))
                                    }
                                    "delete" -> replaceSelectionAt(selStart, selEnd, "")
                                    "heading" -> cycleHeading()
                                    "bold" -> wrapSelection("**")
                                    "italic" -> wrapSelection("*")
                                    "underline" -> wrapSelection("~")
                                    "strike" -> wrapSelection("~~")
                                    "highlight" -> wrapSelection("==")
                                    "code" -> wrapSelection("`")
                                    "list" -> prefixSelectionLines("- ")
                                    "ordered" -> orderedListSelection()
                                    "checkbox" -> prefixSelectionLines("- [ ] ")
                                    "quote" -> prefixSelectionLines("> ")
                                    "hr" -> insertHorizontalRule()
                                    "link" -> insertLink()
                                    "moreFormat" -> formatMoreMode = true
                                    "moreBack" -> formatMoreMode = false
                                    "indent" -> indentSelection(out = false)
                                    "outdent" -> indentSelection(out = true)
                                    "back" -> formatMode = false
                                }
                            },
                        )
                    }
                    }
                }
            }

            // —— 查找与替换：匹配表在上面算好了（正文或关键词一变就重算） ——
            // 跳到第 index 个命中：选中它 + 把它滚到看得见的地方
            fun jumpToMatch(index: Int) {
                val m = findMatches.getOrNull(index) ?: return
                findCursor = index
                contentValue = contentValue.copy(selection = TextRange(m.first, m.last + 1))
                val layout = bodyTextLayout.value
                if (layout != null && m.first < layout.layoutInput.text.length) {
                    val top = runCatching { layout.getBoundingBox(m.first).top }.getOrDefault(0f)
                    scope.launch {
                        scrollState.animateScrollTo((scrollState.value + top).toInt().coerceAtLeast(0))
                    }
                }
            }

            fun replaceCurrent() {
                val m = findMatches.getOrNull(findCursor) ?: return
                val next = content.replaceRange(m.first, m.last + 1, replaceQuery)
                contentValue = TextFieldValue(next, TextRange(m.first + replaceQuery.length))
                AppLog.info("查找", "替换 1 处「$findQuery」")
            }

            fun replaceAllMatches() {
                if (findMatches.isEmpty()) return
                val count = findMatches.size
                val next = content.replace(findQuery, replaceQuery)
                contentValue = TextFieldValue(next, TextRange(next.length))
                AppLog.info("查找", "全部替换 $count 处「$findQuery」")
                showSnackbar("已替换 $count 处")
            }

            // 底栏那排：读「已选中且在显示范围内的前 5 个」（见文件末尾 editorBarVisibleIds）
            val editorBarItems = editorBarVisibleIds(settings)
            // 底栏不在场时（选了字 / 查找 / 录音）把小菜单也收起来，
            // 否则工具栏一回来，那个小菜单会自己又冒出来
            LaunchedEffect(hasSelection, showFind, recording) {
                if (hasSelection || showFind || recording) openGroup = null
            }
            // 查找面板和底部工具栏占同一处，查找时让工具栏退场
            if (!hasSelection && !showFind && !recording) {
                // 包一层 Box：一是给下面那个小菜单当「锚点父节点」（miuix 的定位器按父布局
                // 的窗口位置定位，空间不够会自动翻到上方 —— 底栏在屏幕最下面，正好往上弹）；
                // 二是让底栏的落点/材质修饰符只写一次。
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
                ) {
                Row(
                    modifier = Modifier
                        // 尺寸与材质都跟主底栏走（见 XunjiBar）
                        .height(XunjiBar.height)
                        .xunjiBarSurface(bodyBackdrop)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 通用渲染：图标 / 标题 / 动作全来自上面那份登记表（面板与底栏同源）。
                    // 分组（插入 / 导出）点一下是弹小菜单，不是直接执行。
                    editorBarItems.forEach { barId ->
                        val isGroup = barId in editorGroupIds
                        IconButton(
                            onClick = {
                                haptics.tap()
                                if (isGroup) openGroup = if (openGroup == barId) null else barId
                                else runAction(barId)
                            },
                            backgroundColor = Color.Transparent,
                            minWidth = 48.dp,
                            minHeight = 48.dp,
                        ) {
                            Icon(
                                imageVector = if (isGroup) groupIcon(barId) else actionIcon(barId),
                                contentDescription = if (isGroup) groupLabel(barId) else actionLabel(barId),
                                modifier = Modifier.size(22.dp),
                                tint = if ((isGroup && openGroup == barId) || (!isGroup && actionActive(barId))) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }

                // —— 分组小菜单（小米笔记那颗回形针的用法）——
                // 白底圆角卡片、左侧图标 + 文字，贴在这颗按钮上方弹出来；
                // 定位器由 miuix 给（没空间自动翻上方），点空白处按 onDismissRequest 收起。
                val openAction = editorActionGroups.firstOrNull { it.id == openGroup }
                OverlayListPopup(
                    show = openAction != null,
                    enableWindowDim = false,
                    onDismissRequest = { openGroup = null },
                ) {
                    ListPopupColumn {
                        val children = openAction?.children.orEmpty()
                        children.forEachIndexed { index, childId ->
                            DropdownImpl(
                                item = DropdownItem(
                                    text = actionLabel(childId),
                                    summary = actionSummary(childId),
                                    icon = { m ->
                                        Icon(
                                            imageVector = actionIcon(childId),
                                            contentDescription = null,
                                            modifier = m,
                                        )
                                    },
                                ),
                                optionSize = children.size,
                                isSelected = false,
                                index = index,
                                onSelectedIndexChange = {
                                    val target = childId
                                    openGroup = null
                                    runAction(target)
                                },
                            )
                        }
                    }
                }
                }
            }

            // —— 沉浸式顶部：返回 / 更多（无底色；上滑时顶部渐进模糊） ——
            Box(modifier = Modifier.align(Alignment.TopStart)) {
                XunjiTopBarBandHost(
                    enabled = settings.progressiveBlur,
                    progress = { blurProgress.value },
                    // 关掉模糊时顶栏铺笔记底色（编辑器整页都是有色的，不能用页面默认底色）
                    disabledBackground = pageBackground,
                ) {
                    // —— 查找与替换：占顶栏这个位置（用户要求「自动到顶栏」）——
                    // 打开查找时，正常顶栏（返回 / 分享 / 更多）整条让位给查找条，
                    // 于是它就在状态栏下方、顶栏原来待的地方；正文那边也同步多让一点位
                    // （见内容区的 top padding），标题不会被压住。
                    // 注：下面 Row 那段的缩进没跟着 else 再收一层 —— 纯粹为了少动 190 行，
                    // Kotlin 按花括号解析，不影响行为。
                    if (showFind && !recording) {
                        FindReplaceBar(
                            modifier = Modifier,
                            query = findQuery,
                            onQueryChange = {
                                findQuery = it
                                findCursor = 0
                            },
                            replaceText = replaceQuery,
                            onReplaceChange = { replaceQuery = it },
                            matchCount = findMatches.size,
                            currentIndex = findCursor,
                            expanded = showReplaceRow,
                            onToggleExpand = { showReplaceRow = !showReplaceRow },
                            onPrev = {
                                if (findMatches.isNotEmpty()) {
                                    jumpToMatch((findCursor - 1 + findMatches.size) % findMatches.size)
                                }
                            },
                            onNext = {
                                if (findMatches.isNotEmpty()) {
                                    jumpToMatch((findCursor + 1) % findMatches.size)
                                }
                            },
                            onReplaceOne = { replaceCurrent() },
                            onReplaceAll = { replaceAllMatches() },
                            onClose = {
                                showFind = false
                                showReplaceRow = false
                                findQuery = ""
                                replaceQuery = ""
                            },
                            backdrop = bodyBackdrop,
                        )
                    } else {
                    Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 6.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { nav.pop() },
                        backgroundColor = Color.Transparent,
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                            contentDescription = "返回",
                            modifier = Modifier.size(22.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                        Spacer(Modifier.weight(1f))
                        // —— 顶栏右侧：两组（对齐小米笔记）——
                        // 键盘弹出（编辑中）→ 撤销 / 重做 / ✓ 完成 三颗
                        // 键盘收起（不编辑）→ 分享 / 更多 两颗
                        if (imeVisible) {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    val prev = undoStack.removeLastOrNull() ?: return@IconButton
                                    redoStack.add(lastSnapshot)
                                    lastSnapshot = prev
                                    applySnapshot(prev)
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                                enabled = canUndo,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Undo.toImageVector(),
                                    contentDescription = "撤销",
                                    modifier = Modifier.size(24.dp),
                                    tint = if (canUndo) {
                                        MiuixTheme.colorScheme.onSurface
                                    } else {
                                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    val next = redoStack.removeLastOrNull() ?: return@IconButton
                                    undoStack.add(lastSnapshot)
                                    lastSnapshot = next
                                    applySnapshot(next)
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                                enabled = canRedo,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Redo.toImageVector(),
                                    contentDescription = "重做",
                                    modifier = Modifier.size(24.dp),
                                    tint = if (canRedo) {
                                        MiuixTheme.colorScheme.onSurface
                                    } else {
                                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    repo.updateNote(noteId) { it.copy(title = title, content = content, todos = todos) }
                                    savedAt = System.currentTimeMillis()
                                    showSnackbar("已保存")
                                    nav.pop()
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                                    contentDescription = "完成",
                                    modifier = Modifier.size(26.dp),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        } else {
                            // —— 顶栏右侧：查找与替换 · 分享 · 更多 ——
                            // 查找与替换：用户要求从「更多」菜单里挪出来，放到顶栏、**分享的左边**。
                            // 与底栏/菜单共用同一份动作（runAction），所以行为不变。
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    runAction("find")
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                    contentDescription = "查找与替换",
                                    modifier = Modifier.size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            // —— 分享 / 更多 —— 常驻（这两颗一起显示） ——
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    showShareSheet = true
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Share.toImageVector(),
                                    contentDescription = "分享",
                                    modifier = Modifier.size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            // 这颗「更多」外面包一层 Box —— 它就是「笔记操作」浮层菜单的**锚点**。
                            // 量一次自己的窗口矩形交给菜单去算位置（为什么不能靠 Popup 自己对齐，
                            // 见下面那段注释）。矩形变了会自动重组，菜单位置跟着走。
                            var menuAnchorRect by remember { mutableStateOf<IntRect?>(null) }
                            Box(
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    // boundsInWindow() 给的是浮点 Rect，转成整数 IntRect（按像素取整）
                                    val r = coords.boundsInWindow()
                                    val rect = IntRect(
                                        r.left.roundToInt(),
                                        r.top.roundToInt(),
                                        r.right.roundToInt(),
                                        r.bottom.roundToInt(),
                                    )
                                    if (rect != menuAnchorRect) menuAnchorRect = rect
                                },
                            ) {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    openSheet("menu")
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                    contentDescription = "更多",
                                    modifier = Modifier.size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            // —— 笔记操作：右上角浮层菜单 ——
                            // 位置由**量出来的锚点矩形**（上面那层 Box 的 boundsInWindow）决定：
                            // 右端与「更多」这颗按钮右端对齐，纵向从按钮下方 6dp 开始。
                            // ⚠️ 不要再用 Popup 的 alignment 定位：实测 androidx 把锚点尺寸按 0 处理
                            // （AlignmentOffsetPositionProvider 里用的是 anchorBounds.size，
                            //  而实机给到的是「位置在按钮左上、尺寸为 0」的矩形），
                            // 结果向右对齐变成了「贴在按钮左边缘」，整整偏左一个按钮宽。
                            XunjiPopupMenu(
                                show = showSheet,
                                anchorRect = menuAnchorRect,
                                onDismissRequest = { showSheet = false },
                            ) {
                                // 内容按「笔记操作」的配置渲染（显示 / 隐藏 / 排序）。
                                // **互斥**：底栏正显示着的操作（含「插入」「导出」两颗分组按钮里那些）
                                // 不再出现在这里 —— 同一个操作只在一处。
                                val onBar = editorBarItemsOnBar(settings)
                                val menuIds = noteMenuFullOrder(settings)
                                    .filter { it !in settings.noteMenuHidden }
                                    .filter { it !in onBar }
                                    // 版本历史关掉后入口也一起收起来（点进去只会看到空列表）
                                    .filter { it != "history" || settings.revisionEnabled }
                                // 「取消提醒」不进配置：它只在设了提醒时才有意义，且要紧跟「设置提醒」
                                val rows = if (note.reminderAt > 0) {
                                    menuIds.flatMap { id ->
                                        if (id == "reminder") listOf(id, "unreminder") else listOf(id)
                                    }
                                } else {
                                    menuIds
                                }
                                rows.forEach { opId ->
                                    XunjiMenuRow(
                                        icon = actionIcon(opId),
                                        title = actionLabel(opId),
                                        summary = actionSummary(opId),
                                        danger = opId == "delete",
                                        onClick = {
                                            showSheet = false
                                            runAction(opId)
                                        },
                                    )
                                }
                                // 注：原来这里末尾还有一排「笔记底色」色块，2026-12-20 按用户要求先去掉
                                // （「颜色背景先去掉」）。底色的**渲染**没动 —— noteColor(note.colorIndex)
                                // 仍然给笔记卡片与编辑器整页上色，只是暂时没有改颜色的入口；
                                // 要恢复的话在这里补一行色块，或者另找地方放入口。
                            }
                            }
                        }
                }
                    }   // else（正常顶栏）收尾
                }
            }
        }

        // —— 分享笔记：小米那三种方式（分享文本 / 分享为图片 / 以 Markdown 分享） ——
        XunjiBottomSheet(
            show = showShareSheet,
            onDismissRequest = { showShareSheet = false },
            title = "分享笔记",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            val hasText = title.isNotBlank() || content.isNotBlank() ||
                (note.kind == NoteKind.Todo && todos.any { it.text.isNotBlank() })
            val shareHeader = MiuixTheme.colorScheme.primary.toArgb()
            val shareBody = MiuixTheme.colorScheme.onBackground.toArgb()
            val shareBg = noteColor(note.colorIndex).toArgb()
            val plain = NoteShare.toPlainText(
                title = title,
                content = content,
                todos = todos,
                tags = note.tags,
                isTodo = note.kind == NoteKind.Todo,
                images = note.images.size,
            )
            Column {
                Text(
                    text = "请选择分享方式",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 20.dp, bottom = 10.dp),
                )
                SettingsCard {
                    BasicComponent(
                        title = "分享文本",
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Share.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showShareSheet = false
                            if (!hasText) {
                                showSnackbar("笔记内无文字，请尝试以其他格式分享")
                            } else {
                                NoteShare.shareText(context, title.ifBlank { "未命名笔记" }, plain)
                            }
                        },
                    )
                    BasicComponent(
                        title = "以 Markdown 格式分享",
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showShareSheet = false
                            val markdown = NoteShare.toMarkdown(
                                title = title,
                                content = content,
                                todos = todos,
                                tags = note.tags,
                                isTodo = note.kind == NoteKind.Todo,
                            )
                            if (!hasText) {
                                showSnackbar("笔记内无文字，请尝试以其他格式分享")
                            } else if (!NoteShare.shareMarkdownFile(context, title.ifBlank { "未命名笔记" }, markdown)) {
                                showSnackbar("分享失败，请重试")
                            }
                        },
                    )
                    BasicComponent(
                        title = "分享为图片",
                        startAction = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Photos.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            showShareSheet = false
                            showSnackbar("正在生成图片…")
                            val imageBody = if (note.kind == NoteKind.Todo) {
                                todos.joinToString("\n") { if (it.done) "☑ " else "☐ " + it.text }
                            } else {
                                content.ifBlank { " " }
                            }
                            scope.launch {
                                val ok = withContext(Dispatchers.Default) {
                                    NoteShare.shareImage(
                                        context = context,
                                        title = title.ifBlank { "未命名笔记" },
                                        bodyText = imageBody,
                                        bgColor = shareBg,
                                        headerColor = shareHeader,
                                        textColor = shareBody,
                                    )
                                }
                                if (!ok) showSnackbar("图片生成失败，请重试")
                            }
                        },
                    )
                }
                Spacer(Modifier.height(40.dp))
            }
        }


        // —— 样式面板 ——
        XunjiBottomSheet(
            show = showStyleSheet,
            onDismissRequest = { showStyleSheet = false },
            title = "样式",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            // 每个分组一张卡片（和全软件一致）
            Column {
                // —— 以下三张卡是「Aa」那套格式功能（对照 memo-notes 的格式面板），
                //    并进同一个「样式」面板 —— 用户要求「和这个合并」。
                //    样式一栏按**光标所在段**高亮；字符/列表两栏是「点一下做一次」，所以不高亮任何一项。
                SettingsCard {
                    StyleOptionRow(
                        title = "段落样式",
                        options = paragraphStyleLabels,
                        selectedIndex = currentParagraphStyle(),
                        onSelect = { index -> setParagraphStyle(index) },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "字符格式",
                        options = charFormatLabels,
                        selectedIndex = -1,
                        onSelect = { index ->
                            when (index) {
                                0 -> panelWrapMark("**")
                                1 -> panelWrapMark("*")
                                2 -> panelWrapMark("~")
                                3 -> panelWrapMark("~~")
                                4 -> panelWrapMark("==")
                                5 -> panelWrapMark("`")
                            }
                        },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "列表与缩进",
                        options = listIndentLabels,
                        selectedIndex = -1,
                        onSelect = { index ->
                            when (index) {
                                0 -> panelPrefixLines("- ")
                                1 -> panelOrderedList()
                                2 -> panelPrefixLines("- [ ] ")
                                3 -> panelPrefixLines("> ")
                                4 -> panelIndent(out = true)
                                5 -> panelIndent(out = false)
                            }
                        },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "正文字号",
                        options = bodySizeLabels,
                        selectedIndex = note.bodySizeIndex.coerceIn(0, bodySizeLabels.lastIndex),
                        onSelect = { index -> repo.updateNote(noteId) { it.copy(bodySizeIndex = index) } },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "行距",
                        options = lineHeightLabels,
                        selectedIndex = note.lineHeightIndex.coerceIn(0, lineHeightLabels.lastIndex),
                        onSelect = { index -> repo.updateNote(noteId) { it.copy(lineHeightIndex = index) } },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "对齐",
                        options = alignLabels,
                        selectedIndex = note.alignIndex.coerceIn(0, alignLabels.lastIndex),
                        onSelect = { index -> repo.updateNote(noteId) { it.copy(alignIndex = index) } },
                    )
                }
                SettingsCard {
                    StyleOptionRow(
                        title = "字体",
                        options = fontLabelsFor(customFonts),
                        selectedIndex = note.fontIndex.coerceIn(0, fontLabelsFor(customFonts).lastIndex),
                        onSelect = { index -> repo.updateNote(noteId) { it.copy(fontIndex = index) } },
                    )
                }
                Spacer(Modifier.height(40.dp))
            }
        }

        // —— 选择文件夹 ——
        XunjiBottomSheet(
            show = showFolderSheet,
            onDismissRequest = { showFolderSheet = false },
            title = "移动到文件夹",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                BasicComponent(
                    title = "不分组",
                    onClick = {
                        repo.setFolder(noteId, null)
                        showFolderSheet = false
                        showSnackbar("已移出文件夹")
                    },
                )
                folders.forEach { folder ->
                    BasicComponent(
                        title = folder.name,
                        summary = "${repo.noteCountInFolder(folder.id)} 条笔记",
                        onClick = {
                            repo.setFolder(noteId, folder.id)
                            showFolderSheet = false
                            showSnackbar("已移动到「${folder.name}」")
                        },
                    )
                }
                val noFolderHint = smallHint(
                    settings,
                    "去「设置 → 文件夹分组」新建一个",
                )
                if (folders.isEmpty() && noFolderHint != null) {
                    Text(
                        text = noFolderHint,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }

        // —— 提醒时间：先选日期，再选时间（MIUI 风格滚轮，跟应用主题一致） ——
        XunjiDatePickerDialog(
            show = reminderStep == 1,
            initialMillis = if (note.reminderAt > System.currentTimeMillis()) {
                note.reminderAt
            } else {
                System.currentTimeMillis() + 60 * 60 * 1000L
            },
            onDismiss = { reminderStep = 0 },
            onConfirm = { y, m, d ->
                reminderYear = y
                reminderMonth = m
                reminderDay = d
                reminderStep = 2
            },
        )
        XunjiTimePickerDialog(
            show = reminderStep == 2,
            initialHour = 9,
            initialMinute = 0,
            onDismiss = { reminderStep = 0 },
            onConfirm = { hour, minute ->
                reminderStep = 0
                val cal = java.util.Calendar.getInstance()
                cal.set(reminderYear, reminderMonth - 1, reminderDay, hour, minute, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                val at = cal.timeInMillis
                if (at <= System.currentTimeMillis()) {
                    showSnackbar("请选一个将来的时间")
                } else {
                    repo.setReminder(noteId, at)
                    repo.findNote(noteId)?.let { ReminderScheduler.schedule(context, it) }
                    showSnackbar("已设定提醒")
                }
            },
        )

        // —— 手绘板 ——
        if (showDrawing) {
            DrawingBoardDialog(
                onDismiss = { showDrawing = false },
                onDone = { bitmap ->
                    showDrawing = false
                    saveDrawing(bitmap)
                },
            )
        }

        // —— 表格编辑器（全屏）——
        editingTable?.let { (cells, range, aligns) ->
            TableEditorDialog(
                initial = cells,
                initialAligns = aligns,
                // 返回键也按「完成」处理，不丢改动
                onDismiss = {
                    applyTableEdit(range, cells, aligns)
                },
                onDone = { edited, editedAligns ->
                    editingTable = null
                    applyTableEdit(range, edited, editedAligns)
                },
                onDeleteTable = {
                    editingTable = null
                    // 从正文里摘掉整张表（连带它后面那个换行，别留空行）
                    if (range.first >= 0 && range.last + 1 <= content.length) {
                        val end = (range.last + 1 + (if (content.getOrNull(range.last + 1) == '\n') 1 else 0))
                            .coerceAtMost(content.length)
                        val next = content.removeRange(range.first, end)
                        contentValue = TextFieldValue(next, TextRange(range.first.coerceIn(0, next.length)))
                        showSnackbar("已删除表格")
                    }
                },
            )
        }

        // —— 朗读不可用时的指引 ——
        // 本机没装 TTS 引擎时，唯一出路是去系统里装一个（小米的「文字转语音」多半被精简了）。
        XunjiDialog(
            show = showTtsHelp,
            title = "这台手机没有语音引擎",
            summary = "本机没有可用的中文语音引擎。「朗读」要用系统的文字转语音服务，" +
                "去系统设置里装一个（或启用被停用的「文字转语音」）就能用了。",
            onDismissRequest = { showTtsHelp = false },
        ) {
            ConfirmButtons(
                confirmText = "去系统设置",
                cancelText = "知道了",
                onConfirm = {
                    showTtsHelp = false
                    val opened = runCatching {
                        context.startActivity(
                            Intent("com.android.settings.TTS_SETTINGS")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.isSuccess
                    if (!opened) {
                        runCatching {
                            context.startActivity(
                                Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    AppLog.info("朗读", "已跳转系统语音设置")
                },
                onCancel = { showTtsHelp = false },
            )
        }

        // —— 图片预览：全屏查看，可双指缩放 / 双击放大 / 拖动看细节 ——
        val preview = previewImage
        if (preview != null) {
            ImageViewerDialog(
                file = repo.imageFile(preview),
                onClose = { previewImage = null },
                onDelete = {
                    repo.removeImageFromNote(noteId, preview)
                    previewImage = null
                    showSnackbar("已删除图片")
                },
            )
        }

        // —— 标签：给这条笔记加/删标签（标签页就是按这里的标签聚合的）——
        XunjiBottomSheet(
            show = showTagSheet,
                onDismissRequest = {
                    showTagSheet = false
                    tagInput = ""
                },
                title = "标签",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            // 这段只有面板真的显示时才会被组合（Miuix 在不可见时不组合内容），
            // 所以把「用过的标签」这种小计算放在这里，平时不花代价。
            // 另外保留 show=false 的关闭动画，不要用 if 把它包起来（那样会瞬间消失）。
            val usedTags = repo.notes.value
                .filter { !it.isDeleted && it.id != noteId }
                .flatMap { it.tags }
                .distinct()
            Column {
                Spacer(Modifier.height(4.dp))
                TagEditorPanel(
                    input = tagInput,
                    onInputChange = { tagInput = it },
                    existingTags = note.tags,
                    usedTags = usedTags,
                        onApply = { tags ->
                            repo.setTags(noteId, (note.tags + tags).distinct())
                            showSnackbar("已添加标签 ${tags.joinToString(" ") { "#$it" }}")
                        },
                    onRemove = { tag -> repo.setTags(noteId, note.tags - tag) },
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun TodoRow(
    item: TodoItem,
    bodyStyle: TextStyle,
    placeholderColor: Color,
    focused: Boolean,
    requestFocus: Boolean,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onFocusHandled: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onDelete: () -> Unit,
) {
    // 刚新增的行自动跳到它上面，接着就能打字（和小米一样）
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusHandled()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 勾选框：照小米的 pad_todo_edit_checkbox —— 未选是细描边的圆角方框，已选是主色填充 + 白勾
        val boxColor = if (item.done) {
            MiuixTheme.colorScheme.primary
        } else {
            MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f)
        }
        val boxShape = RoundedCornerShape(6.dp)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(boxShape)
                .background(if (item.done) boxColor else Color.Transparent)
                .border(1.4.dp, boxColor, boxShape)
                .clickable { onToggle(!item.done) },
            contentAlignment = Alignment.Center,
        ) {
            if (item.done) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        // 文本：无边框、无标签，和小米一样是「一行纯文字」；已完成划掉并变浅
        BasicTextField(
            value = item.text,
            onValueChange = onTextChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChanged(it.isFocused) },
            textStyle = bodyStyle.copy(
                color = if (item.done) {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                } else {
                    MiuixTheme.colorScheme.onBackground
                },
                textDecoration = if (item.done) {
                    TextDecoration.LineThrough
                } else {
                    TextDecoration.None
                },
            ),
            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
            decorationBox = { inner ->
                Box(modifier = Modifier.padding(vertical = 8.dp)) {
                    inner()
                    if (item.text.isEmpty()) {
                        Text(
                            text = "清单项",
                            style = bodyStyle.copy(color = placeholderColor),
                        )
                    }
                }
            },
        )

        // 删除入口常驻：每一行右边都有一个淡色的 ×（之前只在光标所在行才出现，等于找不到）
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onDelete,
            backgroundColor = Color.Transparent,
            minWidth = 34.dp,
            minHeight = 34.dp,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                contentDescription = "删除清单项",
                modifier = Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(
                    alpha = if (focused) 0.85f else 0.45f,
                ),
            )
        }
    }
}


/** 编辑器的一份历史快照（撤销/重做的最小单位）。 */
private data class EditorSnapshot(
    val title: String,
    val content: String,
    val todos: List<com.xunji.note.data.TodoItem>,
)

/**
 * ═══════════ 编辑器操作项：统一登记表 ═══════════
 *
 * 「笔记操作」面板（右上角「更多 → 笔记操作」）与**编辑器底栏**共用这一份 id 与动作 ——
 * 两边不各写一套（那是最容易「改一处忘一处」的做法）。
 *
 * **互斥规则（用户明确要求）：同一个操作只在一处出现**
 *   · 底栏正显示着的 → 面板里不再出现；
 *   · 面板里显示的 → 底栏不会再放一个。
 * 落地就是两个 filter：面板渲染处 `filter { it !in editorBarVisibleIds(settings) }`。
 *
 * ⚠️ 以后加新操作要做四件事：① 这里加进 [editorActionIds]；② `actionLabel / actionIcon /
 *    runAction` 三个局部函数各补一个分支（在 EditorScreen 里）；③ 想让它默认出现在底栏，
 *    再加进 [editorBarDefaultIds]（不加就只在面板里，用户可手动挪到底栏）。
 */
internal val editorActionIds = listOf(
    // —— 默认在「笔记操作」面板里 ——
    // ⚠️ 这里**没有** "find"（查找与替换）：它 2026-12-20 起钉在编辑器顶栏「分享」左边，
    // 不再参与菜单/底栏的显示与排序 —— 与当年「撤销/重做」从底栏收进顶栏同一套口径
    // （见 EditorScreen 顶栏那段）。动作本身还在（runAction("find")）。
    "star", "table", "draw", "record", "camera", "history",
    "pdf", "html", "duplicate", "delete", "todo", "reminder", "calendar", "folder", "tag",
    // —— 默认在编辑器底栏那几颗 ——
    "style", "pin", "image",
)

/**
 * 底栏默认会有哪几颗 —— **只有这几个会往老设置里自动补**。
 *
 * 其余操作要用户在「底栏按钮」里手动打开才会进底栏；否则一升级，底栏就会挤满十几个图标。
 */
/**
 * 分组：**只在编辑器底栏**上出现的一颗按钮，点一下在按钮上方弹出小米那种小菜单
 * （图标 + 文字的小卡片），把相关操作收进去 —— 这样「笔记操作」就不用摆一长条，
 * 底栏也能放下更多东西（对照小米笔记：底栏那颗回形针 → 图片 / 拍照 / 音频 / 文档）。
 *
 * 组里的项**不参与面板与底栏的单独特配置**：分组开着时它们只在这个小菜单里；
 * 把分组关掉，它们就各自回到「笔记操作」面板（也能在「底栏按钮」里单独放到底栏）。
 */
internal class EditorActionGroup(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val children: List<String>,
)

/** 两个分组：图标用登记表里已有的，不额外引新图标。 */
private val editorActionGroups = listOf(
    EditorActionGroup(
        id = "insert",
        label = "插入",
        icon = MiuixIcons.Symbol.Add.toImageVector(),
        children = listOf("image", "camera", "record", "table"),
    ),
    EditorActionGroup(
        id = "export",
        label = "导出",
        icon = MiuixIcons.Symbol.Download.toImageVector(),
        children = listOf("pdf", "html", "duplicate"),
    ),
)

internal val editorGroupIds = editorActionGroups.map { it.id }

/** 某个项属于哪个分组（不属于就 null）。 */
private fun groupOf(id: String): String? =
    editorActionGroups.firstOrNull { id in it.children }?.id

private fun groupChildren(id: String): List<String> =
    editorActionGroups.firstOrNull { it.id == id }?.children.orEmpty()

internal fun groupLabel(id: String): String =
    editorActionGroups.firstOrNull { it.id == id }?.label ?: id

internal fun groupIcon(id: String): ImageVector =
    editorActionGroups.firstOrNull { it.id == id }?.icon
        ?: MiuixIcons.Symbol.More.toImageVector()

/**
 * 底栏按钮的默认阵容：三颗老按钮 + 两个分组（分组正好把
 * 「图片 / 拍照 / 录音 / 表格」「导出 PDF / HTML / 复制笔记」收进小菜单）。
 * 老设置里存过的会被去重覆盖（分组开着时组里的项不单独占位置，见 [editorBarChosen]）。
 */
private val editorBarDefaultIds = listOf("style", "pin", "tag", "insert", "export")

/**
 * 编辑器底栏最多同时显示几个按钮。
 *
 * 超过就不放了 —— 5 个已经占满一行（每个 48dp + 间距），再多会挤到一起。
 * 想显示的按钮超过这个数时，靠「底栏按钮」里关掉其余几项来取舍；
 * 关掉的那些**会自动回到「笔记操作」面板里**（见上面的互斥规则）。
 */
private const val EDITOR_BAR_MAX = 5

/** 面板顺序：设置里记过的在前，没记过的按登记表顺序补末尾（和底栏同一套口径）。 */
internal fun noteMenuFullOrder(settings: AppSettings): List<String> =
    settings.noteMenuOrder.filter { it in editorActionIds } +
        editorActionIds.filter { it !in settings.noteMenuOrder }

/** 底栏上「选中」的操作（老设置里只存了三颗，其余由这里补；被隐藏的不算）。 */
/**
 * 能在底栏上**单独占一个位置**的 id。
 *
 * 分组里的项（图片 / 拍照 / 录音 / 表格 / PDF / HTML / 复制笔记）**不算** ——
 * 它们的入口是那颗分组按钮的小菜单，绝不在底栏或列表里单独出现
 * （用户明确要求：「合一起」）。
 */
private fun expressibleOnBar(id: String) =
    id in editorGroupIds || (id in editorActionIds && groupOf(id) == null)

/**
 * 底栏上「选中」的操作（= 底栏上真正会出现的那些）。
 *
 * 两条硬规则：
 *  1. **分组永远在底栏上**（插入 / 导出）——它们是结构性的，点开就是小菜单；
 *     不接受隐藏，历史脏数据（被误关掉的分组）在这里顺手清掉；
 *  2. **上限**：分组先占位置，剩下的名额按用户顺序取，多的自动算「没开」。
 *     这样列表里的开关状态和底栏实际长相永远一致（不会再出现「开关开了却没上底栏」）。
 */
internal fun editorBarChosen(settings: AppSettings): List<String> {
    val onList = (
        settings.editorBarOrder.filter { expressibleOnBar(it) } +
            editorBarDefaultIds.filter { expressibleOnBar(it) && it !in settings.editorBarOrder }
        ).distinct()
    // 分组不受隐藏影响；其余按 hidden 过滤
    val afterHidden = onList.filterNot { it !in editorGroupIds && it in settings.editorBarHidden }
    val groups = afterHidden.filter { it in editorGroupIds }
    val others = afterHidden.filter { it !in editorGroupIds }
        .take((EDITOR_BAR_MAX - groups.size).coerceAtLeast(0))
    return afterHidden.filter { it in groups || it in others }
}

/**
 * 底栏**实际显示**的那排（也就是「在底栏上」的最终答案，面板的互斥 filter 用它）。
 *
 * 没选任何额外的非分组项时，就只剩两个分组 —— 不会变成空胶囊。
 */
internal fun editorBarVisibleIds(settings: AppSettings): List<String> {
    val usable = { id: String -> id != "history" || settings.revisionEnabled }
    val chosen = editorBarChosen(settings)
    // 版本历史关掉时不参与；这时把空出来的名额留给后面一个（顺序不变）
    if (chosen.all(usable)) return chosen
    val picked = chosen.filter(usable)
    val rest = chosen.filterNot(usable)
    val donors = editorBarDefaultIds.filter { it !in chosen && usable(it) }
    return (picked + donors.take(rest.size)).distinct()
}

/**
 * 底栏上「占用了位置」的全部 id：一级按钮 + **分组里那些项**。
 *
 * 「笔记操作」面板与「笔记操作项」列表靠它做互斥 —— 放进「插入」「导出」的操作
 * 也算已经在底栏上了（在那颗分组按钮的小菜单里）。
 */
internal fun editorBarItemsOnBar(settings: AppSettings): List<String> =
    editorBarVisibleIds(settings).flatMap { id ->
        if (id in editorGroupIds) listOf(id) + groupChildren(id) else listOf(id)
    }

/**
 * 配置列表里用的**静态**标签（不带笔记状态）。
 *
 * 编辑器「笔记操作」面板里，同一个 id 的文案会随当前笔记变
 * （「加入收藏 / 取消收藏」「移到回收站 / 删除笔记」…）；
 * 但设置页是在**没有具体笔记**的情况下配置这些按钮，所以需要这版静态文案。
 */
internal fun editorActionLabel(id: String): String = when (id) {
    "star" -> "加入收藏"
    "table" -> "插入表格"
    "draw" -> "手绘涂鸦"
    "record" -> "录音"
    "camera" -> "拍照插入图片"
    "find" -> "查找与替换"
    "history" -> "版本历史"
    "pdf" -> "导出为 PDF"
    "html" -> "导出为 HTML"
    "duplicate" -> "复制笔记"
    "delete" -> "删除笔记"
    "todo" -> "转待办清单"
    "reminder" -> "设置提醒"
    "calendar" -> "添加到日历"
    "folder" -> "移动到"
    "tag" -> "标签"
    "style" -> "样式"
    "pin" -> "置顶"
    "image" -> "图片"
    else -> id
}

/** 配置列表里用的静态图标（与 [editorActionLabel] 配套）。 */
internal fun editorActionIcon(id: String): ImageVector = when (id) {
    "star" -> MiuixIcons.Symbol.Starred.toImageVector()
    "table" -> MiuixIcons.Symbol.ListView.toImageVector()
    "draw" -> XunjiHandwriteIcon
    "record" -> MiuixIcons.Symbol.Mic.toImageVector()
    "camera" -> MiuixIcons.Symbol.Photos.toImageVector()
    "find" -> MiuixIcons.Symbol.Search.toImageVector()
    "history" -> MiuixIcons.Symbol.Undo.toImageVector()
    "pdf", "html" -> MiuixIcons.Symbol.Download.toImageVector()
    "duplicate" -> MiuixIcons.Symbol.Copy.toImageVector()
    "delete" -> MiuixIcons.Symbol.Delete.toImageVector()
    "todo" -> MiuixIcons.Symbol.Tasks.toImageVector()
    "reminder" -> MiuixIcons.Symbol.Alarm.toImageVector()
    "calendar" -> MiuixIcons.Symbol.Schedule.toImageVector()
    "folder" -> MiuixIcons.Symbol.Folder.toImageVector()
    "tag" -> MiuixIcons.Symbol.Bookmark.toImageVector()
    "style" -> MiuixIcons.Symbol.EditSubtitle.toImageVector()
    "pin" -> MiuixIcons.Symbol.Pin.toImageVector()
    "image" -> MiuixIcons.Symbol.Photos.toImageVector()
    else -> MiuixIcons.Symbol.More.toImageVector()
}

/**
 * 「底栏按钮」列表的顺序：在底栏上的在前，其余候选补在后面。
 *
 * 候选 = **不分组里的操作** + 两个分组自己 —— 分组里的项一律不单独列出。
 */
internal fun editorBarManageOrder(settings: AppSettings): List<String> {
    val chosen = editorBarChosen(settings)
    val candidates = editorActionIds.filter { groupOf(it) == null } + editorGroupIds
    return chosen.filter { it in candidates } + candidates.filter { it !in chosen }
}

/** 打开 / 关掉某个操作在底栏上的显示（分组不接受关闭，见 [editorBarChosen]）。 */
internal fun editorBarToggle(settings: AppSettings, id: String, on: Boolean): AppSettings {
    val order = settings.editorBarOrder
        .filter { expressibleOnBar(it) }
        .toMutableList()
    // 分组永不进 hidden（顺手把历史脏数据清掉）
    val hidden = settings.editorBarHidden.filterNot { it in editorGroupIds }.toMutableList()
    if (on) {
        if (id !in order) order.add(id)
        hidden.remove(id)
    } else {
        order.remove(id)
        if (id !in hidden) hidden.add(id)
    }
    return settings.copy(editorBarOrder = order, editorBarHidden = hidden)
}

/**
 * 底栏拖动排序。
 *
 * 只允许在「在底栏上」的那排里换位 —— 隐藏的沉在列表底部，**不接受拖动**。
 * （以前的做法是「拖一个没开的项就顺手把它放到低栏」，但隐藏项沉底以后那条会变得很怪：
 * 拖一下它会先跳进上面那排，再被拖了几行的步数挤得乱走。所以改成：先点开关打开，再拖。）
 * 另外底栏名额是按顺序取的（见 [editorBarChosen]），顺序只在「已在底栏上」的集合里换，
 * 不会因为拖动去挤掉别人的名额。
 */
internal fun editorBarMove(settings: AppSettings, id: String, delta: Int): AppSettings {
    // ⚠️ 关键：在**列表里显示的那个顺序**上换位，而不是只在「底栏那排」上换。
    // 原来用的是 editorBarChosen（只有底栏上那几项）⇒ 拖一个**关掉的**项时 index < 0
    // → 直接 return，界面上「拖了没反应」（用户反馈的「不能拖动排序」就是这个）。
    // 列表展示的顺序 = editorBarManageOrder（在底栏的在前、关掉的在后），与眼睛看到的完全一致。
    val display = editorBarManageOrder(settings)
    val chosen = editorBarChosen(settings)
    // 「沉底」那批 = 不在底栏上的（含两个分组）
    val hidden = editorActionIds.filter { it !in chosen } + editorGroupIds.filter { it !in chosen }
    val moved = moveWithinGroup(display, hidden, id, delta)
    // 换位只在**看得见的这些行**之间发生，写回时套回它们在完整顺序里占的位置
    val merged = applyOrderSubset(editorBarManageOrder(settings), moved)
    // 底栏实际显示哪几项仍由 editorBarChosen 决定（按 editorBarOrder 的顺序取），
    // 所以整份写回 order 是安全的：底栏那几项本来就排在 display 的前面。
    return settings.copy(
        editorBarOrder = merged,
        editorBarHidden = hidden,
    )
}

/** 打开 / 关掉某个操作在「笔记操作」面板里的显示。 */
internal fun noteMenuToggle(settings: AppSettings, id: String): AppSettings {
    val hidden = if (id in settings.noteMenuHidden) {
        settings.noteMenuHidden - id
    } else {
        settings.noteMenuHidden + id
    }
    // 顺手把完整顺序落进 order：以后新增操作也不会因为「没记过」而被丢掉
    return settings.copy(noteMenuOrder = noteMenuFullOrder(settings), noteMenuHidden = hidden)
}

/**
 * 「笔记操作项」管理列表里显示哪些行。
 *
 * **只显示「笔记操作」面板里可能出现的那几项** ——
 *   · 已经合进「插入」「导出」两个分组的操作（表格 / 图片 / 拍照 / 录音 / PDF / HTML / 复制笔记）
 *     不在这里单独占行（它们在底栏那颗分组按钮的小菜单里，面板里也不会出现）；
 *   · 正摆在底栏上的单独特配置（样式 / 置顶 / 标签…）同样不列（它们在底栏，不在面板）。
 * 想把这些挪进面板，就去「底栏按钮」里把它们关掉（那边是全集）。
 * 这样两边看到的东西一致，不会出现「开关开着、实际却不显示」的迷惑行。
 */
internal fun noteMenuManageOrder(settings: AppSettings): List<String> =
    noteMenuFullOrder(settings)
        .filterNot { it in editorBarItemsOnBar(settings) }
        .filter { it != "history" || settings.revisionEnabled }

/** 面板拖动排序（记得把登记表里还漏的补在末尾，别拖一次就丢项）。 */
internal fun noteMenuMove(settings: AppSettings, id: String, delta: Int): AppSettings {
    // ⚠️ 这里算的是**列表里看得见的那几行**（noteMenuManageOrder 会滤掉已经摆在底栏上的项），
    // 而且隐藏的沉在下面那排 —— 所以：
    //  1. 用 moveWithinGroup 只跟同组邻居换位，拖动不会跨过那排隐藏项；
    //  2. 写回时用 applyOrderSubset 把新顺序套回它们在完整顺序里占的那几个位置，
    //     看不见的项原地不动（不然拖一次就会把底栏上那些的顺序挤乱）。
    val display = noteMenuManageOrder(settings)
    val moved = moveWithinGroup(display, settings.noteMenuHidden, id, delta)
    val merged = applyOrderSubset(noteMenuFullOrder(settings), moved)
    return settings.copy(noteMenuOrder = merged + editorActionIds.filter { it !in merged })
}


// —— 划词浮层的按钮 ——
// 主排：图标 + 小字（和一加那排一个用法）
// internal：设置页的「划词浮层按钮」也要用同一份名单来渲染开关列表
internal val selectionBarIds =
    listOf("copy", "cut", "paste", "selectAll", "format", "excerpt", "todo", "speak", "share", "delete")

// 「格式」排：纯文字（正文是纯文本，格式就是往文字里写 Markdown 标记）
/** 「段落样式」5 档（对照 memo-notes：标题 / 小标题 / 副标题 / 正文 / 等宽）。 */
private val paragraphStyleLabels = listOf("正文", "标题", "小标题", "副标题", "等宽")

/** 「字符格式」一栏（点一下包一层 Markdown 标记）。 */
private val charFormatLabels = listOf("加粗", "斜体", "下划线", "删除线", "高亮", "代码")

/** 「列表与缩进」一栏。 */
private val listIndentLabels = listOf("无序", "有序", "待办", "引用", "减缩进", "加缩进")

private val formatBarIds = listOf(
    // 对齐小米笔记的 editor_action_*（它 30 项，我们把能在纯文本里干净表达的都做上）
    // 「返回」不在这里 —— 它固定在浮层左端、不参与滚动（见渲染处）
    "heading", "bold", "italic", "underline", "strike", "highlight", "code",
    "list", "ordered", "checkbox", "quote", "moreFormat",
)

/** 「更多」二级排：用得少的那几项（方案A：主排从 15 项收到 11 项，常用的一眼都在）。 */
private val formatMoreBarIds = listOf("hr", "link", "indent", "outdent", "moreBack")

/** 划词浮层按钮的完整顺序：设置里记过的在前，没记过的补末尾（和底栏标签同一套口径）。 */
internal fun selectionBarFullOrder(settings: AppSettings): List<String> =
    settings.selectionBarOrder.filter { it in selectionBarIds } +
        selectionBarIds.filter { it !in settings.selectionBarOrder }

@Composable
private fun SelectionBarButton(
    id: String,
    speaking: Boolean,
    onClick: () -> Unit,
    /**
     * 「格式」那一排专用：**纯文字、宽度按内容自适应**。
     *
     * 主排是「图标 + 两字小标签」，按固定 32dp 排得整齐；
     * 但格式排是纯文字、而且有「下划线」「选择框」这种三字标签 ——
     * 套 32dp 就会**折行**成「下/划线」，整排变成两行高（用户截图反馈）。
     * 所以格式排改成本模式：宽度随文字走（左右各 10dp 内边距）、单行不换行。
     */
    textOnly: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    // 删除那颗用警示色，别跟旁边几颗长得一样
    val tint = if (id == "delete") MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    val icon = selectionBarIcon(id, speaking)
    Column(
        modifier = Modifier
            .then(
                if (textOnly) {
                    // 不设宽：由文字撑开（padding 放在 clickable 之后 = 内边距，点击区含它）
                    Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        haptics.tap(); onClick()
                    }.padding(horizontal = 11.dp)
                } else {
                    Modifier.width(XunjiBar.selectionButtonWidth).height(38.dp)
                        .clip(RoundedCornerShape(10.dp)).clickable {
                            haptics.tap(); onClick()
                        }
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null && !textOnly) {
            Icon(
                imageVector = icon,
                contentDescription = selectionBarLabel(id),
                modifier = Modifier.size(17.dp),
                tint = tint,
            )
            Spacer(Modifier.height(1.dp))
        }
        Text(
            text = selectionBarLabel(id),
            style = MiuixTheme.textStyles.footnote1.copy(fontSize = if (textOnly || icon == null) 12.sp else 9.sp),
            color = tint,
            // 关键：单行不换行，宁可让它宽一点
            maxLines = 1,
            softWrap = false,
        )
    }
}

internal fun selectionBarLabel(id: String): String = when (id) {
    "copy" -> "复制"
    "cut" -> "剪切"
    "paste" -> "粘贴"
    "selectAll" -> "全选"
    "format" -> "格式"
    "excerpt" -> "摘录"
    "todo" -> "待办"
    "speak" -> "朗读"
    "share" -> "分享"
    "delete" -> "删除"
    "heading" -> "标题"
    "bold" -> "加粗"
    "italic" -> "斜体"
    "underline" -> "下划线"
    "strike" -> "删除线"
    "highlight" -> "高亮"
    "code" -> "代码"
    "list" -> "列表"
    "ordered" -> "有序"
    // 「选择框」三字太宽，缩成「勾选」—— 这样格式排整排能塞进屏幕、不用横滑（方案A 的收尾）
    "checkbox" -> "勾选"
    "quote" -> "引用"
    "hr" -> "分隔线"
    "link" -> "链接"
    "moreFormat" -> "更多"
    "moreBack" -> "返回"
    "indent" -> "缩进"
    "outdent" -> "减缩进"
    "back" -> "返回"
    else -> id
}

internal fun selectionBarIcon(id: String, speaking: Boolean): ImageVector? = when (id) {
    "copy" -> MiuixIcons.Symbol.Copy.toImageVector()
    "cut" -> MiuixIcons.Symbol.Cut.toImageVector()
    "paste" -> MiuixIcons.Symbol.PasteEditPoint.toImageVector()
    "selectAll" -> MiuixIcons.Symbol.SelectAll.toImageVector()
    "format" -> MiuixIcons.Symbol.EditSubtitle.toImageVector()
    "excerpt" -> MiuixIcons.Symbol.QuickNotes.toImageVector()
    "todo" -> MiuixIcons.Symbol.Tasks.toImageVector()
    "speak" -> if (speaking) MiuixIcons.Symbol.Pause.toImageVector() else MiuixIcons.Symbol.Read.toImageVector()
    "share" -> MiuixIcons.Symbol.Share.toImageVector()
    "delete" -> MiuixIcons.Symbol.Delete.toImageVector()
    // 「返回」只留文字：那一排其它项也都是纯文字，多一个 ✕ 图标反而显得突兀
    "moreFormat" -> MiuixIcons.Symbol.More.toImageVector()
    "back" -> null
    "moreBack" -> null
    else -> null
}


/**
 * 横滑选行（对齐一加笔记的划词方式）。
 *
 * 在正文**任意一行**上横向滑动（左滑右滑都认）：
 *  · 立刻选中那一整行；
 *  · 手指不松继续上下移动 → 选区逐行扩展；
 *  · 松手后选区留着，底下的划词浮层（复制/剪切/格式/待办/朗读/分享/删除）自动浮上来。
 *
 * 为什么只认「横向为主」：页面本身是竖向滚动的，只有横向开局才不和滚动打架。
 * 一旦判定为横向，后续 pointer change 全部 consume ——
 * 父级 verticalScroll 收不到位移（不会一边选行一边把页面滚走），
 * 输入框自己的「点一下定位光标」也会因手势被判成拖动而取消（不会顺手弹键盘）。
 */
private fun Modifier.xunjiSwipeLineSelect(
    textState: androidx.compose.runtime.MutableState<TextFieldValue>,
    layoutState: androidx.compose.runtime.MutableState<TextLayoutResult?>,
    wholeParagraph: Boolean,
    onBegin: () -> Unit,
    onLineStep: () -> Unit,
): Modifier = this.pointerInput(wholeParagraph) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var travelled = Offset.Zero
        var owning = false
        var anchorLine = -1
        var lastLine = -1

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break          // 松手：选区留在原地
            travelled += (change.position - change.previousPosition)

            val layout = layoutState.value
            if (!owning) {
                // 还没过阈值：先不表态，让输入框 / 滚动照常处理
                if (travelled.getDistance() < viewConfiguration.touchSlop * 1.2f) continue
                // 竖向为主 → 这是滚动手势，交还给页面
                if (abs(travelled.x) <= abs(travelled.y)) break
                if (layout == null || layout.lineCount <= 0) break
                owning = true
                anchorLine = layout.getLineForVerticalPosition(down.position.y)
                    .coerceIn(0, layout.lineCount - 1)
                lastLine = anchorLine
                onBegin()
            }

            if (layout != null && layout.lineCount > 0) {
                val currentLine = layout.getLineForVerticalPosition(change.position.y)
                    .coerceIn(0, layout.lineCount - 1)
                if (currentLine != lastLine) {
                    lastLine = currentLine
                    onLineStep()
                }
                val from = min(anchorLine, currentLine)
                val to = max(anchorLine, currentLine)
                var start = layout.getLineStart(from)
                // visibleEnd = true：行尾的换行 / 空白不算进选区，复制出来不会多一个空行
                var end = layout.getLineEnd(to, visibleEnd = true).coerceAtLeast(start)
                if (wholeParagraph) {
                    // 整段档：把「行范围」扩到段落边界（上下各吃到空行为止）
                    val para = paragraphRange(textState.value.text, start, end)
                    start = para.first
                    end = para.last + 1
                }
                val next = textState.value.copy(selection = TextRange(start, end))
                if (next != textState.value) textState.value = next
            }
            change.consume()
        }
    }
}


/**
 * 查找命中高亮。
 *
 * 只改「怎么画」，不改文本本身 —— 所以 OffsetMapping.Identity 就够了
 * （选区偏移与原文一一对应，不需要做任何映射）。
 */
private class MatchHighlightTransformation(
    private val ranges: List<IntRange>,
    private val activeIndex: Int,
    private val normalColor: Color,
    private val activeColor: Color,
    /** 正文里的链接位置：画成主题色 + 下划线，让人看得出可以点。 */
    private val linkRanges: List<IntRange> = emptyList(),
    private val linkColor: Color = Color.Unspecified,
    /** 是否把 Markdown 标记渲染成样式（见 applyMarkdownStyles）。 */
    private val markdown: Boolean = false,
    private val markerColor: Color = Color.Unspecified,
    private val quoteColor: Color = Color.Unspecified,
    private val dimColor: Color = Color.Unspecified,
    private val baseFontSizeSp: Float = 16f,
    /**
     * 表格里那些「只是标记」的字符偏移（`|` 与分隔行的 `-`/`:`）。
     * 渲染时**等长换成空格**：屏幕上不再出现 `|`、`---`，而文本长度不变，
     * 所以 [OffsetMapping.Identity] 依旧成立 —— 光标 / 选区 / 查找 / 点表格都不用做偏移映射。
     */
    private val tableMarks: Set<Int> = emptySet(),
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty() && linkRanges.isEmpty() && !markdown && tableMarks.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        // 有表格标记时要**重建** AnnotatedString（逐段 append，标记段换成等长空格）；
        // 没有就沿用原来的 Builder(text)（保住 text 自带的 span）。
        val builder = if (tableMarks.isEmpty()) {
            AnnotatedString.Builder(text)
        } else {
            AnnotatedString.Builder().also { b ->
                val raw = text.text
                var i = 0
                while (i < raw.length) {
                    val marked = i in tableMarks
                    var j = i
                    while (j < raw.length && ((j in tableMarks) == marked)) j++
                    if (marked) b.append(" ".repeat(j - i)) else b.append(raw.substring(i, j))
                    i = j
                }
            }
        }
        // Markdown 先铺（在最底层），链接与查找高亮后加 —— 后加的样式会盖住底层的同属性
        if (markdown) {
            applyMarkdownStyles(
                builder = builder,
                text = text.text,
                markerColor = markerColor,
                quoteColor = quoteColor,
                dimColor = dimColor,
                baseFontSizeSp = baseFontSizeSp,
            )
        }
        linkRanges.forEach { range ->
            val end = (range.last + 1).coerceAtMost(text.length)
            if (range.first in 0 until end) {
                builder.addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    range.first,
                    end,
                )
            }
        }
        ranges.forEachIndexed { index, range ->
            val end = (range.last + 1).coerceAtMost(text.length)
            if (range.first in 0 until end) {
                builder.addStyle(
                    SpanStyle(background = if (index == activeIndex) activeColor else normalColor),
                    range.first,
                    end,
                )
            }
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

/**
 * 把正文里的表格画成「一张真表格」的观感：表头灰底 + 网格线。
 *
 * 坐标全部取自 [layout]（正文那次文本布局的结果），所以**永远和文字严格对齐** ——
 * 中文在等宽字体里会走 fallback，自己按字号算字宽必错，这里不自己算。
 *
 * 局限（这套方案的天花板，先写下来免得以后误判）：
 * 列宽由每行文字长度决定，所以各行的竖线位置**可能不齐**。这是「表格 = 正文 Markdown 文本」
 * 的固有结果。要做到参考实现（memo-notes）那种铁板一块的规整网格，得把表格从文本流里
 * 拿出来当 ReplacementSpan 自绘 —— 代价是光标连贯性、选区、查找、撤销全都要重做，
 * 对一个「一个 BasicTextField 装全文」的纯文本编辑器来说不划算。
 */
private fun DrawScope.drawTableGrid(
    blocks: List<List<TableRowSpan>>,
    layout: TextLayoutResult?,
    headerFill: Color,
    lineColor: Color,
    strokePx: Float,
) {
    if (layout == null || blocks.isEmpty()) return
    val textLen = layout.layoutInput.text.length
    fun yTop(span: TableRowSpan): Float =
        layout.getLineTop(layout.getLineForOffset(span.start.coerceIn(0, textLen)))
    fun yBottom(span: TableRowSpan): Float =
        layout.getLineBottom(layout.getLineForOffset(span.start.coerceIn(0, textLen)))
    fun xOf(offset: Int): Float =
        layout.getBoundingBox(offset.coerceIn(0, textLen)).left

    blocks.forEach { block ->
        if (block.isEmpty()) return@forEach
        // ⚠️ 这里取到的是**竖线条数**，不是列数：N 列有 N+1 条竖线。
        // 之前直接把它当列数用，于是 colW = 宽/条数 偏小、循环也只画到第「条数」条线 ——
        // 结果**右边界那条线漏画**、而且各列看起来不均（实测灰底伸到 790px、竖线只到 760px）。
        val pipes = block.maxOfOrNull { it.pipes.size } ?: 0
        val cols = (pipes - 1).coerceAtLeast(1)
        if (pipes < 2) return@forEach

        // 折行兜底：表格文字一旦超出屏幕（正文字号调到最大、或单元格里写了很长的内容），
        // 一行会折成多个视觉行 —— 那时「一行 = 一条横线」的前提就没了，网格必然错位。
        // 这种情况**不画网格**（退回纯文本观感），而不是画一张错位的图。
        val wrapped = block.any { span ->
            val from = span.start.coerceIn(0, textLen)
            val to = span.end.coerceIn(0, textLen)
            layout.getLineForOffset(from) != layout.getLineForOffset(to)
        }
        if (wrapped) return@forEach

        // ⚠️ 关键：**所有行共用同一套列边界**。
        // 每列取「各行里最靠右」的那条 `|` 位置 —— 取 max 既能让竖线一张到底都对齐，
        // 又保证线一定落在每行文字的**右侧**（不会从字里穿过去）。
        //
        // 为什么不能逐行各画各的（上一版的 bug，用户截图里那一团错位的线）：
        // 各行的文字长短不同（表头「列1 列2 列3」比数据「1 2 3」长、空行最短），
        // 竖线位置逐行不同 ⇒ 竖线接不上；而横线是按整块宽度画的 ⇒ 出现悬空的横线。
        val bounds = FloatArray(pipes) { Float.NEGATIVE_INFINITY }
        block.forEach { span ->
            span.pipes.forEachIndexed { i, p ->
                val x = xOf(p)
                if (x > bounds[i]) bounds[i] = x
            }
        }
        val left = bounds[0]
        val right = bounds[pipes - 1]
        if (!left.isFinite() || !right.isFinite() || right <= left) return@forEach

        val top = yTop(block.first())
        val bottom = yBottom(block.last())

        // ① 表头灰底：第一行 +（紧跟其后的话）那条分隔行，连成**一整块**。
        //    分隔行在屏幕上是空白（标记都换成空格了），把它算进表头，观感才像「表头区」。
        val headLast = if (block.size > 1 && block[1].isDivider) 1 else 0
        val headBottom = yBottom(block[headLast.coerceAtMost(block.size - 1)])
        drawRect(
            color = headerFill,
            topLeft = Offset(left, top),
            size = Size(right - left, (headBottom - top).coerceAtLeast(0f)),
        )

        // ② 竖线：整块**通高**（从上到下一条到底）。
        //    位置**均匀分割**（而不是取各列 `|` 的实测 x）：单元格已经按等宽补齐，
        //    等宽字体下每列视觉宽度本来就相同 —— 均匀分割比逐字符 measured x 更贴合，
        //    也不会因为某个字符的边距误差让某一列显得更宽。
        // 画 cols+1 条（含右边界）：均匀分割，右边界那条就是表格右边线
        val colW = (right - left) / cols
        for (i in 0..cols) {
            val x = left + colW * i
            drawLine(lineColor, Offset(x, top), Offset(x, bottom), strokeWidth = strokePx)
        }

        // ③ 横线：每行行顶 + 一条底线，横跨整表宽度。
        //    分隔行那一行的「行顶线」不画 —— 它在表头灰底内部，
        //    画出来会在灰底中间划一道，把整块表头切成两半。
        block.forEach { span ->
            if (span.isDivider && span !== block.first()) return@forEach
            val y = yTop(span)
            drawLine(lineColor, Offset(left, y), Offset(right, y), strokeWidth = strokePx)
        }
        drawLine(lineColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = strokePx)
    }
}

/**
 * 找出正文里所有 http / https 链接的字符区间。
 *
 * 结尾刻意把中文标点（，。；！？、书名号括号等）排掉 ——
 * 中文笔记里链接后面紧跟一个句号是常态，不排掉就会把句号也当成链接的一部分。
 */
private fun httpLinkRanges(text: String): List<IntRange> {
    if (!text.contains("http")) return emptyList()
    // 竖线要排掉：Markdown 表格的单元格里，URL 后面紧跟 `|`，
    // 不排的话会把分隔符也吞进链接（导出 HTML 时那条表格就散了）
    return Regex("https?://[^ ，。；：！？、（）【】「」《》|]+")
        .findAll(text)
        .map { it.range }
        .toList()
}

/**
 * 全屏图片查看器：双指缩放 + 拖动 + 双击放大。
 *
 * 底部两个按钮：删除这张图 / 关闭。单击空白也能关（看图的常见习惯）。
 */
@Composable
private fun ImageViewerDialog(
    file: java.io.File,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    var imageScale by remember { mutableFloatStateOf(1f) }
    var imageOffset by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalXunjiHaptics.current

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        // decorFitsSystemWindows = false：看图是全屏黑底，铺满（含状态栏区域）才对
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                // 双指缩放 + 拖动：放大后才有得拖，缩到 1x 就归位
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (imageScale * zoom).coerceIn(1f, 6f)
                        imageScale = next
                        imageOffset = if (next > 1f) imageOffset + pan else Offset.Zero
                    }
                }
                // 双击放大 / 再双击还原；单击关掉
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptics.tap()
                            if (imageScale > 1.2f) {
                                imageScale = 1f
                                imageOffset = Offset.Zero
                            } else {
                                imageScale = 2.5f
                            }
                        },
                        onTap = { onClose() },
                    )
                },
        ) {
            NoteImage(
                file = file,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = imageScale,
                        scaleY = imageScale,
                        translationX = imageOffset.x,
                        translationY = imageOffset.y,
                    ),
                contentScale = ContentScale.Fit,
                requestedPx = 2048,
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
                    .xunjiBarSurface(backdrop = null, corner = 24.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "删除这张图片",
                    style = MiuixTheme.textStyles.main,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.tap()
                            onDelete()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
                Text(
                    text = "关闭",
                    style = MiuixTheme.textStyles.main,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.tap()
                            onClose()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/**
 * 编辑器底部的查找替换面板。
 *
 * 两行：第一行「关键词 + n/m + 上一条/下一条 + 展开替换 + 关闭」，
 * 展开后第二行「替换为 + 替换 + 全部替换」。
 * 材质和划词浮层、底部工具栏同一套（玻璃档是 SoftGlass，无材质档是卡片底色）。
 */
@Composable
private fun FindReplaceBar(
    modifier: Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    replaceText: String,
    onReplaceChange: (String) -> Unit,
    matchCount: Int,
    currentIndex: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    backdrop: com.haooz.softglass.backdrop.backdrops.LayerBackdrop?,
) {
    val haptics = LocalXunjiHaptics.current
    val fieldBg = MiuixTheme.colorScheme.surfaceContainerHigh

    @Composable
    fun findField(
        value: String,
        onValue: (String) -> Unit,
        hint: String,
        modifier: Modifier,
    ) {
        Box(
            modifier = modifier
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fieldBg)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = MiuixTheme.textStyles.main.copy(
                    color = MiuixTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box {
                        inner()
                        if (value.isEmpty()) {
                            Text(
                                text = hint,
                                style = MiuixTheme.textStyles.main,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                },
            )
        }
    }

    Column(
        modifier = modifier
            // 它现在挂在**顶栏**那个位置（见 XunjiTopBarBandHost 那段）：让开状态栏。
            // 原来那套「imePadding + navigationBarsPadding + 贴底 8dp」是贴屏幕底部时的口径，
            // 挪到顶栏就用不到了。
            .statusBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .xunjiBarSurface(backdrop)
            .padding(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            findField(
                value = query,
                onValue = onQueryChange,
                hint = "查找",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (matchCount == 0) {
                    if (query.isEmpty()) "" else "无"
                } else {
                    "${currentIndex.coerceIn(0, matchCount - 1) + 1}/$matchCount"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = {
                    haptics.tap()
                    onPrev()
                },
                backgroundColor = Color.Transparent,
                minWidth = 36.dp,
                minHeight = 40.dp,
                enabled = matchCount > 0,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.ExpandLess.toImageVector(),
                    contentDescription = "上一条",
                    modifier = Modifier.size(20.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onNext()
                },
                backgroundColor = Color.Transparent,
                minWidth = 36.dp,
                minHeight = 40.dp,
                enabled = matchCount > 0,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.ExpandMore1.toImageVector(),
                    contentDescription = "下一条",
                    modifier = Modifier.size(20.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onToggleExpand()
                },
                backgroundColor = Color.Transparent,
                minWidth = 36.dp,
                minHeight = 40.dp,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Replace.toImageVector(),
                    contentDescription = "替换",
                    modifier = Modifier.size(20.dp),
                    tint = if (expanded) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                )
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    onClose()
                },
                backgroundColor = Color.Transparent,
                minWidth = 36.dp,
                minHeight = 40.dp,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "关闭查找",
                    modifier = Modifier.size(20.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                findField(
                    value = replaceText,
                    onValue = onReplaceChange,
                    hint = "替换为",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "替换",
                    style = MiuixTheme.textStyles.main,
                    color = if (matchCount > 0) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = matchCount > 0) {
                            haptics.tap()
                            onReplaceOne()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                Text(
                    text = "全部替换",
                    style = MiuixTheme.textStyles.main,
                    color = if (matchCount > 0) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = matchCount > 0) {
                            haptics.tap()
                            onReplaceAll()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}


/**
 * 把一个「行范围」扩到它所在的自然段（段落之间以空行分隔）。
 *
 * 这是「整段」档的核心：横滑落在哪一行，就把那一行所在的一整段都选上 ——
 * 往上、往下各吃到空行（或文本开头 / 结尾）为止。
 * 如果整篇都没有空行，那整篇就是一段，选出来就是全部 —— 这也是为什么
 * 建议长笔记用空行分段：分段的粒度就是你横滑一次拿到的粒度。
 */
private fun paragraphRange(text: String, fromOffset: Int, toOffset: Int): IntRange {
    // 每一行的起始偏移
    val starts = ArrayList<Int>()
    starts.add(0)
    text.forEachIndexed { index, c -> if (c == '\n') starts.add(index + 1) }
    if (starts.size == 1) return fromOffset.coerceAtLeast(0)..toOffset.coerceAtLeast(0)

    fun lineOf(offset: Int): Int {
        var lo = 0
        var hi = starts.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (starts[mid] <= offset) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun lineText(i: Int): String {
        if (i !in starts.indices) return ""
        val end = if (i + 1 < starts.size) starts[i + 1] - 1 else text.length
        return text.substring(starts[i], end.coerceAtMost(text.length))
    }

    var first = lineOf(fromOffset.coerceIn(0, text.length))
    var last = lineOf(toOffset.coerceIn(0, text.length))
    while (first > 0 && lineText(first - 1).isNotBlank()) first--
    while (last + 1 < starts.size && lineText(last + 1).isNotBlank()) last++

    val start = starts[first]
    val end = (if (last + 1 < starts.size) starts[last + 1] - 1 else text.length) - 1
    return start..end.coerceAtLeast(start)
}


/** 格式标记的中文名（写日志用，跟按钮标签一致）。 */
private fun markName(mark: String): String = when (mark) {
    "**" -> "加粗"
    "*" -> "斜体"
    "~~" -> "删除线"
    else -> mark
}

/** 整行前缀的中文名。 */
private fun prefixName(prefix: String): String = when (prefix) {
    "## " -> "标题"
    "- " -> "列表"
    "> " -> "引用"
    else -> prefix
}

/**
 * 日志里显示的一小段原文。
 *
 * 换行 / 制表符在日志里会断行，统一换成可见符号；太长就截断 ——
 * 日志是给人扫的，不是存档。
 */
private fun brief(text: String, limit: Int = 60): String {
    val flat = text.replace("\n", "⏎").replace("\t", "→")
    return if (flat.length <= limit) flat else flat.take(limit) + "…"
}

/** 划词浮层按钮的连点防抖窗口（毫秒）。 */
private const val BAR_ACTION_COOLDOWN_MS = 800L


/**
 * 把 Markdown 标记「画」成样式（**不改文本，也不动选区偏移**）。
 *
 * 只做视觉：正文存的还是纯文本，Markdown 导出/导入、查找替换、划词全都不受影响。
 * 认的语法（够用就行，不做完整 Markdown 解析器）：
 *  · 行首 `# ` / `## ` / `### ` —— 标记缩小淡化，后面整行变大变粗（标题感）
 *  · 行首 `- ` / `* ` / `+ ` / `1. ` / `> ` —— 标记染成主题色（引用则整行用次要色）
 *  · 行内 `**粗**` / `*斜*` / `~~删~~` / `` `等宽` `` —— 内容套对应样式，标记本身淡化
 */
internal fun applyMarkdownStyles(
    builder: AnnotatedString.Builder,
    text: String,
    markerColor: Color,
    quoteColor: Color,
    dimColor: Color,
    baseFontSizeSp: Float,
) {
    if (text.isEmpty()) return

    // ——— 逐行：行首标记 ———
    // ``` 围栏内的行（= 等宽段落）要整行等宽，所以跨行记一个状态。
    var inFence = false
    var lineStart = 0
    while (lineStart <= text.length) {
        val nl = text.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) text.length else nl
        if (lineEnd > lineStart) {
            val line = text.substring(lineStart, lineEnd)
            // —— 代码块（``` 围栏）——
            // 这一段就是「等宽段落」：整行等宽 + 淡底；围栏那两行本身也淡化（它是标记）。
            // 对照 memo-notes 的 5 档段落样式里的「等宽」档。
            val fenceLine = line.trimStart().startsWith("```")
            val inFenceBlock = inFence || fenceLine
            if (fenceLine) inFence = !inFence
            if (inFenceBlock &&
                !line.trimStart().startsWith("|")   // 表格行另有处理，别叠两层
            ) {
                builder.addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = markerColor.copy(alpha = 0.07f),
                        color = if (fenceLine) markerColor else Color.Unspecified,
                    ),
                    lineStart,
                    lineEnd,
                )
            }
            // 表格行：整行以 `|` 开头（Markdown 表格语法）→ 等宽字体 + 淡底，
            // 让它在正文里"看起来像一块表"，但不动布局（见下方说明）
            if (!inFenceBlock && line.trimStart().startsWith("|")) {
                val trimOffset = line.indexOf('|')
                // 表格行：仍然用等宽字体（列才对得齐），但**不再铺淡底** ——
                // 底色与网格线交给正文里那层 Canvas 画（见 drawTableGrid），
                // 画出来才像一张「真表格」，而不是一段加底的文字。
                builder.addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace),
                    lineStart + trimOffset,
                    lineEnd,
                )
            }
            // 标题：`# ` 到 `###### `（围栏内不当标题处理）
            val hashes = if (inFenceBlock) 0 else line.takeWhile { it == '#' }.length
            if (hashes in 1..6 && line.length > hashes && line[hashes] == ' ') {
                val markerEnd = (lineStart + hashes + 1).coerceAtMost(lineEnd)
                builder.addStyle(
                    SpanStyle(color = markerColor, fontSize = (baseFontSizeSp * 0.82f).sp),
                    lineStart,
                    markerEnd,
                )
                builder.addStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = when (hashes) {
                            1 -> (baseFontSizeSp * 1.32f).sp
                            2 -> (baseFontSizeSp * 1.18f).sp
                            else -> (baseFontSizeSp * 1.06f).sp
                        },
                    ),
                    markerEnd,
                    lineEnd,
                )
            } else if (!inFenceBlock && (line.startsWith("> ") || line == ">")) {
                // 引用：标记染色，整行用次要色（"侧边条"的感觉靠颜色区分）
                builder.addStyle(SpanStyle(color = markerColor), lineStart, (lineStart + 1).coerceAtMost(lineEnd))
                if (lineEnd > lineStart + 1) {
                    builder.addStyle(SpanStyle(color = quoteColor), lineStart + 1, lineEnd)
                }
            } else if (!inFenceBlock) {
                // 列表：`- ` / `* ` / `+ ` / `1. `
                val listMarker = when {
                    line.length >= 2 && (line[0] == '-' || line[0] == '*' || line[0] == '+') &&
                        line[1] == ' ' -> 2
                    else -> {
                        val digits = line.takeWhile { it.isDigit() }.length
                        if (digits in 1..9 && line.length > digits + 1 &&
                            (line[digits] == '.' || line[digits] == '、') && line[digits + 1] == ' '
                        ) {
                            digits + 2
                        } else {
                            0
                        }
                    }
                }
                if (listMarker > 0) {
                    builder.addStyle(
                        SpanStyle(color = markerColor, fontWeight = FontWeight.Bold),
                        lineStart,
                        (lineStart + listMarker).coerceAtMost(lineEnd),
                    )
                }
            }
        }
        if (nl < 0) break
        lineStart = nl + 1
    }

    // ——— 行内标记 ———
    addPairStyles(builder, text, markerColor, dimColor)
}

/** 行内成对标记：内容套样式 + 标记淡化。 */
private fun addPairStyles(
    builder: AnnotatedString.Builder,
    text: String,
    markerColor: Color,
    dimColor: Color,
) {
    // 注意顺序：先长后短（`**` 要在 `*` 之前，否则 `**粗**` 会被单个 `*` 抢先匹配）
    listOf(
        "**" to SpanStyle(fontWeight = FontWeight.Bold),
        "__" to SpanStyle(fontWeight = FontWeight.Bold),
        "~~" to SpanStyle(textDecoration = TextDecoration.LineThrough, color = dimColor),
        // 单 ~ = 下划线（小米也是这个口径：hover_underline = "MD: ~Text~"）
        "~" to SpanStyle(textDecoration = TextDecoration.Underline),
        "==" to SpanStyle(background = markerColor.copy(alpha = 0.35f)),
        "*" to SpanStyle(fontStyle = FontStyle.Italic),
        "`" to SpanStyle(fontFamily = FontFamily.Monospace),
    ).forEach { (mark, style) ->
        var searchFrom = 0
        while (searchFrom < text.length) {
            val start = text.indexOf(mark, searchFrom)
            if (start < 0) break
            val contentStart = start + mark.length
            val end = text.indexOf(mark, contentStart)
            // 找不到配对 / 空内容 / 跨行 —— 都不处理（宁可原样显示，也别把整篇搞乱）
            if (end < 0) break
            val segment = text.substring(contentStart, end)
            if (segment.isEmpty() || segment.contains('\n')) {
                searchFrom = contentStart
                continue
            }
            builder.addStyle(style, contentStart, end)
            builder.addStyle(SpanStyle(color = markerColor, fontSize = (0.85f).em), start, contentStart)
            builder.addStyle(SpanStyle(color = markerColor, fontSize = (0.85f).em), end, end + mark.length)
            searchFrom = end + mark.length
        }
    }
}
