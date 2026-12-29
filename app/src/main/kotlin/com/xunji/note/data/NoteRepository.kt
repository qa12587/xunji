package com.xunji.note.data

import android.content.Context
import com.xunji.note.ui.components.SMALL_TEXT_BAR_EDITOR
import com.xunji.note.ui.components.SMALL_TEXT_BAR_HOME
import com.xunji.note.ui.components.SMALL_TEXT_BAR_MULTI
import com.xunji.note.ui.components.SMALL_TEXT_BAR_SELECTION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private fun newId(): String = UUID.randomUUID().toString()

class NoteRepository(context: Context) {

    private val store = NoteStore(context.filesDir)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _folders = MutableStateFlow<List<Folder>>(emptyList())
    val folders: StateFlow<List<Folder>> = _folders.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    // 笔记的历史版本（revisions.json）
    private val _revisions = MutableStateFlow<List<NoteRevision>>(emptyList())
    val revisions: StateFlow<List<NoteRevision>> = _revisions.asStateFlow()

    fun load() {
        scope.launch {
            _notes.value = store.loadNotes()
            _folders.value = store.loadFolders()
            _settings.value = migrateSettings(store.loadSettings())
            _revisions.value = store.loadRevisions()
            _fonts.value = store.listFonts()
        }
    }

