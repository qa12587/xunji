package com.xunji.note.ui.nav

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Notes : Route

    @Serializable
    data object Todos : Route

    @Serializable
    data object Starred : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object Trash : Route

    @Serializable
    data object Search : Route

    @Serializable
    data object CloudBackup : Route

    @Serializable
    data object Appearance : Route

    @Serializable
    data object ListSettings : Route

    /** 时间轴：按天把笔记排成一条线。 */
    @Serializable
    data object Timeline : Route

    /** 笔记与提醒：列表显示、编辑手感、通知（从「外观与主题」里分出来的）。 */
    @Serializable
    data object NotePrefs : Route

    /** 综合功能：私密空间密码、导出为 Markdown（原来是设置页的弹层，现为独立页）。 */
    @Serializable
    data object Misc : Route

    @Serializable
    data object Stats : Route

    @Serializable
    data object Logs : Route

    @Serializable
    data object Private : Route

    @Serializable
    data object PrivateLock : Route

    @Serializable
    data object About : Route

    /** 底栏那个「标签」页（主页式：大标题、无搜索框）。 */
    @Serializable
    data object Tags : Route

    /**
     * 设置里的「标签管理」（返回式常规页面，和底栏那个不是同一个页面）。
     *
     * ⚠️ 这个 `@Serializable` 一个都不能少（2026-12-19 日志确诊的崩溃）：
     * `Route` 是 `@Serializable sealed interface`，多态分发靠「所有子类都在 polymorphic
     * scope 里」。少一个注解，序列化返回栈时就会抛
     *   Serializer for subclass 'X' is not found in the polymorphic scope of 'Route'
     * 崩溃点在 `onSaveInstanceState`（切后台 / 被系统回收前保存状态），
     * 表现为**离开 App 时闪退**，而且只在导航栈里真的存在该路由时才触发 ——
     * 极难复现，所以这里必须逐个注解齐全，别靠记性。
     */
    @Serializable
    data object TagsManage : Route

    @Serializable
    data object Folders : Route

    /** 某篇笔记的版本历史（编辑器「更多 → 版本历史」进来）。 */
    @Serializable
    data class NoteHistory(val noteId: String) : Route

    @Serializable
    data class Editor(val noteId: String) : Route

    @Serializable
    data class FolderNotes(val folderId: String) : Route

    @Serializable
    data class TagNotes(val tag: String) : Route

    /** 思维导图：把这条笔记的结构画成一张图。 */
    @Serializable
    data class Mindmap(val noteId: String) : Route

    /** PDF 列表：已导入到应用里的 PDF（可以进阅读器）。 */
    @Serializable
    data object PdfList : Route

    /** PDF 阅读器（用系统自带的 PdfRenderer 渲染，不引第三方库）。 */
    @Serializable
    data class PdfReader(val name: String) : Route
}
