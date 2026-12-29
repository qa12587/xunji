package com.xunji.note.data

import kotlinx.serialization.Serializable

@Serializable
enum class NoteKind {
    Text,
    Todo,
}

@Serializable
data class TodoItem(
    val id: String,
    val text: String = "",
    val done: Boolean = false,
)

/**
 * 提醒的重复方式。
 *
 * 值直接存在 [Note.reminderRepeat] 里。**新字段**，所以老数据反序列化出来是 0 = 只响一次，
 * 和从前行为完全一致。
 *
 * 口径：`reminderAt` 里存的**始终是「下一次该响的时间」** —— 重复提醒响过一次之后，
 * 由 [com.xunji.note.util.ReminderScheduler] 就地推进到下一次。好处是整个应用里
 * 「有没有生效的提醒」的判断（`reminderAt > now`）一行都不用改。
 */
object ReminderRepeat {
    const val ONCE = 0
    const val DAILY = 1
    const val WEEKLY = 2
    const val MONTHLY = 3
    const val YEARLY = 4

    /** 选择器里的顺序（值 to 标签）。 */
    val ALL: List<Pair<Int, String>> = listOf(
        ONCE to "不重复",
        DAILY to "每天",
        WEEKLY to "每周",
        MONTHLY to "每月",
        YEARLY to "每年",
    )

    fun normalize(value: Int): Int = if (value in ONCE..YEARLY) value else ONCE

    fun labelOf(value: Int): String =
        ALL.firstOrNull { it.first == normalize(value) }?.second ?: "不重复"

    /** 「不重复」给空串；菜单第二行的小字用它。 */
    fun shortOf(value: Int): String = if (normalize(value) == ONCE) "" else labelOf(value)
}

@Serializable
data class Note(
    val id: String,
    val title: String = "",
    val content: String = "",
    val images: List<String> = emptyList(),
    // 录音附件（内部文件名，存在 files/xunji/audios/ 下）。
    // 和图片一样是「附在笔记上的文件」，只记名字不记内容。
    val audios: List<String> = emptyList(),
    val kind: NoteKind = NoteKind.Text,
    val todos: List<TodoItem> = emptyList(),
    val tags: List<String> = emptyList(),
    val folderId: String? = null,
    val pinned: Boolean = false,
    val starred: Boolean = false,
    val colorIndex: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val archived: Boolean = false,
    // 手动排序位（拖动排序时写入，0 表示没排过）
    val orderIndex: Int = 0,
    // 提醒时间（0 表示没设）
    val reminderAt: Long = 0L,
    // 提醒的重复方式（ReminderRepeat：0 不重复 / 1 每天 / 2 每周 / 3 每月 / 4 每年）
    val reminderRepeat: Int = 0,
    // 该笔记的排版样式
    // 正文字号档：0 小 / 1 标准 / 2 大 / 3 特大
    val bodySizeIndex: Int = 1,
    // 行距档：0 紧凑 / 1 标准 / 2 宽松
    val lineHeightIndex: Int = 1,
    // 对齐：0 左 / 1 居中 / 2 右
    val alignIndex: Int = 0,
    // 字体：0 默认 / 1 衬线 / 2 等宽
    val fontIndex: Int = 0,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val isTodo: Boolean get() = kind == NoteKind.Todo && todos.isNotEmpty()
    val todoDone: Int get() = todos.count { it.done }
    val todoTotal: Int get() = todos.size

    /** 显示标题：无标题时用正文首行兜底。 */
    val displayTitle: String
        get() = when {
            title.isNotBlank() -> title.trim()
            kind == NoteKind.Todo && todos.isNotEmpty() -> todos.first().text.trim().ifBlank { "待办清单" }
            content.isNotBlank() -> content.trim().lineSequence().first().take(60)
            else -> "无标题"
        }

    /** 卡片摘要文本（列表页用）。 */
    val preview: String
        get() = when {
            kind == NoteKind.Todo -> todos.joinToString("\n") { it.text }.trim()
            content.isNotBlank() -> content.trim()
            else -> ""
        }
}

@Serializable
data class Folder(
    val id: String,
    val name: String,
    val colorIndex: Int = 0,
    val createdAt: Long = 0L,
    // 分类标签：显示顺序（越小越靠前）与是否在主页隐藏
    val order: Int = 0,
    val hidden: Boolean = false,
    /**
     * 父文件夹（`null` = 顶层）。2026-12-24 起支持**多层级**。
     *
     * 新字段，所以老数据反序列化出来是 `null` —— 全部落在顶层，和从前一模一样。
     * `order` 只在**同一层内**比较（见 NoteRepository.moveFolder）。
     */
    val parentId: String? = null,
)

