package com.xunji.note.ui.settings

import com.xunji.note.data.AppLog
import androidx.compose.ui.unit.DpSize
import com.xunji.note.util.AppIconVariant
import com.xunji.note.util.AppIcon
import com.xunji.note.ui.components.AppIconListRow
import com.xunji.note.ui.components.XunjiIconVectors
import com.xunji.note.ui.components.AppIconBrushes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.StartupGuard
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.ThemePreviewCard
import com.xunji.note.ui.components.ToggleOrderItem
import com.xunji.note.ui.components.ToggleOrderList
import com.xunji.note.ui.components.moveWithinGroup
import com.xunji.note.ui.components.barFullOrder
import com.xunji.note.ui.components.multiSelectItemNames
import com.xunji.note.ui.components.multiSelectIcon
import com.xunji.note.ui.components.multiSelectFullOrder
import com.xunji.note.ui.components.barItemIcon
import com.xunji.note.ui.components.barItemNames
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.components.smallTextSpotLabels
import com.xunji.note.util.TodoNotification
import top.yukonga.miuix.kmp.icon.symbol.More
import com.xunji.note.ui.editor.selectionBarFullOrder
import com.xunji.note.ui.editor.editorActionIds
import com.xunji.note.ui.editor.editorActionLabel
import com.xunji.note.ui.editor.editorActionIcon
import com.xunji.note.ui.editor.editorBarManageOrder
import com.xunji.note.ui.editor.editorBarChosen
import com.xunji.note.ui.editor.editorBarToggle
import com.xunji.note.ui.editor.editorBarMove
import com.xunji.note.ui.editor.editorGroupIds
import com.xunji.note.ui.editor.groupLabel
import com.xunji.note.ui.editor.groupIcon
import com.xunji.note.ui.editor.noteMenuManageOrder
import com.xunji.note.ui.editor.noteMenuToggle
import com.xunji.note.ui.editor.noteMenuMove
import com.xunji.note.ui.editor.selectionBarIcon
import com.xunji.note.ui.editor.selectionBarLabel
import com.xunji.note.ui.material.GlassSafety
import com.xunji.note.ui.material.XunjiMaterial
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.ui.theme.MAX_FONT_SCALE
import com.xunji.note.ui.theme.MIN_FONT_SCALE
import com.xunji.note.ui.theme.selectableKeyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import com.xunji.note.ui.components.XunjiBottomSheet
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.xunjiScrollTick

/** 图标样式 → 底色。加新图标时在 AppIconVariant 里加一项，这里补一行即可（编译器会提醒）。 */
private fun iconBrush(variant: AppIconVariant) = when (variant) {
    AppIconVariant.Blue -> AppIconBrushes.Blue
    AppIconVariant.Amber -> AppIconBrushes.Amber
}

/** 图标样式 → 前景矢量。 */
private fun iconVector(variant: AppIconVariant): androidx.compose.ui.graphics.vector.ImageVector =
    when (variant) {
        AppIconVariant.Blue -> XunjiIconVectors.Blue
        AppIconVariant.Amber -> XunjiIconVectors.Amber
    }

private val blurStyleLabels = listOf("默认样式", "COUI 样式")