    /**
     * 设置的一次性迁移（按 [AppSettings.settingsSchema] 逐版推进，改完立刻落盘，只跑一次）。
     *
     * 场景：改某个设置的**默认值**。因为设置是全字段落盘的，老机器里存的是旧默认值，
     * 光改 [AppSettings] 的默认值它们不会变 —— 必须在这里显式改一次。
     */
    private fun migrateSettings(loaded: AppSettings): AppSettings {
        var next = loaded
        if (next.settingsSchema < 1) {
            // v1（2026-12-20）：「版本历史」改为默认关闭。
            // 老存档里带的是旧默认值 true，这里一次性关掉（想开在「设置 → 笔记与提醒」里打开）。
            next = next.copy(revisionEnabled = false, settingsSchema = 1)
        }
        if (next.settingsSchema < 2) {
            // v2（2026-12-20）：底栏「标签」默认隐藏。老存档里 navBarHidden 是空列表，
            // 只改代码默认值对它无效，这里一次性加进去（幂等：已经在里面就不重复加）。
            next = next.copy(
                navBarHidden = (next.navBarHidden + "tags").distinct(),
                settingsSchema = 2,
            )
        }
        if (next.settingsSchema < 3) {
            // v3（2026-12-21）：编辑器的「笔记操作」菜单与底栏按钮，恢复成用户截图的默认阵容
            // （用户原话：「一打开就是这种排序这种设置，默认这种设置，改就自己弄」）。
            // 具体：
            //  · 底栏 = 样式 / 置顶 / 待办（第三颗以前是标签，截图里是待办）+ 插入 / 导出两个分组；
            //  · 菜单顺序 = 标签 / 移动到 / 加入收藏 / 手绘涂鸦 / 设置提醒 / 添加到日历 / 移到回收站，
            //    其余项跟在后面；
            //  · 两处的「隐藏」清空 —— 否则老存档里被关掉的项复原不出来。
            next = next.copy(
                editorBarOrder = listOf("style", "pin", "todo"),
                editorBarHidden = emptyList(),
                noteMenuOrder = listOf(
                    "tag", "folder", "star", "draw", "reminder", "calendar", "delete",
                    "table", "record", "camera", "find", "history",
                    "pdf", "html", "duplicate", "todo",
                ),
                noteMenuHidden = emptyList(),
                settingsSchema = 3,
            )
        }
        if (next.settingsSchema < 4) {
            // v4（2026-12-21）：材质档默认改为**「无材质」**，且下拉列表里排最上面
            // （用户：「把无材质移动到最上面，默认这个」）。
            // 老存档里存的是 best（柔光玻璃）等旧默认，只改代码默认值对它无效，这里一次性改过来。
            // 用户之后自己去外观页选的档不受影响 —— 这段只在 v3 → v4 那一次跑。
            next = next.copy(appMaterial = "none", settingsSchema = 4)
        }
        if (next.settingsSchema < 6) {
            // v6（2026-12-21）：四条悬浮底栏的文字**默认显示**（用户：「bug」——图标光秃秃的）。
            //
            // 回溯：曾经有过一段 v5 把四条底栏文字**默认隐藏**（理由是「对齐小米的纯图标胶囊」），
            // 但那条与用户更早的明确要求相冲 —— 他先说过「这个底栏加上小字」，
            // 后来又要「把这处拆成四条独立开关」。装上 v5 之后他看到的就是「小字没了」，
            // 判定为 bug。所以这里把四条统一**从隐藏列表里移除**：默认有字，想只留图标
            // 就去「设置 → 外观与主题 → 界面小字」把对应那条打开（一共四条，各管一条底栏）。
            //
            // ⚠️ 这条只跑一次（schema<6）；跑过之后再手动关掉某一条，不会被它改回去。
            next = next.copy(
                hiddenSmallTextSpots = next.hiddenSmallTextSpots - listOf(
                    SMALL_TEXT_BAR_HOME,
                    SMALL_TEXT_BAR_EDITOR,
                    SMALL_TEXT_BAR_MULTI,
                    SMALL_TEXT_BAR_SELECTION,
                ),
                settingsSchema = 6,
            )
        }
        if (next.settingsSchema < 7) {
            // v7（2026-12-21，接在 v6 之后的一条兜底）：**四条底栏的文字默认显示**。
            //
            // 为什么 v6 之后还要再来一条：v6 只在「schema < 6」时跑一次，而
            //  · 默认值里又被写进了一个 3（= 主页底栏的文字）→ **全新安装**的机器会带着它，
            //    总开关一打开、主页底栏的小字就消失（用户报的正是这个）；
            //  · 已经跑过 v6 的机器不受影响，但「全新安装 / 清数据」的机器必须靠默认值或这条兜底。
            // 所以这里再显式移除一次（幂等）：不管走哪条路径，四条底栏默认都是有字的。
            next = next.copy(
                hiddenSmallTextSpots = next.hiddenSmallTextSpots - listOf(
                    SMALL_TEXT_BAR_HOME,
                    SMALL_TEXT_BAR_EDITOR,
                    SMALL_TEXT_BAR_MULTI,
                    SMALL_TEXT_BAR_SELECTION,
                ),
                settingsSchema = 7,
            )
        }
        if (next.settingsSchema < 8) {
            // v8（2026-12-21）：**小字提示默认显示**（用户：「把小字提示设置为默认显示」）。
            //
            // 以前默认清单里带 0/1/2 = 设置里的说明 / 顶栏标题下方 / 菜单与面板的当前值；
            // 只要总开关一打开，这三处字就全没了。现在默认清单清空 —— 开箱即用全是显示的，
            // 想收敛哪一处就单独打开哪一处（分处开关一共七条）。
            //
            // ⚠️ 只跑一次（schema<8）：跑过之后再手动关掉某一处，不会被这条改回去。
            next = next.copy(hiddenSmallTextSpots = emptyList(), settingsSchema = 8)
        }
        if (next.settingsSchema < 9) {
            // v9（2026-12-21）：多选操作栏的默认阵容改成用户给的那套
            // （置顶 / 设为私密 / 移动到 / 删除 / 分享）。
            // 老存档里存的是旧顺序，只改代码默认值对它无效，这里一次性改过来。
            // ⚠️ 只跑一次；跑过之后再自己拖，不会被改回去。
            next = next.copy(
                multiSelectOrder = listOf("pin", "private", "move", "delete", "share"),
                multiSelectHidden = emptyList(),
                settingsSchema = 9,
            )
        }
        if (next.settingsSchema < 10) {
            // v10（2026-12-22）：**快捷输入栏默认关**。
            // 它和底栏是上下两条胶囊，开键盘时叠在一起很挤（用户：「有点影响观感」）。
            // 老存档里默认是 true，只改代码默认值对它无效，这里一次性关掉。
            // ⚠️ 只跑一次；跑过之后自己再去开，不会被改回去。
            next = next.copy(editorQuickBar = false, settingsSchema = 10)
        }
        if (next.settingsSchema < 11) {
            // v11（2026-12-22）：把「格式美化 / 导出 / 预览」这几项从菜单末尾提到前面。
            //
            // 背景：v3 迁移写进存档的那套顺序里没有这几项（那时还没做），
            // 而 noteMenuFullOrder 会把「不在存档里的项」追加到**末尾** ——
            // 于是它们排到第 17~20 位，菜单得往下滚才看得到（用户以为功能没生效）。
            //
            // ⚠️ **只在他从没自己拖过顺序时**才重排：存的顺序正好等于 v3 那套旧默认，
            //    才认为是「没动过」；自己整理过的一律不碰。
            val legacyOrder = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar", "delete",
                "table", "record", "camera", "find", "history",
                "pdf", "html", "duplicate", "todo",
            )
            val migratedOrder = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar",
                "tidyBlank", "keepOneBlank", "pdf", "html", "snapshot",
                "delete",
                "table", "record", "camera", "find", "history", "duplicate", "todo",
            )
            next = if (next.noteMenuOrder == legacyOrder) {
                AppLog.info("设置", "笔记操作菜单：把新增的导出/格式美化提到前面")
                next.copy(noteMenuOrder = migratedOrder, settingsSchema = 11)
            } else {
                next.copy(settingsSchema = 11)
            }
        }
        if (next.settingsSchema < 12) {
            // v12（2026-12-24）：新增「大纲」这一项。
            //
            // ⚠️ 只**插入**这一项，不动其余顺序：用户很可能已经自己拖过菜单，
            //    整份重排等于把他的整理白做（v11 那次能整份重排，是因为当时判断
            //    「顺序正好等于旧默认 = 没动过」）。
            //    插在「移到回收站」前面 —— 那里正好是「功能项」与「危险项」的分界。
            val order = next.noteMenuOrder
            next = if ("outline" !in order) {
                val at = order.indexOf("delete")
                val inserted = if (at >= 0) {
                    order.toMutableList().apply { add(at, "outline") }
                } else {
                    order + "outline"
                }
                next.copy(noteMenuOrder = inserted, settingsSchema = 12)
            } else {
                next.copy(settingsSchema = 12)
            }
        }
        if (next.settingsSchema < 13) {
            // v13（2026-12-24）：**新增功能一律默认关**。
            //
            // v12 那版是「先亮出来给人看见」，用户随后明确了口径：
            // 「新加的功能有开关的，不要给默认」—— 所以这里一次性关掉：
            //  · 「快速开始」（quickStartChips 那会儿默认 true）
            //  · 「大纲」（v12 把它插进了菜单且没藏，这里补进 noteMenuHidden）
            //
            // 只跑一次：之后用户自己去设置里打开的，不会再被改回去。
            next = next.copy(
                quickStartChips = false,
                noteMenuHidden = (next.noteMenuHidden + "outline").distinct(),
                settingsSchema = 13,
            )
        }
        if (next.settingsSchema < 14) {
            // v14（2026-12-24）：「移到回收站」提到菜单第 7 位（一屏正好 7 行）。
            //
            // ⚠️ 只在存档顺序**正好还是那套旧默认**时才重排 —— 用户自己拖过的一律不碰
            //    （与 v11 同一套判断口径）。旧默认 = 把 delete 放在 tidyBlank/…/outline 之后的那份。
            val legacy = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar",
                "tidyBlank", "keepOneBlank", "pdf", "html", "snapshot", "outline",
                "delete",
                "table", "record", "camera", "find", "history", "duplicate", "todo",
            )
            val reordered = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar",
                "delete",
                "tidyBlank", "keepOneBlank", "pdf", "html", "snapshot", "outline",
                "table", "record", "camera", "find", "history", "duplicate", "todo",
            )
            next = if (next.noteMenuOrder == legacy) {
                AppLog.info("设置", "笔记操作菜单：「移到回收站」提到第 7 位")
                next.copy(noteMenuOrder = reordered, settingsSchema = 14)
            } else {
                next.copy(settingsSchema = 14)
            }
        }
        if (next.settingsSchema < 15) {
            // v15（2026-12-24）：**底栏与「笔记操作」菜单彻底分开**（用户：「不弄在一起」）。
            //
            // 上一版两边是互斥的：菜单渲染时会把「底栏正显示着的操作」滤掉。
            // 现在解除互斥、两份清单独立 —— 于是菜单会**突然多出**原先被挡住的那些
            //（底栏那三颗 style/pin/todo + 「插入」「导出」两个分组里的项）。
            // 那显然不是用户要的（他只想要「配置不互相牵制」，不是「菜单里塞满」），
            // 所以这里把这些项**显式写进隐藏清单**：菜单的默认长相与改动前一模一样，
            // 之后要不要把它们放进菜单，由用户自己在「笔记操作项」里打开。
            //
            // ⚠️ 为什么是「加进 hidden」而不是别的写法：
            //    hidden 只影响菜单；底栏那份（editorBarOrder/Hidden）一个字都没动。
            val fromBar = listOf(
                // 底栏默认那三颗
                "style", "pin", "todo",
                // 「插入」分组里的项
                "image", "camera", "record", "table",
                // 「导出」分组里的项
                "pdf", "html", "snapshot", "txt", "duplicate",
            )
            next = next.copy(
                noteMenuHidden = (next.noteMenuHidden + fromBar).distinct(),
                settingsSchema = 15,
            )
        }
        if (next.settingsSchema < 16) {
            // v16（2026-12-24）：**把「其余功能」按语义归位**。
            //
            // 用户：「除了默认的，你看看其余功能放哪里更合适」。
            // 默认可见的那 9 项（标签/移动到/收藏/涂鸦/提醒/日历/删除/消除空行/留一个空行）
            // **一个字都没动**；这里整理的只是「默认关着的那批」在完整顺序里的位置 ——
            // 它决定两件事：① 「笔记操作项」里沉底那批怎么排；
            // ② 用户把某一项打开后，它出现在菜单里的哪儿。
            // 归类依据：排版 / 标记 / 内容形态 / 回溯 / 插入 / 导出产出（见 Model.kt 的注释）。
            //
            // ⚠️ 同 v11/v14：只在存档顺序**正好还是那套旧默认**时才重排，
            //    用户自己拖过的一律不碰。
            val legacy = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar", "delete",
                "tidyBlank", "keepOneBlank", "pdf", "html", "snapshot", "outline",
                "table", "record", "camera", "find", "history", "duplicate", "todo",
            )
            val grouped = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar", "delete",
                "tidyBlank", "keepOneBlank",
                "style", "pin", "todo", "outline", "history",
                "table", "record", "camera", "image",
                "pdf", "html", "snapshot", "txt", "duplicate",
                "find",
            )
            next = if (next.noteMenuOrder == legacy) {
                AppLog.info("设置", "笔记操作菜单：其余功能按语义归位")
                next.copy(noteMenuOrder = grouped, settingsSchema = 16)
            } else {
                next.copy(settingsSchema = 16)
            }
        }
        if (next.settingsSchema < 17) {
            // v17（2026-12-24）：**收藏搬到底栏，菜单那一格换成置顶**。
            //
            // 用户：「把收藏放底栏，做上角就显示六个，最后一个还是移动到回收站」。
            // 菜单一屏从 7 行收到 6 行（第 6 行仍是「移到回收站」），
            // 于是原来第 3 格的「加入收藏」腾出来 —— 换成与它成对的「置顶」。
            //
            // 三处都只在**还是旧默认**时才改（用户自己排过的顺序一个字都不动）：
            //  · 菜单顺序里 star ↔ pin 对调（可见格与「默认关着的那批」里各一处）；
            //  · 底栏阵容里补进 star（收藏），上限由 EDITOR_BAR_MAX 从 5 提到 6；
            //  · 隐藏清单里 star ↔ pin 对调（收藏进了底栏就不该再被默认藏，
            //    置顶既然默认出现在菜单里，也不该再是「藏着的」）。
            val legacyMenu = listOf(
                "tag", "folder", "star", "draw", "reminder", "calendar", "delete",
                "tidyBlank", "keepOneBlank",
                "style", "pin", "todo", "outline", "history",
                "table", "record", "camera", "image",
                "pdf", "html", "snapshot", "txt", "duplicate",
                "find",
            )
            val swappedMenu = listOf(
                "tag", "folder", "pin", "draw", "reminder", "calendar", "delete",
                "tidyBlank", "keepOneBlank",
                "style", "star", "todo", "outline", "history",
                "table", "record", "camera", "image",
                "pdf", "html", "snapshot", "txt", "duplicate",
                "find",
            )
            val legacyBar = listOf("style", "pin", "todo")
            val withStar = listOf("style", "pin", "star", "todo")
            val menuNext = if (next.noteMenuOrder == legacyMenu) {
                AppLog.info("设置", "笔记操作菜单：收藏与置顶对调（收藏已搬到底栏）")
                swappedMenu
            } else {
                next.noteMenuOrder
            }
            val barNext = if (next.editorBarOrder == legacyBar) withStar else next.editorBarOrder
            val hiddenNext = if ("star" in next.noteMenuHidden && "pin" !in next.noteMenuHidden) {
                (next.noteMenuHidden - "star" + "pin").distinct()
            } else {
                next.noteMenuHidden
            }
            next = next.copy(
                noteMenuOrder = menuNext,
                editorBarOrder = barNext,
                editorBarHidden = next.editorBarHidden.filterNot { it == "star" },
                noteMenuHidden = hiddenNext,
                settingsSchema = 17,
            )
        }
        if (next.settingsSchema < 18) {
            // v18（2026-12-24）：**底栏默认去掉「样式」**（用户对着真机截图：「这样改为默认」）。
            //
            // 默认阵容定为：置顶 / 收藏 / 待办 + 插入 / 导出 = 5 颗 ——
            // 正好是底栏一屏能放下的数量，不用横向滑。
            // 这里只把「样式」从底栏那排摘掉；它仍在底栏的候选里，
            // 想要的人去「设置 → 外观与主题 → 笔记操作底栏按钮」打开。
            //
            // ⚠️ 同前几次：只在顺序**正好还是旧默认**时才动，用户自己排过的不碰。
            val legacyBar = listOf("style", "pin", "star", "todo")
            val legacyBarOld = listOf("style", "pin", "todo")
            next = if (next.editorBarOrder == legacyBar || next.editorBarOrder == legacyBarOld) {
                AppLog.info("设置", "底栏默认去掉「样式」（一排 5 颗，不用滑）")
                next.copy(
                    editorBarOrder = listOf("pin", "star", "todo"),
                    editorBarHidden = (next.editorBarHidden + "style").distinct(),
                    settingsSchema = 18,
                )
            } else {
                next.copy(settingsSchema = 18)
            }
        }
        if (next.settingsSchema < 19) {
            // v19（2026-12-24）：**「样式」从底栏摘掉，归菜单**（见 EditorScreen.editorBarOwnedIds）。
            //
            // ⚠️ 为什么还要再来一次：v18 那次只在「顺序正好等于旧默认」时才摘，
            //    用户自己拖动过顺序的话就漏了 —— 他看到的仍然是「样式还在底栏、
            //    而第 6 颗要靠滑动才出来」。这次**不管它排在第几位都摘掉**。
            //
            // 只从「底栏那排」摘；「样式」这个功能一点没删：
            // 它现在归「笔记操作项」管（默认仍是关着的），想放回菜单里的人自己打开。
            next = next.copy(
                editorBarOrder = next.editorBarOrder.filterNot { it == "style" },
                editorBarHidden = (next.editorBarHidden + "style").distinct(),
                settingsSchema = 19,
            )
        }
        if (next.settingsSchema < 20) {
            // v20（2026-12-24）：**把「样式」放回底栏** —— 撤销 v19 那次擅自搬运。
            //
            // 背景：用户说「不是得滑动显示这种」，我误读成「把样式挪出底栏」，
            // 于是 v19 把它摘掉并改归菜单。用户随后明确纠正：谁让你把样式移动到别的地方。
            // 真正要做的是「让底栏那几颗一屏排得下、不用滑」（见 EDITOR_BAR_ITEM_W
            // 从 48 收到 44dp）—— 功能位置**一点都不该动**。
            //
            // 这里把「样式」放回底栏那排的**第一位**（它原来就在那儿），
            // 并从底栏的隐藏清单里去掉它。用户自己排过的顺序不动：只保证它回到排头、
            // 且不再被隐藏。
            val ordered = if ("style" in next.editorBarOrder) {
                next.editorBarOrder
            } else {
                listOf("style") + next.editorBarOrder
            }
            next = next.copy(
                editorBarOrder = ordered,
                editorBarHidden = next.editorBarHidden.filterNot { it == "style" },
                settingsSchema = 20,
            )
        }
        if (next.settingsSchema < 21) {
            // v21（2026-12-24）：**「样式」挪到底栏最后一位**。
            //
            // 用户原话：「谁让你把样式移动到别的地方，放在最后面不就行，隐藏起来需要就滑动」。
            // v19 把它挪出了底栏、v20 又把它放回**第一位** —— 两次都不对：
            // 正确做法是**位置留在底栏、排到最后**，一屏放 5 颗，它滑出来。
            //
            // 只动 style 一个：从顺序里摘出来再追加到末尾（其余项的相对顺序一个字不动）。
            val order = next.editorBarOrder.filterNot { it == "style" } + "style"
            next = next.copy(
                editorBarOrder = order,
                editorBarHidden = next.editorBarHidden.filterNot { it == "style" },
                settingsSchema = 21,
            )
        }
        if (next != loaded) {
            runCatching { store.saveSettings(next) }
            AppLog.info("设置", "设置已迁移到 v${next.settingsSchema}（…）")
        }
        return next
    }

    // ---------- 查询 ----------

    val activeNotes: List<Note> get() = _notes.value.filter { !it.isDeleted && !it.archived }

    fun findNote(id: String?): Note? = id?.let { nid -> _notes.value.firstOrNull { it.id == nid } }

    fun sortedActive(settings: AppSettings): List<Note> {
        // 置顶永远在最前；其余按所选方式排。
        // 按标题时用「显示标题」（无标题的笔记会用正文首行兜底），排序结果更符合直觉。
        return when (settings.sortMode) {
            2 -> activeNotes.sortedWith(
                compareByDescending<Note> { it.pinned }
                    .thenBy { it.orderIndex.takeIf { i -> i > 0 } ?: Int.MAX_VALUE },
            )
            3 -> activeNotes.sortedWith(
                compareByDescending<Note> { it.pinned }
                    .thenBy { it.displayTitle.lowercase() },
            )
            else -> activeNotes.sortedWith(
                compareByDescending<Note> { it.pinned }
                    .thenByDescending { note -> if (settings.sortMode == 0) note.createdAt else note.updatedAt },
            )
        }
    }