/**
 * 一条笔记的历史版本（笔记版本历史用）。
 *
 * 只存「标题 + 正文 + 清单」这三样真正会被改坏的东西；图片、标签、颜色这些
 * 不进历史（改错了容易看出来，也免得版本文件膨胀）。
 */
@Serializable
data class NoteRevision(
    val id: String,
    val noteId: String,
    val title: String = "",
    val content: String = "",
    val todos: List<TodoItem> = emptyList(),
    val kind: NoteKind = NoteKind.Text,
    val savedAt: Long = 0L,
    /** 是「恢复某版本之前」自动留的底（用户点恢复后还能退回来） */
    val autoBackup: Boolean = false,
) {
    val preview: String
        get() = when {
            kind == NoteKind.Todo -> todos.joinToString("\n") { it.text }.trim()
            content.isNotBlank() -> content.trim()
            else -> ""
        }
}

@Serializable
data class NoteBackupFile(
    val notes: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
)

/** 应用设置。所有字段持久化到 settings.json。 */
@Serializable
data class AppSettings(
    // 0=跟随系统 1=浅色 2=深色 3=Monet跟随 4=Monet浅色 5=Monet深色
    val colorMode: Int = 0,
    // 0=网格视图 1=列表视图
    val listMode: Int = 1,
    // 排序方向：true = 最新的排最前
    val sortDescending: Boolean = true,
    // 筛选：0=全部 1=置顶 2=收藏 3=待办
    val filterMode: Int = 0,
    val fontScale: Float = 1.0f,
    // 0=文本笔记 1=待办清单
    val defaultNewKind: Int = 0,
    // 0=按创建时间 1=按修改时间 2=自定义顺序（拖动排序） 3=按标题
    val sortMode: Int = 1,
    val showPreview: Boolean = true,
    // 隐藏小字提示：总开关
    val hideSmallText: Boolean = false,
    // 分处开关：总开关打开时，这几处各自是否隐藏
    // （0 = 设置里的说明，1 = 顶栏标题下方，2 = 菜单与面板的当前值，
    //   3/4/5/6 = 主页 / 编辑器 / 多选操作栏 / 划词浮层 的文字）
    //
    // ⚠️ **一处都不藏**（2026-12-21 用户：『把小字提示设置为默认显示』）。
    // 开箱即用 = 全部显示；想收敛哪一处，去「外观与主题 → 界面小字」单独打开那一处。
    // 这里曾经默认带 0/1/2（设置说明 / 顶栏副标题 / 菜单当前值），于是总开关一开就少三处字 ——
    // 现在默认清单为空，老存档由迁移 v8 一并清空（只跑一次，之后的手动选择不会再被动）。
    val hiddenSmallTextSpots: List<Int> = emptyList(),
    // 隐藏日期：笔记卡片与列表行上的时间小字
    val hideDate: Boolean = false,
    // 数据统计的起点（清空统计时写入当前时间，0 表示没清空过）
    val statsStartAt: Long = 0L,
    // 动态取色（Monet）：开启时从系统壁纸取色，关闭时使用下面的预设色
    val monetColor: Boolean = true,
    // 顶栏渐进式模糊：内容滚动到标题栏下方时逐渐虚化
    val progressiveBlur: Boolean = true,
    // 底栏标签：顺序与逐个隐藏（id: notes / todos / starred / settings）
    val navBarOrder: List<String> = listOf("notes", "todos", "starred", "settings"),
    // 默认隐藏「标签」那一栏（2026-12-20 用户要求）：
    // 底栏只留 笔记 / 待办 / 收藏 / 我的 四栏；想看标签页，去
    // 「设置 → 外观与主题 → 底栏标签」把它打开（页面本身还在，只是不占底栏）。
    val navBarHidden: List<String> = listOf("tags"),
    // 多选操作栏：顺序与逐个隐藏（id: delete / private / pin / move）
    // 2026-12-21 用户给了张图：「底栏这个改为默认」—— 这一套就是默认阵容：
    // 置顶 / 设为私密 / 移动到 / 删除 / 分享（正好 5 项 = 一屏露得下的上限）。
    // 其余两项（收藏、标签）排在后面，左滑可见。
    val multiSelectOrder: List<String> =
        listOf("pin", "private", "move", "delete", "share"),
    val multiSelectHidden: List<String> = emptyList(),
    // 编辑器底栏按钮：顺序与逐个隐藏（id 见 EditorScreen.editorActionIds / editorGroupIds；
    // 撤销、重做与更多都在顶栏。默认五颗 = 样式 / 置顶 / 待办 + 「插入」「导出」两个分组，
    // 由 EditorScreen.editorBarDefaultIds 补上 —— 分组点开是小米那种锚定小菜单）
    // ⚠️ 用户 2026-12-21 给的截图里第三颗就是「待办」（勾选框图标），不是标签
    //（标签因此出现在上面的「笔记操作」菜单里 —— 两者互斥，同一个操作只在一处）
    // 2026-12-24：收藏进底栏（与置顶成对）；「样式」**保留**在底栏第一位。
    // 2026-12-24 用户定：「（样式）放在最后面不就行，隐藏起来需要就滑动」。
    // 前 5 颗（置顶 / 收藏 / 待办 / 插入 / 导出）就是一屏的容量，
    // 「样式」排在**最后**，往右滑一下才出来（见 EditorScreen.EDITOR_BAR_VISIBLE）。
    val editorBarOrder: List<String> =
        listOf("pin", "star", "todo", "insert", "export", "style"),
    val editorBarHidden: List<String> = emptyList(),
    // 笔记操作面板（「更多 → 笔记操作」）的项与顺序
    // 和编辑器底栏共用同一份登记表（EditorScreen.editorActionIds）：
    // **底栏显示着的操作不会在面板里重复出现，反之亦然**（同一个操作只在一处）。
    // 默认顺序 = 用户 2026-12-21 截图的顺序：标签 / 移动到 / 加入收藏 / 手绘涂鸦 /
    // 设置提醒 / 添加到日历 / 移到回收站；其余（表格、录音…）排在后面，要就自己往上拖
    val noteMenuOrder: List<String> = listOf(
        // ⚠️ 前 6 位是**可见区**（菜单一屏 6 行），不要随手动：
        //    第 6 位必须是「移到回收站」（2026-12-24 用户：「做上角就显示六个，
        //    最后一个还是移动到回收站」）。
        //    · 原来的第 3 格是「加入收藏」，2026-12-24 收藏**搬到底栏**，
        //      这一格换成与它成对的**置顶** —— 「标记」这一类在菜单里仍留一个入口。
        "tag", "folder", "pin", "draw", "reminder", "calendar",
        "delete",
        // 第 7 位（也就是可见区之外的第一项）要往下滑才看得到
        "tidyBlank", "keepOneBlank",
        // ── 以下默认都是「关」的（见 noteMenuHidden）══
        // 它们的顺序只影响「设置 → 笔记操作项」里沉底那批的排列，
        // 以及用户把某一项打开之后它出现在菜单里的位置。
        // 所以这里**按语义归好类**，别按「想到哪写到哪」（2026-12-24 整理）：
        //
        // ① 排版：单颗（样式进它自己的面板）
        "style",
        // ② 标记：收藏（2026-12-24 从菜单搬到底栏之后，这一格归置顶用过了；
        //    收藏在菜单里默认是关着的，谁想两处都有、打开它即可）
        "star",
        // ③ 内容形态：文本 / 待办的互转
        "todo",
        // ④ 回溯：长文看结构 + 改动看历史
        "outline", "history",
        // ⑤ 插入：图片 / 拍照 / 录音 / 表格（正常走底栏「插入」那颗分组，不在这里单独出现）
        "table", "record", "camera", "image",
        // ⑥ 导出与产出：PDF / HTML / 长图 / 纯文本 / 复制笔记
        //    （正常走底栏「导出」那颗分组，同上）
        "pdf", "html", "snapshot", "txt", "duplicate",
        // ⑦ 已退役：查找替换钉在顶栏，不再参与菜单/底栏的显示与排序
        //    （动作本身还在，runAction("find") 照旧可用）
        "find",
    ),
    // 默认就把这些藏起来：
    //  · 「大纲」—— 新增功能，按用户定的「新加的一律默认关」；
    //  · 底栏默认占用着的那几项（style/pin/todo + 「插入」「导出」两个分组里的项）——
    //    2026-12-24 起两份清单独立，这几项**不再**被自动挡在菜单外，
    //    所以默认显式写成「关」，菜单的长相才和从前一致（要放进菜单自己去开）。
    //  · 2026-12-24 更新：**收藏搬到底栏**，所以这里从 `pin` 换成 `star`
    //    （pin 现在默认出现在菜单第 3 格，不该再是「藏着的」）。
    val noteMenuHidden: List<String> = listOf(
        "outline",
        "style", "star", "todo",
        "image", "camera", "record", "table",
        "pdf", "html", "snapshot", "txt", "duplicate",
    ),
    // 划词浮层的按钮：顺序与逐个隐藏
    // （id: copy / cut / selectAll / format / todo / speak / share / delete）
    val selectionBarOrder: List<String> =
        listOf("copy", "cut", "paste", "selectAll", "format", "todo", "speak", "share", "delete"),
    val selectionBarHidden: List<String> = emptyList(),
    // 设置页分组顺序：0 内容与外观 / 1 数据与备份 / 2 其他
    val groupOrder: List<Int> = listOf(0, 1, 2),
    // 快捷输入栏（2026-12-22 抄自椒盐笔记）：编辑器底栏上方一条胶囊，
    // 左边两颗「← →」微移光标，右边一排常用符号（横滑）点一下插到光标处。
    //
    // ⚠️ **默认关**（用户 2026-12-22：「有点影响观感」）：它和底栏是两条胶囊叠在一起，
    //    一开键盘就显得挤（截图里那一幕）。想要的人去「设置 → 笔记编辑器 → 快捷输入栏」开。
    val editorQuickBar: Boolean = false,
    /**
     * 空笔记里的「快速开始」那一排模板（2026-12-24）。
     *
     * 默认开 —— 新建之后有个起点总比对着白屏强；
     * 但它每进一次新笔记就会出现一次，觉得碍眼的人应该能关掉。
     */
    // ⚠️ 默认**关**（用户 2026-12-24 定的规矩：「新加的功能有开关的，不要给默认」）：
    //    新加的东西一律默认不出现，想要的人自己去设置里打开。
    val quickStartChips: Boolean = false,

    // 自动首行缩进（2026-12-22 抄自椒盐笔记）：正文里按回车换行时，
    // 新段落自动补两个全角空格（中文写作的「空两格」）。默认关，用户自己去编辑器设置里开。
    val autoIndentFirstLine: Boolean = false,
    // 使用回收站：关闭后删除的笔记直接清除，不进回收站
    val useTrash: Boolean = true,
    // 回收站自动清理：进回收站超过 trashKeepDays 天的笔记自动彻底删除
    val trashAutoPurge: Boolean = true,
    // 保留天数（自定义，1..3650），默认 30 天
    val trashKeepDays: Int = 30,
    // 备份是否包含「设置」（备份内容里的第三项）
    val backupIncludeSettings: Boolean = true,
    // 私密空间密码：是否需要验证 / 盐 / 派生结果（不存明文）
    val privateLockEnabled: Boolean = false,
    val privateLockSalt: String = "",
    val privateLockHash: String = "",
    // 允许用指纹/人脸解锁私密空间
    val privateLockBiometric: Boolean = false,
    // 私密空间防截屏：开着时在私密空间（含密码页）给窗口加 FLAG_SECURE，
    // 系统截图 / 录屏 / 最近任务缩略图都拿不到内容。
    // 代价是最近任务里寻记那张卡片会变成白板（缩略图是整窗快照，没法只糊私密那一页），所以给个开关。
    val privateSecureScreen: Boolean = true,
    // 主页是否显示「全部」标签（有其它分类时才能关掉）
    val showAllChip: Boolean = true,
    /**
     * 主页**上次选中的文件夹**（2026-12-26）。
     *
     * 为什么要存在设置里：主页的选中项原来是 `remember { null }` ——
     * 离开这一页再回来（打开笔记再返回、从「文件夹管理」进来又返回）会重新组合，
     * 这个值就被重置成 null，于是「隐藏全部 chip」那条兜底规则又会把它设成**第一个文件夹**。
     * 用户看到的就是「从『密码』进去，返回却回到了『生活』」。
     *
     * 存下来之后：从哪儿进、从哪儿回，主页都停在你上次看的那个文件夹上。
     * `null` = 没有记忆（新装用户），按 [showAllChip] 的兜底规则走。
     */
    val homeFolderId: String? = null,
    // 主题色预设索引（0 = 跟随系统壁纸，1 起为具体颜色：澎湃蓝…琥珀金）
    val keyColorIndex: Int = 0,
    // 底栏：false=普通底栏 true=悬浮底栏
    val navBarFloating: Boolean = false,
    // 应用材质效果：best 柔光玻璃 / liquid 液态玻璃 / balanced 清透磨砂 / none 无材质
    // （底栏、顶栏、弹层、卡片的材质统一看它，见 XunjiMaterial）
    // **默认「无材质」**（用户 2026-12-21：「把无材质移动到最上面，默认这个」）。
    // 想要玻璃去「设置 → 外观与主题 → 应用材质效果」自己开；老存档由迁移 v4 改过来。
    val appMaterial: String = "none",
    // 渐进模糊样式：true = 默认样式（逐像素 AGSL），false = COUI 样式（两遍可变半径高斯）
    val progressiveBlurStyle: Boolean = true,
    // 触感反馈：轻点、长按、勾选、拖动排序与列表甩到边界时振动
    val hapticEnabled: Boolean = true,
    // 液态档底栏的滑块回弹：拖动时会拉伸、松手回弹；关掉就变成一个只跟手移动的滑块
    val liquidSliderBounce: Boolean = true,
    // 坚果云 WebDAV
    val webdavServer: String = "https://dav.jianguoyun.com/dav/",
    val webdavUser: String = "",
    val webdavPassword: String = "",
    val webdavFolder: String = "xunji",
    val autoBackup: Boolean = false,
    // 定时备份：间隔（0=每天 1=每 3 天 2=每周）+ 触发时刻
    val autoBackupInterval: Int = 0,
    val autoBackupHour: Int = 3,
    val autoBackupMinute: Int = 0,
    val keepBackupCount: Int = 10,
    // 备份内容选择
    val backupIncludeNotes: Boolean = true,
    val backupIncludeImages: Boolean = true,
    val backupIncludeFonts: Boolean = true,
    /**
     * 备份加密（2026-12-24）：上传到云端的包要不要用口令加密。
     *
     * 原先是**明文 zip**（`notes.json` / `settings.json` 谁拿到都能读）——
     * 笔记是很私人的东西，躺在别人服务器上不该是这种形态。
     * 默认关：老用户升级后行为不变，要用的人自己开。
     */
    val backupEncrypt: Boolean = false,
    /**
     * 加密口令。
     *
     * ⚠️ 存在本机（settings.json，应用私有目录）——自动备份必须在无人值守时也能加密，
     *    所以没法做到「每次输一遍」。界面上必须说清「忘了就解不回来」。
     *    口令本身也随备份包一起进云端吗？**不会** —— 它不在打包内容里（不进 notes/settings
     *    条目，它只活在本地设置里）。
     */
    val backupPassphrase: String = "",
    val lastBackupAt: Long = 0L,
    val lastBackupResult: String = "",
    val lastRestoreAt: Long = 0L,
    // 横滑选行（对齐一加笔记的手势）：0 = 关闭，1 = 选中一行，2 = 选中整段（到空行为止）
    val swipeLineSelectMode: Int = 1,
    // 笔记版本历史：编辑时自动留版本，改坏了能退回去。
    // ⚠️ **默认关闭**（2026-12-20 用户要求）：它会给每次编辑都存一份快照，
    // 对「只想记点东西」的人是纯负担；要用的去「设置 → 笔记与提醒」里自己打开。
    val revisionEnabled: Boolean = false,
    /**
     * 设置结构的版本号，只用来做**一次性迁移**（0 = 早期存档）。
     *
     * 为什么需要它：设置是**全字段落盘**的（[NoteStore.json] 里 `encodeDefaults = true`），
     * 所以「只改代码里的默认值」对**已经装过的机器完全无效** —— 存档里早写死了旧默认值。
     * 以后每次改默认值，就把这个号 +1，并在 [NoteRepository.migrateSettings] 里补一段。
     */
    val settingsSchema: Int = 0,
    // 【已废弃】划词浮层的位置开关（false = 贴屏幕底 / true = 跟随选区）。
    // 2026-12-20 划词浮层改成**小米那种竖向菜单**后，「贴底」档不再存在 —— 菜单只能弹在选区旁，
    // 这个开关已无意义。**字段保留**（老存档里存着它，删了会反序列化失败），只是不再被读。
    val selectionBarFollowSelection: Boolean = true,
    // 正文的 Markdown 渲染：把 `**粗**`、`## 标题`、`- 列表` 这些标记「画」成样式。
    // 正文本身仍然是纯文本（Markdown 导出/导入、查找替换都不受影响），只影响观感。
    val markdownRendering: Boolean = true,
    // 待办常驻通知：通知栏常驻今天还没做完的待办
    val todoNotification: Boolean = false,
)
