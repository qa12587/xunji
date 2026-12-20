package com.xunji.note.ui.settings

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xunji.note.data.AppGraph
import com.xunji.note.data.AppLog
import com.xunji.note.ui.components.SettingsCard
import com.xunji.note.ui.components.XunjiPage
import com.xunji.note.ui.components.XunjiTopBarBandHost
import com.xunji.note.ui.components.rememberBlurProgress
import com.xunji.note.ui.components.smallHint
import com.xunji.note.ui.components.xunjiScrollTick
import com.xunji.note.ui.nav.Navigator
import com.xunji.note.util.TodoNotification
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 笔记与提醒。
 *
 * 这些项原来都塞在「外观与主题」里 —— 它们是**怎么记笔记 / 怎么提醒**，
 * 跟主题配色没关系，堆在一起会让人找不到。现在按用途单独成页：
 *  · 笔记列表（列表上显示什么）
 *  · 笔记编辑器（编辑时的手感）
 *  · 提醒（通知栏）
 * 「外观与主题」那边只留真正管外观的：深色模式、颜色与材质、应用图标、字体。
 */
@Composable
fun NotePrefsScreen(nav: Navigator, showSnackbar: (String) -> Unit) {
    val repo = AppGraph.repo
    val settings by repo.settings.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val blurProgress = rememberBlurProgress(scrollState)

    // 权限结果要处理：被拒时把开关**回滚**并说明原因 ——
    // 否则开关看着是开的，实际一条通知都发不出去（用户会以为功能坏了）
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            repo.updateSettings { s -> s.copy(todoNotification = false) }
            TodoNotification.cancel(context)
            AppLog.warn("通知", "通知权限被拒，已把「待办常驻通知」关掉")
            showSnackbar("没有通知权限，已关闭待办常驻通知")
        }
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
                    title = "笔记与提醒",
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
            SmallTitle("笔记列表")
            SettingsCard {
                SwitchPreference(
                    checked = settings.hideDate,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(hideDate = it) } },
                    title = "隐藏日期",
                )
                SwitchPreference(
                    checked = settings.showPreview,
                    onCheckedChange = { repo.updateSettings { s -> s.copy(showPreview = it) } },
                    title = "显示内容预览",
                )
            }

            SmallTitle("笔记编辑器")
            SettingsCard {
                OverlayDropdownPreference(
                    items = swipeLabels,
                    selectedIndex = settings.swipeLineSelectMode.coerceIn(0, swipeLabels.lastIndex),
                    title = "横滑选行",
                    // 下拉右侧已经显示当前档位，小字只在选档时说清楚差别
                    summary = smallHint(
                        settings,
                        when (settings.swipeLineSelectMode) {
                            0 -> ""
                            1 -> "只选手指划过的那一行"
                            else -> "选中到空行为止的一整段"
                        },
                    ),
                    onSelectedIndexChange = { index ->
                        repo.updateSettings { s -> s.copy(swipeLineSelectMode = index) }
                        AppLog.info(
                            "编辑",
                            "横滑选行：" + when (index) {
                                0 -> "已关闭"
                                1 -> "选中一行"
                                else -> "选中整段"
                            },
                        )
                    },
                )
                SwitchPreference(
                    checked = settings.selectionBarFollowSelection,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(selectionBarFollowSelection = on) }
                        AppLog.info("编辑", if (on) "划词浮层：跟随选区" else "划词浮层：贴屏幕底")
                    },
                    title = "划词浮层跟随选区",
                    summary = smallHint(
                        settings,
                        if (settings.selectionBarFollowSelection) {
                            "浮在选中那段文字的上方"
                        } else {
                            "关掉则贴在屏幕底部（和底部工具栏同一处）"
                        },
                    ),
                )
                SwitchPreference(
                    checked = settings.markdownRendering,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(markdownRendering = on) }
                        AppLog.info("编辑", if (on) "Markdown 渲染：已开启" else "Markdown 渲染：已关闭")
                    },
                    title = "Markdown 渲染",
                    summary = smallHint(
                        settings,
                        "把 # 标题、**加粗**、- 列表这些标记画成样式；正文仍是纯文本，导出不受影响",
                    ),
                )
                SwitchPreference(
                    checked = settings.revisionEnabled,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(revisionEnabled = on) }
                        AppLog.info("版本", if (on) "版本历史：已开启" else "版本历史：已关闭")
                    },
                    title = "版本历史",
                    summary = smallHint(settings, "编辑时自动留版本，改坏了能退回；每篇最多 30 个（默认关闭）"),
                )
            }

            SmallTitle("提醒")
            SettingsCard {
                SwitchPreference(
                    checked = settings.todoNotification,
                    onCheckedChange = { on ->
                        repo.updateSettings { s -> s.copy(todoNotification = on) }
                        AppLog.info("通知", if (on) "待办常驻通知：已开启" else "待办常驻通知：已关闭")
                        if (on) {
                            // Android 13+ 没通知权限这条通知发不出去，顺手要一下
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            TodoNotification.cancel(context)
                        }
                    },
                    title = "待办常驻通知",
                    summary = smallHint(settings, "通知栏常驻还没做完的待办，清空后自动消失"),
                )
            }

            Spacer(Modifier.height(130.dp))
        }
    }
}

private val swipeLabels = listOf("关闭", "选中一行", "选中整段")
