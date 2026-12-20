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
    // 分处开关：总开关打开时，这三处各自是否隐藏
    // （0 = 设置里的说明，1 = 顶栏标题下方，2 = 菜单与面板的当前值）
    val hiddenSmallTextSpots: List<Int> = listOf(0, 1, 2),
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
    val multiSelectOrder: List<String> = listOf("delete", "private", "pin", "move", "tag"),
    val multiSelectHidden: List<String> = emptyList(),
    // 编辑器底栏按钮：顺序与逐个隐藏（id 见 EditorScreen.editorActionIds / editorGroupIds；
    // 撤销、重做与更多都在顶栏。默认只放三颗，其余操作与「插入」「导出」两个分组
    // 由 EditorScreen.editorBarDefaultIds 补上 —— 分组点开是小米那种锚定小菜单）
    val editorBarOrder: List<String> = listOf("style", "pin", "image"),
    val editorBarHidden: List<String> = emptyList(),
    // 笔记操作面板（「更多 → 笔记操作」）的项与顺序
    // 和编辑器底栏共用同一份登记表（EditorScreen.editorActionIds）：
    // **底栏显示着的操作不会在面板里重复出现，反之亦然**（同一个操作只在一处）
    val noteMenuOrder: List<String> = listOf(
        "star", "table", "draw", "record", "camera", "find", "history",
        "pdf", "html", "duplicate", "delete", "todo", "reminder", "folder", "tag",
    ),
    val noteMenuHidden: List<String> = emptyList(),
    // 划词浮层的按钮：顺序与逐个隐藏
    // （id: copy / cut / selectAll / format / todo / speak / share / delete）
    val selectionBarOrder: List<String> =
        listOf("copy", "cut", "paste", "selectAll", "format", "todo", "speak", "share", "delete"),
    val selectionBarHidden: List<String> = emptyList(),
    // 设置页分组顺序：0 内容与外观 / 1 数据与备份 / 2 其他
    val groupOrder: List<Int> = listOf(0, 1, 2),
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
    // 主题色预设索引（0 = 跟随系统壁纸，1 起为具体颜色：澎湃蓝…琥珀金）
    val keyColorIndex: Int = 0,
    // 底栏：false=普通底栏 true=悬浮底栏
    val navBarFloating: Boolean = false,
    // 应用材质效果：best 柔光玻璃 / liquid 液态玻璃 / balanced 清透磨砂 / none 无材质
    // （底栏、顶栏、弹层、卡片的材质统一看它，见 XunjiMaterial）
    val appMaterial: String = "best",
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