private fun queryDisplayName(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

/** 字体缩放的百分比范围，与滑块保持一致。 */

@Composable
fun AppearanceScreen(
    nav: Navigator,
    showSnackbar: (String) -> Unit,
) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val fonts by repo.fonts.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showNavBarSheet by remember { mutableStateOf(false) }
    var showMultiSelectSheet by remember { mutableStateOf(false) }
    var showSelectionBarSheet by remember { mutableStateOf(false) }
    // 编辑器「底栏按钮」与「笔记操作项」的配置（从编辑器的「笔记操作」面板挪过来的）
    var showEditorBarSheet by remember { mutableStateOf(false) }
    var showNoteMenuSheet by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)
    var showIconSheet by remember { mutableStateOf(false) }
    // 应用图标（activity-alias 切换）
    var currentIcon by remember { mutableStateOf(AppIcon.current(context)) }
    val switchIcon: (AppIconVariant) -> Unit = { variant ->
        if (AppIcon.apply(context, variant)) {
            currentIcon = variant
            showSnackbar("已切换为「${variant.label}」图标，桌面可能需要几秒刷新")
        } else {
            showSnackbar("当前已经是「${variant.label}」图标")
        }
    }

    val toggleNavBarItem: (String) -> Unit = { id ->
        repo.updateSettings { s ->
            s.copy(
                navBarHidden = if (id in s.navBarHidden) s.navBarHidden - id else s.navBarHidden + id,
            )
        }
    }

    val toggleMultiSelectItem: (String) -> Unit = { id ->
        repo.updateSettings { s ->
            s.copy(
                multiSelectHidden = if (id in s.multiSelectHidden) {
                    s.multiSelectHidden - id
                } else {
                    s.multiSelectHidden + id
                },
            )
        }
    }

    // —— 划词浮层的按钮：和「底栏标签」「多选操作栏」同一套 ——
    val toggleSelectionBarItem: (String) -> Unit = { id ->
        repo.updateSettings { s ->
            s.copy(
                selectionBarHidden = if (id in s.selectionBarHidden) {
                    s.selectionBarHidden - id
                } else {
                    s.selectionBarHidden + id
                },
            )
        }
    }

    val moveSelectionBarItem: (String, Int) -> Unit = { id, delta ->
        repo.updateSettings { s ->
            // 隐藏的沉在下面那排，所以只在**本组内**换位（见 moveWithinGroup）
            s.copy(
                selectionBarOrder = moveWithinGroup(
                    ids = selectionBarFullOrder(s),
                    hidden = s.selectionBarHidden,
                    id = id,
                    delta = delta,
                ),
            )
        }
    }

    val moveMultiSelectItem: (String, Int) -> Unit = { id, delta ->
        repo.updateSettings { s ->
            s.copy(
                multiSelectOrder = moveWithinGroup(
                    ids = multiSelectFullOrder(s.multiSelectOrder),
                    hidden = s.multiSelectHidden,
                    id = id,
                    delta = delta,
                ),
            )
        }
    }

    val moveNavBarItem: (String, Int) -> Unit = { id, delta ->
        repo.updateSettings { s ->
            // ⚠️ 必须用 barFullOrder 而不是 s.navBarOrder：
            // 后者是「上次保存的顺序」，里面没有后来新增的标签（tags）——
            // 拿它去找索引会得到 -1，于是新标签怎么拖都不动。
            // 用完整顺序算完再整份写回，老数据也就顺手补齐了。
            s.copy(
                navBarOrder = moveWithinGroup(
                    ids = barFullOrder(s.navBarOrder),
                    hidden = s.navBarHidden,
                    id = id,
                    delta = delta,
                ),
            )
        }
    }

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val pickFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        val displayName = queryDisplayName(context, uri)
                            ?: "font-${System.currentTimeMillis()}.ttf"
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            repo.importFont(input, displayName)
                        }
                    }.getOrNull()
                }
                if (imported != null) {
                    showSnackbar("已导入字体「${imported.substringBeforeLast('.')}」")
                } else {
                    showSnackbar("字体导入失败，请选择 .ttf / .otf 文件")
                }
            }
        }
    }

    val systemDark = isSystemInDarkTheme()
    val followSystem = settings.colorMode == 0 || settings.colorMode == 3
    val darkSelected = settings.colorMode == 2 || settings.colorMode == 5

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
                    title = "外观与主题",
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
            Spacer(Modifier.height(14.dp))

            SmallTitle("深色模式")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                ThemePreviewCard(
                    label = "浅色模式",
                    dark = false,
                    selected = !followSystem && !darkSelected,
                    following = followSystem && !systemDark,
                    onClick = { repo.updateSettings { it.copy(colorMode = 1) } },
                    modifier = Modifier.weight(1f),
                )
                ThemePreviewCard(
                    label = "深色模式",
                    dark = true,
                    selected = !followSystem && darkSelected,
                    following = followSystem && systemDark,
                    onClick = { repo.updateSettings { it.copy(colorMode = 2) } },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            SettingsCard {
                SwitchPreference(
                    checked = followSystem,
                    onCheckedChange = { on ->
                        repo.updateSettings {
                            it.copy(colorMode = if (on) 3 else if (darkSelected) 2 else 1)
                        }
                    },
                    title = "跟随系统",
                )
            }

            // 颜色与底栏合成一张卡：Monet 动态取色已移除，主题色固定由下方预设色生成
            SmallTitle("颜色与材质")
            SettingsCard {
                OverlayDropdownPreference(
                    items = selectableKeyColors.map { it.first },
                    selectedIndex = (settings.keyColorIndex - 1).coerceIn(0, selectableKeyColors.lastIndex),
                    title = "主题颜色",
                    onSelectedIndexChange = { repo.updateSettings { s -> s.copy(keyColorIndex = it + 1) } },
                )
                OverlayDropdownPreference(
                    items = listOf("普通底栏", "悬浮底栏"),
                    selectedIndex = if (settings.navBarFloating) 1 else 0,
                    title = "底栏样式",
                    onSelectedIndexChange = { repo.updateSettings { s -> s.copy(navBarFloating = it == 1) } },
                )
                // 应用材质效果：柔光玻璃 / 液态玻璃 / 清透磨砂 / 无材质（与 Pexiov 同一套档位）
                // 触感反馈（与 Pexiov 同序：在应用材质效果之前）
                SwitchPreference(
                    checked = settings.hapticEnabled,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(hapticEnabled = on) }
                        AppLog.info("触感反馈", if (on) "已开启" else "已关闭")
                    },
                    title = "触感反馈",
                    summary = smallHint(settings, "拖动与按压时振动"),
                )
                // 材质状态：这是「状态」不是「说明」，**不受「隐藏小字提示」管** ——
                // 藏了就会出现「沉浸莫名没了、还查不出为什么」这种事
                // （用户既定口径：说明受开关管，状态永不隐藏）。
                // 读一下 revision：材质档、降级状态一变，这一行要跟着变。
                @Suppress("UNUSED_VARIABLE")
                val materialRevision = GlassSafety.revision
                val materialDown = GlassSafety.safeMode || GlassSafety.lastFailure != null
                OverlayDropdownPreference(
                    items = XunjiMaterial.labels(),
                    selectedIndex = XunjiMaterial.indexOf(settings.appMaterial),
                    title = "应用材质效果",
                    // 下拉右侧已经显示当前档位，这行只在「降级 / 本机不支持」时才出现
                    summary = when {
                        GlassSafety.safeMode -> "已临时关闭（上次启动异常），整机正在用纯色"
                        GlassSafety.lastFailure != null -> "已自动降级为纯色（材质绘制异常）"
                        !XunjiMaterial.isSelectable() -> "本机不支持模糊"
                        else -> null
                    },
                    enabled = XunjiMaterial.isSelectable(),
                    onSelectedIndexChange = { index ->
                        val value = XunjiMaterial.valueAt(index)
                        // 手动选档 = 明确表态要再试一次：清掉降级状态与安全模式，
                        // 并把「自愈额度」还回去（见 StartupGuard.probeCrash）
                        // 切档 → 异步重探（见 GlassSafety.retryProbe 的说明：
                        // 同步编译 5 份 AGSL 就是「切换材质时卡一下」的原因）
                        GlassSafety.retryProbe("用户手动选择", async = true)
                        StartupGuard.resetProbeCrash(context)
                        repo.updateSettings { s -> s.copy(appMaterial = value) }
                        AppLog.info("材质", "已切换为「${XunjiMaterial.labelOf(value)}」")
                    },
                )
                if (materialDown) {
                    // 一键把沉浸要回来：不必去猜「先换别的档再换回来」那套。
                    // 只在降级/安全模式时出现 —— 正常状态下不留多余的入口。
                    BasicComponent(
                        title = "恢复沉浸",
                        summary = "重新开启玻璃材质，现在就试一次",
                        onClick = {
                            GlassSafety.retryProbe("用户手动恢复", async = true)
                            StartupGuard.resetProbeCrash(context)
                            AppLog.info("材质", "用户点了「恢复沉浸」")
                            showSnackbar("已重新开启材质")
                        },
                    )
                }
                // 顶栏渐进式模糊：**「无材质」档下直接不可用**（用户 2026-12-21：
                // 「用无材质，渐进式模糊那个就不能打开显示」）。
                // 理由也说得通：渐进模糊本身就依赖材质那套模糊能力，无材质档下它本来就没效果，
                // 与其让开关开着却没反应，不如在这里就拦住。
                SwitchPreference(
                    checked = settings.progressiveBlur,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(progressiveBlur = on) }
                        AppLog.info("顶栏模糊", if (on) "已开启" else "已关闭")
                    },
                    title = "顶栏渐进式模糊",
                    enabled = settings.appMaterial != XunjiMaterial.NONE,
                    summary = smallHint(
                        settings,
                        if (settings.appMaterial == XunjiMaterial.NONE) {
                            "「无材质」档下用不了；想用它先把「应用材质效果」换成别的档"
                        } else {
                            ""
                        },
                    ),
                )
                // 液态档滑块回弹：只对「液态玻璃」有意义
                SwitchPreference(
                    checked = settings.liquidSliderBounce,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(liquidSliderBounce = on) }
                        AppLog.info("材质", if (on) "液态滑块回弹：已开启" else "液态滑块回弹：已关闭")
                    },
                    title = "液态滑块回弹",
                    summary = smallHint(
                        settings,
                        when {
                            settings.appMaterial != XunjiMaterial.LIQUID -> "仅「液态玻璃」档可见"
                            settings.liquidSliderBounce -> "拖动时会拉伸、松手弹回"
                            else -> "只跟手移动，不拉伸、不回弹"
                        },
                    ),
                )
                // 渐进模糊样式：默认样式（AGSL 逐像素渐变） / COUI 样式（两遍可变半径高斯）
                OverlayDropdownPreference(
                    items = blurStyleLabels,
                    selectedIndex = if (settings.progressiveBlurStyle) 0 else 1,
                    title = "渐进模糊样式",
                    summary = smallHint(
                        settings,
                        when {
                            !settings.progressiveBlur -> "顶栏模糊已关"
                            settings.appMaterial == XunjiMaterial.NONE -> "无材质档下不可用"
                            else -> ""
                        },
                    ),
                    enabled = settings.progressiveBlur && settings.appMaterial != XunjiMaterial.NONE,
                    onSelectedIndexChange = { index ->
                        repo.updateSettings { s -> s.copy(progressiveBlurStyle = index == 0) }
                        AppLog.info("顶栏模糊", if (index == 0) "样式：默认样式" else "样式：COUI 样式")
                    },
                )
                ArrowPreference(
                    title = "底栏标签",
                    onClick = { showNavBarSheet = true },
                )
                ArrowPreference(
                    title = "多选操作栏",
                    onClick = { showMultiSelectSheet = true },
                )
                ArrowPreference(
                    title = "划词浮层按钮",
                    onClick = { showSelectionBarSheet = true },
                )
                // —— 下面两项从编辑器的「笔记操作」面板挪到这里（2026-12-20）——
                // 理由：它们本来就是**配置项**（配编辑器底栏 / 配「笔记操作」面板放什么），
                // 不是「对这条笔记做什么操作」，放在设置里更顺，也省得每次要进笔记才能改。
                ArrowPreference(
                    title = "笔记操作底栏按钮",
                    onClick = { showEditorBarSheet = true },
                )
                ArrowPreference(
                    title = "笔记操作项",
                    onClick = { showNoteMenuSheet = true },
                )
            }

            SmallTitle("应用图标")
            SettingsCard {
                ArrowPreference(
                    title = "图标样式",
                    // 这行也是「说明性的第二行」（用户要求一并隐藏）：
                    // 当前用的是哪一套图标，点进去那一页就能看到，藏了不影响选择。
                    summary = smallHint(settings, currentIcon.label),
                    onClick = { showIconSheet = true },
                )
            }

            SmallTitle("字体")
            SettingsCard {
                SliderPreference(
                    value = settings.fontScale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE),
                    onValueChange = { v -> repo.updateSettings { s -> s.copy(fontScale = v) } },
                    title = "字体大小",
                    valueText = "${(settings.fontScale * 100).roundToInt()}%",
                    valueRange = MIN_FONT_SCALE..MAX_FONT_SCALE,
                    steps = 8,
                    showKeyPoints = true,
                    keyPoints = listOf(1f),
                )
                BasicComponent(
                    title = "导入字体",
                    startAction = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Import.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    onClick = {
                        pickFont.launch(
                            arrayOf(
                                "font/ttf",
                                "font/otf",
                                "font/collection",
                                "application/x-font-ttf",
                                "application/x-font-opentype",
                                "application/octet-stream",
                            ),
                        )
                    },
                )
                fonts.forEach { fileName ->
                    BasicComponent(
                        title = fileName.substringBeforeLast('.'),
                        // 字体文件名在「字体大小 / 导入字体」下面就是一行说明性小字，
                        // 那块本身就归小字开关管，跟着一起走
                        summary = smallHint(settings, fileName),
                        endActions = {
                            IconButton(onClick = {
                                repo.deleteFont(fileName)
                                showSnackbar("已删除字体「${fileName.substringBeforeLast('.')}」")
                            }) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            }

            // —— 界面小字 ——
            // 放最后：它是「界面干净度」的开关，和字体一样属于"显示层"的偏好；
            // 改完能立刻在这页看到效果（这页本身的每一行说明小字就归它管）。
            SmallTitle("界面小字")
            SettingsCard {
                SwitchPreference(
                    checked = settings.hideSmallText,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(hideSmallText = on) }
                        AppLog.info("界面", if (on) "隐藏小字提示：已开启" else "隐藏小字提示：已关闭")
                    },
                    title = "隐藏小字提示",
                )
                // 分处开关：总开关打开后才显示，免得关着的时候摆一排没用的开关
                if (settings.hideSmallText) {
                    smallTextSpotLabels.forEachIndexed { spot, label ->
                        SwitchPreference(
                            checked = spot in settings.hiddenSmallTextSpots,
                            onCheckedChange = { on ->
                                repo.updateSettings { s ->
                                    s.copy(
                                        hiddenSmallTextSpots = if (on) {
                                            (s.hiddenSmallTextSpots + spot).distinct()
                                        } else {
                                            s.hiddenSmallTextSpots - spot
                                        },
                                    )
                                }
                            },
                            title = label,
                        )
                    }
                }
            }


            Spacer(Modifier.height(130.dp))
        }

        // 图标选择：弹窗式，两块小预览并排
        XunjiBottomSheet(
            show = showIconSheet,
            onDismissRequest = { showIconSheet = false },
            title = "图标样式",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                // 横排：一行一个，左边小图标 + 名称，右边打勾。
                // 以后加图标只需往 AppIconVariant 里加一项，这里自动长出来。
                SettingsCard {
                    AppIconVariant.entries.forEach { variant ->
                        AppIconListRow(
                            label = variant.label,
                            background = iconBrush(variant),
                            foreground = iconVector(variant),
                            selected = currentIcon == variant,
                            onClick = {
                                switchIcon(variant)
                                showIconSheet = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

            // —— 编辑器底栏按钮：显示 / 隐藏 + 拖动排序（原来在编辑器的「笔记操作」里）——
            XunjiBottomSheet(
                show = showEditorBarSheet,
                onDismissRequest = { showEditorBarSheet = false },
                title = "笔记操作底栏按钮",
                insideMargin = DpSize(0.dp, 0.dp),
            ) {
                Column {
                    Spacer(Modifier.height(4.dp))
                    ToggleOrderList(
                        items = editorBarManageOrder(settings).map { barId ->
                            // 分组（插入 / 导出）用组名与组图标，普通项用操作自己的
                            val isGroup = barId in editorGroupIds
                            ToggleOrderItem(
                                barId,
                                if (isGroup) groupLabel(barId) else editorActionLabel(barId),
                                if (isGroup) groupIcon(barId) else editorActionIcon(barId),
                            )
                        },
                        // 「在底栏上」= 已选中的那些；其余显示为关
                        hidden = editorActionIds.filter { it !in editorBarChosen(settings) } +
                            editorGroupIds.filter { it !in editorBarChosen(settings) },
                        onToggle = { id ->
                            repo.updateSettings { s -> editorBarToggle(s, id, id !in editorBarChosen(s)) }
                        },
                        onMove = { id, delta ->
                            repo.updateSettings { s -> editorBarMove(s, id, delta) }
                        },
                        hint = "拖动排序；关掉的沉到底部，最多 6 个｜只列归底栏的功能",
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            // —— 「笔记操作」面板放哪些、什么顺序 ——
            XunjiBottomSheet(
                show = showNoteMenuSheet,
                onDismissRequest = { showNoteMenuSheet = false },
                title = "笔记操作项",
                insideMargin = DpSize(0.dp, 0.dp),
            ) {
                Column {
                    Spacer(Modifier.height(4.dp))
                    ToggleOrderList(
                        items = noteMenuManageOrder(settings).map { opId ->
                            ToggleOrderItem(opId, editorActionLabel(opId), editorActionIcon(opId))
                        },
                        hidden = settings.noteMenuHidden,
                        onToggle = { id -> repo.updateSettings { s -> noteMenuToggle(s, id) } },
                        onMove = { id, delta -> repo.updateSettings { s -> noteMenuMove(s, id, delta) } },
                        hint = "「更多」菜单里的项；关掉的沉到底部｜只列归菜单的功能",
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }


        XunjiBottomSheet(
            show = showNavBarSheet,
            onDismissRequest = { showNavBarSheet = false },
            title = "底栏标签",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                Spacer(Modifier.height(4.dp))
                ToggleOrderList(
                    // 按 settings.navBarOrder 排（不能再用固定常量 barItemNames，否则拖动没有任何视觉变化）
                    items = barFullOrder(settings.navBarOrder).mapNotNull { id ->
                        val name = barItemNames.firstOrNull { it.first == id }?.second ?: id
                        barItemIcon(id)?.let { ToggleOrderItem(id, name, it) }
                    },
                    hidden = settings.navBarHidden,
                    onToggle = toggleNavBarItem,
                    onMove = moveNavBarItem,
                )
                // 底部只留一点缝：以前留 40dp，看着像多出一大块空白
                Spacer(Modifier.height(10.dp))
            }
        }

        // —— 多选操作栏：显示 / 隐藏 + 长按拖动排序（同一套 ToggleOrderList） ——
        XunjiBottomSheet(
            show = showMultiSelectSheet,
            onDismissRequest = { showMultiSelectSheet = false },
            title = "多选操作栏",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                Spacer(Modifier.height(4.dp))
                ToggleOrderList(
                    items = multiSelectFullOrder(settings.multiSelectOrder).map { id ->
                        ToggleOrderItem(
                            id = id,
                            label = multiSelectItemNames.firstOrNull { it.first == id }?.second ?: id,
                            icon = multiSelectIcon(id),
                        )
                    },
                    hidden = settings.multiSelectHidden,
                    onToggle = toggleMultiSelectItem,
                    onMove = moveMultiSelectItem,
                )
                // 底部只留一点缝：以前留 40dp，看着像多出一大块空白
                Spacer(Modifier.height(10.dp))
            }
        }

        // —— 划词浮层按钮：显示 / 隐藏 + 长按拖动排序（同一套 ToggleOrderList） ——
        XunjiBottomSheet(
            show = showSelectionBarSheet,
            onDismissRequest = { showSelectionBarSheet = false },
            title = "划词浮层按钮",
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Column {
                Spacer(Modifier.height(4.dp))
                ToggleOrderList(
                    items = selectionBarFullOrder(settings).map { id ->
                        ToggleOrderItem(
                            id = id,
                            label = selectionBarLabel(id),
                            icon = selectionBarIcon(id, speaking = false)
                                ?: MiuixIcons.Symbol.More.toImageVector(),
                        )
                    },
                    hidden = settings.selectionBarHidden,
                    onToggle = toggleSelectionBarItem,
                    onMove = moveSelectionBarItem,
                    hint = "拖动排序；全藏起来回落默认那排",
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
