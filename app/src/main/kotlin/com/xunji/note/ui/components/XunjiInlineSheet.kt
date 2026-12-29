package com.xunji.note.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xunji.note.ui.material.xunjiGlassSheetSurface
import com.xunji.note.ui.components.xunjiBarSurface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「底栏永远在」专用：自绘的底部面板（**不是** Popup）。
 *
 * 为什么不能直接用 [XunjiBottomSheet]（miuix 的 OverlayBottomSheet）：
 * 它渲染在应用根 Scaffold 的弹层宿主里，也就是**窗口级 Popup 层**，
 * 层级天然高于页面自己画的底栏 —— 面板一开，底栏整条被盖住。
 * 用户原话：「做什么操作这底栏都得在」。
 *
 * 自绘这一版：
 *  · 和底栏同处一个 Box，由调用方把它**声明在底栏之前** —— 后声明的画在上层，
 *    于是底栏稳稳压在面板之上，永远看得见；
 *  · 面板底边停在底栏上沿（[bottomReserve]），连遮罩也只盖到那里 ——
 *    底栏不光看得见，面板开着的时候还照样点得到（点底栏＝照常干活）。
 *
 * @param show 是否显示。
 * @param title 面板标题（居中，标题上方有一条拖动条）。
 * @param onDismissRequest 点面板以外（遮罩）时收起。
 * @param modifier 由调用方给：`Modifier.matchParentSize()`（占满父 Box，好让遮罩铺开）。
 * @param bottomReserve 面板底边离屏幕底边留出的高度，即底栏高 + 一条缝。
 * @param maxContentFraction 内容区最多占屏幕高度的多少（超出就内部竖滚）。
 */
@Composable
fun XunjiInlineSheet(
    show: Boolean,
    title: String? = null,
    onDismissRequest: () -> Unit = {},
    /**
     * 标题行**右端**的动作槽（2026-12-21 照苹果备忘录那张加）——
     * 传了它，标题就靠左、右侧放这颗按钮（「样式」面板传一颗 ✕）；
     * 不传就还是原来的「标题居中」。
     */
    endAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    bottomReserve: Dp = 0.dp,
    maxContentFraction: Float = 0.62f,
    /**
     * 面板**最大宽度**。给了它就变成一张**浮动卡片**（四角全圆、左右留边距、居中），
     * 而不是铺满整屏的底部弹层 —— 2026-12-21 用户：「不用全页面，类似这么宽就行」。
     */
    maxWidth: Dp? = null,
    /**
     * **朴素底**：不画玻璃，只铺实色 + 一道细描边。
     *
     * 用途（2026-12-21）：点「样式」就闪退——那个面板从 miuix 弹层改自绘之后才开始崩，
     * 而它唯一「重」的绘制就是 SoftGlass 玻璃。把它拿掉后，面板只剩普通矩形 + 文字，
     * 不可能再把进程带走。（外观差别：这张白卡不再透背景。）
     */
    plainSurface: Boolean = false,
    /**
     * 玻璃采样层（由调用方给）。**必须是「不包含本面板自己」的那一层**：
     * 采到包含自己的层会形成自我采样/反馈环 —— 一画玻璃就崩，
     * 这正是「无材质档不闪退、其他材质都闪退」（2026-12-21）的根因
     * （无材质时 `xunjiGlass` 直接返回实色、**根本不采样**）。
     * 编辑器传 `bodyBackdrop`（只录正文那一层，和底栏同一个口径）。
     */
    backdrop: LayerBackdrop? = null,
    content: @Composable () -> Unit,
) {
    val screenH = LocalConfiguration.current.screenHeightDp
    // 底栏自己会躲开键盘与导航条（imePadding / navigationBarsPadding），面板要停在它上沿，
    // 这两样就得一起算进来 —— 不然键盘一弹、或三键导航一开，面板会压到底栏上。
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val reserve = bottomReserve + navBottom
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(120)),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize().imePadding()) {
            // 「点面板外面收起」的**透明**感应区：
            // ⚠️ 不再压暗（原来铺的是 windowDimming）—— 那层灰只盖到面板上沿，
            //    会把底栏上下切成一明一暗（用户 2026-12-21：「悬浮底栏周边的是什么」）。
            //    编辑器是个常驻编辑的场景，本来也不需要「弹窗式」的变暗。
            // 仍然只盖到面板上沿：底栏那条留给底栏，面板开着时底栏照样能点。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = reserve)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
            // 面板本体：贴着底栏上沿，从下往上长（高度随内容，顶到上限就内部滚）
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (maxWidth == null) {
                            Modifier.fillMaxWidth()
                        } else {
                            // 窄卡片：限宽 + 左右留边距（四角全圆交给 surface）
                            Modifier
                                .padding(horizontal = 12.dp)
                                .widthIn(max = maxWidth)
                        }
                    )
                    .padding(bottom = reserve)
                    .then(
                        when {
                            // ① 有采样层：走**底栏那套表面**（同一个 fill/tone/backdrop 口径，
                            //    已验证任何材质档都不崩）
                            backdrop != null && !plainSurface ->
                                Modifier.xunjiBarSurface(backdrop, corner = XunjiBar.corner)
                            // ② 没采样层：朴素底（实色 + 描边），完全不碰玻璃
                            else ->
                                Modifier
                                    .clip(RoundedCornerShape(XunjiBar.corner))
                                    .background(MiuixTheme.colorScheme.surface)
                                    .border(
                                        width = 1.dp,
                                        color = MiuixTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(XunjiBar.corner),
                                    )
                        },
                    )
                    // 窄卡片补一圈细描边（无材质档下兜底色和页面底色几乎一样，不描边卡片就"消失"）
                    // —— 朴素底已经自带描边，这里只在「非朴素底」时补。
,
            ) {
                // 2026-12-21：**去掉那条装饰性拖拽条**（这个面板不吃拖拽手势，
                // 画一条像能拖的横条是误导），顺带把留白省下来。
                Spacer(Modifier.height(10.dp))
                if (title != null) {
                    // 2026-12-21 照小米那张改：**标题靠左、右侧一颗 ✕**（endAction）。
                    // 没传 endAction 时保持原来的「标题居中」。
                    if (endAction != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = title,
                                style = MiuixTheme.textStyles.title4,
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            endAction()
                        }
                    } else {
                        Text(
                            text = title,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            style = MiuixTheme.textStyles.main,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                } else {
                    Spacer(Modifier.height(8.dp))
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = (screenH * maxContentFraction).dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    content()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
