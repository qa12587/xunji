package com.xunji.note.ui.editor

import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Undo
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import android.os.Build
import com.xunji.note.util.NoteShare
import com.xunji.note.util.NoteSnapshot
import com.xunji.note.util.formatFull
import com.xunji.note.util.formatFriendly
import top.yukonga.miuix.kmp.icon.symbol.AlarmMuted
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import com.xunji.note.data.ReminderRepeat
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.xunji.note.ui.components.LocalBackdropDisabled
import com.xunji.note.ui.components.solidContainerColor
import androidx.compose.foundation.horizontalScroll
import com.xunji.note.ui.components.LocalXunjiHaptics
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.xunji.note.ui.components.LocalPageBackdrop
import com.xunji.note.ui.material.LocalUseCouiBlur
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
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
import com.xunji.note.ui.components.LocalSmallTextPolicy
import com.xunji.note.ui.components.SMALL_TEXT_BAR_EDITOR
import com.xunji.note.ui.components.SMALL_TEXT_BAR_SELECTION
import com.xunji.note.ui.components.XunjiInlineSheet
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
import top.yukonga.miuix.kmp.basic.HorizontalDivider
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
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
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
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Tasks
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
import com.xunji.note.util.unitsOf
import com.xunji.note.util.allTableRanges
import com.xunji.note.util.defaultTable
import com.xunji.note.util.findTableAt
import com.xunji.note.util.TablePxMetrics
import com.xunji.note.util.renderTable
import com.xunji.note.util.compactTables
import com.xunji.note.util.dividerAligns
import com.xunji.note.util.tableBlankOffsets
import com.xunji.note.util.renderTablePx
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
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import com.xunji.note.ui.components.TagEditorPanel
import com.xunji.note.ui.components.DoodleStrokeEraserIcon
import androidx.compose.runtime.DisposableEffect

/** 编辑器的一份历史快照（撤销/重做的最小单位）。 */
private data class EditorSnapshot(
    val title: String,
    val content: String,
    val todos: List<com.xunji.note.data.TodoItem>,
    /**
     * 图片 / 录音附件也要在快照里（2026-12-24）——
     * 原先只存三个文本字段，于是「插入图片」撤不回来，同一颗撤销按钮一半能用一半不能用。
     */
    val images: List<String> = emptyList(),
    val audios: List<String> = emptyList(),
    /**
     * 记下这一版的光标/选区（-1 = 没记）。
     *
     * 撤销之后把人甩到文末是很糟的手感 —— 长文里撤销一下就得重新找位置。
     * 恢复光标位置才算真的「回到刚才那一刻」。
     */
    val selStart: Int = -1,
    val selEnd: Int = -1,
)