/** 拖动排序：把当前列表的新顺序写进 orderIndex（从 1 开始）。 */
fun applyManualOrder(orderedIds: List<String>) = mutate { list ->
    val indexMap = orderedIds.withIndex().associate { (index, id) -> id to (index + 1) }
    list.map { note -> if (note.id in indexMap) note.copy(orderIndex = indexMap.getValue(note.id)) else note }
}

fun createNote(
        kind: NoteKind = NoteKind.Text,
        title: String = "",
        content: String = "",
        /**
         * 直接归入的文件夹（2026-12-26 用户：「如果要新建书签，正好在娱乐，
         * 那书签就保存在娱乐而不是全部」）。
         *
         * 主页正在按某个文件夹筛选时新建，笔记就该落进那个文件夹 —— 否则新建完
         * 它当场从列表里消失（因为当前的筛选条件看不到「无文件夹」的它），
         * 用户会以为「怎么没建上」。`null` = 不归任何文件夹（＝「全部」那一档）。
         */
        folderId: String? = null,
    ): Note {
        val now = System.currentTimeMillis()
        val note = Note(
            id = newId(),
            title = title,
            content = content,
            kind = kind,
            folderId = folderId,
            todos = if (kind == NoteKind.Todo) listOf(TodoItem(id = newId())) else emptyList(),
            createdAt = now,
            updatedAt = now,
        )
        mutate { listOf(note) + it }
        AppLog.add("笔记", "新建「${note.displayTitle}」")
        return note
    }

    fun upsert(note: Note) {
        mutate { list ->
            if (list.any { it.id == note.id }) list.map { if (it.id == note.id) note else it }
            else list + note
        }
    }

    fun updateNote(id: String?, transform: (Note) -> Note) {
        val target = findNote(id) ?: return
        upsert(transform(target).copy(updatedAt = System.currentTimeMillis()))
    }

    fun touchNote(id: String?) {
        updateNote(id) { it }
    }

    fun setPinned(id: String?, pinned: Boolean) = updateNote(id) { it.copy(pinned = pinned) }

    fun setStarred(id: String?, starred: Boolean) = updateNote(id) { it.copy(starred = starred) }

    fun setColor(id: String?, colorIndex: Int) = updateNote(id) { it.copy(colorIndex = colorIndex) }

    fun setFolder(id: String?, folderId: String?) = updateNote(id) { it.copy(folderId = folderId) }

    /** 整份替换笔记的标签（标签面板里增删都走它）。 */
    fun setTags(id: String?, tags: List<String>) = updateNote(id) { it.copy(tags = tags) }

    /**
     * 重命名标签：所有用了旧名字的笔记一起改（含回收站里的，免得恢复后又冒出来）。
     *
     * @return 实际改动的笔记条数
     */
    fun renameTag(from: String, to: String): Int {
        val name = to.trim().removePrefix("#").trim()
        if (name.isEmpty() || name == from) return 0
        var changed = 0
        mutate { list ->
            list.map { note ->
                if (from in note.tags) {
                    changed++
                    // distinct：改名后可能和已有标签重复，去重
                    note.copy(tags = note.tags.map { if (it == from) name else it }.distinct())
                } else {
                    note
                }
            }
        }
        return changed
    }

    /**
     * 删除标签：从所有笔记上摘掉（笔记本身不动）。
     *
     * @return 实际改动的笔记条数
     */
    fun deleteTag(tag: String): Int {
        var changed = 0
        mutate { list ->
            list.map { note ->
                if (tag in note.tags) {
                    changed++
                    note.copy(tags = note.tags - tag)
                } else {
                    note
                }
            }
        }
        return changed
    }

    /** 设为私密（归档）：归档后不在主页列表出现。 */
    fun setArchived(id: String?, archived: Boolean) = updateNote(id) { it.copy(archived = archived) }

    /** 提醒时间（0 = 取消提醒）；[repeat] 见 [ReminderRepeat]。 */
    fun setReminder(id: String?, at: Long, repeat: Int = ReminderRepeat.ONCE) =
        updateNote(id) {
            it.copy(
                reminderAt = at,
                // 取消提醒（at = 0）时顺手把重复方式也清掉，免得下次设置时还留着上一次的档
                reminderRepeat = if (at > 0) ReminderRepeat.normalize(repeat) else ReminderRepeat.ONCE,
            )
        }

    /**
     * 重复提醒响过之后，把「下一次」写回这条笔记。
     *
     * ⚠️ 刻意**不走 [updateNote]**：那个方法会顺手把 `updatedAt` 改成现在 ——
     * 而这是系统自己推进的时间，不是用户编辑。否则一条「每天」的提醒会把这篇笔记
     * 天天顶到「最近修改」的最前面，列表排序、时间轴、分组全跟着乱。
     */
    fun advanceReminder(id: String?, at: Long) {
        val target = findNote(id) ?: return
        if (target.reminderAt == at) return
        upsert(target.copy(reminderAt = at))
    }

    // ---------- 图片附件 ----------

    fun imageFile(name: String): File = store.imageFile(name)

    fun importImage(open: java.io.InputStream, extensionHint: String?): String? =
        store.importImage(open, extensionHint)

    fun addImageToNote(noteId: String?, name: String) =
        updateNote(noteId) { it.copy(images = it.images + name) }

    fun removeImageFromNote(noteId: String?, name: String) {
        updateNote(noteId) { it.copy(images = it.images - name) }
        val stillUsed = _notes.value.any { name in it.images }
        if (!stillUsed) store.deleteImage(name)
    }

    fun writeImageFile(name: String, bytes: ByteArray): Boolean = store.writeImage(name, bytes)

    // ---------- 自定义字体 ----------

    private val _fonts = MutableStateFlow<List<String>>(emptyList())
    val fonts: StateFlow<List<String>> = _fonts.asStateFlow()

    // ---------- 录音附件 ----------

    fun audioFile(name: String): File = store.audioFile(name)

    fun importAudio(source: File, extensionHint: String? = "m4a"): String? =
        store.importAudio(source, extensionHint)

    fun addAudioToNote(noteId: String?, name: String) =
        updateNote(noteId) { it.copy(audios = it.audios + name, updatedAt = System.currentTimeMillis()) }

    /**
     * **整份替换图片列表**（给编辑器撤销用，2026-12-24）。
     *
     * 为什么需要：撤销快照原先只含「标题/正文/清单」—— 于是「插入图片」是撤不回来的
     * （images 不在快照里），同一颗撤销按钮一半能撤一半不能撤。
     * 这里连同**被撤掉的那些素材**一起清掉：撤销后没人再引用它，
     * 文件留着只会在 files/xunji/images 里越攒越多。
     *
     * 用 [upsert] 而不是 updateNote：撤销是回到过去的状态，不该再动 updatedAt
     * （否则每撤销一次就把这篇笔记顶到「最近修改」最前面）。
     */
    fun setImages(id: String?, images: List<String>) {
        val target = findNote(id) ?: return
        if (target.images == images) return
        upsert(target.copy(images = images))
        val removed = target.images - images.toSet()
        removed.forEach { name ->
            // 还有别的笔记在用它就别删（同一张图可以被多篇引用）
            if (_notes.value.none { name in it.images }) store.deleteImage(name)
        }
    }

    /** 整份替换录音列表（同上，给撤销用）。 */
    fun setAudios(id: String?, audios: List<String>) {
        val target = findNote(id) ?: return
        if (target.audios == audios) return
        upsert(target.copy(audios = audios))
        val removed = target.audios - audios.toSet()
        removed.forEach { name ->
            if (_notes.value.none { name in it.audios }) store.deleteAudio(name)
        }
    }

    fun removeAudioFromNote(noteId: String?, name: String) {
        updateNote(noteId) { it.copy(audios = it.audios - name) }
        // 从笔记里摘掉后顺手把文件也删了（附件目录没有别的引用方）
        store.deleteAudio(name)
    }

    fun refreshFonts() {
        _fonts.value = store.listFonts()
    }

    fun fontFile(name: String): File = store.fontFile(name)

    fun importFont(open: java.io.InputStream, displayName: String): String? =
        store.importFont(open, displayName)?.also { refreshFonts() }

    /** 删除字体；已使用该字体的笔记回退到默认字体，后面的索引整体前移。 */
    fun deleteFont(name: String) {
        val removedIndex = _fonts.value.indexOf(name)
        store.deleteFont(name)
        refreshFonts()
        if (removedIndex >= 0) {
            mutate { list ->
                list.map { note ->
                    when {
                        // 索引 3 起是自定义字体（与 UI 层的约定一致）
                        note.fontIndex == removedIndex + 3 -> note.copy(fontIndex = 0)
                        note.fontIndex > removedIndex + 3 -> note.copy(fontIndex = note.fontIndex - 1)
                        else -> note
                    }
                }
            }
        }
    }

    fun folderName(id: String?): String? = id?.let { fid -> _folders.value.firstOrNull { it.id == fid }?.name }

    fun findFolder(id: String?): Folder? = id?.let { fid -> _folders.value.firstOrNull { it.id == fid } }

    /** 某个文件夹**直接**装着的笔记数（不含子文件夹）。 */
    fun noteCountInFolder(folderId: String): Int =
        _notes.value.count { it.folderId == folderId && !it.isDeleted }

    /** 某个文件夹**连同其所有子文件夹**里的笔记数（界面上显示这个更有意义）。 */
    fun noteCountDeep(folderId: String): Int {
        val ids = descendantsOf(folderId) + folderId
        return _notes.value.count { it.folderId in ids && !it.isDeleted }
    }

    /** 某个文件夹及其所有后代的 id（不含自身）。深度优先、按显示顺序。 */
    fun descendantsOf(folderId: String): List<String> {
        val all = _folders.value
        val out = ArrayList<String>()
        fun walk(parent: String) {
            all.filter { it.parentId == parent }.sortedBy { it.order }.forEach { child ->
                out += child.id
                walk(child.id)
            }
        }
        walk(folderId)
        return out
    }

    /** 某一层的子文件夹（parentId == null 时是顶层），按显示顺序。 */
    fun childFolders(parentId: String?): List<Folder> =
        _folders.value.filter { it.parentId == parentId }.sortedBy { it.order }

    /** 顶层文件夹（主页那一排 chip 用），排除已隐藏。 */
    fun topLevelFolders(): List<Folder> =
        _folders.value.filter { it.parentId == null && !it.hidden }.sortedBy { it.order }

    /**
     * 文件夹的完整路径，如「工作 / 项目」。
     *
     * 界面上凡是把文件夹**平铺**成一列的地方（编辑器的「移动到」、备份导出等），
     * 都要用路径而不是单名，否则同名的子文件夹根本分不清。
     * 带环保护：数据万一被手改坏也不会死循环。
     */
    fun folderPath(id: String?, separator: String = " / "): String? {
        val target = findFolder(id) ?: return null
        val all = _folders.value
        val parts = ArrayList<String>()
        var cursor: Folder? = target
        var guard = 0
        while (cursor != null && guard < 64) {
            parts.add(0, cursor.name)
            cursor = cursor.parentId?.let { pid -> all.firstOrNull { it.id == pid } }
            guard++
        }
        return parts.joinToString(separator)
    }

    /** 层级深度：顶层 = 0。 */
    fun folderDepth(id: String?): Int {
        val all = _folders.value
        var cursor = findFolder(id)
        var depth = 0
        var guard = 0
        while (cursor?.parentId != null && guard < 64) {
            cursor = all.firstOrNull { it.id == cursor?.parentId }
            depth++
            guard++
        }
        return depth
    }

    /** [candidateId] 是不是 [ancestorId] 的后代（含自身）—— 移动文件夹时用来防环。 */
    fun isFolderWithin(candidateId: String, ancestorId: String): Boolean =
        candidateId == ancestorId || candidateId in descendantsOf(ancestorId)

    fun duplicate(id: String?): String? {
        val src = findNote(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = src.copy(
            id = newId(),
            title = if (src.title.isBlank()) "" else "${src.title} 副本",
            todos = src.todos.map { it.copy(id = newId()) },
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            // ⚠️ 副本**不继承提醒**（2026-12-24 顺手修）：提醒是挂在「那一条」上的闹钟，
            //    原样复制会得到一个「谁也没给它排过闹钟」的时间 ——
            //    直到下次打开 App 被 rescheduleAll 重新扫到才突然响，
            //    表现就是「复制的笔记过一阵莫名弹提醒」（重复提醒下更是天天弹）。
            //    界面上的「有没有提醒」靠 reminderAt > 0 判断，所以这里必须真的清掉。
            reminderAt = 0L,
            reminderRepeat = 0,
        )
        mutate { it + copy }
        return copy.id
    }

    /** 删掉一条待办事项（待办页长按事项时用）。 */
    fun deleteTodo(noteId: String?, todoId: String) {
        updateNote(noteId) { note ->
            note.copy(todos = note.todos.filterNot { it.id == todoId })
        }
    }

    fun setTodoDone(noteId: String?, todoId: String, done: Boolean) {
        updateNote(noteId) { note ->
            note.copy(todos = note.todos.map { if (it.id == todoId) it.copy(done = done) else it })
        }
    }

    // ---------- 回收站 ----------

    fun moveToTrash(id: String?) = updateNote(id) { it.copy(deletedAt = System.currentTimeMillis()) }

    /** 按「使用回收站」开关决定：进回收站，还是直接彻底删除。 */
    fun deleteNote(id: String?) {
        if (id == null) return
        val title = findNote(id)?.displayTitle ?: "笔记"
        if (_settings.value.useTrash) {
            moveToTrash(id)
            AppLog.add("笔记", "移入回收站「$title」")
        } else {
            purge(id)
            AppLog.add("笔记", "删除「$title」")
        }
    }

    fun restore(id: String?) {
        val title = findNote(id)?.displayTitle ?: "笔记"
        updateNote(id) { it.copy(deletedAt = null) }
        AppLog.add("笔记", "还原「$title」")
    }

    fun purge(id: String?) {
        if (id == null) return
        val note = findNote(id) ?: return
        val title = note.displayTitle
        mutate { it.filterNot { n -> n.id == id } }
        // ⚠️ 以前只把笔记从列表里摘掉，**附件文件留在磁盘上没人管** ——
        // 彻底删除的笔记越多，孤儿图片/录音就攒得越多（还都会被备份打包上传）。
        // 现在按「还有没有别的笔记引用」来清：duplicate 出来的副本是共用文件名的，
        // 所以不能见一个删一个。
        dropOrphanAttachments(note.images, note.audios)
        // 版本历史也跟着走 —— dropRevisionsOf 之前只定义、没人调用，
        // 于是彻底删掉的笔记在 revisions.json 里永远留着（死数据越攒越多）
        dropRevisionsOf(id)
        AppLog.add("笔记", "彻底删除「$title」")
    }

    /**
     * 清掉不再被任何笔记引用的附件文件。
     *
     * 引用判定看的是**整份列表**（含回收站里的笔记）：只要还有一条笔记（哪怕在回收站里）
     * 引用着这个文件，就不能删 —— 否则回收站里那条恢复出来就是坏图。
     */
    private fun dropOrphanAttachments(images: List<String>, audios: List<String>) {
        if (images.isEmpty() && audios.isEmpty()) return
        val allImages = _notes.value.flatMap { it.images }.toSet()
        val allAudios = _notes.value.flatMap { it.audios }.toSet()
        var freed = 0
        images.filterNot { it in allImages }.forEach { name ->
            store.deleteImage(name)
            freed++
        }
        audios.filterNot { it in allAudios }.forEach { name ->
            store.deleteAudio(name)
            freed++
        }
        if (freed > 0) AppLog.add("笔记", "顺带清理未引用的附件 $freed 个")
    }

    // ---------- 新建草稿（避免"点了 + 又返回"留下空笔记）----------

    /**
     * 「空笔记」＝ 没标题、没正文、没图片、没清单项、没标签。
     *
     * 用在小草稿的判定上：从「+」新建进来、用户一个字都没写就返回时，
     * 这条笔记会被自动丢掉（见 [discardBlankDraft]），不在列表里留垃圾。
     */
    private fun Note.isBlankNote(): Boolean =
        title.isBlank() &&
            content.isBlank() &&
            images.isEmpty() &&
            todos.none { it.text.isNotBlank() } &&
            tags.isEmpty()

    /** 本次会话里「从 + 新建、还没写东西」的笔记 id。 */
    private val drafts = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** 标记为草稿（只有「点 + 新建」这一条路会调）。 */
    fun markDraft(id: String) {
        drafts.add(id)
    }

    /**
     * 退出编辑器时调用：如果这条是刚新建的草稿、而且**仍然一个字都没写**，
     * 就直接把它删掉（不进回收站），返回 true。
     *
     * 写过了（标题/正文/清单/图片/标签任意一样有内容）就保留，只把草稿标记去掉。
     */
    fun discardBlankDraft(id: String?): Boolean {
        if (id == null) return false
        if (!drafts.remove(id)) return false
        val note = findNote(id) ?: return false
        if (!note.isBlankNote()) return false
        mutate { list -> list.filterNot { n -> n.id == id } }
        AppLog.add("笔记", "丢弃未编辑的空笔记")
        return true
    }

    fun purgeAllTrashed() {
        val trashed = _notes.value.filter { it.isDeleted }
        val count = trashed.size
        mutate { list -> list.filterNot { it.isDeleted } }
        trashed.forEach { note ->
            dropOrphanAttachments(note.images, note.audios)
            dropRevisionsOf(note.id)
        }
        AppLog.add("笔记", "清空回收站 $count 条")
    }

    fun trashedNotes(): List<Note> = _notes.value.filter { it.isDeleted }.sortedByDescending { it.deletedAt }

    /**
     * 回收站自动清理：把进回收站超过「保留天数」的笔记彻底删掉。
     *
     * 什么时候跑：App 启动时跑一次（见 XunjiApp 里的 LaunchedEffect）——
     * 定时任务要常驻后台，为了一个清理动作不值当；启动时补一次就够了。
     *
     * 返回这次清掉的条数（0 表示没有该清的）。
     */
    fun purgeExpiredTrash(): Int {
        val settings = _settings.value
        if (!settings.useTrash || !settings.trashAutoPurge) return 0
        val keepDays = settings.trashKeepDays.coerceIn(1, 3650)
        val deadline = System.currentTimeMillis() - keepDays.toLong() * 24L * 60L * 60L * 1000L
        val expired = _notes.value.filter { it.isDeleted && (it.deletedAt ?: 0L) in 1..deadline }
        if (expired.isEmpty()) return 0
        mutate { list ->
            list.filterNot { n -> n.isDeleted && (n.deletedAt ?: 0L) in 1..deadline }
        }
        // ⚠️ 必须跟「清空回收站」一样顺手清掉附件与版本历史。
        //    以前这条自动清理只做了 mutate{ filterNot } —— 被自动清掉的笔记，
        //    它的图片/录音（私有目录里的真实文件）和版本历史会**永久留在磁盘上**，
        //    越积越多且再也点不到。2026-12-19 五轮审查发现并补上。
        expired.forEach { note ->
            dropOrphanAttachments(note.images, note.audios)
            dropRevisionsOf(note.id)
        }
        AppLog.add("笔记", "回收站自动清理 ${expired.size} 条（保留 $keepDays 天）")
        return expired.size
    }

    // 说明：曾经还有个 expiredTrashCount（算「已过期条数」给设置页显示），
    // 回收站页改成逐条显示「还有 N 天」之后它就没用了，已删除（避免留死代码）。

    // ---------- 文件夹 ----------

    /**
     * 新建文件夹。
     *
     * @param parentId 父文件夹；`null` = 建在顶层。`order` 只在**同一层内**排序，
     *   所以这里取的是「同层最大值 + 1」——取全库最大值会让新文件夹排到很后面。
     */
    fun createFolder(name: String, parentId: String? = null): Folder {
        val siblings = _folders.value.filter { it.parentId == parentId }
        val nextOrder = (siblings.maxOfOrNull { it.order } ?: -1) + 1
        val folder = Folder(
            id = newId(),
            name = name,
            createdAt = System.currentTimeMillis(),
            order = nextOrder,
            parentId = parentId,
        )
        mutateFolders { it + folder }
        return folder
    }

    /** 主页标签栏用：顶层、未隐藏、按顺序。 */
    fun visibleFolders(): List<Folder> = topLevelFolders()

    /**
     * 全库文件夹按**树的显示顺序**摊平（父在前、子紧跟其后）。
     *
     * 设置页统计、备份导出这类「要全部」的地方用它 —— 顺序和界面上看到的一致。
     */
    fun allFoldersOrdered(): List<Folder> {
        val out = ArrayList<Folder>()
        fun walk(parentId: String?) {
            _folders.value.filter { it.parentId == parentId }.sortedBy { it.order }.forEach {
                out += it
                walk(it.id)
            }
        }
        walk(null)
        // 兜底：父文件夹已被删掉（数据被手改过）的孤儿也要出现在列表里，不能凭空消失
        _folders.value.filterNot { it in out }.sortedBy { it.order }.forEach { out += it }
        return out
    }

    fun setFolderHidden(id: String, hidden: Boolean) = mutateFolders { list ->
        list.map { if (it.id == id) it.copy(hidden = hidden) else it }
    }

    /** 把一个文件夹在**同层内**上移/下移 delta 位（主页拖动排序用）。 */
    fun moveFolder(id: String, delta: Int) {
        val target = _folders.value.firstOrNull { it.id == id } ?: return
        val siblings = _folders.value.filter { it.parentId == target.parentId }
            .sortedBy { it.order }.toMutableList()
        val index = siblings.indexOfFirst { it.id == id }
        if (index < 0) return
        val to = (index + delta).coerceIn(0, siblings.lastIndex)
        if (to == index) return
        siblings.add(to, siblings.removeAt(index))
        // 同层重排后写回各自的 order（其它层的文件夹原样保留）
        val orderById = siblings.mapIndexed { i, folder -> folder.id to i }.toMap()
        mutateFolders { list ->
            list.map { if (orderById.containsKey(it.id)) it.copy(order = orderById.getValue(it.id)) else it }
        }
    }

    /**
     * 把文件夹挪到另一个文件夹下（[newParentId] 为 `null` = 挪到顶层）。
     *
     * 两道保护：① 不能挪进自己或自己的后代里（会成环，之后整棵树都遍历不出来）；
     * ② 挪过去之后 `order` 取目标层末尾，免得和那边的兄弟抢同号。
     *
     * @return 是否真的挪了
     */
    fun moveFolderTo(id: String, newParentId: String?): Boolean {
        val target = _folders.value.firstOrNull { it.id == id } ?: return false
        if (newParentId != null && isFolderWithin(newParentId, id)) return false
        if (target.parentId == newParentId) return false
        val nextOrder = (_folders.value.filter { it.parentId == newParentId }
            .maxOfOrNull { it.order } ?: -1) + 1
        mutateFolders { list ->
            list.map {
                if (it.id == id) it.copy(parentId = newParentId, order = nextOrder) else it
            }
        }
        return true
    }

    fun renameFolder(id: String, name: String) = mutateFolders { list ->
        list.map { if (it.id == id) it.copy(name = name) else it }
    }

    /**
     * 删除文件夹：**连同它的所有子文件夹**一起删。
     *
     * 里面的笔记不会被删，只是取消分组（和从前单层时的口径一致）——
     * 删一个文件夹顺手删掉用户几十条笔记是不可接受的。
     */
    fun deleteFolder(id: String) {
        val doomed = (descendantsOf(id) + id).toSet()
        mutateFolders { list -> list.filterNot { it.id in doomed } }
        mutate { list -> list.map { if (it.folderId in doomed) it.copy(folderId = null) else it } }
    }

    // ---------- 设置 ----------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        scope.launch { store.saveSettings(next) }
    }

    // ---------- 批量数据（备份/恢复/导入） ----------

    fun snapshot(): NoteBackupFile = NoteBackupFile(notes = _notes.value, folders = _folders.value)

    fun exportJsonText(): String = store.json.encodeToString(NoteBackupFile.serializer(), snapshot())

    /** 覆盖式恢复：整库替换。 */
    fun replaceAll(data: NoteBackupFile) {
        _notes.value = data.notes
        _folders.value = data.folders
        scope.launch {
            store.saveNotes(data.notes)
            store.saveFolders(data.folders)
        }
    }

    /** 合并式恢复：按 id 去重，云端版本覆盖本地同 id 笔记。返回新增条数。 */
    fun mergeAll(data: NoteBackupFile): Int {
        val result = _notes.value.toMutableList()
        var added = 0
        for (note in data.notes) {
            val idx = result.indexOfFirst { it.id == note.id }
            if (idx >= 0) result[idx] = note else { result.add(note); added++ }
        }
        val folders = _folders.value.toMutableList()
        for (folder in data.folders) {
            if (folders.none { it.id == folder.id }) folders.add(folder)
        }
        _notes.value = result
        _folders.value = folders
        scope.launch {
            store.saveNotes(result)
            store.saveFolders(folders)
        }
        return added
    }

    fun importFromJson(text: String): NoteBackupFile = store.importJson(text)

    /**
     * 备份用的设置文本。
     *
     * ⚠️ **备份密码不进备份包**（2026-12-24）：它是「锁」的钥匙，不该跟着包走 ——
     *    尤其是「加密关了但包里还留着旧密码」这种情况：包是明文传上去的，
     *    等于把旧密码贴在锁旁边（用它还能解开以前那些加密包）。
     *    代价是换机恢复后要重新填一次密码 —— 这是应该的。
     */
    fun exportSettingsJson(): String =
        store.exportSettingsJson(_settings.value.copy(backupPassphrase = ""))

    /**
     * 恢复设置。
     *
     * @param keepCredentials true 时保留当前的 WebDAV 账号密码与备份状态字段
     *    （免得刚恢复完就把自己的备份通道换掉/清掉，而且正在执行的恢复流程也需要它们）
     * @return 是否成功应用
     */
    fun applySettingsJson(text: String, keepCredentials: Boolean = true): Boolean {
        val parsed = store.importSettingsJson(text) ?: return false
        val next = if (keepCredentials) {
            parsed.copy(
                webdavServer = _settings.value.webdavServer,
                webdavUser = _settings.value.webdavUser,
                webdavPassword = _settings.value.webdavPassword,
                // 备份密码同上：恢复包里本来就没带它，这里明确保留本机现有的，
                // 免得「恢复一次设置」就把自己的加密密码清空、之后连备用份都加密不出来。
                backupEncrypt = _settings.value.backupEncrypt,
                backupPassphrase = _settings.value.backupPassphrase,
                lastBackupAt = _settings.value.lastBackupAt,
                lastBackupResult = _settings.value.lastBackupResult,
                lastRestoreAt = _settings.value.lastRestoreAt,
            )
        } else {
            parsed
        }
        updateSettings { next }
        return true
    }

    private fun mutate(transform: (List<Note>) -> List<Note>) {
        val next = transform(_notes.value)
        _notes.value = next
        scope.launch { store.saveNotes(next) }
    }

    /** 版本历史的 JSON 文本（备份用）。 */
    fun exportRevisionsJson(): String =
        store.json.encodeToString(ListSerializerRevisions, _revisions.value)

    /** 恢复备份时把版本历史合进来（按 id 去重，避免重复导入同一份备份时翻倍）。 */
    fun importRevisionsJson(text: String): Int = runCatching {
        val incoming = store.json.decodeFromString(ListSerializerRevisions, text)
        val existing = _revisions.value.map { it.id }.toSet()
        val merged = _revisions.value + incoming.filterNot { it.id in existing }
        if (merged.size != _revisions.value.size) {
            _revisions.value = merged
            scope.launch { store.saveRevisions(merged) }
        }
        merged.size - existing.size
    }.getOrDefault(0)

    // ---------- 笔记版本历史 ----------

    /** 每篇最多留这么多版本（再多就删最旧的） */
    private val maxRevisionsPerNote = 30

    /** 同一篇在这个间隔内的连续改动合并成一条，免得打字打出一堆版本 */
    private val revisionMergeWindowMs = 3 * 60 * 1000L

    /** 某篇笔记的版本，最新的排最前。 */
    fun revisionsOf(noteId: String): List<NoteRevision> =
        _revisions.value.filter { it.noteId == noteId }.sortedByDescending { it.savedAt }

    fun revisionCount(noteId: String): Int = _revisions.value.count { it.noteId == noteId }

    private fun mutateRevisions(transform: (List<NoteRevision>) -> List<NoteRevision>) {
        val next = transform(_revisions.value)
        _revisions.value = next
        scope.launch { store.saveRevisions(next) }
    }

    /**
     * 记一个版本。编辑器保存时调它。
     *
     * 节流规则（都是为了避免"版本历史"变成一长串没用的碎片）：
     *  · 内容与最新那条完全一样 → 不记；
     *  · 距最新那条不到 [revisionMergeWindowMs] → **就地更新**那条（相当于攒一段）；
     *  · 每篇超过 [maxRevisionsPerNote] 条 → 删最旧的。
     */
    fun maybePushRevision(noteId: String, force: Boolean = false): Boolean {
        if (!_settings.value.revisionEnabled) return false
        val note = findNote(noteId) ?: return false
        val mine = revisionsOf(noteId)
        val latest = mine.firstOrNull()
        val now = System.currentTimeMillis()
        val unchanged = latest != null &&
            latest.title == note.title &&
            latest.content == note.content &&
            latest.todos.map { it.id to it.text to it.done } == note.todos.map { it.id to it.text to it.done }
        if (unchanged) return false
        val mergeInto = latest?.takeIf { !force && now - it.savedAt < revisionMergeWindowMs }
        mutateRevisions { list ->
            if (mergeInto != null) {
                list.map { rev ->
                    if (rev.id == mergeInto.id) {
                        rev.copy(
                            title = note.title,
                            content = note.content,
                            todos = note.todos,
                            kind = note.kind,
                            savedAt = now,
                        )
                    } else {
                        rev
                    }
                }
            } else {
                val fresh = NoteRevision(
                    id = newId(),
                    noteId = noteId,
                    title = note.title,
                    content = note.content,
                    todos = note.todos,
                    kind = note.kind,
                    savedAt = now,
                )
                val afterAdd = list + fresh
                val mineNow = afterAdd.filter { it.noteId == noteId }.sortedByDescending { it.savedAt }
                val drop = mineNow.drop(maxRevisionsPerNote).map { it.id }.toSet()
                afterAdd.filterNot { it.id in drop }
            }
        }
        return true
    }

    /**
     * 把某篇笔记退回到某个版本。
     *
     * 退回去**之前**先给当前内容留一条（标 autoBackup），
     * 所以点错了还能再退回来 —— 不然"恢复"本身就是一次不可逆的破坏。
     */
    fun restoreRevision(revisionId: String): Boolean {
        val target = _revisions.value.firstOrNull { it.id == revisionId } ?: return false
        val current = findNote(target.noteId) ?: return false
        mutateRevisions { list ->
            list + NoteRevision(
                id = newId(),
                noteId = current.id,
                title = current.title,
                content = current.content,
                todos = current.todos,
                kind = current.kind,
                savedAt = System.currentTimeMillis(),
                autoBackup = true,
            )
        }
        updateNote(target.noteId) {
            it.copy(
                title = target.title,
                content = target.content,
                todos = target.todos,
                kind = target.kind,
                updatedAt = System.currentTimeMillis(),
            )
        }
        AppLog.add("版本", "恢复到「${target.title.ifBlank { "无标题" }}」的 ${com.xunji.note.util.formatFull(target.savedAt)} 版本")
        return true
    }

    fun deleteRevision(revisionId: String) = mutateRevisions { list -> list.filterNot { it.id == revisionId } }

    fun clearRevisions(noteId: String) {
        mutateRevisions { list -> list.filterNot { it.noteId == noteId } }
        AppLog.add("版本", "已清空这篇笔记的版本历史")
    }

    /** 笔记被彻底删除时，把它的版本也带走（回收站里还原不受影响）。 */
    private fun dropRevisionsOf(noteId: String) {
        if (_revisions.value.none { it.noteId == noteId }) return
        mutateRevisions { list -> list.filterNot { it.noteId == noteId } }
    }

    private fun mutateFolders(transform: (List<Folder>) -> List<Folder>) {
        val next = transform(_folders.value)
        _folders.value = next
        scope.launch { store.saveFolders(next) }
    }
}
