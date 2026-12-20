package com.xunji.note.data

import android.content.Context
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
        if (next != loaded) {
            runCatching { store.saveSettings(next) }
            AppLog.info("设置", "设置已迁移到 v${next.settingsSchema}（版本历史默认关闭、底栏标签默认隐藏）")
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

fun createNote(kind: NoteKind = NoteKind.Text, title: String = "", content: String = ""): Note {
        val now = System.currentTimeMillis()
        val note = Note(
            id = newId(),
            title = title,
            content = content,
            kind = kind,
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

    /** 提醒时间（0 = 取消提醒）。 */
    fun setReminder(id: String?, at: Long) = updateNote(id) { it.copy(reminderAt = at) }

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

    fun noteCountInFolder(folderId: String): Int =
        _notes.value.count { it.folderId == folderId && !it.isDeleted }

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

    fun createFolder(name: String): Folder {
        val nextOrder = (_folders.value.maxOfOrNull { it.order } ?: -1) + 1
        val folder = Folder(
            id = newId(),
            name = name,
            createdAt = System.currentTimeMillis(),
            order = nextOrder,
        )
        mutateFolders { it + folder }
        return folder
    }

    /** 主页标签栏用：按顺序排列、排除已隐藏的分类。 */
    fun visibleFolders(): List<Folder> =
        _folders.value.filter { !it.hidden }.sortedBy { it.order }

    /** 分类管理页用：全部，按顺序。 */
    fun allFoldersOrdered(): List<Folder> = _folders.value.sortedBy { it.order }

    fun setFolderHidden(id: String, hidden: Boolean) = mutateFolders { list ->
        list.map { if (it.id == id) it.copy(hidden = hidden) else it }
    }

    /** 把一个分类上移/下移 delta 位（主页拖动排序用）。 */
    fun moveFolder(id: String, delta: Int) {
        val list = _folders.value.sortedBy { it.order }.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return
        val item = list.removeAt(index)
        list.add(target, item)
        mutateFolders { _ -> list.mapIndexed { i, folder -> folder.copy(order = i) } }
    }

    fun renameFolder(id: String, name: String) = mutateFolders { list ->
        list.map { if (it.id == id) it.copy(name = name) else it }
    }

    fun deleteFolder(id: String) {
        mutateFolders { list -> list.filterNot { it.id == id } }
        mutate { list -> list.map { if (it.folderId == id) it.copy(folderId = null) else it } }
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

    /** 备份用的设置文本。 */
    fun exportSettingsJson(): String = store.exportSettingsJson(_settings.value)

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