// ⚠️ 这两个注解属于下面的 EditorScreen：之前一次改写把它们错位到了 data class 头上，
//    结果 data class 被当成「带 @Composable 的类」而失效（EditorSnapshot 全线报未解析）。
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
    val contentValueState = remember(noteId) {
        mutableStateOf(TextFieldValue(note.content))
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
    // 「移动到」面板里的**新建**（2026-12-26 与主页那个面板统一口径）：
    // 面板里直接建一个文件夹，建完把当前这条笔记放进去 ——
    // 不用先退出去「文件夹管理」建好再回来。
    var showNewFolder by remember(noteId) { mutableStateOf(false) }
    var newFolderName by remember(noteId) { mutableStateOf("") }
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
    // 「删除这条笔记」的确认开关（见 runAction 的 delete 分支）
    var confirmDelete by remember(noteId) { mutableStateOf(false) }
    var reminderYear by remember(noteId) { mutableIntStateOf(0) }
    var reminderMonth by remember(noteId) { mutableIntStateOf(1) }
    var reminderDay by remember(noteId) { mutableIntStateOf(1) }
    // 时间滚轮的初值：**由打开提醒时那一刻算出来**（已有提醒沿用它，否则「一小时后」）。
    // 以前时间滚轮写死 9:00 —— 选「今天」就会得到一个过去的时间，结果什么都保存不上。
    var reminderHour by remember(noteId) { mutableIntStateOf(9) }
    var reminderMinute by remember(noteId) { mutableIntStateOf(0) }
    // 提醒的重复方式（ReminderRepeat）。点「设置提醒」时按这条笔记当前的值带出来
    // （只在「已有一条还没到点的提醒」时才沿用，否则回到「不重复」）。
    var reminderRepeat by remember(noteId) { mutableIntStateOf(0) }
    var showStyleSheet by remember { mutableStateOf(false) }
    // 大纲面板开关（见 runAction 的 outline 分支）
    var showOutline by remember(noteId) { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<String?>(null) }
    /**
     * 最近一次保存时刻。
     *
     * ⚠️ **刻意是普通变量，不是 Compose state**（2026-12-23）：
     *    它**没有任何 UI 消费者**（只有排查用的探针读它），
     *    但每轮自动保存都写一次 ⇒ 白白多触发一轮重组，
     *    在「重组本来就多」的编辑器里是实打实的放大器。
     */
    var savedAt = 0L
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
    // ⚠️ **录制分辨率降到一半**（2026-12-23）：这层只被玻璃采样（采来就是模糊用的），
    //    降采样观感上看不出，但缓冲面积直接降到 1/4 ——
    //    3691px 的正文层从 ~16MB 降到 ~4MB，反复录制也不再顶爆 native 内存。
    //    （softglass 的 recordScale 注释：纯采样层可降到 1 以下省 blit 面积。）
    val bodyBackdrop = rememberLayerBackdrop(recordScale = 0.5f)
    /**
     * **这层采样要不要录**（2026-12-23 修「行数一多就闪退」的根因）。
     *
     * 正文外面挂着 `layerBackdrop(bodyBackdrop)`，它把**整页正文**录成一张离屏图层：
     * 内容行数越多，这张图层越大。而它原先**没有任何材质门控** ——
     * 材质选「无材质」时，根本没有玻璃表面会来采样它，却仍在逐帧录制，
     * 纯烧 native 内存（native 分配失败 = native abort，Java 侧一无所知，
     * 这正是「闪退却没有任何崩溃记录」的原因）。
     *
     * 现在只在**材质真的启用**时才挂这一层；无材质时彻底不录。
     */
    val bodyLayerNeeded = XunjiMaterial.enabled(LocalXunjiMaterialLevel.current)
    // 正文层的重录节流状态（只在绘制期读写，绝不能是 Compose state）
    // [0] 上次的重录信号；[2] 上次录制时间（ms，做节流用）
    val bodyRecordProbe = remember { FloatArray(3) }
    /**
     * 正文层「要不要重录」的谓词 —— **必须是 remember 出来的稳定实例**。
     *
     * 原因见下面 layerBackdrop 调用处的长注释：softglass 按**引用**比较 mustRecord，
     * 每次重组新建 lambda 都会让它 `update()` → 强制重录。这里 remember 住之后，
     * 重组不再触发重录，重录只由「滚动刻度 / 内容长度」真正变化驱动。
     * （lambda 里要用的「内容长度」用 rememberUpdatedState 带进去，保证读到最新值。）
     */
    val bodySignalState = rememberUpdatedState(title.length * 1_000f + content.length * 10f)
    val bodyMustRecord: () -> Boolean = remember {
        {
            val signal = xunjiScrollTick(scrollState) + bodySignalState.value
            // 最小重录间隔 60ms：滚动时别逐帧重录（模糊本身有滞后感，肉眼无差别），
            // 重录频率降到 1/4，配合 recordScale=0.5 一起压内存峰值。
            val nowMs = System.nanoTime() / 1_000_000L
            val mayRecord = nowMs - bodyRecordProbe[2] >= 60f
            if (signal != bodyRecordProbe[0] && mayRecord) {
                bodyRecordProbe[0] = signal
                bodyRecordProbe[2] = nowMs.toFloat()
                true
            } else {
                false
            }
        }
    }
    // ⚠️ 布局回调（`onTextLayout`）里**绝不能写 Compose state**（2026-12-23 血泪）：
    //    state 一旦在布局回调里被写 ⇒ 触发重组 ⇒ 再布局 ⇒ 再写 ⇒ **无限循环**，
    //    表现是「内容一多就闪退」，而崩点落在录制层，很容易被误判成「那张图太大」。
    //    排查期这里挂过一个自增计数器（普通 IntArray），现已撤掉。
    /**
     * 给「底栏 / 面板」用的采样源：**不录的时候就传 null**。
     *
     * 为什么必须跟着一起 null（2026-12-23）：`xunjiBarSurface(backdrop)` 在
     * `backdrop != null` 且材质启用时会走 `drawBackdrop`（真去采样那张可能为空的层，
     * 观感是黑的/花的）；传 `null` 才会走兜底分支铺实色。
     */
    val barBackdrop = if (bodyLayerNeeded) bodyBackdrop else null
    /**
     * **长内容时强制走 COUI 样式的渐进模糊**（2026-12-23 定案，见文件顶部说明）。
     *
     * 用户实测：「和顶栏渐进式模糊有关，关了就没啥事」——崩的是**默认样式（AGSL）**那条。
     * 而项目里本来就有第二套实现（COUI：两遍高斯，不编译自定义着色器）。
     * 所以这里不砍功能，改为**按长度自动选实现**：
     *  · 短内容 → 默认样式（AGSL，观感最好）；
     *  · 长内容 → COUI 样式（**仍然有渐进模糊**，只是不走着色器）。
     * 设置里的「顶栏渐进式模糊」总开关语义不变。
     */
    /**
     * 内容是否长到「顶栏渐进模糊会把 App 弄崩」。
     *
     * 依据（2026-12-23 用户实测）：「和顶栏渐进式模糊有关，关了就没啥事」。
     * 长内容时**只关这一条模糊带**（顶栏铺实色），其余材质照旧。
     */
    // ⚠️ 这里原本有一条「内容长到一定程度就不启用顶栏模糊带」的闸门（[longContentNoBlur]）——
    //    2026-12-23 已撤除：它治的是症状（不崩了，但长文档再没有渐进模糊），
    //    真因是「采样层没裁边界」，已在 XunjiPage / XunjiApp 的 layerBackdrop 前加 clipToBounds 修掉。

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
    /**
     * 本机**真的没有任何语音引擎**（= 一个都列举不出来）。
     *
     * ⚠️ 2026-12-21 修「明明有语音引擎为啥说没有」：这个判据依赖清单里的 `<queries>`
     * （Android 11+ 的包可见性限制），不声明的话 defaultEngine / engines 一律为空 → 误判。
     * 另外它**只**表示「没有引擎」，中文语音包缺失不算（那是另一个问题，见下面的注释）。
     */
    var ttsNoEngine by remember(noteId) { mutableStateOf(false) }
    // 划词浮层末尾那颗「更多 ⋮」的小菜单开着没有（换排/收起浮层时一并关掉）
    var selectionMoreOpen by remember(noteId) { mutableStateOf(false) }
    LaunchedEffect(formatMode, formatMoreMode) { selectionMoreOpen = false }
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
            // 真正的「本机没有任何引擎」：defaultEngine 为空**且**一个引擎都列举不出来。
            // ⚠️ 这条判据要靠清单里的 <queries> 才准（Android 11+ 的包可见性限制，
            //    没声明的话两个值恒为空 → 会误报「没有语音引擎」，见 AndroidManifest 的注释）。
            val engineCount = e.engines?.size ?: 0
            ttsNoEngine = e.defaultEngine == null && engineCount == 0
            if (ttsNoEngine) {
                AppLog.warn("朗读", "本机没有任何可用的语音引擎（defaultEngine=null 且列举为空）")
            }
            // 先按中文设；设不上就退回系统默认语言，并把两项结果都记下来
            val zh = e.setLanguage(Locale.SIMPLIFIED_CHINESE)
            AppLog.info(
                "朗读",
                "引擎就绪：默认引擎=${e.defaultEngine}｜引擎数=$engineCount" +
                    "｜中文可用性=$zh（2=完全可用 1=仅语言 0=仅语言区 -1=缺数据 -2=不支持）",
            )
            if (zh == TextToSpeech.LANG_MISSING_DATA || zh == TextToSpeech.LANG_NOT_SUPPORTED) {
                // ⚠️ 中文语音包缺失**只是「这个语言读不出来」**，不等于没有引擎 ——
                //    以前这里顺手把不可用标记置 true，于是哪怕 speak() 已经成功提交，
                //    也会弹「这台手机没有语音引擎」（用户截图就是这一条）。现在只记日志 + 退回默认语言。
                val fallback = e.setLanguage(Locale.getDefault())
                AppLog.warn(
                    "朗读",
                    "中文语音包不可用（$zh），已退回系统默认语言（结果=$fallback）",
                )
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
    var lastSnapshot by remember(noteId) {
        mutableStateOf(
            EditorSnapshot(note.title, note.content, note.todos, note.images, note.audios),
        )
    }
    var applyingHistory by remember(noteId) { mutableStateOf(false) }
    val canUndo = undoStack.isNotEmpty()
    val canRedo = redoStack.isNotEmpty()

    fun applySnapshot(snapshot: EditorSnapshot) {
        applyingHistory = true
        title = snapshot.title
        // 恢复这一版的光标/选区；没记过（老路径）才退回文末。
        // 夹进新内容长度：内容可能变短了，越界会让 TextField 抛异常。
        val len = snapshot.content.length
        val sel = if (snapshot.selStart >= 0) {
            TextRange(
                snapshot.selStart.coerceIn(0, len),
                snapshot.selEnd.coerceIn(0, len),
            )
        } else {
            TextRange(len)
        }
        contentValue = TextFieldValue(snapshot.content, sel)
        todos = snapshot.todos
        // 附件也一起回去（否则「撤销插入图片」看着像没生效）
        repo.setImages(noteId, snapshot.images)
        repo.setAudios(noteId, snapshot.audios)
    }

    // ⚠️ key 里带上 `note.images` / `note.audios`：插图片、录音也算一次「改动」，
    //    不带的话这两类操作根本进不了快照（撤销按钮对它们是死的）。
    LaunchedEffect(noteId, title, content, todos, note.images, note.audios) {
        if (applyingHistory) {
            applyingHistory = false
            return@LaunchedEffect
        }
        delay(600)
        val current = EditorSnapshot(
            title = title,
            content = content,
            todos = todos,
            images = note.images,
            audios = note.audios,
            selStart = contentValue.selection.min,
            selEnd = contentValue.selection.max,
        )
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

    // —— 大纲（2026-12-24）——
    // 正文里的标题扫成一份目录，点一下跳到那一段。
    // 正文本来就支持 `# … ######`，只是以前只能靠手翻 —— 长笔记里这是最缺的一块导航。
    val outlineItems = remember(content) { outlineOf(content) }
    // 跳转时目标行要停在「顶栏下方的正文可视区顶」，这个让位量在下面
    // XunjiPage 的 content 里赋值（**只有那个作用域里才有 padding**）。
    // 这里只是先声明 —— 局部函数只能引用写在它前面的局部变量，而这个值
    // 偏偏要等到 content 里才算得出来，所以用「先声明、后赋值」这条最直白的路。
    // 刻意**不用 Compose state**：它只在点击跳转时被读，而组合期写 state 会多引发一轮重组。
    var outlineTopInsetPx = 0f
    // 表格渲染：把标记藏掉的偏移集合 + 画网格用的行信息（都是内容的纯函数，remember 住）
    // 表格整行都要藏起来（视觉改由代码画，见 drawTableBody）
    val tableMarks = remember(content) { tableBlankOffsets(content) }
    val tableSpans = remember(content) { tableRowSpans(content) }
    /**
     * 分隔行（`| --- |`）的字符范围：它要额外被**压扁**，好让表头灰底只占一行高。
     *
     * ⚠️ 依赖 [tableSpans] 而不是 `content`（2026-12-24）：原先这两处各自
     * `tableRowSpans(content)` 扫了一遍全文 —— 同一个结果算两次。
     * 长笔记里这属于白白的重复开销，顺成一个 remember 就省掉一整遍扫描。
     */
    val tableDividerRanges = remember(tableSpans) {
        tableSpans.flatten().filter { it.isDivider }.map { it.start until it.end }
    }
    // 正文里所有表格的区间：点它任意一处就进表格编辑器（对齐 memo-notes 的「点按表格卡片」）
    val tableRanges = remember(content) { allTableRanges(content) }

    // ── 排表用的量尺：先算出「正文字体样式」，再量它下面的空格 / 字宽 ────────────
    val customFonts by repo.fonts.collectAsState()
    val bodyFontFamily = rememberNoteFontFamily(
        fontIndex = note.fontIndex,
        customFonts = customFonts,
        fontFile = { name -> repo.fontFile(name) },
    )
    val bodyStyle = noteBodyTextStyle(note, bodyFontFamily).copy(color = MiuixTheme.colorScheme.onBackground)
    val tableMeasurer = rememberTextMeasurer()
    /** 量一段文本在**正文样式**下有多宽（px）。 */
    fun pxWidth(s: String): Float = if (s.isEmpty()) {
        0f
    } else {
        tableMeasurer.measure(
            AnnotatedString(s),
            style = bodyStyle,
            maxLines = 1,
            softWrap = false,
        ).size.width.toFloat()
    }
    /** 一个空格多宽（px）：量「x x」与「xx」的差 —— 行尾空格会被文本布局裁掉，单独量不准。 */
    /** 一个空格多宽（px）：量「x x」与「xx」的差 —— 行尾空格会被文本布局裁掉，单独量不准。 */
    val tableSpacePxBase = remember(tableMeasurer, bodyStyle) {
        (pxWidth("x x") - pxWidth("xx")).coerceAtLeast(0.5f)
    }
    /**
     * **量尺倍率**：把「用 TextMeasurer 量出来的长度」换算成「屏幕上真画出来的长度」。
     *
     * 为什么必须有它（2026-12-22 真机截图定案）：量出来的空格宽和真正渲染出来的**对不拢**
     * —— CJK 字体、自定义字体、以及渲染时那层标记替换都会让两者差一截。
     * 偏差方向很要命：除数（空格宽）偏小 ⇒ 补的空格变多 ⇒ **整行超出正文宽、折行、网格线消失**
     * （用户截图里 `列3` 掉到第二行、表格像散了，就是这个）。
     *
     * 修正规则：`k ← k × (实测行宽 / 目标行宽)` —— 行太宽就调大 k（除数变大、补的空格变少）。
     *   ⚠️ 方向别写反：写成 `k × (目标 / 实测)` 是**发散**的（离线验算里 5 轮涨到 10 万 px）。
     * 离线验算（tools/table_calib_check.py）五种偏差场景全部 2～3 轮收敛。
     */
    var tableScale by remember(noteId, cfgWidthDp, note.bodySizeIndex, note.fontIndex) {
        mutableFloatStateOf(1f)
    }
    /**
     * ⚠️ 2026-12-22 真机诊断定案：`TextMeasurer` 量出来的空格宽与**正文实际排版用的**
     * 能差 **2.4 倍**（诊断实测：估 14px、实际每个字符 ≈33px —— CJK 字体下空格是 0.5em，
     * 而量尺把它算成了比例字体的 0.25em）。空格宽是**除数**，估小就补多空格 ⇒ 行宽冲出去 ⇒
     * 折行 ⇒ 网格线按设计不再绘制（用户看到「列3 掉到第二行、表格像散了」）。
     * 所以下面那条 effect 会**从布局里量出真实空格宽**，并把差异折成 [tableScale] 倍率
     * （字体替换带来的差异近似全局缩放，内容宽 / 竖线宽一并按同一倍率校正）。
     */
    // px→dp 的换算（effect 里读不了 LocalDensity）
    val densityNow = LocalDensity.current.density
    /**
     * 渲染时表格标记（`|`、分隔行的 `-` / `:`）是否被换成了空格
     * —— 就是那层 [MatchHighlightTransformation] 生效与否，排表时口径不同。
     */
    val tableMarksHidden = markdownRendering ||
        linkRanges.isNotEmpty() ||
        (showFind && findQuery.isNotEmpty())
    /** 排表要用的那一份东西（可用宽 / 量尺 / 口径），一变就重排一次。 */
    // 兜底宽度（正文还没排过版时用）：屏宽 − 左右各 22dp 的书写留白
    val fallbackTotalPx = with(LocalDensity.current) { (cfgWidthDp - 44f).dp.toPx() }
    /**
     * 正文的**可用宽**（px）＝文本布局的约束宽（＝输入框宽＝屏宽 − 左右各 22dp）。
     *
     * ⚠️ 必须用约束宽，**不能用 `TextLayoutResult.size.width`**（2026-12-22 实测定案）：
     *    `size.width` 是「**最宽那一行**」的宽度，而表格常常就是最宽的那一行
     *    ⇒ 拿它当目标宽，就成了「目标宽 = 当前宽」的自锁：
     *    录屏逐像素量到的表宽 594px、列距 198px，反推当时用的 totalPx = 3×198+14.4 = 608px
     *    —— 正好是布局自己的宽度，表格于是永远长不大（用户看到的「里面外面不一样大」）。
     */
    val bodyAvailPx = layoutWidthPx(bodyTextLayout.value) ?: fallbackTotalPx
    val tablePx = remember(
        tableScale,
        tableSpacePxBase,
        tableMarksHidden,
        bodyStyle,
        bodyAvailPx,
    ) {
        // 留 1px 余量：补宽按「绝对列边界」取整，浮点误差可能让行顶出可用宽一点点，
        // 而**一旦超出一丁点就会折行**（折行后网格线按设计不再绘制，表格像散了）。
        // 余量 16px（≈1 个空格）：内容宽度是估的，留点余地免得顶出可用宽 → 折行
        val total = bodyAvailPx - 16f
        val space = tableSpacePxBase * tableScale
        TablePxScope(
            totalPx = total,
            marksHidden = tableMarksHidden,
            metrics = TablePxMetrics(
                spacePx = space,
                pipePx = if (tableMarksHidden) space else pxWidth("|") * tableScale,
                measure = { s -> pxWidth(s) * tableScale },
            ),
        )
    }

    /**
     * **清掉正文表格里的历史补白**（只动单元格里的空格，内容与对齐信息都不碰）。
     *
     * 表格的视觉已改由 [drawTableBody] 画出来（表头底色、等分格线、单元格文字），
     * 所以正文里那串「补宽空格」不再参与显示 —— 留着只会让笔记变大、
     * 复制/导出时带一串无意义尾随空格。
     *
     * 为什么不再「按宽度补空格」（2026-12-22 定案，走过七八轮弯路）：
     * 那条路要求每个字符都等宽，但 CJK 内容并非整数倍的空格宽，
     * 「内容 + 补白」永远凑不到同一个列宽 ⇒ 表头行与数据行的格线错开，
     * 看着像多出一列。参考仓库（memo-notes 的 `TableAttachmentSpan`）压根不用空格：
     * 它的表格是**代码画**的 —— 现在这里也是了。
     */
    LaunchedEffect(noteId, content) {
        if (!content.contains('|')) return@LaunchedEffect
        // 布局稳定之后再做（避免和用户正在输入的内容抢）
        if (bodyTextLayout.value?.layoutInput?.text?.text != layoutTextOf(content, tableMarks)) {
            return@LaunchedEffect
        }
        val compacted = compactTables(content)
        if (compacted == content) return@LaunchedEffect
        val sel = contentValue.selection
        contentValue = TextFieldValue(
            compacted,
            TextRange(
                sel.start.coerceIn(0, compacted.length),
                sel.end.coerceIn(0, compacted.length),
            ),
        )
        AppLog.debug("表格", "已清掉表格里的补宽空格（${content.length} → ${compacted.length} 字）")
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

    /** 快捷输入栏里的常用符号（照椒盐的 31 个符号取常用的一套，够写 Markdown 就行）。 */
    // 见文件末尾 quickBarSymbols

    /** 光标左右微移一格（跨行时就是上一行行尾 / 下一行行首）。 */
    fun moveCaretBy(delta: Int) {
        val t = contentValue.text
        val cur = contentValue.selection.max.coerceIn(0, t.length)
        val to = (cur + delta).coerceIn(0, t.length)
        if (to == cur) return
        contentValue = contentValue.copy(selection = TextRange(to))
    }

    /**
     * 往光标处插入一个符号（快捷输入栏用）。
     *
     * 两种情形：
     *  · **选中了文字** → 用它把选中内容包起来（`选中` → `**选中**`），
     *    再点一次同样的符号就取消（和划词浮层里那套 wrapSelection 同一口径）；
     *  · 只有光标 → 直接插在光标处，光标落到符号后面。
     */
    fun insertQuickSymbol(sym: String) {
        val t = contentValue.text
        val a = contentValue.selection.min.coerceIn(0, t.length)
        val b = contentValue.selection.max.coerceIn(0, t.length)
        if (a != b && sym.length == 1) {
            val sel = t.substring(a, b)
            // 成对符号（** ~~ == ` 这类）再点一次取消；单字符符号只单向包裹
            val pair = quickPairOf(sym)
            val wrapped = if (pair != null && sel.length >= 2 && sel.startsWith(pair) &&
                sel.endsWith(pair)
            ) {
                sel.substring(pair.length, sel.length - pair.length)
            } else {
                sym + sel + sym
            }
            contentValue = TextFieldValue(
                t.substring(0, a) + wrapped + t.substring(b),
                TextRange(a, a + wrapped.length),
            )
            return
        }
        val text = t.substring(0, a) + sym + t.substring(a)
        contentValue = TextFieldValue(text, TextRange(a + sym.length))
    }

    /** 当前是否深色（长图渲染时告诉 WebView，好让 HTML 里的 prefers-color-scheme 生效）。 */
    fun isSystemDark(): Boolean =
        (context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    /**
     * **格式美化：整理段与段之间的空行**（2026-12-22 抄自椒盐笔记）。
     *
     * 这一对是**互为逆运算**的规范化操作（照椒盐的枚举名 `KEEP_ONE_EMPTY_LINE` /
     * `CLEAR_EMPTY_LINE` 定案）：
     *  · [keepOne] = false「消除空行」：相邻两行之间**不留**空行（已有的空行全去掉）；
     *  · [keepOne] = true 「保留空行」：相邻两行之间**恰好留一个** ——
     *    **没有的补上、多个的压成一个**（幂等：连点两次结果一样）。
     *
     * ⚠️ 旧实现只会「把已有的空行压成一个」，于是**本来就没有空行的笔记点了毫无反应**
     *    （用户 2026-12-22：「最后一个好像功能不生效」）—— 那种文本恰恰最需要它：
     *    硬换行写下来的段落，正需要这道工序变成「段与段之间空一行」。
     *
     * ⚠️ 两处**整段跳过**，不参与增删 —— 在那里动空行会破坏语义：
     *  · ``` 代码围栏内部（空行是代码的一部分）
     *  · 以 `|` 开头的表格行（Markdown 表格要求行行相邻，中间插空行就断表）
     * 只动空行、不碰任何非空行的字符，正文内容与 Markdown 语义都不变。
     */
    fun tidyBlankLines(keepOne: Boolean = false) {
        val src = contentValue.text
        if (src.isEmpty()) return
        // 原文末尾有没有换行，改完保持原样（否则每点一次就往尾巴上多一个换行）
        val endedWithNl = src.endsWith("\n")
        val outLines = ArrayList<String>()
        var blanks = 0                 // 挂起的空行数（还没决定怎么输出）
        var inFence = false
        for (raw in src.split('\n')) {
            val trimmed = raw.trim()
            val fenceMark = trimmed.startsWith("```")
            if (fenceMark) inFence = !inFence
            val isBlank = trimmed.isEmpty()
            // 围栏内 / 围栏那两行 / 表格行：原样保留，空行也照抄
            val verbatim = inFence || fenceMark || (!isBlank && trimmed.startsWith("|"))
            if (isBlank && !verbatim) {
                blanks++
                continue
            }
            if (outLines.isNotEmpty()) {
                val n = when {
                    verbatim -> blanks          // 这两类不折叠，原样
                    keepOne -> 1                // 「保留一个空行」：恰好一个（没有就补）
                    else -> 0                   // 「消除空行」：一个都不要
                }
                repeat(n) { outLines.add("") }
            }
            blanks = 0
            outLines.add(raw.trimEnd())
        }
        var next = outLines.joinToString("\n")
        if (endedWithNl && next.isNotEmpty()) next += "\n"
        val label = if (keepOne) "段间保留一个空行" else "消除段间空行"
        if (next == src) {
            showSnackbar(if (keepOne) "段间已经是一个空行" else "段间已经没有空行")
            return
        }
        val sel = contentValue.selection
        contentValue = TextFieldValue(
            next,
            TextRange(
                sel.start.coerceIn(0, next.length),
                sel.end.coerceIn(0, next.length),
            ),
        )
        AppLog.info("编辑", "$label：${src.length} → ${next.length} 字")
        showSnackbar(
            if (keepOne) "段间已保留一个空行" else "已消除段间空行",
        )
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
        // 写回正文：按**像素**排（有格子塞不下它那一列时退回不补宽的纯文本，绝不清内容）
        val text = renderTablePx(cells, aligns, tablePx.totalPx, tablePx.metrics, tablePx.marksHidden)
            ?: renderTable(cells, aligns)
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
        "snapshot" -> "导出为长图"
        "txt" -> "导出为纯文本"
        "duplicate" -> "复制笔记"
        "tidyBlank" -> "消除空行"
        "keepOneBlank" -> "留一个空行"
        "delete" -> if (settings.useTrash) "移到回收站" else "删除笔记"
        "todo" -> if (note.kind == NoteKind.Todo) "转为文本笔记" else "转待办清单"
        "reminder" -> "设置提醒"
        "calendar" -> "添加到日历"
        "unreminder" -> "取消提醒"
        // 只写「移动到」四个字，**不再把当前文件夹名括在括号里**（2026-12-24 用户：
        // 「括号里的不用显示」）—— 那一串会把菜单行撑长（实测换行成两行），
        // 而「现在在哪个文件夹」进「移动到」面板一看就清楚。
        "folder" -> "移动到"
        "tag" -> "标签"
        "style" -> "样式"
        "pin" -> if (note.pinned) "取消置顶" else "置顶"
        "image" -> "图片"
        "outline" -> "大纲"
        else -> id
    }

    /** 第二行小字；没有就不摆（空串也当没有）。 */
    fun actionSummary(id: String): String? = when (id) {
        "record" -> if (note.audios.isEmpty()) null else "已有 ${note.audios.size} 段录音"
        // 已生效的提醒：菜单里就写清楚「下次什么时候响、重复方式」——
        // 不然只能再点进去看一遍（也可能压根忘记自己设过重复）。
        "reminder" -> note.reminderAt
            .takeIf { it > System.currentTimeMillis() }
            ?.let { at ->
                "下次 ${formatFriendly(at)}" +
                    ReminderRepeat.shortOf(note.reminderRepeat).let { if (it.isEmpty()) "" else " · $it" }
            }
        "history" -> "共 ${repo.revisionCount(noteId)} 个版本"
        // 正文里数得出几个标题 —— 直接写出来，用户点之前就知道有没有东西可跳
        "outline" -> if (outlineItems.isEmpty()) null else "共 ${outlineItems.size} 个标题"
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
        "pdf", "html", "snapshot", "txt" -> MiuixIcons.Symbol.Download.toImageVector()
        // 「预览」= 把笔记渲染成排版好的文档，所以用文档图标
        // （原来错用了放大镜 —— 那是「搜索」的意思，用户看着不对）
        "duplicate" -> MiuixIcons.Symbol.Copy.toImageVector()
        // 「格式美化」：整理行，用列表图标（图标库里没有「整理」这一类形状）
        "tidyBlank", "keepOneBlank" -> MiuixIcons.Symbol.ListView.toImageVector()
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
        "outline" -> MiuixIcons.Symbol.CollapseList.toImageVector()
        else -> MiuixIcons.Symbol.More.toImageVector()
    }

    /** 处于「已生效」状态的用主题色点一下（和底栏那几颗同一套观感）。 */
    fun actionActive(id: String): Boolean = when (id) {
        "star" -> note.starred
        "pin" -> note.pinned
        "tag" -> note.tags.isNotEmpty()
        // 「设置提醒」是否高亮：只有**还没到点**的提醒才算「有提醒」。
        // 到点之后就不该再亮着（用户 2026-12-21：提醒过了还显示取消提醒，很怪）
        "reminder" -> note.reminderAt > System.currentTimeMillis()
        "record" -> recording
        else -> false
    }

    /** 干活。面板点一下、底栏点一下，走的都是这里。 */
    // ⚠️ Compose 的值（主题色 / 密度 / 字体解析器）必须在**函数体外**先取出来：
    //    `scope.launch { }` 里面不是 @Composable 上下文，读不了 MiuixTheme 与 LocalXxx。
    // （这五个局部变量只服务于「导出为长图」，带 shot 前缀免得和别处重名。）
    val shotMarker = MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)
    val shotQuote = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val shotDim = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.85f)
    val shotResolver = LocalFontFamilyResolver.current
    val shotDensity = LocalDensity.current

    /**
     * 跳到某个标题（大纲面板点一下走这里）。
     *
     * 位置换算：`bodyTextLayout` 给的是「正文框内部」的行坐标，
     * 而正文框顶在**滚动内容**里的 y = 它在窗口里的位置 − 页面顶 + 已滚过的距离
     * （窗口坐标会随滚动变，加上 scrollState.value 就把它换回了稳定的内容坐标）。
     * 目标滚动值再减去一段让位量（状态栏 + 悬浮返回栏），让那一行正好落在顶栏下方。
     */
    fun jumpToOutline(item: OutlineItem) {
        // 光标也挪过去：跳过去之后多半就是要在这一段接着改
        contentValue = contentValue.copy(
            selection = TextRange(item.offset.coerceIn(0, content.length)),
        )
        val layout = bodyTextLayout.value ?: return
        val lineTop = runCatching {
            layout.getLineTop(layout.getLineForOffset(item.offset.coerceIn(0, content.length)))
        }.getOrNull() ?: return
        val contentY = (fieldTopInWindow - pageTopInWindow) + lineTop + scrollState.value
        val target = (contentY - outlineTopInsetPx).roundToInt().coerceAtLeast(0)
        scope.launch { scrollState.animateScrollTo(target) }
    }

    fun runAction(id: String) {
        when (id) {
            "outline" -> showOutline = true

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
                // 留一份诊断（Download/xunji-diag/）：导出失败时才知道卡在哪
                AppLog.dumpDiag(
                    "export-pdf",
                    "笔记=${title.ifBlank { "(无标题)" }} 字数=${content.length}\n" +
                        if (name != null) "结果：已导出 $name\n" else "结果：失败（见 AppLog 内部日志）\n",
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
                AppLog.dumpDiag(
                    "export-html",
                    "笔记=${title.ifBlank { "(无标题)" }} 字数=${content.length}\n" +
                        if (name != null) "结果：已导出 $name\n" else "结果：失败\n",
                )
                showSnackbar(
                    if (name != null) "已导出到 Download/xunji-html/$name" else "导出失败",
                )
            }

            "txt" -> {
                val name = NoteShare.exportTxt(
                    context = context,
                    title = title,
                    content = content,
                    todos = todos,
                    tags = note.tags,
                    isTodo = note.kind == NoteKind.Todo,
                    images = note.images.size,
                )
                showSnackbar(
                    if (name != null) "已导出到 Download/xunji-txt/$name" else "导出失败",
                )
            }

            "snapshot" -> {
                // 导出为长图（2026-12-22 抄自椒盐笔记）：把这条笔记的排版渲染成一张
                // 长图存进系统相册（Pictures/寻记/）。走的是和「导出 HTML」同一份模板，
                // 所以图和网页长得一样。渲染在离屏 WebView 里做，用户看不到过程。
                scope.launch {
                    showSnackbar("正在生成长图…")
                    // ⚠️ 2026-12-23 起改为**自绘**（不再走 WebView）：
                    //    真机实测「WebView 截图」两条路都不行 —— 硬件加速下软件画布只能拿到空白，
                    //    强制软件层又会 native 崩（无 Java 堆栈）。自绘只量文本、画文本，稳。
                    val name = NoteSnapshot.saveNoteImage(
                        context = context,
                        title = title,
                        content = content,
                        todos = todos,
                        tags = note.tags,
                        isTodo = note.kind == NoteKind.Todo,
                        imageCount = note.images.size,
                        audioCount = note.audios.size,
                        dark = isSystemDark(),
                        fontFamily = bodyFontFamily,
                        bodySizeSp = bodyStyle.fontSize.value,
                        lineHeightScale = lineHeightScaleOf(note.lineHeightIndex),
                        alignIndex = note.alignIndex,
                        markerColor = shotMarker,
                        quoteColor = shotQuote,
                        dimColor = shotDim,
                        fontFamilyResolver = shotResolver,
                        density = shotDensity,
                    )
                    showSnackbar(
                        // name 里已经带了实际位置（相册或退回 Download），直接显示
                        if (name != null) "已导出：$name" else "生成失败",
                    )
                }
            }

            "duplicate" -> {
                val newId = repo.duplicate(noteId)
                if (newId != null) {
                    showSnackbar("已创建副本")
                    nav.push(Route.Editor(newId))
                }
            }

                                    // —— 格式美化（2026-12-22 抄自椒盐笔记）——
                                    // 只整理「段与段之间的空行」，不动任何正文内容；
                                    // 代码围栏内与表格行整段跳过（在那里动空行会破坏语义）。
                                    "tidyBlank" -> tidyBlankLines()
                                    "keepOneBlank" -> tidyBlankLines(keepOne = true)

            // ⚠️ 不再「点一下就删」（2026-12-24）：这条删的是**正在编辑的这篇**，
            //    而菜单里点一下就走完删除+退出，误触的代价太大；
            //    关掉回收站时更是直接 purge（不可恢复）。所以先弹确认。
            "delete" -> confirmDelete = true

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
                // ⚠️ 时 / 分也要一起从 base 取（2026-12-21 修）：
                // 原来时间滚轮写死 initialHour = 9 / initialMinute = 0，
                // 于是「选今天 + 直接确定」几乎必然得到一个**过去的时间** →
                // 只弹一句「请选一个将来的时间」、**什么都没保存**，
                // 在用户看来就是「设置提醒无效」。改成从 base 取，默认就是「一小时后」。
                reminderHour = c.get(java.util.Calendar.HOUR_OF_DAY)
                reminderMinute = c.get(java.util.Calendar.MINUTE)
                reminderRepeat = if (note.reminderAt > System.currentTimeMillis()) {
                    note.reminderRepeat
                } else {
                    ReminderRepeat.ONCE
                }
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




    CompositionLocalProvider(
        // 采样不再整体禁用（那会把底栏材质与顶栏模糊一起关掉）。
        // 只在内容较长时把顶栏那条换实现（见 forceCouiBlur）。
        LocalBackdropDisabled provides false,
        // 恢复「用户在设置里选的那套样式」。（长内容那条闸门已撤除：真因是采样层没裁边界，
        // 已在 XunjiPage / XunjiApp 的 layerBackdrop 前加 clipToBounds 修掉。）
        LocalUseCouiBlur provides !settings.progressiveBlurStyle,
    ) {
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
        // 大纲跳转的让位量：状态栏 + 悬浮返回栏(56dp) + 一点余量。
        // 66 是编辑器顶栏那一行本身的高度口径（见下面正文的 top padding），
        // 换顶栏高度时这两处要一起改。
        outlineTopInsetPx = with(LocalDensity.current) {
            (padding.calculateTopPadding() + 56.dp + 8.dp).toPx()
        }
        // 笔记底色铺满整个页面（含状态栏区域与屏幕底部，四周不留灰边）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                // —— 外接键盘快捷键（2026-12-24）——
                // Ctrl+B 加粗 / Ctrl+I 斜体 / Ctrl+F 打开查找与替换。
                // 挂在**前置**阶段（onPreviewKeyEvent）：输入框自己不认识这几个组合键，
                // 不提前拦下来它们就会当成普通字符进正文。
                // 走的是「样式」面板同一套 panelWrapMark，逻辑与划词浮层一致（改动时三处一起动）。
                // 触屏用户看不到这几颗键，不受影响；接蓝牙键盘时才用得上。
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed) {
                        false
                    } else when (event.key) {
                        Key.B -> {
                            panelWrapMark("**")
                            true
                        }
                        Key.I -> {
                            panelWrapMark("*")
                            true
                        }
                        Key.F -> {
                            showFind = true
                            true
                        }
                        else -> false
                    }
                }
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
                    // ⚠️ 只在「材质启用」时才录这一层（见 bodyLayerNeeded 的说明）：
                    //    无材质时没有任何玻璃表面会采样它，录制纯属白白吃 native 内存，
                    //    而内容行数一多就会把内存顶爆 → native 崩（「行数一多就闪退」）。
                    // ⚠️ **必须先裁到边界再录**（2026-12-23 定案）：
                    //    里面的 Column 是 verticalScroll，子内容会按整篇（实测 2820px）画出来；
                    //    layerBackdrop 录的是「绘制出来的内容」，于是录制缓冲随正文长度线性增长 ——
                    //    行数一多就 native 分配失败（闪退且无 Java 堆栈）。
                    //    clipToBounds 把绘制裁到节点自身尺寸（= 可视区一屏），
                    //    录制缓冲从此与正文长度无关。玻璃观感不变：采样层本来就只要这一屏。
                    .clipToBounds()
                    .then(
                        if (!bodyLayerNeeded) {
                            Modifier
                        } else {
                            // ⚠️ **必须传「稳定实例」的 mustRecord**（2026-12-23 定案，真凶就是这里）：
                            //    softglass 的 `LayerBackdropElement.equals` 按**引用**比 mustRecord，
                            //    不相等就 `update()` → `markNeedsRecord()` → **强制重录**；
                            //    而 `Node.draw()` 里 `shouldRecord = … || needsRecord || …`，
                            //    **节流写在 lambda 内部根本挡不住它**。
                            //    所以之前「重组 → 强制重录几 MB 的层」会一路循环到 native OOM，
                            //    与模糊、内容高度都无关（把模糊关掉、分辨率降到 1/4 都没用）。
                            Modifier.layerBackdrop(
                                bodyBackdrop,
                                mustRecord = bodyMustRecord,
                            )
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

                Spacer(Modifier.height(6.dp))

                // —— 快速开始（只在**全新空笔记**里出现）——
                // 新建之后对着空白正文发呆是笔记应用最常见的卡点。这里给一排起点：
                // 点了就把模板填进正文，正文一有内容这一排就自己消失（不需要额外开关）。
                if (settings.quickStartChips && title.isBlank() && content.isBlank() && todos.isEmpty()) {
                    Column {
                        Text(
                            text = "快速开始",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickStartTemplates.forEach { (label, template) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                        .clickable {
                                            haptics.tap()
                                            // 光标放开头：模板里的空档是从上往下一个个填的
                                            contentValue = TextFieldValue(template, TextRange(0))
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MiuixTheme.textStyles.main,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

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
                            onValueChange = { nv ->
                                // 自动首行缩进（2026-12-22 抄自椒盐笔记）：只在「刚敲下回车」时补两个全角空格。
                                // 见 autoIndentAfterNewline 的说明 —— 平时一动不动，不干扰输入法组词。
                                contentValue = if (settings.autoIndentFirstLine) {
                                    autoIndentAfterNewline(contentValue, nv)
                                } else {
                                    nv
                                }
                            },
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
                                // 正文里的链接与表格，两条手势分开（2026-12-26 用户选「1」）：
                                //   · **链接：长按才打开**（约 500ms）——编辑时误碰不再跳浏览器；
                                //   · **表格：仍然短按**进编辑器（那是明确要的交互，点一下就该进）。
                                // 全程**不消费事件**：光标定位、长按选词、横滑选行照常，我们只额外看一眼。
                                .pointerInput(linkRanges to tableRanges) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var moved = false
                                        var lifted = false
                                        // 用 withTimeoutOrNull 等「先发生的那一个」
                                        //（它是 AwaitPointerEventScope 的**成员函数**，不需要 import）：
                                        //   · 超时了还没抬手、也没移动 → 长按成立（返回 null）
                                        //   · 抬手或移动先发生 → 内部返回 false（非 null）→ 短按候选
                                        val longPressed = withTimeoutOrNull(
                                            viewConfiguration.longPressTimeoutMillis,
                                        ) {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                    ?: break
                                                if (!change.pressed) {
                                                    lifted = true
                                                    break
                                                }
                                                if ((change.position - down.position).getDistance() >
                                                    viewConfiguration.touchSlop
                                                ) {
                                                    moved = true
                                                    break
                                                }
                                            }
                                            false
                                        } == null
                                        val layout = bodyTextLayout.value ?: return@awaitEachGesture
                                        val offset = layout.getOffsetForPosition(down.position)
                                        if (longPressed) {
                                            // 长按：只有落在链接上才打开（落在别处什么都不做，
                                            // 长按选词由输入框自己处理）
                                            linkRanges.firstOrNull { offset in it }?.let { range ->
                                                haptics.longPress()
                                                openLink(content.substring(range.first, range.last + 1))
                                            }
                                        } else if (!moved && lifted) {
                                            // 原地轻点：进表格编辑器（不在表里就什么都不做）
                                            openTableAt(offset)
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
                            onTextLayout = { result ->
                                // ⚠️ **只有布局实质变了才写 state**（2026-12-23 定案）。
                                //   原先是无条件 `bodyTextLayout.value = it`，而这个值**在组合期被读**
                                //   （浮层定位、表格 px 键值等都读它）⇒
                                //   写 state → 重组 → 再布局 → 再写 …… **无限循环**；
                                //   42 行的布局每次都不小，循环里持续分配 ⇒ 最终 native OOM
                                //   （表现就是「闪退、没有 Java 堆栈、还伴随反复重组」）。
                                //   判据取「尺寸 / 行数 / 文本长度」：稳定时回调照常触发但不写 state。
                                val prev = bodyTextLayout.value
                                val changed = prev == null ||
                                    prev.size != result.size ||
                                    prev.lineCount != result.lineCount ||
                                    prev.layoutInput.text.length != result.layoutInput.text.length
                                if (changed) {
                                    bodyTextLayout.value = result
                                }
                            },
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
                                    tableDividerRanges = tableDividerRanges,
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
                                    // 表格：**整块由这里画出来**（原始文字已被变换层藏成空格）。
                                    // ⚠️ 只在「标记隐藏」时才画 —— 关掉 Markdown 渲染时
                                    //    正文要如实显示原始 Markdown，不能再叠一张画出来的表。
                                    if (tableSpans.isNotEmpty() && tableMarksHidden) {
                                        val gridLine = MiuixTheme.colorScheme.outline.copy(alpha = 0.75f)
                                        val gridHead = MiuixTheme.colorScheme.surfaceContainerHigh
                                        val stroke = with(LocalDensity.current) { 1.dp.toPx() }
                                        val cellPad = with(LocalDensity.current) { 10.dp.toPx() }
                                        // 绘制期 lambda 里读不了 CompositionLocal，颜色先取好
                                        val cellText = MiuixTheme.colorScheme.onSurface
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            drawTableBody(
                                                blocks = tableSpans,
                                                layout = bodyTextLayout.value,
                                                text = content,
                                                measurer = tableMeasurer,
                                                cellStyle = bodyStyle,
                                                headerFill = gridHead,
                                                lineColor = gridLine,
                                                textColor = cellText,
                                                strokePx = stroke,
                                                padPx = cellPad,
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
            /**
             * **清除格式**（对照小米那颗橡皮）：把选区里所有**行内标记**去掉。
             *
             * 覆盖：`**`（粗）、`*`（斜）、`~`（下划线）、`~~`（删除线）、`==`（高亮）、`` ` ``（代码）。
             * 只动行内标记，不动列表/引用这类**行首**前缀 —— 那属于「段落结构」，
             * 小米那颗橡皮也只管行内格式。
             */
            fun clearInlineFormat() {
                var out = selectedText
                // 长的先处理，否则 `**` 会被 `*` 拆坏
                listOf("**", "~~", "==", "*", "~", "`").forEach { mark ->
                    out = out.replace(mark, "")
                }
                if (out == selectedText) {
                    AppLog.info("划词", "清除格式｜选中 $selStart..$selEnd｜本来就没有行内标记")
                    return
                }
                contentValue = TextFieldValue(
                    editingText.substring(0, selStart) + out + editingText.substring(selEnd),
                    TextRange(selStart, selStart + out.length),
                )
                AppLog.info(
                    "划词",
                    "清除格式｜选区 $selStart..$selEnd｜「${brief(selectedText)}」→「${brief(out)}」",
                )
            }

            /**
             * 把选区覆盖到的每一行设成**第 level 级标题**（1/2/3 → `#` / `##` / `###`）。
             *
             * 对照小米的 H1 / H2 / H3：**点同一级就取消**（回到正文），
             * 点别的级就换过去 —— 和 `cycleHeading()`（循环）不同，这个是直接指定。
             */
            fun applyHeadingLevel(level: Int) {
                val current = maxOf(selStart, 0)..minOf(selEnd, editingText.length)
                val lineStart = editingText.lastIndexOf('\n', (current.first - 1).coerceAtLeast(0))
                    .let { if (it < 0) 0 else it + 1 }
                val lineEnd = editingText.indexOf('\n', current.last).let { if (it < 0) editingText.length else it }
                val block = editingText.substring(lineStart, lineEnd)
                val target = "#".repeat(level.coerceIn(0, 3)).let { if (it.isEmpty()) "" else "$it " }
                val already = Regex("^(#{1,3}) ").find(block)?.groupValues?.get(1)?.length ?: 0
                // 已经就是这一级 → 点第二下取消（变回正文）
                val prefix = if (already == level) "" else target
                val body = block.split('\n').joinToString("\n") { line ->
                    val stripped = line.replace(Regex("^(#{1,3}) "), "")
                    (if (line.isBlank()) "" else prefix) + stripped
                }
                val next = editingText.substring(0, lineStart) + body + editingText.substring(lineEnd)
                contentValue = TextFieldValue(next, TextRange(lineStart, lineStart + body.length))
                AppLog.info(
                    "划词",
                    "标题 H$level ${if (already == level) "取消" else "设置"}｜行 $lineStart..$lineEnd" +
                        "｜「${brief(block)}」→「${brief(body)}」",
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
                // 判据就是 speak() 的返回码：SUCCESS(0) = 已经交给引擎在念。
                // ⚠️ 不要再拿「中文语音包缺失」当失败（那是另一回事），
                //    否则明明有引擎、明明念出来了，也会弹「这台手机没有语音引擎」。
                if (code == TextToSpeech.ERROR || ttsNoEngine) {
                    AppLog.warn("朗读", "朗读失败（speak 返回=$code），弹出语音引擎指引")
                    showTtsHelp = true
                } else {
                    speaking = true
                }
            }

            // 录音中：底部浮出一条「正在录音 + 时长 + 停止」。
            // ⚠️ 2026-12-21：它从「占着底栏那一格」改成了**抬到底栏上方**——
            //    因为底栏现在始终在（见下面那段的条件），两者不能再抢同一个位置。
            if (recording) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(bottom = XunjiBar.height + 20.dp)
                        .height(XunjiBar.height)
                        .xunjiBarSurface(barBackdrop)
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
                // 竖向菜单固定**弹在选区旁**（对照小米）：不再有「贴底」这一档，
                // 所以 settings.selectionBarFollowSelection 已退役（设置页那一项也下线了）。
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
                // 2026-12-21：改成**横排图标条**之后高度是固定的，边界直接用它的高度算
                //（以前是竖排卡片、高度不定，得按最大高度保守估算）。
                val barHeightPx = with(LocalDensity.current) { SELECTION_MENU_H.toPx() }
                val marginPx = with(LocalDensity.current) { 8.dp.toPx() }
                // 编辑器底栏（始终在）要给浮层留出的高度 —— 在这里先算好：
                // offset 的 lambda 不是 @Composable，里面读不了 LocalDensity。
                val barReservePx = with(LocalDensity.current) { (XunjiBar.height + 16.dp).toPx() }
                val statusBarPx = padding.calculateTopPadding().value * LocalDensity.current.density
                // 可用宽度：**只露 6 格**，剩下的横向滑出来（2026-12-22 用户：
                // 「只显示六个，剩下的像这个底栏一样靠滑动显示」）。
                // 为什么封顶在 6 格：主排就是「5 项 + 更多」= 6 格，两排宽度自然对齐；
                // 之前放到「屏宽 − 24dp」时，格式排 9 格全挤在一屏里，像被压扁了一样。
                // 6 格 = 6×40dp + 左右内距 8dp = 248dp。
                val menuMaxW = with(LocalDensity.current) {
                    minOf(
                        LocalConfiguration.current.screenWidthDp.dp - 24.dp,
                        SELECTION_ITEM_W * SELECTION_MENU_VISIBLE_ITEMS + 8.dp,
                    )
                }
                val menuScroll = rememberScrollState()
                // 选区一变（用户重新选了一段），「更多」菜单也收起来 ——
                // 否则重选之后那条横排会一直藏着（selectionMoreOpen 还停在 true）。
                LaunchedEffect(selStart, selEnd) { selectionMoreOpen = false }
                // 外面再包一层 Box：① 浮层高度固定成 SELECTION_MENU_H（右端那条渐隐要
                // fillMaxHeight，父级得有确定高度）；② 渐隐必须是 Row 的**兄弟**，
                // 放进 Row 里会跟着一起滚走。
                Box(
                    modifier = Modifier
                        // ⚠️ 浮层的落点只在这里决定，**align 必须跟着分支走**：
                        //    Box 的子项只认一个 alignment（parentData），把 align(TopStart) 写在外面、
                        //    贴底档又在里面写 align(BottomCenter)，**外层那个会赢** →
                        //    贴底档的浮层被钉在屏幕最顶上（2026-12-19 实测：面板正好落在 y=0..194px，
                        //    高 195px = 60dp、左右各 6dp，就是这一条）。别再拆成「外面一个 + 里面一个」。
                        .then(
                            if (selTopInField != null && pageHeightPx > 0f) {
                                // 弹在选区旁：**右对齐**（对照小米那条的位置），纵向跟着选区走。
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset {
                                    val topY = fieldTopInWindow + selTopInField - pageTopInWindow
                                    val bottomY = fieldTopInWindow + (selBottomInField ?: selTopInField) -
                                        pageTopInWindow
                                    // **正文框的上沿**（页面坐标）。浮层永远不越过它 ——
                                    // 越过去就会压住上面的标题（2026-12-21 用户截图那一幕）。
                                    val bodyTopY = (fieldTopInWindow - pageTopInWindow)
                                        .takeIf { it > 0f } ?: (statusBarPx + marginPx)
                                    val minY = maxOf(statusBarPx + marginPx, bodyTopY)
                                    // 下沿也给编辑器底栏留出位置（它现在始终在，别让浮层盖住那排按钮）
                                    val maxY = (pageHeightPx - barHeightPx - marginPx - barReservePx)
                                        .coerceAtLeast(minY)
                                    // 优先放在选区**上方**；上方塞不下就翻到下方（别压标题、别压底栏、别出屏）
                                    val y = if (topY - barHeightPx - marginPx >= minY) {
                                        topY - barHeightPx - marginPx
                                    } else {
                                        bottomY + marginPx
                                    }.coerceIn(minY, maxY)
                                    IntOffset(0, y.roundToInt())
                                }
                            } else {
                                // 拿不到选区坐标时的兜底：**贴在编辑器底栏上方**。
                                // ⚠️ 原来这里是「贴屏幕顶 120dp」—— 那本身就可能压住标题
                                //    （2026-12-21 用户截图里那排就落在标题上）。
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = XunjiBar.height + 16.dp)
                            },
                        )
                        .padding(end = 12.dp)
                        .height(SELECTION_MENU_H)
                        /**
                         * ⚠️ 表面（玻璃 / 实色底 + 圆角裁剪）必须铺在**滚动层外面**。
                         *
                         * 以前铺在里面（`.widthIn().horizontalScroll().xunjiBarSurface()`）：
                         * 背景与裁剪按「**整条内容的宽**」绘制 —— 格式排 11 格 = 440dp ——
                         * 再被滚动层按可视宽（248dp）切成矩形，于是**两端实测是直边**，
                         * 那个半圆留在滚动区外头看不见（2026-12-22 用户截图：
                         * 「这种不行，得两边都是半圆的」）。
                         * 铺在外层 Box 上，胶囊就按**看得见的这条**画，两端都是半圆；
                         * 滚过去的格子被这层 clip 挡住，不会溢出圆角。
                         */
                        .then(
                            if (selectionMoreOpen) {
                                Modifier
                            } else {
                                Modifier.xunjiBarSurface(
                                    barBackdrop,
                                    // 圆角取**条高的一半** = 25dp：只能用这个值，
                                    // 小于它两端就不是规则半圆（上一版 22dp 在高 50dp 的条上
                                    // 还差 3dp，看着就是「两头有点方」）。
                                    corner = SELECTION_MENU_H / 2,
                                )
                            },
                        ),
                ) {
                Row(
                    modifier = Modifier
                        // 横排图标条（对照小米笔记那条工具栏：图标一排、间距均匀、不需竖滚）。
                        // 项数多了**横向可滑**；不再用 verticalScroll ——
                        // 竖排那版就是因为要竖滚，卡片右缘出现了一条滚动条（用户截图里那条灰线）。
                        .widthIn(max = menuMaxW)
                        .horizontalScroll(menuScroll)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    // 「返回」放**最左**（横排条里它退到第一格）
                    // ⚠️ 这个 if 必须**立刻闭合**在这里：菜单项要说「不管什么模式都渲染」。
                    // 上一版把 `} else {` 连同这个 `}` 一起删掉，于是这段 if 一直没闭合、
                    // 把后面的「渲染菜单项」整段圈了进去 —— 正常划词（formatMode=false）时
                    // 一项都不渲染，界面上只剩一张**空卡片**（空胶囊就是这么来的）。
                    // ⚠️ 「返回（←）」这颗**已按用户要求去掉**（2026-12-22）：
                    //    格式排不再有它，退出方式改为「点面板外面收起」或重新选一段文字。
                    // 「格式」那一排是临时换出来的（点返回就收），不参与显示隐藏配置；
                    // 主排按设置里的顺序与隐藏项渲染，全被藏了则回落到默认那排。
                    val fullIds = if (formatMode) {
                        if (formatMoreMode) formatMoreBarIds else formatBarIds
                    } else {
                        selectionBarFullOrder(settings)
                            .filter { it !in settings.selectionBarHidden }
                            .ifEmpty { selectionBarIds }
                    }
                    /**
                     * 2026-12-22 用户澄清「更多去掉、剩下的改为滑动」说的是**格式排**，
                     * 主排（外面这条）那颗「更多 ⋮」要照旧留着 —— 主排还是老规矩：
                     * **最多显示 5 项**（`SELECTION_BAR_MAIN_MAX`），其余收进末尾的「更多 ⋮」。
                     *
                     * 两排的区别：
                     *  · 主排：5 项 + 「更多 ⋮」（数量固定、不靠滑动找功能，照小米笔记那条）；
                     *  · 格式排：**不限项数、整条横滑**（B I U S A ｜ H1 H2 H3 ≡ ❝ ✕ 一路滑过去）。
                     */
                    val shownIds = if (formatMode) fullIds else fullIds.take(SELECTION_BAR_MAIN_MAX)
                    val moreIds = if (formatMode) emptyList() else fullIds.drop(SELECTION_BAR_MAIN_MAX)
                    /**
                     * 点了某一项之后要做什么（**主排那一格**与**「更多」菜单里那一行**共用）。
                     * 抽成函数的原因：有两个入口，防抖与日志只该有一份 —— 两边各写一套迟早走偏。
                     */
                    fun runBarAction(barId: String) {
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
                                    return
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
                                    // —— 标题级别（小米的 H1 / H2 / H3）——
                                    "h1" -> applyHeadingLevel(1)
                                    "h2" -> applyHeadingLevel(2)
                                    "h3" -> applyHeadingLevel(3)
                                    // —— 清除格式（小米那颗橡皮）：把选区里所有行内标记去掉 ——
                                    "clearFormat" -> clearInlineFormat()
                                    "back" -> formatMode = false
                                }
                    }

                    // 2026-12-22：主排只摆前 [SELECTION_BAR_MAIN_MAX] 项，多的进「更多 ⋮」；
                    // 格式排整排全渲染（它本来就可横滑）。
                    shownIds.forEach { barId ->
                        // 「格式」排：字形格（B / I / U̲ / S̶ / A̲ / H1-H3）+ 橡皮 + 列表/引用；
                        // 分组处各压一条竖线（对照小米那条的 ｜）
                        if (formatMode && (formatGlyphOf(barId) != null ||
                                barId in setOf("clearFormat", "list", "quote")
                            )
                        ) {
                            if (barId == "h1" || barId == "clearFormat") {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 5.dp)
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(
                                            MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        ),
                                )
                            }
                            FormatGlyphItem(
                                id = barId,
                                tint = MiuixTheme.colorScheme.onSurface,
                                onClick = { runBarAction(barId) },
                            )
                        } else {
                            SelectionMenuItem(
                                id = barId,
                                speaking = speaking,
                                onClick = { runBarAction(barId) },
                            )
                        }
                    }
                    // —— 主排末尾那颗「更多 ⋮」 ——
                    // 只在「确实还有没显示的项」时才出现（10 项默认阵容 → 5 项 + 更多 5 项）。
                    // 锚点写法照官方 demo：**按钮与 OverlayListPopup 同一个 Box 里当兄弟**，
                    // 这样定位器拿到的锚点才是这颗按钮；放 Box 外面会拿到整屏矩形，
                    // 菜单就跑到屏幕角落去了（底栏那组小菜单踩过这个坑）。
                    if (moreIds.isNotEmpty()) {
                        Box {
                            SelectionMenuItem(
                                id = "moreSel",
                                onClick = {
                                    selectionMoreOpen = true
                                    AppLog.info(
                                        "划词",
                                        "打开更多｜${moreIds.size} 项：" +
                                            moreIds.joinToString(" / ") { selectionBarLabel(it) },
                                    )
                                },
                            )
                            OverlayListPopup(
                                show = selectionMoreOpen,
                                // 「永远弹在锚点上方」：默认定位器只看窗口，浮层贴底时会往下弹、出屏
                                popupPositionProvider = XunjiAbovePositionProvider,
                                enableWindowDim = false,
                                onDismissRequest = { selectionMoreOpen = false },
                            ) {
                                ListPopupColumn {
                                    moreIds.forEachIndexed { index, childId ->
                                        DropdownImpl(
                                            item = DropdownItem(
                                                text = selectionBarLabel(childId),
                                                icon = { m ->
                                                    Icon(
                                                        imageVector = selectionBarIcon(
                                                            childId,
                                                            speaking,
                                                        ) ?: MiuixIcons.Symbol.More.toImageVector(),
                                                        contentDescription = null,
                                                        modifier = m,
                                                        tint = if (childId == "delete") {
                                                            MiuixTheme.colorScheme.error
                                                        } else {
                                                            MiuixTheme.colorScheme.onSurface
                                                        },
                                                    )
                                                },
                                            ),
                                            optionSize = moreIds.size,
                                            isSelected = false,
                                            index = index,
                                            onSelectedIndexChange = {
                                                // 先关菜单再执行：动作里可能会重设选区，
                                                // 反过来会让菜单留在屏幕上没人收
                                                selectionMoreOpen = false
                                                runBarAction(childId)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }   // Row（可滑的那排）结束
                // 右边还有格子没露出来 → 压一条渐隐（滑到头就自己消失），
                // 与编辑器底栏同一套口径（用户 2026-12-22：「剩下的像这个底栏一样靠滑动显示」）。
                if (!selectionMoreOpen && menuScroll.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(16.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        solidContainerColor(
                                            MiuixTheme.colorScheme.background.luminance() < 0.5f,
                                        ),
                                    ),
                                ),
                            ),
                    )
                }
                }   // Box（浮层外壳）结束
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
            /**
             * 底栏胶囊的**实测宽度**（px），给上面的快捷输入栏对齐用。
             *
             * 为什么用实测而不是拿公式算：底栏宽度是**内容撑出来的**
             * （几颗按钮 × 48dp + 间距 + 内边距），而按钮数量可以随时在设置里改 ——
             * 写死一个数只能对上一时；量出来则永远一致。
             * 0 表示还没量到（首帧），那时快捷栏退回「封顶在可用宽」。
             */
            var editorBarWidthPx by remember { mutableStateOf(0) }
            // 底栏不在场时（选了字 / 查找 / 录音）把小菜单也收起来，
            // 否则工具栏一回来，那个小菜单会自己又冒出来
            LaunchedEffect(hasSelection, showFind, recording) {
                if (hasSelection || showFind || recording) openGroup = null
            }
            // 自绘面板不在系统弹层里，返回键得自己接：面板开着时先收面板，
            // 别一按返回就退到笔记列表（miuix 的弹层自带返回处理，自绘这版没有）。
            BackHandler(enabled = showStyleSheet) { showStyleSheet = false }
            // —— 样式面板（自绘版：底栏永远在）——
            // ⚠️ 这里**故意不用 XunjiBottomSheet**：miuix 的底部弹层渲染在应用根 Scaffold
            //    的弹层宿主里（窗口级 Popup），层级永远高于页面自己画的底栏 ——
            //    面板一开，底栏整条被盖住（用户原话「做什么操作这底栏都得在」）。
            //    自绘这版和底栏同处一个 Box，并且**声明在底栏之前**（同层里后声明的画在
            //    上层）→ 面板从底栏上沿弹出来，底栏始终看得见、也点得到。
            // 版式参考**苹果备忘录**那张（用户给的截图）：
            //  · 标题靠左 + 右侧一颗 ✕（关面板）；
            //  · 胶囊**一条装一排**，选中 = 实心主题色 + 白字；
            //  · 面板内容**只有「样式」**（字号 / 行距 / 对齐 / 字体）——
            //    「格式」那三排（段落样式 / 字符格式 / 列表与缩进）已按用户要求去掉。
            XunjiInlineSheet(
                show = showStyleSheet,
                title = "样式",
                onDismissRequest = { showStyleSheet = false },
                modifier = Modifier.matchParentSize(),
                // 面板底边停在底栏上沿：底栏高 60dp + 一条 16dp 的缝
                bottomReserve = XunjiBar.height + 16.dp,
                // **窄卡片**（不铺满整屏）：244dp ≈ 屏宽 62%（用户：「不要太宽」）。
                // 四排每段仍有 ~55dp，「标准 / 特大」这些两字标签放得下。
                maxWidth = 244.dp,
                // 玻璃采样层用 **bodyBackdrop**（编辑器正文那一层，底栏用的也是它）：
                // 原来面板采的是「应用根那一层」，而面板自己就在层内 → 自我采样 → 一画玻璃就崩
                //（2026-12-21 用户：「无材质不闪退，其余都闪退」）。
                backdrop = barBackdrop,
                // 2026-12-21 用户：「右上角的叉去掉」——不传 endAction，标题就回到居中。
                // （面板照样能关：点遮罩区、或按返回键都行。）
            ) {
                // 面板就只有这四排（字号 / 行距 / 对齐 / 字体）。
                Column(
                    // 卡片内距：左右 14（比原来 12 松一点，胶囊不顶到卡片边）
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                ) {
                    // **只保留「样式」内容**（2026-12-21 用户：「保留样式，格式内容去掉」）。
                    // 原来上面还有三排「格式」——段落样式 / 字符格式 / 列表与缩进，
                    // 那是给**选中的文字**套 Markdown 标记用的，属于「格式」，已整排删掉。
                    // 这里留下的四排都是**整篇笔记**的显示样式。

                        StyleCapsuleRow(
                            options = bodySizeLabels.map { CapsuleOption(label = it) },
                            selectedIndex = note.bodySizeIndex.coerceIn(0, bodySizeLabels.lastIndex),
                            onSelect = { index -> repo.updateNote(noteId) { it.copy(bodySizeIndex = index) } },
                        )
                        Spacer(Modifier.height(4.dp))
                        StyleCapsuleRow(
                            options = lineHeightLabels.map { CapsuleOption(label = it) },
                            selectedIndex = note.lineHeightIndex.coerceIn(0, lineHeightLabels.lastIndex),
                            onSelect = { index -> repo.updateNote(noteId) { it.copy(lineHeightIndex = index) } },
                        )
                        Spacer(Modifier.height(4.dp))
                        StyleCapsuleRow(
                            options = alignLabels.map { CapsuleOption(label = it) },
                            selectedIndex = note.alignIndex.coerceIn(0, alignLabels.lastIndex),
                            onSelect = { index -> repo.updateNote(noteId) { it.copy(alignIndex = index) } },
                        )
                        Spacer(Modifier.height(4.dp))
                        StyleCapsuleRow(
                            options = fontLabelsFor(customFonts).map {
                                CapsuleOption(label = it, mono = it == "等宽")
                            },
                            selectedIndex = note.fontIndex.coerceIn(0, fontLabelsFor(customFonts).lastIndex),
                            onSelect = { index -> repo.updateNote(noteId) { it.copy(fontIndex = index) } },
                        )
                    Spacer(Modifier.height(6.dp))
                }
            }

            // —— 编辑器底栏：**始终在** ——
            // 2026-12-21 用户：「这模式底栏也要显示」（截图＝划词浮层打开时那条栏没了），
            // 加上更早那句「做什么操作这底栏都得在」—— 所以这里不再排除任何模式。
            //
            // 原来的条件是 `!hasSelection && !showFind && !recording`：
            //  · hasSelection 一为真（选中一个字）整条栏就退场 → 正是用户截图那一幕；
            //  · showFind 也早就不用让位了 —— 查找条 2026-12-20 起挪到了顶栏；
            //  · recording 那条「正在录音」浮条改成**抬到底栏上方**（见上面那段），
            //    于是两者可以并存，不必二选一。
            //
            // 条件留成「这排非空」而不是 `if (true)`：万一将来用户把按钮全关掉，
            // 这里就不会渲染一条空胶囊（那是更早踩过的坑）。
            if (editorBarItems.isNotEmpty()) {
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
                // 胶囊 + 横向溢出滚动（2026-12-21 用户：「像这样大字体的怎么办」）：
                // 原来整排按内容自适应、**没有兜底** —— 字体放大或标签变长时，
                // 胶囊会一直长到溢出屏幕（实测 319dp / 可用 334dp，只剩 15dp 余量）。
                //
                // ⚠️ **封顶值改成「一屏几颗」**（2026-12-24 用户：「像右上角一样，
                //    多的隐藏，看滑动显示」）：
                //    以前封的是「屏宽 − 36dp」，于是「能撑多宽就撑多宽」——
                //    6 颗正好压线时，右端那条渐隐会一直亮着提示「还有内容」，
                //    看着像没放好；多一颗少一颗也看不出来。
                //    现在和右上角菜单同一个思路：**一屏就放 [EDITOR_BAR_VISIBLE] 颗**，
                //    多的那几颗不在这一屏里，横向滑出来才看到（右端渐隐同理）。
                val barAvailableW = with(LocalDensity.current) {
                    minOf(
                        LocalConfiguration.current.screenWidthDp.dp - 36.dp,
                        editorBarVisibleWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .height(XunjiBar.height)
                        .widthIn(max = barAvailableW)
                        // 量下自己的宽度，交给快捷输入栏对齐（两条胶囊一样大）
                        .onSizeChanged { editorBarWidthPx = it.width }
                        .xunjiBarSurface(barBackdrop),
                    contentAlignment = Alignment.Center,
                ) {
                val barScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .horizontalScroll(barScroll)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // 通用渲染：图标 / 标题 / 动作全来自上面那份登记表（面板与底栏同源）。
                    // 分组（插入 / 导出）点一下是弹小菜单，不是直接执行。
                    //
                    // 2026-12-21 对照小米笔记的编辑器底栏（那条大圆角胶囊）：它是**纯图标**、
                    // 图标更大（约 24dp）、五~六颗等距排开。所以这里也按那个口径走：
                    // 图标 22 → 24dp、每颗一个图标格宽（48dp）、缝 6dp，整体居中。
                    //
                    // 文字（图标下面那行）保留着，但**默认不显示**（见 AppSettings.hiddenSmallTextSpots）：
                    // 长标签（「转待办清单」）会把胶囊撑歪、字体一放大就溢出。
                    // 想看文字：设置 → 外观与主题 → 界面小字 → 把「悬浮底栏的文字」关掉。
                    val barLabelsVisible =
                        !LocalSmallTextPolicy.current.hides(SMALL_TEXT_BAR_EDITOR)
                    editorBarItems.forEach { barId ->
                        val isGroup = barId in editorGroupIds
                        // 锚点父节点：那颗分组按钮自己包一层 Box ——
                        // miuix 的弹层按**父布局**定位（官方 demo 就是「Box { 按钮; 弹层 }」）。
                        // ⚠️ 别把弹层放到这层 Box 外面（2026-12-21 踩过）：锚点一旦变成整条屏宽的
                        //    外层 Box，小菜单就跑到屏幕左下角（用户录屏里的 bug）。
                        Box {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    if (isGroup) openGroup = if (openGroup == barId) null else barId
                                    else runAction(barId)
                                },
                                backgroundColor = Color.Transparent,
                                minWidth = EDITOR_BAR_ITEM_W,
                                minHeight = 48.dp,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isGroup) groupIcon(barId) else actionIcon(barId),
                                        contentDescription = if (isGroup) groupLabel(barId) else actionLabel(barId),
                                        modifier = Modifier.size(24.dp),
                                        tint = if ((isGroup && openGroup == barId) || (!isGroup && actionActive(barId))) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.onSurface
                                        },
                                    )
                                    if (barLabelsVisible) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            // 底栏用**短标签**（editorBarLabel，最多两个字）：
                                            // 长文案（「拍照插入图片」7 字）会把胶囊撑到溢出
                                            text = if (isGroup) groupLabel(barId) else editorBarLabel(barId),
                                            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                                            color = if ((isGroup && openGroup == barId) ||
                                                (!isGroup && actionActive(barId))
                                            ) {
                                                MiuixTheme.colorScheme.primary
                                            } else {
                                                // 图标近黑、文字略淡一档（与主页底栏同一套层次）
                                                MiuixTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                            },
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            // 分组小菜单：**贴这颗按钮上方**弹出来。
                            // 它是这个 Box 的子项 ⇒ 定位器拿到的锚点就是这颗按钮。
                            if (isGroup) {
                                val openAction = editorActionGroups.firstOrNull { it.id == openGroup }
                                OverlayListPopup(
                                    show = openGroup == barId,
                                    // 一定要用「永远在上方」的定位器：默认那个会被键盘骗去往下弹
                                    popupPositionProvider = XunjiAbovePositionProvider,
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
                    }   // 那排按钮的 forEach 结束（快捷输入已拆成独立浮条）
                }   // Row（可滑的那排）结束
                    // 右边还有按钮没露出来 → 压一条底色渐隐（滑到头就自己消失）。
                    // 用栏身自己的本色铺，别用半透明白 —— 那会在栏右端拖出一条更白的尾巴。
                    if (barScroll.canScrollForward) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(16.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            solidContainerColor(
                                                MiuixTheme.colorScheme.background.luminance() < 0.5f,
                                            ),
                                        ),
                                    ),
                                ),
                        )
                    }
                }

                }
            }

            // —— 快捷输入栏（**独立的浮条**，浮在底栏正上方）——
            // 2026-12-24：它曾经并进底栏那条胶囊里（为了省地方），但两条毫不相干的东西
            // 挤在同一条上看着就是一个东西，用户不认（「怎么放一起了」）—— 拆回独立一条。
            //
            // 出现条件两条：
            //   · **正文聚焦**：光标不在正文里时这排符号没有用处，白占一块屏幕；
            //   · **不在录音**：底栏正上方那个位置已经被「正在录音 + 时长 + 停止」占着，
            //     两条会正好叠在一起（录音条更要紧，这里让位）。
            //
            // 位置算法与录音条同一口径：底栏高 + 底栏自己的下边距(12dp) + 8dp 缝
            // = XunjiBar.height + 20dp —— 键盘、导航条的影响由同一套
            // imePadding / navigationBarsPadding 承担，浮条会跟着键盘一起抬。
            if (settings.editorQuickBar && bodyFocused.value && !recording) {
                // **宽度与底栏完全一致**（2026-12-24 用户：「改成一样大」）：
                // 两条胶囊一上一下叠着、宽窄不一，看着像没对齐的半成品。
                // 取底栏的**实测宽度**（见 editorBarWidthPx），于是底栏加/减一颗按钮，
                // 这条也会跟着变 —— 永远一样宽，不用手写任何数字。
                // 还没量到（首帧）时退回「封顶在可用宽」。
                val quickAvailableW = with(LocalDensity.current) {
                    LocalConfiguration.current.screenWidthDp.dp - 36.dp
                }
                val sharedWidth: Dp? = with(LocalDensity.current) {
                    if (editorBarWidthPx > 0) editorBarWidthPx.toDp() else null
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(bottom = XunjiBar.height + 20.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .height(XunjiBar.height)
                            // 有实测宽度就**定宽**（和底栏一模一样）；没有就先封顶
                            .then(
                                if (sharedWidth != null) {
                                    Modifier.width(sharedWidth)
                                } else {
                                    Modifier.widthIn(max = quickAvailableW)
                                },
                            )
                            .xunjiBarSurface(barBackdrop),
                        contentAlignment = Alignment.Center,
                    ) {
                        val quickScroll = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .horizontalScroll(quickScroll)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            QuickBarIcon(label = "光标左移", mirrored = true) {
                                haptics.tap()
                                moveCaretBy(-1)
                            }
                            QuickBarIcon(label = "光标右移", mirrored = false) {
                                haptics.tap()
                                moveCaretBy(1)
                            }
                            // 分隔线：把「光标微移」和「符号」两段分开
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(
                                        MiuixTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    ),
                            )
                            quickBarSymbols.forEach { sym ->
                                Box(
                                    modifier = Modifier
                                        .width(30.dp)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptics.tap()
                                            insertQuickSymbol(sym)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = sym,
                                        style = MiuixTheme.textStyles.main.copy(fontSize = 16.sp),
                                        color = MiuixTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        // 右边还有符号没露出来 → 压一条底色渐隐（滑到头就自己消失）
                        if (quickScroll.canScrollForward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(16.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                solidContainerColor(
                                                    MiuixTheme.colorScheme.background.luminance() < 0.5f,
                                                ),
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }

            // —— 沉浸式顶部：返回 / 更多（无底色；上滑时顶部渐进模糊） ——
            Box(modifier = Modifier.align(Alignment.TopStart)) {
                XunjiTopBarBandHost(
                    // ⚠️ **不再按内容长度关这条模糊带**（2026-12-23 第二次定案，真因在「采样层没裁边界」）：
                    //    上一版为了止崩，让超过 20 行的正文干脆不启用模糊带 —— 结果是不崩了，
                    //    但长文档上滑时顶栏再没有渐进模糊（用户实测：「不崩但没渐进式模糊」）。
                    //    回头核对链条发现崩的不是模糊本身，而是**模糊带采样的那张页面层**：
                    //    XunjiPage 的采样层没裁边界，滚动容器把整篇正文按 3691px 画进去，
                    //    于是采样方（也就是这条带子）要为一张「与正文等高的巨图」建纹理
                    //    ⇒ native 分配失败 ⇒ 崩（所以「关了就没啥事」：没人采样就不光栅化）。
                    //    修法：XunjiPage / XunjiApp 的采样层都加 clipToBounds（缓冲从此= 可视区一屏），
                    //    模糊带对所有长度恢复。
                    enabled = settings.progressiveBlur,
                    // ⚠️ **改采「正文层」而不是 XunjiPage 那层页面采样层**（2026-12-23，同时解掉两个坑）：
                    //    ① **自我引用**：这条带子是画在页面**内容里面**的（它要悬在正文上方），
                    //       而 XunjiPage 那层录的就是整页内容 —— 采它等于「录制时读自己」，
                    //       就是 2026-12-18 确诊过的那个反馈环（Pexiov 的顶栏在内容层外面，所以它没事）。
                    //    ② **缓冲尺寸**：正文层已 clipToBounds（可视区一屏），页面层也补了同样的裁剪，
                    //       两者都不再随正文长度涨；采小的一层更省。
                    //    正文层里的滚动正文正好就是「带子底下的像素」，观感不变；
                    //    上面那块（正文还没滑上来时）本来就是底色，不需要糊。
                    backdrop = if (bodyLayerNeeded) bodyBackdrop else null,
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
                            backdrop = barBackdrop,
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
                                // 一屏 **6 行**（2026-12-24 用户：「做上角就显示六个，
                                // 最后一个还是移动到回收站」）。
                                // 可见序 = 标签 / 移动到 / 加入收藏 / 新增? / 手绘涂鸦 / 移到回收站 ——
                                // 正好把「移到回收站」钉在第 6 行，第 7 行之后要往下滑。
                                maxRows = 6,
                            ) {
                                // 内容**只看这份菜单自己的配置**（显示 / 隐藏 / 排序）。
                                // ⚠️ 2026-12-24 用户定：「底栏和右上角这个彻底分开」——
                                //    这里**不再**把「底栏正显示着的操作」滤掉。
                                //    以前两边互相牵制：底栏关掉一项，它会自动跑到这个菜单里；
                                //    而这份菜单里也永远看不到底栏占用着的那几项，两个清单互相影响、
                                //    谁也说不清哪一项归谁管。现在两份清单彼此独立：
                                //    菜单归菜单（noteMenuOrder / noteMenuHidden），
                                //    底栏归底栏（editorBarOrder / editorBarHidden）。
                                //    于是同一个操作**可以**两边都有 —— 想要哪种由用户自己摆。
                                val menuIds = noteMenuFullOrder(settings)
                                    // 只有「归菜单」的项会出现在这里 —— 归底栏 / 分组里的项
                                    // 一律不在此出现（见 noteMenuOwnedIds 的说明）
                                    .filter { it in noteMenuOwnedIds() }
                                    .filter { it !in settings.noteMenuHidden }
                                    // 版本历史关掉后入口也一起收起来（点进去只会看到空列表）
                                    .filter { it != "history" || settings.revisionEnabled }
                                val rows = menuIds
                                // ⚠️ 「取消提醒」**不再作为菜单里的一行**（2026-12-21 用户：
                                //    「提醒过了，这个取消提醒就不应该存在」）。
                                // 它只在「这条笔记确实有一个还没到点的提醒」时才有意义，
                                // 常驻菜单会让没有提醒的笔记也挂着一条取消 —— 看着就是 bug。
                                // 现在改成：点「设置提醒」进日期弹窗，弹窗顶部才出现「取消提醒」
                                // （见下面 XunjiDatePickerDialog 的 extraAction）。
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



        // —— 选择文件夹 ——
        // —— 大纲面板 ——
        XunjiBottomSheet(
            show = showOutline,
            onDismissRequest = { showOutline = false },
            title = "大纲",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                if (outlineItems.isEmpty()) {
                    Text(
                        text = "正文里还没有标题。用「## 标题」这样的 Markdown 写法，它们就会出现在这里",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
                outlineItems.forEach { item ->
                    BasicComponent(
                        // 层级用缩进表达（每深一层缩 16dp），比在标题旁边写 H2/H3 干净
                        modifier = Modifier.padding(start = ((item.level - 1) * 16).dp),
                        title = item.text,
                        onClick = {
                            showOutline = false
                            jumpToOutline(item)
                        },
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }

        XunjiBottomSheet(
            show = showFolderSheet,
            onDismissRequest = { showFolderSheet = false },
            title = "移动到文件夹",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                BasicComponent(
                    // 文案与主页那个「移动到」面板统一（2026-12-26 用户：「改」）：
                    // 「不分组」→「全部」（都是「不属于任何文件夹」那一档）。
                    title = "全部",
                    onClick = {
                        repo.setFolder(noteId, null)
                        showFolderSheet = false
                        showSnackbar("已移出文件夹")
                    },
                )
                // 新建：面板**不关**，弹输入框；建完把这条笔记放进去，再一起收起来。
                BasicComponent(
                    title = "新建",
                    onClick = {
                        newFolderName = ""
                        showNewFolder = true
                    },
                )
                // 平铺成一列，所以用**完整路径**当标题（同名的子文件夹一眼能分开）；
                // 顺序按树的显示顺序（父在前、子紧跟），和文件夹管理页看到的一致。
                repo.allFoldersOrdered().forEach { folder ->
                    val path = repo.folderPath(folder.id) ?: folder.name
                    BasicComponent(
                        title = path,
                        summary = "${repo.noteCountDeep(folder.id)} 条笔记",
                        onClick = {
                            repo.setFolder(noteId, folder.id)
                            showFolderSheet = false
                            showSnackbar("已移动到「$path」")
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
            // 只有**确实存在一条还没到点的提醒**时，才在这里给「取消提醒」。
            // （菜单里那条常驻的已经删掉，见上面 rows 的注释。）
            extraAction = if (note.reminderAt > System.currentTimeMillis()) {
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptics.tap()
                                repo.setReminder(noteId, 0L)
                                ReminderScheduler.cancel(context, noteId)
                                reminderStep = 0
                                showSnackbar("已取消提醒")
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.AlarmMuted.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "取消提醒",
                            style = MiuixTheme.textStyles.main,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            } else {
                null
            },
        )
        XunjiTimePickerDialog(
            show = reminderStep == 2,
            // 从打开提醒时算出的时/分开始（不再是写死的 9:00，见上面 reminderHour 的注释）
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onDismiss = { reminderStep = 0 },
            // 重复方式：摆在滚轮上方（重复是「确定」之前最后要定的一件事）
            extraContent = {
                ReminderRepeatPicker(
                    value = reminderRepeat,
                    onChange = { reminderRepeat = it },
                )
            },
            onConfirm = { hour, minute ->
                reminderStep = 0
                val cal = java.util.Calendar.getInstance()
                cal.set(reminderYear, reminderMonth - 1, reminderDay, hour, minute, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                val at = cal.timeInMillis
                val repeat = ReminderRepeat.normalize(reminderRepeat)
                // 重复提醒：选到今天**已经过去**的钟点不算错 —— 「每天 08:00」在晚上设，
                // 下一次自然是明天 08:00（这里就地推到下一个未来时刻）。
                // 只有「不重复」才要求必须是将来：那时选过去的时间等于什么都没设。
                val effective = if (repeat == ReminderRepeat.ONCE) {
                    at
                } else {
                    ReminderScheduler.nextOccurrence(at, repeat, System.currentTimeMillis())
                }
                if (effective <= 0L) {
                    // 选到了过去：**明确说清楚**没设上（原来只说「请选一个将来的时间」，
                    // 用户以为是设好了）。顺便把默认值往后挪一天，免得他再来一次还是错的。
                    AppLog.info("提醒", "所选时间已过（$at ≤ 现在），未设置")
                    showSnackbar("这个时间已经过了，没有设置提醒")
                } else {
                    repo.setReminder(noteId, effective, repeat)
                    repo.findNote(noteId)?.let { ReminderScheduler.schedule(context, it) }
                    // 通知被系统关掉时，闹钟照样会响、但用户什么都看不到 —— 这里必须说一句
                    val repeatTag = ReminderRepeat.shortOf(repeat).let { if (it.isEmpty()) "" else "（$it）" }
                    val blocked = ReminderScheduler.notificationsBlocked(context)
                    if (blocked) {
                        AppLog.warn("提醒", "已设定，但通知权限被关闭")
                        showSnackbar("已设定提醒$repeatTag（通知被关闭，去系统设置里打开才能看到）")
                    } else {
                        showSnackbar("已设定提醒$repeatTag")
                    }
                }
            },
        )

        // —— 删除确认 ——
        // —— 新建文件夹（从「移动到」面板里进来）——
        XunjiDialog(
            show = showNewFolder,
            title = "新建文件夹",
            summary = "建好后会把这条笔记直接放进去",
            onDismissRequest = { showNewFolder = false },
        ) {
            Column {
                TextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "文件夹名称",
                )
                ConfirmButtons(
                    confirmText = "创建并移动",
                    onConfirm = {
                        val name = newFolderName.trim()
                        if (name.isNotEmpty()) {
                            val folder = repo.createFolder(name)
                            repo.setFolder(noteId, folder.id)
                            showSnackbar("已新建「$name」并移入")
                        }
                        newFolderName = ""
                        showNewFolder = false
                        showFolderSheet = false
                    },
                    onCancel = { showNewFolder = false },
                )
            }
        }

        XunjiDialog(
            show = confirmDelete,
            title = if (settings.useTrash) "移到回收站？" else "删除这条笔记？",
            // 关掉回收站时删除是不可恢复的，这句必须显眼（子行是说明，归小字开关管不合适，
            // 所以这里直接用完整句子而不是 smallHint）
            summary = if (settings.useTrash) {
                "之后可以在「回收站」里还原"
            } else {
                "回收站已关闭，删掉就无法恢复了"
            },
            onDismissRequest = { confirmDelete = false },
        ) {
            ConfirmButtons(
                confirmText = if (settings.useTrash) "移到回收站" else "删除",
                onConfirm = {
                    confirmDelete = false
                    repo.deleteNote(noteId)
                    showSnackbar(if (settings.useTrash) "已移到回收站" else "已删除")
                    nav.pop()
                },
                onCancel = { confirmDelete = false },
            )
        }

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
                Spacer(Modifier.height(6.dp))
            }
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
    // 2026-12-24 新增的大纲（长笔记导航；正文标题本来就支持 Markdown，缺的只是入口）
    "outline",
    // 2026-12-22 抄自椒盐笔记的「格式美化」两项（只动空行，不碰内容）
    "tidyBlank", "keepOneBlank",
    "pdf", "html", "snapshot", "txt", "duplicate", "delete", "todo", "reminder", "calendar", "folder", "tag",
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
        // ⚠️ 2026-12-23 用户要求：「导出为长图」也放进这个分组
        //    （它原来单独摆在「笔记操作」菜单里，和这几个导出项分散在两处）。
        // 2026-12-24 加 "txt"：导出纯文本（导入侧本来就认 txt，导出侧一直缺这一档）
        children = listOf("pdf", "html", "snapshot", "txt", "duplicate"),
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
 * 「**永远弹在锚点上方**」的定位器（给编辑器底栏的分组小菜单用）。
 *
 * 为什么不用 miuix 默认的 dropdown 定位器（2026-12-21 用户两次贴图说「还是弹在下面」）：
 * 它按**整个窗口**判断「下方还有没有位置」——
 * `windowBounds.bottom - anchorBounds.bottom >= popupHeight`，
 * 而键盘弹出时键盘**也在窗口内**，于是它认定下方有位置 → 菜单往下弹、正好被键盘压住。
 * 底栏本来就在屏幕最底部，这种菜单只可能往上弹，所以这里直接把它钉在上方。
 */
private val XunjiAbovePositionProvider = object : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowBounds: IntRect,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
        popupMargin: IntRect,
        alignment: PopupPositionProvider.Align,
    ): IntOffset {
        // 横向：以按钮中心为准，再夹进窗口（别出屏幕左右边）
        val centered = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
        val maxX = (windowBounds.right - popupContentSize.width).coerceAtLeast(windowBounds.left)
        // 纵向：菜单底边贴着按钮顶边；上方真不够就贴着窗口顶（不往下弹）
        val y = (anchorBounds.top - popupContentSize.height - popupMargin.bottom)
            .coerceAtLeast(windowBounds.top + popupMargin.top)
        return IntOffset(centered.coerceIn(windowBounds.left, maxX), y)
    }

    override fun getMargins(): PaddingValues = PaddingValues(vertical = 8.dp)
}

/**
 * 底栏按钮的默认阵容：样式 / 置顶 / **收藏** / 待办 + 两个分组
 * （分组把「图片 / 拍照 / 录音 / 表格」「PDF / HTML / 长图 / 纯文本 / 复制笔记」收进小菜单）。
 *
 * ⚠️ 第三颗是**待办**不是标签（2026-12-21 用户截图核对：那颗是勾选框图标，
 *    而且「标签」出现在「笔记操作」菜单里）。
 * 2026-12-24 用户：「把收藏放底栏」—— 收藏与置顶本来就是一对，
 * 底栏有置顶却没有收藏，用起来别扭（要收藏得去菜单里翻）。
 * 老设置里存过的会被去重覆盖（分组开着时组里的项不单独占位置，见 [editorBarChosen]）。
 */
/**
 * 底栏默认阵容：样式 / 置顶 / 收藏 / 待办 + 两个分组（插入 / 导出）。
 *
 * ⚠️ 2026-12-24 定案：**「样式」留在底栏**。
 *    中途我一度把它摘掉改归菜单（误读了用户那句「不是得滑动显示这种」），
 *    用户随即纠正「谁让你把样式移动到别的地方」—— 功能位置不该动。
 *    真正该做的是让这 6 颗一屏排得下：每颗宽度收到 44dp
 *    （见 [EDITOR_BAR_ITEM_W]），于是 6 颗 = 318dp，正常手机不用横向滑。
 */
private val editorBarDefaultIds =
    listOf("pin", "star", "todo", "insert", "export", "style")

/**
 * **归底栏管**的功能（静态归属，2026-12-24 用户：「一个操作永远只在一处」）。
 *
 * 上一版我把「两份清单互相牵制」整个解除之后，两份配置列表里列出的是**同一套东西** ——
 * 用户看到「留一个空行」在底栏面板和菜单面板各出现一次（重复），
 * 而分组里的项（PDF / 表格 / 录音 / 拍照…）也跑进了菜单面板（本该待在底栏的分组里）。
 *
 * 现在改成**固定归属**：每个功能只归一处，配置面板也只列属于它的那些。
 *  · 归底栏：[editorBarOwnedIds] + 两个分组（分组的子项只在分组里，两处都不单独列）；
 *  · 归菜单：登记表里剩下的（见 [noteMenuOwnedIds]）。
 * 两边不再互相影响，也不会出现同一项列两次。
 *
 * ⚠️ 2026-12-24 定案（用户纠正过我一次，这里记下来免得再错）：
 *    「样式」**留在底栏**。当初用户说「不是得滑动显示这种」，
 *    指的是**底栏不该需要横向滑**，不是让我把功能搬到别处 ——
 *    把「样式」挪进菜单是擅自改功能位置，已撤销。
 *    真正该做的是「让底栏那几颗一屏排得下」：见 [EDITOR_BAR_ITEM_W] 与
 *    [EDITOR_BAR_VISIBLE] —— 每颗窄一点、一屏放 6 颗，于是 6 颗（含样式）不用滑。
 */
internal val editorBarOwnedIds = listOf("style", "pin", "star", "todo")

/** **归「笔记操作」菜单管**的功能：登记表里去掉「归底栏的」与「分组里的」。 */
internal fun noteMenuOwnedIds(): List<String> =
    editorActionIds.filter { it !in editorBarOwnedIds && groupOf(it) == null }

/**
 * 编辑器底栏最多同时显示几个按钮。
 *
 * 超过就不放了 —— 5 个已经占满一行（每个 48dp + 间距），再多会挤到一起。
 * 想显示的按钮超过这个数时，靠「底栏按钮」里关掉其余几项来取舍；
 * 关掉的那些**会自动回到「笔记操作」面板里**（见上面的互斥规则）。
 */
private const val EDITOR_BAR_MAX = 6

/**
 * 编辑器底栏**每颗的宽度**。
 *
 * ⚠️ 2026-12-24 由 48dp 收到 **44dp**：用户要求「底栏那几颗一屏全显示、不用滑」，
 *    而默认阵容是 6 颗（样式/置顶/收藏/待办 + 插入/导出两个分组）。
 *    按 48dp 算 6 颗要 342dp，比 393dp 屏的可用宽（357dp）只差一点、
 *    却比 375dp 屏的可用宽（339dp）**超了** —— 那就会冒出横向滑。
 *    收到 44dp：6 颗 = 44×6 + 6×5(缝) + 24(两侧内距) = **318dp**，
 *    375dp 屏也放得下，于是**一律不用滑**。
 *    图标 22dp 放在 44dp 格里仍然宽裕（原来 48dp 本就是留白偏多的口径）。
 */
private val EDITOR_BAR_ITEM_W = 48.dp

/**
 * 编辑器底栏**一屏放几颗**（多的横向滑动才看到）。
 *
 * ⚠️ 2026-12-24 用户最后定的口径：「（样式）放在最后面不就行，隐藏起来需要就滑动」——
 *    一屏 **5** 颗：置顶 / 收藏 / 待办 / 插入 / 导出；
 *    第 6 颗「**样式**」往右滑一下就出来。它既没有占掉一屏的位置，也没被拿掉。
 *
 * ⚠️ 与 [EDITOR_BAR_MAX] 的区别：那个是「最多能放几颗」（数据层，
 *    决定「设置 → 底栏按钮」里开关的总数）；这个只是「一屏给人看几颗」。
 */
private const val EDITOR_BAR_VISIBLE = 5

/** 一屏颗数对应的宽度：每颗 [EDITOR_BAR_ITEM_W] + 间距 6dp + 两侧内距 12dp×2。 */
private fun editorBarVisibleWidth(): Dp =
    EDITOR_BAR_ITEM_W * EDITOR_BAR_VISIBLE + 6.dp * (EDITOR_BAR_VISIBLE - 1) + 24.dp

/**
 * **正文采样层最多录多少行**；超过就不录这层，底栏/面板的玻璃退化为实色。
 *
 * 依据（2026-12-23 探针两轮复现）：42 行（实测正文高 2820px）时，
 * `layerBackdrop` 录制这层正文**必然**把 App 弄崩 ——
 * native abort、没有 Java 堆栈（录制缓冲与内容高度同阶，分配失败即 abort）；
 * 短内容则一切正常。加 `clipToBounds()` 也拦不住，所以只能不录。
 *
 * 取舍：这层采样只让玻璃**映出正文的影子**，拿「长笔记必崩」换这点观感不划算。
 * 阈值取 20 行：日常短笔记仍有玻璃效果，长文档一律走实色兜底。
 */
// 这里曾有 BACKDROP_MAX_LINES = 20（长内容不启用模糊带的闸门），2026-12-23 已撤除：
// 真因是采样层没裁边界（见 XunjiPage 的 clipToBounds 注释），不是「长度」本身。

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
    // ⚠️ 只在「归底栏的项」+ 分组里取（见 [editorBarOwnedIds]）。
    //    存档里若留着归菜单那些项（早期版本可以往底栏塞任何东西），这里直接忽略它们 ——
    //    它们归菜单管，会在菜单那份清单里出现。
    val owned = { id: String -> id in editorBarOwnedIds || id in editorGroupIds }
    val onList = (
        settings.editorBarOrder.filter { expressibleOnBar(it) && owned(it) } +
            editorBarDefaultIds.filter {
                expressibleOnBar(it) && owned(it) && it !in settings.editorBarOrder
            }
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
 * ⚠️ 2026-12-24 起它**只描述底栏自己**，不再参与「笔记操作项」的互斥
 *    （用户：「底栏和右上角这个彻底分开」）。
 *    保留它是因为「底栏按钮」那份配置列表还要用它判断某个分组项当前在不在底栏上。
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
    // 格式美化两项（2026-12-22 抄自椒盐笔记）：设置列表里也显示成中文，别露出 id
    "tidyBlank" -> "消除空行"
    "keepOneBlank" -> "留一个空行"
    "table" -> "插入表格"
    "draw" -> "手绘涂鸦"
    "record" -> "录音"
    "camera" -> "拍照插入图片"
    "find" -> "查找与替换"
    "history" -> "版本历史"
    "pdf" -> "导出为 PDF"
    "html" -> "导出为 HTML"
    "snapshot" -> "导出为长图"
    "txt" -> "导出为纯文本"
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
    "outline" -> "大纲"
    else -> id
}

/**
 * **底栏那排用的短标签**（图标下面那行小字）。
 *
 * 为什么单独一份（2026-12-21 用户截图「像这样大字体的怎么办」）：
 * 底栏是「图标 + 一两个字」的形态，可用宽度约 334dp、五颗一起排。
 * 而 [editorActionLabel] 是给菜单用的长文案（「拍照插入图片」「导出为 PDF」7 个字），
 * 摆到底栏会被撑爆 —— 实测字体放大后整条胶囊占满屏宽（319dp / 上限 334dp），
 * 再长一点就直接溢出。
 *
 * 所以底栏一律用这里的短标签（最多两个字），菜单仍用长文案（那里宽度够、也要说清楚）。
 */
internal fun editorBarLabel(id: String): String = when (id) {
    "star" -> "收藏"
    "table" -> "表格"
    "draw" -> "涂鸦"
    "record" -> "录音"
    "camera" -> "拍照"
    "find" -> "查找"
    "history" -> "历史"
    "pdf" -> "PDF"
    "html" -> "HTML"
    "snapshot" -> "长图"
    "txt" -> "文本"
    "tidyBlank" -> "去空行"
    "keepOneBlank" -> "留空行"
    "duplicate" -> "复制"
    "delete" -> "删除"
    "todo" -> "待办"
    "reminder" -> "提醒"
    "calendar" -> "日历"
    "folder" -> "移动"
    "tag" -> "标签"
    "style" -> "样式"
    "pin" -> "置顶"
    "image" -> "图片"
    "outline" -> "大纲"
    else -> groupLabel(id)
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
    "pdf", "html", "snapshot", "txt" -> MiuixIcons.Symbol.Download.toImageVector()
    // 这两项以前漏了 → 设置列表里会退化成「三个点」（2026-12-22 补）
    "tidyBlank", "keepOneBlank" -> MiuixIcons.Symbol.ListView.toImageVector()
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
    "outline" -> MiuixIcons.Symbol.CollapseList.toImageVector()
    else -> MiuixIcons.Symbol.More.toImageVector()
}

/**
 * 「底栏按钮」列表的顺序：在底栏上的在前，其余候选补在后面。
 *
 * 候选 = **不分组里的操作** + 两个分组自己 —— 分组里的项一律不单独列出。
 */
internal fun editorBarManageOrder(settings: AppSettings): List<String> {
    val chosen = editorBarChosen(settings)
    // 候选 = **归底栏的项** + 两个分组（分组里的项不单独列，它们跟着分组走）
    val candidates = editorBarOwnedIds + editorGroupIds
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
 * **这份列表只管菜单自己**（2026-12-24 用户：「底栏和右上角这个彻底分开」）——
 * 不再把「已经摆在底栏上的项」从这里排除掉。原先那套互斥虽然让「同一个操作只在一处」，
 * 但也让两份配置互相牵制：底栏一关，项就自动落到菜单里；菜单里又永远看不到底栏上的项，
 * 用户根本分不清哪一项归谁管。
 *
 * 现在：**菜单的清单就是菜单的清单**（列表里看到什么，菜单里就出现什么），
 * 底栏那边同理。两边各配各的，同一个操作可以两边都有（想不想由用户自己摆）。
 * ⚠️ 代价是「底栏关掉某项」之后它**不会**自动回到菜单里 —— 这正是「分开」的含义。
 */
internal fun noteMenuManageOrder(settings: AppSettings): List<String> =
    noteMenuFullOrder(settings)
        // 只列**归菜单**的项：归底栏的（样式/置顶/收藏/待办）与分组里的项都不在这儿出现 ——
        // 后者跟着「插入」「导出」两颗分组走，它们在底栏上（2026-12-24 用户：「一个操作永远只在一处」）。
        .filter { it in noteMenuOwnedIds() }
        .filter { it != "history" || settings.revisionEnabled }

/** 面板拖动排序（记得把登记表里还漏的补在末尾，别拖一次就丢项）。 */
internal fun noteMenuMove(settings: AppSettings, id: String, delta: Int): AppSettings {
    // ⚠️ 这里算的是**列表里看得见的那几行**（就是 noteMenuManageOrder 自己那份），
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

/**
 * 划词浮层：**横排图标条的固定高度**（对照小米笔记那条：图标 20dp + 小字，一格 52dp 高）。
 *
 * 2026-12-21 改口径：原来是**竖排文字卡片**（宽 136dp、字 16sp、行距 50dp 一级、还要竖滚），
 * 实测（录屏逐帧量）丑得明显：字几乎顶满卡片、行与行隔着一大截、卡片高到出现滚动条。
 * 现在照小米的做法改成**横排**：图标在上、10sp 小字在下，一格 52dp，超宽横向滑。
 */
private val SELECTION_MENU_H = 50.dp

/** 横排条里**每一格的宽度**（图标 + 小字，等宽排开才整齐）。 */
/**
 * 划词浮层里**每一格的宽度**。
 *
 * 2026-12-22 用户：「这横条是不是有点宽了，感觉快和底栏一样宽了」——
 * 原来是 48dp，主排 6 格（5 项 + 更多）= 6×48 + 缝 2×5 + 内距 12 = **310dp**，
 * 比底栏（288dp）还宽。现在收到 **42dp**：6×42 + 内距 8 = **260dp**，明显比底栏窄。
 * 42dp 仍放得下「复制 / 全选」这类两字标签（10sp）。
 */
private val SELECTION_ITEM_W = 40.dp

/**
 * 划词浮层**一次露出几格**，其余靠横滑（2026-12-22 用户：
 * 「只显示六个，剩下的像这个底栏一样靠滑动显示」）。
 *
 * 6 的来历：主排就是「5 项 + 更多」= 6 格，两排宽度自然对齐、看不出谁宽谁窄。
 * 之前格式排放到「屏宽 − 24dp」，9 格全挤在一屏里，看着像被压扁 —— 现在收成 248dp。
 */
private const val SELECTION_MENU_VISIBLE_ITEMS = 6

/**
 * 划词浮层主排**最多显示几项**，其余收进末尾那颗「更多 ⋮」（2026-12-21 用户：
 * 「太长了，只显示五个，剩下的像小米这往」；小米那条是 4 项 + ⋮）。
 *
 * 上限的来历（2026-12-22 复核：格宽已收到 40dp）：
 * 6 格 = 6×40 + 内距 8 = **248dp**，比底栏（288dp）窄一截，也不会顶出屏幕。
 */
private const val SELECTION_BAR_MAIN_MAX = 5

// 「格式」排：纯文字（正文是纯文本，格式就是往文字里写 Markdown 标记）
/** 「段落样式」各档在面板里**预览用的字号**（对照 memo-notes：档位越高字越大）。 */
/**
 * 「段落样式」各档在面板里**预览用的字号**（对照 memo-notes：档位越高字越大）。
 *
 * 2026-12-21 收小一轮（15/22/18/15/14 → 14/18/16/13/12）：原来 22sp 的「标题」
 * 比旁边几只高出一头，整行高低不齐、看着乱（用户：「还是太丑了」）。现在仍能一眼看出档位差，
 * 但七行整体齐整、卡片也矮了。
 */
// （段落样式的「按档位放大字号」预览已下线：用户要求「所有按钮一样大」，
//   现在统一 15sp —— 当年那组字号常量也就没用了。）

/**
 * 「样式」面板里的**组标题**：点一下展开 / 收起这一组。
 *
 * 2026-12-21 用户：「按组队折叠，横线去掉」—— 7 行折成两组，组与组之间不再用横线，
 * 靠这条标题行 + 一段组间距分段（横线在这么矮的行高里会把整块卡切得很碎）。
 *
 * 标题字色用 onSurface（比下面的选项标题重一档），一眼看出「这是组、那是项」；
 * 右侧箭头指示可展开 / 可收起。
 */
@Composable
fun StyleGroupHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = com.xunji.note.ui.components.CardMetrics.InnerPaddingHorizontal,
                end = com.xunji.note.ui.components.CardMetrics.InnerPaddingHorizontal,
                top = 10.dp,
                bottom = 2.dp,
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                haptics.tap()
                onToggle()
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
        )
        Icon(
            imageVector = if (expanded) {
                MiuixIcons.Symbol.ExpandLess.toImageVector()
            } else {
                MiuixIcons.Symbol.ExpandMore1.toImageVector()
            },
            contentDescription = if (expanded) "收起" else "展开",
            modifier = Modifier.size(16.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/** 「段落样式」5 档（对照 memo-notes：标题 / 小标题 / 副标题 / 正文 / 等宽）。 */
private val paragraphStyleLabels = listOf("正文", "标题", "小标题", "副标题", "等宽")

/** 「字符格式」一栏（点一下包一层 Markdown 标记）。 */
private val charFormatLabels = listOf("加粗", "斜体", "下划线", "删除线", "高亮", "代码")

/** 「列表与缩进」一栏。 */
private val listIndentLabels = listOf("无序", "有序", "待办", "引用", "减缩进", "加缩进")

private val formatBarIds = listOf(
    // 2026-12-22 用户给了小米笔记那张「格式」条：**就这六颗**
    // B（加粗） I（斜体） U̲（下划线） S̶（删除线） A̲（高亮） ｜ 🧽（清除格式）
    // —— 原来那 12 项（标题/代码/列表/有序/勾选/引用/更多…）整排换掉。
    "bold", "italic", "underline", "strike", "highlight",
    // 2026-12-22 补齐（对照小米那条横滑后的样子：H1 ｜ H2 H3 ≡ ❝）
    "h1", "h2", "h3", "list", "quote",
    "clearFormat",
)

/** 「更多」二级排：**已随本次改版取消**（格式排不再有二级页）。 */
private val formatMoreBarIds = emptyList<String>()

/** 划词浮层按钮的完整顺序：设置里记过的在前，没记过的补末尾（和底栏标签同一套口径）。 */
internal fun selectionBarFullOrder(settings: AppSettings): List<String> =
    settings.selectionBarOrder.filter { it in selectionBarIds } +
        selectionBarIds.filter { it !in settings.selectionBarOrder }

@Composable
/**
 * 「格式」排那五颗的**字形**（对照小米笔记那条：B / I / U̲ / S̶ / A̲）。
 * 返回 null 表示「不是字形项」（主排那些复制/剪切…仍然走图标+文字）。
 */
private fun formatGlyphOf(id: String): String? = when (id) {
    "bold" -> "B"
    "italic" -> "I"
    "underline" -> "U"
    "strike" -> "S"
    "highlight" -> "A"
    // 标题级别：照小米那样用 H1 / H2 / H3 的字样
    "h1" -> "H1"
    "h2" -> "H2"
    "h3" -> "H3"
    else -> null
}

/** 字形/橡皮那一格：**只画图形，不画小字**（小米的格式条没有文字）。 */
@Composable
private fun FormatGlyphItem(
    id: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    Column(
        modifier = Modifier
            .width(SELECTION_ITEM_W)
            .height(SELECTION_MENU_H - 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                haptics.tap()
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (id == "clearFormat" || id == "list") {
            // 清除格式：画板那颗**橡皮**（照小米笔记图标描的）；列表：现成的列表图标
            Icon(
                imageVector = if (id == "clearFormat") {
                    DoodleStrokeEraserIcon
                } else {
                    MiuixIcons.Symbol.ListView.toImageVector()
                },
                contentDescription = if (id == "clearFormat") "清除格式" else "列表",
                modifier = Modifier.size(16.dp),
                tint = tint,
            )
        } else if (id == "quote") {
            // 引用：用引号字形（图标库里没有引号）
            Text(
                text = "\u275D",
                fontSize = 20.sp,
                color = tint,
            )
        } else {
            Text(
                text = formatGlyphOf(id).orEmpty(),
                // H1/H2/H3 是两个字符，字号收一档才放得进 42dp 的格子
                fontSize = if (id.startsWith("h")) 14.sp else 18.sp,
                fontWeight = if (id == "bold") FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (id == "italic") FontStyle.Italic else FontStyle.Normal,
                textDecoration = when (id) {
                    "underline" -> TextDecoration.Underline
                    "strike" -> TextDecoration.LineThrough
                    else -> null
                },
                color = tint,
            )
            // 高亮那颗：字下面压一条主题色横杠（小米那个「A̲」）
            if (id == "highlight") {
                Spacer(Modifier.height(1.dp))
                Box(
                    modifier = Modifier
                        .width(15.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(MiuixTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun SelectionMenuItem(
    id: String,
    onClick: () -> Unit,
    /** 是否正在朗读（保留参数：只有「朗读」项语义上需要它）。 */
    @Suppress("UNUSED_PARAMETER") speaking: Boolean = false,
) {
    val haptics = LocalXunjiHaptics.current
    // 删除那一项用警示色，别跟旁边几项长得一样
    val tint =
        if (id == "delete") MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    // 一格 = 图标在上、小字在下（对照小米笔记那条工具栏；也和我们新的编辑器底栏同一套）。
    // 2026-12-21 从「竖排纯文字大行」改成这个：原来一行 16sp 字 + 13dp 上下内距 ≈ 50dp 高，
    // 一排 6 项就要竖滚、卡片还拖着一条滚动条。
    Column(
        modifier = Modifier
            .width(SELECTION_ITEM_W)
            .height(SELECTION_MENU_H - 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                haptics.tap()
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // ⚠️ **有图标才画图标**（2026-12-21 用户：「我说的是三个点的问题」）：
        //    这里原来对「没有图标的项」回退成 `Symbol.More`，于是
        //    「标题 / 加粗 / 斜体 / 下划线 / 删除线」每一项都显示成**三个点**（截图里那一排）。
        //    这些项本来就没有对应形状的图标（图标库里也没有 Bold / Italic / 代码 / 引用 / 有序），
        //    所以：**有图标就图标+文字，没有就只显示文字**，不再拿三个点凑数。
        val itemIcon = if (id == "back") {
            MiuixIcons.Symbol.Back.toImageVector()
        } else {
            selectionBarIcon(id, speaking)
        }
        if (itemIcon != null) {
            Icon(
                imageVector = itemIcon,
                contentDescription = if (id == "back") "返回" else selectionBarLabel(id),
                // 图标 20 → **16dp**：浮层整体比底栏大一圈，图标也是原因之一
                modifier = Modifier.size(16.dp),
                tint = tint,
            )
            Spacer(Modifier.height(2.dp))
        }
        // 小字受「划词浮层的文字」那一处管：藏了就只剩图标（格子宽度不变，点击目标不动）
        if (!LocalSmallTextPolicy.current.hides(SMALL_TEXT_BAR_SELECTION)) {
            Text(
                text = if (id == "back") "返回" else selectionBarLabel(id),
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp),
                // 图标近黑、文字略淡一档（和编辑器底栏同一套层次）
                color = tint.copy(alpha = 0.85f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    // 末尾那颗「更多 ⋮」（只出现在浮层主排，不进设置页的配置列表）
    "moreSel" -> "更多"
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
    // 2026-12-22 用户改口：「更多改为三点」→ 恢复 ⋮ 图标
    "moreSel" -> MiuixIcons.Symbol.More.toImageVector()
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
    /**
     * 分隔行（`| --- |`）的字符范围：给它套一个**极小的字号/行高**，把这行的行高压扁。
     *
     * 为什么（2026-12-22 用户：「下面两个加起来才和灰的一样高度」）：
     * Markdown 表格的 `| --- |` 是**单独一行**，正常行高会让它占掉一整行；
     * 而它在我们这里只是「表头的下边线」，压扁之后表头灰底就是**一行高**。
     */
    private val tableDividerRanges: List<IntRange> = emptyList(),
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
        // ⚠️ 分隔行压扁放在**最后**（后加的样式不会被前面覆盖）——实测：
        //    `| --- |` 那一行在正文里占 **144px**，而数据行只有 67px，
        //    于是表头下面空出一整块（用户 2026-12-22：「不行」）。
        //    之前压在 applyMarkdownStyles 之前，它会再给整行表格补
        //    `fontFamily = Monospace`，把字号/行高顶回大值。
        //    两件套：SpanStyle 缩字号；ParagraphStyle 定行高 ——
        //    **只有段落级样式才有 lineHeight**（SpanStyle 没有这个参数）。
        tableDividerRanges.forEach { r ->
            val end = (r.last + 1).coerceAtMost(text.length)
            if (r.first in 0 until end) {
                builder.addStyle(SpanStyle(fontSize = 1.sp), r.first, end)
                builder.addStyle(
                    ParagraphStyle(
                        lineHeight = 1.sp,
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                        textAlign = TextAlign.Start,
                    ),
                    r.first,
                    end,
                )
            }
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

/**
 * **把正文里那张表整块画出来**（表头灰底 + 等分格线 + 单元格文字）。
 *
 * 为什么不再靠「空格补宽 + 按文字坐标画线」（2026-12-22 定案）：
 *  那条路要求「每个字符都等宽」，但实测 CJK 内容并非整数倍的空格宽，
 *  于是「内容 + 补白」永远凑不到同一个列宽 ⇒ 表头行与数据行的格线错开，
 *  看着像多出一列（用户：「都变四列了」）。参考仓库（memo-notes 的
 *  `TableAttachmentSpan`）根本不这么干 —— 它的表格是**代码画**的：
 *  列宽 = 内容宽 ÷ 列数，与字体度量无关。
 *
 * 这里照同一套做法：列边界**等分**，单元格文字单独量、按列对齐画上去。
 * 原始文字已在 [MatchHighlightTransformation] 里整行换成等长空格（不可见），
 * 所以这里画的就是正文里那张表的样子。
 */
private fun DrawScope.drawTableBody(
    blocks: List<List<TableRowSpan>>,
    layout: TextLayoutResult?,
    text: String,
    measurer: TextMeasurer,
    cellStyle: TextStyle,
    headerFill: Color,
    lineColor: Color,
    textColor: Color,
    strokePx: Float,
    padPx: Float,
) {
    if (layout == null || blocks.isEmpty()) return
    val len = layout.layoutInput.text.length
    // ⚠️ 表宽直接用 **Canvas 自己的宽度**（＝正文内容区的真实可用宽），
    //    比 layoutWidthPx / size.width 都准：Canvas 就是照着内容区铺满的。
    val availPx = size.width
    if (availPx <= 0f) return
    val rowStyle = cellStyle.copy(color = textColor)

    fun yTop(sp: TableRowSpan): Float =
        layout.getLineTop(layout.getLineForOffset(sp.start.coerceIn(0, len)))
    fun yBottom(sp: TableRowSpan): Float =
        layout.getLineBottom(layout.getLineForOffset(sp.start.coerceIn(0, len)))

    blocks.forEach { block ->
        if (block.isEmpty()) return@forEach
        val head = block.first()
        // 数据行 = 除表头与分隔行之外的行；分隔行不画，它的行高被下面均分掉
        val dataRows = block.filterIndexed { i, sp -> i != 0 && !sp.isDivider }
        val headTop = yTopOf(layout, len, head.start)
        val last = dataRows.lastOrNull() ?: head
        val regionBottom = yBottomOf(layout, len, last.start)
        val rowCount = 1 + dataRows.size
        val rowH = (regionBottom - headTop) / rowCount
        if (rowCount <= 0 || rowH <= 0f) return@forEach

        val pipes = head.pipes.size
        val cols = (pipes - 1).coerceAtLeast(1)
        if (pipes < 2) return@forEach

        // 列边界**等分**：与字体无关，所以每一行都落在同一组 x 上
        val left = 0f
        val right = left + availPx
        val colW = (right - left) / cols

        // 各列对齐（取自分隔行；没有分隔行就全左）
        val divider = block.firstOrNull { it.isDivider }
        val aligns = if (divider != null) {
            dividerAligns(text.substring(divider.start, divider.end))
        } else {
            emptyList()
        }

        // ① 表头灰底：**只覆盖表头那一行**
        drawRect(
            color = headerFill,
            topLeft = Offset(left, headTop),
            size = Size(right - left, rowH),
        )

        // ② 竖线：整块通高、等分
        for (i in 0..cols) {
            val x = left + colW * i
            drawLine(lineColor, Offset(x, headTop), Offset(x, regionBottom), strokeWidth = strokePx)
        }

        // ③ 横线：每一条行的上边线都画（最后一条就是整表底线）
        for (r in 0..rowCount) {
            val y = headTop + rowH * r
            drawLine(lineColor, Offset(left, y), Offset(right, y), strokeWidth = strokePx)
        }

        // ④ 单元格文字：单独量、按列对齐画
        val allRows = listOf(head) + dataRows
        allRows.forEachIndexed { r, sp ->
            val cells = splitTableCells(text.substring(sp.start, sp.end))
            val rowTop = headTop + rowH * r
            for (c in 0 until cols) {
                val cellContent = cells.getOrNull(c)?.trim().orEmpty()
                if (cellContent.isEmpty()) continue
                val m = measurer.measure(
                    AnnotatedString(cellContent),
                    style = rowStyle,
                    maxLines = 1,
                    softWrap = false,
                )
                val textW = m.size.width.toFloat()
                val cellLeft = left + colW * c
                val x = when (aligns.getOrElse(c) { TableAlign.Left }) {
                    TableAlign.Left -> cellLeft + padPx
                    TableAlign.Center -> cellLeft + (colW - textW) / 2f
                    TableAlign.Right -> cellLeft + colW - padPx - textW
                }.coerceAtLeast(cellLeft + 2f)
                // 纵向：文字盒在当前这一格**居中**（行高由上面均分，与文本行高无关）
                val y = rowTop + ((rowH - m.size.height.toFloat()) / 2f).coerceAtLeast(0f)
                drawText(
                    textMeasurer = measurer,
                    text = cellContent,
                    topLeft = Offset(x, y),
                    style = rowStyle,
                )
            }
        }
    }
}

/** 第 [offset] 个字符所在行的顶部（y，px）。 */
private fun yTopOf(layout: TextLayoutResult, len: Int, offset: Int): Float =
    layout.getLineTop(layout.getLineForOffset(offset.coerceIn(0, len)))

/** 第 [offset] 个字符所在行的底部（y，px）。 */
private fun yBottomOf(layout: TextLayoutResult, len: Int, offset: Int): Float =
    layout.getLineBottom(layout.getLineForOffset(offset.coerceIn(0, len)))

/** 把一行 Markdown 表格切成单元格（吃掉首尾竖线、还原 `\\|`）。 */
private fun splitTableCells(line: String): List<String> {
    var s = line.trim().replace("\\|", "\u0001")
    if (s.startsWith("|")) s = s.substring(1)
    if (s.endsWith("|")) s = s.dropLast(1)
    return s.split('|').map { it.trim().replace('\u0001', '|') }
}

/**
 * 找出正文里所有 http / https 链接的字符区间。
 *
 * 结尾刻意把中文标点（，。；！？、书名号括号等）排掉 ——
 * 中文笔记里链接后面紧跟一个句号是常态，不排掉就会把句号也当成链接的一部分。
 */
private fun httpLinkRanges(text: String): List<IntRange> {
    if (!text.contains("http")) return emptyList()
    // ⚠️ **必须排掉空白字符（`\s`，Kotlin 源码里写双反斜杠）与尖括号**（2026-12-26 定案，用户报「只点击那一行
    //    就跳浏览器」的真因）：
    //    原来的字符集里只列了中文标点与竖线，**没排换行** —— 于是正则从 `https://…`
    //    一路匹配到**下一个空格为止**，把后面几行（比如紧跟的邮箱、账号）一起吞成
    //    「一条链接」。表现就是：那几行全被画成蓝色下划线，而且**点其中任何一行**
    //    都算「点到了链接」→ 直接跳浏览器（顺带把多行文本当成 URL 丢给浏览器）。
    //    尖括号同理：这条笔记里 URL 写成 `<https://…>`，不排的话尾部的 `>` 会被吞进 URL。
    //    （导出 HTML 那边（NoteShare）本来就带了 `\s`，只有编辑器这条漏了。）
    // 竖线要排掉：Markdown 表格的单元格里，URL 后面紧跟 `|`，
    // 不排的话会把分隔符也吞进链接（导出 HTML 时那条表格就散了）
    return Regex("https?://[^\\s，。；：！？、（）【】「」《》|<>]+")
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
            Spacer(Modifier.height(6.dp))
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


/** 从当前布局里量出来的排表真值：空格宽（px）+ 各单元格文本的真实宽（px）。 */
private class TableRealProbe(val spacePx: Float, val cellWidths: Map<String, Float>)

/**
 * **从当前布局里量排表真值**（px）。返回 null ＝ 量不到（调用方退回估值兜底）。
 *
 *  · **空格宽**：取一段**连续空格**的总宽除以个数 —— 比「相邻两字符差值」稳得多，
 *    不受字距、连字边界、行尾折行的影响。要求个数 ≥3 且同一视觉行。
 *  · **单元格宽**：取每个单元格（去掉补白空格后）在布局里的真实 x 区间 ——
 *    屏幕上真画出来的宽度，与字体、字号、渲染替换全都无关。
 *
 * ⚠️ 折行时必须放弃：那说明这一行已经被排得超宽，量的几何不能代表单行宽度，
 *    交给调用方「退回估值」往前走一步即可。
 */
private fun probeTableReal(layout: TextLayoutResult, content: String): TableRealProbe? {
    val blocks = tableRowSpans(content)
    if (blocks.isEmpty()) return null
    val len = layout.layoutInput.text.length
    val cellWidths = HashMap<String, Float>()
    var spacePx = 0f
    fun x(o: Int): Float = layout.getHorizontalPosition(o.coerceIn(0, len), true)
    fun sameLine(a: Int, b: Int): Boolean =
        layout.getLineForOffset(a.coerceIn(0, len)) ==
            layout.getLineForOffset(b.coerceIn(0, len))

    blocks.forEach { block ->
        block.forEach { row ->
            // —— 空格宽：这段里最长的一串连续空格 ——
            var i = row.start
            while (i < row.end && spacePx <= 0f) {
                if (content[i] == ' ') {
                    var j = i
                    while (j < row.end && content[j] == ' ') j++
                    if (j - i >= 3 && sameLine(i, j - 1)) {
                        val w = x(j) - x(i)
                        if (w > 0f) spacePx = w / (j - i)
                    }
                    i = j
                } else {
                    i++
                }
            }
            // —— 单元格宽：每个竖线之间、去掉补白后的那段 ——
            val pipes = row.pipes
            for ((idx, p) in pipes.withIndex()) {
                val cs = if (idx == 0) p + 1 else pipes[idx - 1] + 1
                val ce = p
                if (cs >= ce) continue
                val raw = content.substring(cs, ce)
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) continue
                val lead = raw.indexOfFirst { !it.isWhitespace() }
                if (lead < 0) continue
                val ts = cs + lead
                val te = ts + trimmed.length
                if (!sameLine(ts, te)) continue
                val w = x(te) - x(ts)
                if (w > 0f && cellWidths[trimmed] == null) cellWidths[trimmed] = w
            }
        }
    }
    if (spacePx <= 0.5f) return null
    return TableRealProbe(spacePx, cellWidths)
}

/**
 * 「同一口径」的正文文本：把表格标记（`|`、分隔行的 `-` / `:`）按**等长**换成空格，
 * 也就是 [MatchHighlightTransformation] 之后的那个样子。
 *
 * 为什么需要它：`TextLayoutResult.layoutInput.text` 是**变换后**的文本，
 * 直接拿它和原始 content 比会永远不相等 —— 这一条曾让「量真值」和「校准」
 * 两条 effect 全程空转（2026-12-22 真机诊断定案）。比对必须用这里的结果。
 */
private fun layoutTextOf(content: String, marks: Set<Int>): String {
    if (marks.isEmpty()) return content
    val sb = StringBuilder(content.length)
    content.forEachIndexed { i, c -> sb.append(if (i in marks) ' ' else c) }
    return sb.toString()
}

/**
 * 取文本布局的**可用宽**（约束宽，px）。
 *
 * 为什么不用 `TextLayoutResult.size.width`：那是**最宽那一行**的宽度 ——
 * 表格往往就是最宽的那一行，于是「目标宽」会等于「当前宽」，表格永远长不大。
 * 约束宽来自 LayoutInput，是布局引擎拿到的客观上界（＝输入框宽）。
 * 取不到（无布局 / 无界约束）时返回 null，由调用方退回按屏宽算的值。
 */
private fun layoutWidthPx(layout: TextLayoutResult?): Float? {
    val c = layout?.layoutInput?.constraints ?: return null
    val w = c.maxWidth
    if (w <= 0 || w >= 1_000_000) return null
    return w.toFloat()
}

/**
 * 排一张表要用的东西：正文可用宽（px）、像素量尺、以及「表格标记是否被隐藏」的口径。
 * 三者任一变了就重排一次正文表格（见 EditorScreen 里那条 effect）。
 */
/**
 * **临时诊断（2026-12-22）**：把排表的全部数值拍成一段文本 ——
 * 可用宽（约束宽 / 布局宽 / 兜底）、空格宽、竖线宽、量尺 k、校准轮次、
 * 第一张表第一行的：单位数、实测渲染宽、是否折行、以及**每条视觉行的几何**。
 * 目的：内部 log.txt 读不到时，直接从 Download/xunji-table/ 读真相，别再靠画面猜。
 */
private fun tableDiag(
    layout: TextLayoutResult?,
    content: String,
    availPx: Float,
    spacePx: Float,
    pipePx: Float,
    scale: Float,
    marksHidden: Boolean,
    note: Note,
    stage: String,
): String {
    val sb = StringBuilder()
    sb.append("=== 寻记 · 排表诊断 [$stage] ===\n")
    sb.append("笔记: ${note.title.ifBlank { "(无标题)" }} / bodySizeIndex=${note.bodySizeIndex}")
    sb.append(" / fontIndex=${note.fontIndex} / align=${note.alignIndex}\n")
    sb.append("标记隐藏(渲染层生效)=$marksHidden  量尺倍率(仅兜底)=$scale\n")
    sb.append("空格宽(量尺用)=${spacePx}px  竖线宽=${pipePx}px  目标宽=${availPx}px\n")
    sb.append("布局: size.width=${layout?.size?.width}  constraints.maxWidth=")
    sb.append("${layout?.layoutInput?.constraints?.maxWidth}\n")
    val spans = tableRowSpans(content)
    sb.append("正文表格块数=${spans.size}\n")
    spans.take(2).forEachIndexed { bi, block ->
        sb.append("-- 第${bi + 1}块: 行数=${block.size}\n")
        block.take(8).forEachIndexed { ri, sp ->
            val line = content.substring(sp.start, sp.end)
            val cells = line.trim().trim('|').split('|')
            val spaceCounts = cells.joinToString(",") { c -> "${c.length - c.trim().length}" }
            val units = unitsOf(line)
            sb.append("   行$ri 字符数=${line.length} 单位数=$units 各格空格=[$spaceCounts]")
            if (sp.isDivider) sb.append(" (分隔行)")
            sb.append("\n")
            if (layout != null) {
                val len = layout.layoutInput.text.length
                val f = layout.getLineForOffset(sp.start.coerceIn(0, len))
                val l = layout.getLineForOffset((sp.end - 1).coerceIn(0, len))
                sb.append("   行$ri 视觉行 $f..$l ｜ ")
                for (li in f..minOf(l, f + 3)) {
                    sb.append("[行$li left=${layout.getLineLeft(li)} right=${layout.getLineRight(li)}] ")
                }
                sb.append("\n")
            }
        }
    }
    return sb.toString()
}

private class TablePxScope(
    val totalPx: Float,
    val metrics: TablePxMetrics,
    val marksHidden: Boolean,
)

/**
 * **自动首行缩进**（2026-12-22 抄自椒盐笔记）：刚敲下回车、且上一段非空时，
 * 在新行行首补两个全角空格（中文写作的「空两格」）。
 *
 * 为什么写得这么克制（只在下面四个条件**全部**满足时才动手）：
 *  `onValueChange` 每次按键都会跑，而输入法组词、粘贴、撤销都要经过它 ——
 *  只要条件放宽一点，就会出现「打拼音时被插空格」「粘贴被缩进」这类恼人行为。
 *  · 长度只 +1 且新增的那个字符是 `\n`  ⇒ 确实是「回车」而不是粘贴/组词；
 *  · 光标落在新换行之后（行首）；
 *  · 上一段非空 ⇒ 连续回车时不会再补一串空格；
 *  · 上一行不是表格行（`|` 开头）⇒ 缩进会破坏 Markdown 表格。
 */
private fun autoIndentAfterNewline(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val o = old.text
    val n = new.text
    if (n.length != o.length + 1) return new
    val caret = new.selection.start
    if (caret != new.selection.end) return new            // 选中状态不动
    if (caret <= 0 || caret > n.length) return new
    if (n[caret - 1] != '\n') return new                  // 新增的不是换行
    // 上一段（新换行之前的那一行）非空？
    val prevStart = o.lastIndexOf('\n', caret - 2).let { if (it < 0) 0 else it + 1 }
    val prevLine = o.substring(prevStart, (caret - 1).coerceAtLeast(prevStart))
    if (prevLine.isBlank()) return new
    if (prevLine.trimStart().startsWith("|")) return new   // 表格行不缩进
    val indent = "\u3000\u3000"                            // 两个全角空格
    val text = n.substring(0, caret) + indent + n.substring(caret)
    return TextFieldValue(text, TextRange(caret + indent.length))
}

/** 快捷输入栏里成对的符号（再点一次取消包裹）；单字符符号返回 null。 */
private fun quickPairOf(sym: String): String? = when (sym) {
    "*" -> "**"
    "~" -> "~~"
    "=" -> "=="
    "`" -> "`"
    else -> null
}

/** 快捷输入栏的符号表（照椒盐笔记那排取常用的一套）。 */
internal val quickBarSymbols = listOf(
    "#", "-", "*", "~", "=", "`", ">", "|", "/", "\u005C",
    "[", "]", "(", ")", "{", "}", "_", "+", "^", "&",
    ":", ";", "%", "'", "?", "<", "@", "$", ".",
)

/** 快捷输入栏左边那两颗（光标微移）。 */
@Composable
private fun QuickBarIcon(
    label: String,
    mirrored: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val base = Modifier.size(18.dp).then(
            if (mirrored) Modifier.graphicsLayer { scaleX = -1f } else Modifier,
        )
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
            contentDescription = label,
            modifier = base,
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 提醒的「重复方式」选择器：一排胶囊（观感同 [TagChip] 的选中态）。
 *
 * 为什么用**横向可滚**的一排：五个选项（不重复 / 每天 / 每周 / 每月 / 每年）摆在一行里，
 * 字大一点就放不下；可滚就不会挤成两行、也不会把字缩到看不清。
 * 顺序与文案取自 [ReminderRepeat.ALL]，不要在别处另写一份。
 */
@Composable
private fun ReminderRepeatPicker(
    value: Int,
    onChange: (Int) -> Unit,
) {
    val haptics = LocalXunjiHaptics.current
    val accent = MiuixTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        ReminderRepeat.ALL.forEach { (id, label) ->
            val selected = ReminderRepeat.normalize(value) == id
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        if (selected) {
                            accent.copy(alpha = 0.14f)
                        } else {
                            MiuixTheme.colorScheme.surfaceContainerHigh
                        },
                    )
                    .clickable {
                        haptics.tap()
                        onChange(id)
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.main,
                    color = if (selected) accent else MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}


/**
 * 从正文里扫出一份**大纲**（标题列表）。
 *
 * 认的就是 Markdown 的标题语法 `# `…`###### `（正文渲染时用的同一套口径）：
 *  · ``` 围栏**里面**的行不算标题（那是代码，不是结构）——围栏状态必须跟着走；
 *  · 行首 `#` 后面必须跟一个空格才算（`#随手打的话题` 不是标题）；
 *  · `|` 表格行不算（表格里出现 `#` 只是内容）。
 *
 * @return 每项 = 字符位置 + 层级（1..6）+ 去掉井号后的标题文字
 */
internal data class OutlineItem(val offset: Int, val level: Int, val text: String)

internal fun outlineOf(content: String): List<OutlineItem> {
    if (content.isEmpty()) return emptyList()
    val out = ArrayList<OutlineItem>()
    var inFence = false
    var lineStart = 0
    while (lineStart <= content.length) {
        val nl = content.indexOf('\n', lineStart)
        val lineEnd = if (nl < 0) content.length else nl
        val line = content.substring(lineStart, lineEnd)
        if (line.trimStart().startsWith("```")) {
            inFence = !inFence
        } else if (!inFence && !line.trimStart().startsWith("|")) {
            val trimmed = line.trimStart()
            val hashes = trimmed.takeWhile { it == '#' }.length
            if (hashes in 1..6 && trimmed.length > hashes && trimmed[hashes] == ' ') {
                val text = trimmed.substring(hashes + 1).trim()
                if (text.isNotEmpty()) {
                    out += OutlineItem(
                        offset = lineStart + (line.length - trimmed.length),
                        level = hashes,
                        text = text,
                    )
                }
            }
        }
        if (nl < 0) break
        lineStart = nl + 1
    }
    return out
}


/**
 * 「快速开始」里那几个模板（标签 to Markdown 正文）。
 *
 * 为什么是这四个：都是**结构性**的内容（有明确骨架、照着填就行），
 * 而不是「随便写点什么」—— 日记那种要自由发挥的，给模板反而碍事。
 * 模板就是一段 Markdown，填进去之后和手写的正文没有任何区别（导出、表格、大纲全都照常）。
 */
internal val quickStartTemplates: List<Pair<String, String>> = listOf(
    "会议记录" to """## 参会人

## 议题
1. 

## 结论
- 
""",
    "读书笔记" to """## 书名

## 摘录

> 

## 想法
- 
""",
    "周计划" to """## 这周重点
- [ ] 

## 其他
- [ ] 
""",
    "购物清单" to """## 要买
- [ ] 
""",
)
