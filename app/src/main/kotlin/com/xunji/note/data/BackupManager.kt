package com.xunji.note.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 坚果云（WebDAV）备份与恢复，备份包含图片附件与自定义字体。 */
class BackupManager(private val context: Context, private val repo: NoteRepository) {

    companion object {
        const val MANIFEST = "manifest.json"
        const val NOTES = "notes.json"
        const val SETTINGS = "settings.json"
        /** 版本历史也跟着备份：不带的话换机恢复后「版本历史」整页是空的。 */
        const val REVISIONS = "revisions.json"
        private const val REMOTE_PREFIX = "xunji-"
        private const val IMAGES_PREFIX = "images/"
        private const val FONTS_PREFIX = "fonts/"
        private const val AUDIOS_PREFIX = "audios/"
        /** 导入的 PDF：也是用户自己的资料，换机恢复不该丢（跟录音一样挂在「笔记」开关下）。 */
        private const val PDFS_PREFIX = "pdfs/"
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    private fun cacheDir(): File =
        File(context.cacheDir, "xunji-backup").apply { if (!exists()) mkdirs() }

    private fun imagesDir(): File =
        File(context.filesDir, "xunji/images").apply { if (!exists()) mkdirs() }

    private fun fontsDir(): File =
        File(context.filesDir, "xunji/fonts").apply { if (!exists()) mkdirs() }

    private fun audiosDir(): File =
        File(context.filesDir, "xunji/audios").apply { if (!exists()) mkdirs() }

    /** PDF 的落点跟 [com.xunji.note.util.PdfStore] 保持一致（files/pdf）。 */
    private fun pdfsDir(): File =
        File(context.filesDir, "pdf").apply { if (!exists()) mkdirs() }

    /** 按用户选择打包为 zip 临时文件，避免整份备份驻留内存。 */
    fun buildBackupZip(settings: AppSettings): File {
        val out = File(cacheDir(), "xunji-${stamp()}.zip")
        val snapshot = repo.snapshot()
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            if (settings.backupIncludeNotes) {
                zip.putNextEntry(ZipEntry(NOTES))
                zip.write(repo.exportJsonText().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val imageFiles: List<File> = if (settings.backupIncludeImages) {
                imagesDir().listFiles()?.filter { it.isFile }.orEmpty()
            } else {
                emptyList()
            }
            val fontFiles: List<File> = if (settings.backupIncludeFonts) {
                fontsDir().listFiles()?.filter { it.isFile }.orEmpty()
            } else {
                emptyList()
            }
            // 录音附件：跟着「笔记与文件夹」那个开关走，**不要绑在图片开关上** ——
            // 用户关掉「图片附件」是为了少传图，不代表要把录音也丢掉；
            // 绑错开关的话录音会静默消失（扫代码时发现）。
            val audioFiles: List<File> = if (settings.backupIncludeNotes) {
                audiosDir().listFiles()?.filter { it.isFile }.orEmpty()
            } else {
                emptyList()
            }
            // 导入的 PDF 也跟「笔记」开关走（理由同录音：那不是图片，不该被图片开关带走）
            val pdfFiles: List<File> = if (settings.backupIncludeNotes) {
                pdfsDir().listFiles()?.filter { it.isFile }.orEmpty()
            } else {
                emptyList()
            }

            if (settings.backupIncludeNotes) {
                zip.putNextEntry(ZipEntry(REVISIONS))
                zip.write(repo.exportRevisionsJson().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            if (settings.backupIncludeSettings) {
                zip.putNextEntry(ZipEntry(SETTINGS))
                zip.write(repo.exportSettingsJson().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val notesCount = if (settings.backupIncludeNotes) snapshot.notes.size else 0
            val foldersCount = if (settings.backupIncludeNotes) snapshot.folders.size else 0
            val manifest = """{"app":"xunji","version":1,"exportedAt":${System.currentTimeMillis()},""" +
                """"count":$notesCount,"folders":$foldersCount,""" +
                """"images":${imageFiles.size},"fonts":${fontFiles.size},"pdfs":${pdfFiles.size},""" +
                """"includeNotes":${settings.backupIncludeNotes},""" +
                """"includeImages":${settings.backupIncludeImages},""" +
                """"includeFonts":${settings.backupIncludeFonts},""" +
                """"includeSettings":${settings.backupIncludeSettings},""" +
                """"localStamp":"${stamp()}"}"""
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            imageFiles.forEach { file ->
                zip.putNextEntry(ZipEntry(IMAGES_PREFIX + file.name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }

            fontFiles.forEach { file ->
                zip.putNextEntry(ZipEntry(FONTS_PREFIX + file.name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }

            audioFiles.forEach { file ->
                zip.putNextEntry(ZipEntry(AUDIOS_PREFIX + file.name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }

            pdfFiles.forEach { file ->
                zip.putNextEntry(ZipEntry(PDFS_PREFIX + file.name))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return out
    }

    /** 立即备份到坚果云，返回结果描述。 */
    suspend fun backupNow(settings: AppSettings): String {
        if (settings.webdavUser.isBlank() || settings.webdavPassword.isBlank()) {
            return "请先在设置里填写坚果云账号与应用密码"
        }
        val client = WebDavClient(settings.webdavServer, settings.webdavUser, settings.webdavPassword)
        return withContext(Dispatchers.IO) {
            if (!client.ensureDir(settings.webdavFolder)) {
                return@withContext "无法创建远端目录 ${settings.webdavFolder}（请确认账号密码正确）"
            }
            val zip = buildBackupZip(settings)
            val fileName = "$REMOTE_PREFIX${stamp()}.zip"
            val path = "${settings.webdavFolder}/$fileName"
            val ok = client.upload(path, zip)
            if (!ok) {
                zip.delete()
                return@withContext "上传失败，请检查网络或账号权限"
            }
            cleanupOldBackups(client, settings)
            val count = repo.snapshot().notes.size
            val sizeKb = zip.length() / 1024
            zip.delete()
            repo.updateSettings {
                it.copy(
                    lastBackupAt = System.currentTimeMillis(),
                    lastBackupResult = "备份成功：$fileName（$count 条笔记）",
                )
            }
            "备份成功：$fileName（$count 条笔记，${sizeKb} KB）"
        }
    }

    private suspend fun cleanupOldBackups(client: WebDavClient, settings: AppSettings) {
        val files = client.list(settings.webdavFolder)
            .filter { it.name.startsWith(REMOTE_PREFIX) && it.name.endsWith(".zip") }
            .sortedByDescending { it.name }
        files.drop(settings.keepBackupCount).forEach { client.delete(it.path) }
    }

    suspend fun listBackups(settings: AppSettings): List<RemoteFile> {
        val client = WebDavClient(settings.webdavServer, settings.webdavUser, settings.webdavPassword)
        return client.list(settings.webdavFolder)
            .filter { it.name.endsWith(".zip") }
            .sortedByDescending { it.name }
    }

    /** 从远端备份恢复。overwrite = true 覆盖本地，false 合并。 */
    suspend fun restore(settings: AppSettings, remote: RemoteFile, overwrite: Boolean): String {
        val client = WebDavClient(settings.webdavServer, settings.webdavUser, settings.webdavPassword)
        val zip = File(cacheDir(), "restore-${stamp()}.zip")
        if (!client.downloadTo(remote.path, zip)) return "下载失败：${remote.name}"
        val data = extractBackup(zip)
        zip.delete()
        if (data == null) return "备份文件解析失败：${remote.name}"
        return if (overwrite) {
            repo.replaceAll(data)
            repo.updateSettings { it.copy(lastRestoreAt = System.currentTimeMillis()) }
            "已覆盖恢复 ${data.notes.size} 条笔记" + if (settingsTextPresent) "（含设置）" else ""
        } else {
            val added = repo.mergeAll(data)
            repo.updateSettings { it.copy(lastRestoreAt = System.currentTimeMillis()) }
            "已合并恢复：新增 $added 条，共 ${repo.snapshot().notes.size} 条" + if (settingsTextPresent) "（含设置）" else ""
        }
    }

    /** 解压备份：notes.json 解析为数据，images/ / fonts/ / audios/ 内的文件写回本地。 */
    /** 上一次 extractBackup 的包里是否带了设置（用于结果文案）。 */
    private var settingsTextPresent: Boolean = false

    fun extractBackup(zipFile: File): NoteBackupFile? {
        var jsonText: String? = null
        var settingsText: String? = null
        var revisionsText: String? = null
        var fontsWritten = 0
        ZipInputStream(zipFile.inputStream().buffered()).use { zin ->
            var entry = zin.nextEntry
            while (entry != null) {
                when {
                    entry.name == NOTES -> jsonText = zin.readBytes().toString(Charsets.UTF_8)
                    entry.name == SETTINGS -> settingsText = zin.readBytes().toString(Charsets.UTF_8)
                    entry.name == REVISIONS ->
                        revisionsText = zin.readBytes().toString(Charsets.UTF_8)
                    entry.name.startsWith(IMAGES_PREFIX) -> {
                        val name = entry.name.removePrefix(IMAGES_PREFIX)
                        if (name.isNotBlank()) {
                            File(imagesDir(), name).outputStream().use { out -> zin.copyTo(out) }
                        }
                    }
                    entry.name.startsWith(FONTS_PREFIX) -> {
                        val name = entry.name.removePrefix(FONTS_PREFIX)
                        if (name.isNotBlank()) {
                            File(fontsDir(), name).outputStream().use { out -> zin.copyTo(out) }
                            fontsWritten++
                        }
                    }
                    entry.name.startsWith(AUDIOS_PREFIX) -> {
                        val name = entry.name.removePrefix(AUDIOS_PREFIX)
                        if (name.isNotBlank()) {
                            File(audiosDir(), name).outputStream().use { out -> zin.copyTo(out) }
                        }
                    }
                    entry.name.startsWith(PDFS_PREFIX) -> {
                        val name = entry.name.removePrefix(PDFS_PREFIX)
                        // 只按文件名落地，别让 zip 里的 ../ 跑出目录（防目录穿越）
                        if (name.isNotBlank() && !name.contains('/')) {
                            File(pdfsDir(), name).outputStream().use { out -> zin.copyTo(out) }
                        }
                    }
                }
                zin.closeEntry()
                entry = zin.nextEntry
            }
        }
        if (fontsWritten > 0) repo.refreshFonts()
        // 版本历史：按 id 去重合并（这一步要在导入笔记之前做完，无所谓先后；
        // 放这里是为了「恢复完立刻能看到版本」）
        revisionsText?.let { repo.importRevisionsJson(it) }
        // 设置：有就恢复（保留当前 WebDAV 账号，免得把恢复通道自己换掉）
        settingsTextPresent = settingsText != null
        settingsText?.let { repo.applySettingsJson(it, keepCredentials = true) }
        val text = jsonText ?: return null
        return runCatching { repo.importFromJson(text) }.getOrNull()
    }

    /**
     * 从本地文件恢复：**zip 全量备份包** 或 **json 笔记包** 都支持。
     *
     * zip 走 [extractBackup]（含图片/字体/设置），json 只含笔记与文件夹。
     *
     * @return 结果描述（成功时带上条数；失败时说明原因）
     */
    fun restoreFromFile(file: File, overwrite: Boolean): String {
        return if (file.name.endsWith(".zip", ignoreCase = true)) {
            val data = extractBackup(file) ?: return "恢复失败：这个备份包读不出内容"
            if (overwrite) {
                repo.replaceAll(data)
                "已从备份包恢复 ${data.notes.size} 条笔记" + if (settingsTextPresent) "（含设置）" else ""
            } else {
                val added = repo.mergeAll(data)
                "已从备份包合并：新增 $added 条，共 ${repo.snapshot().notes.size} 条" +
                    if (settingsTextPresent) "（含设置）" else ""
            }
        } else {
            val text = runCatching { file.readText() }.getOrElse { return "恢复失败：读不了这个文件" }
            val data = runCatching { repo.importFromJson(text) }.getOrNull()
                ?: return "恢复失败：这个文件不是寻记的备份"
            val added = repo.mergeAll(data)
            "已从 JSON 恢复：新增 $added 条，共 ${repo.snapshot().notes.size} 条"
        }
    }

    /** 导出为 Markdown 到系统 Download 目录（走 MediaStore，无需存储权限）。 */
    suspend fun exportMarkdownToDownloads(): String = withContext(Dispatchers.IO) {
        val notes = repo.snapshot().notes.filter { !it.isDeleted }
        if (notes.isEmpty()) return@withContext "没有可导出的笔记"
        val folderName = "xunji-export-${stamp()}"
        var written = 0
        for (note in notes) {
            val md = buildString {
                append("# ").append(note.displayTitle).append("\n\n")
                if (note.tags.isNotEmpty()) append("标签：").append(note.tags.joinToString("、")).append("\n\n")
                if (note.kind == NoteKind.Todo) {
                    note.todos.forEach { append(if (it.done) "- [x] " else "- [ ] ").append(it.text).append('\n') }
                } else {
                    append(note.content)
                }
                if (note.images.isNotEmpty()) {
                    append("\n\n（含 ").append(note.images.size).append(" 张图片，见同步备份包 images/ 目录）")
                }
                append("\n\n---\n创建于 ").append(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(note.createdAt)))
            }
            val fileName = "xunji-${note.id.take(8)}.md"
            if (writeToDownloads("$folderName/$fileName", md.toByteArray(Charsets.UTF_8))) written++
        }
        if (written == 0) "导出失败：无法写入 Download 目录" else "已导出 $written 条笔记到 Download/$folderName"
    }

    /** 把某份崩溃报告导出到 Download（用户可以直接把它发出来）。 */
    suspend fun exportCrashToDownloads(file: File): String = withContext(Dispatchers.IO) {
        val name = "xunji-crash-${stamp()}.txt"
        val text = runCatching { file.readText() }.getOrElse { "读取失败: ${it.message}" }
        if (writeToDownloads(name, text.toByteArray(Charsets.UTF_8))) {
            "已导出到 Download/$name"
        } else {
            "导出失败：无法写入 Download 目录"
        }
    }

    /** 把运行日志导成 txt 放到 Download。 */
    suspend fun exportLogToDownloads(): String = withContext(Dispatchers.IO) {
        if (AppLog.entries.value.isEmpty()) return@withContext "日志是空的"
        val text = AppLog.exportText()
        val fileName = "xunji-log-${stamp()}.txt"
        if (writeToDownloads(fileName, text.toByteArray(Charsets.UTF_8))) {
            "已导出到 Download/$fileName"
        } else {
            "导出失败：无法写入 Download 目录"
        }
    }

    private fun writeToDownloads(relativePath: String, bytes: ByteArray): Boolean {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, relativePath.substringAfterLast('/'))
                put(MediaStore.MediaColumns.MIME_TYPE, "text/markdown")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/" + relativePath.substringBeforeLast('/', ""),
                )
            }
            val uri: Uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return false
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            true
        }.getOrDefault(false)
    }
}
