package com.xunji.note.data

import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID

/** 基于 JSON 文件的本地存储（原子写，避免中途被杀导致文件损坏）。 */
class NoteStore(baseDir: File) {

    private val dir = File(baseDir, "xunji").apply { if (!exists()) mkdirs() }
    private val notesFile = File(dir, "notes.json")
    private val foldersFile = File(dir, "folders.json")
    private val settingsFile = File(dir, "settings.json")
    private val revisionsFile = File(dir, "revisions.json")
    private val imagesDir = File(dir, "images").apply { if (!exists()) mkdirs() }
    private val fontsDir = File(dir, "fonts").apply { if (!exists()) mkdirs() }
    private val audiosDir = File(dir, "audios").apply { if (!exists()) mkdirs() }

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun loadNotes(): List<Note> = readList(notesFile) { json.decodeFromString(ListSerializerNotes, it) }

    fun saveNotes(notes: List<Note>) = writeAtomically(notesFile, json.encodeToString(ListSerializerNotes, notes))

    fun loadFolders(): List<Folder> = readList(foldersFile) { json.decodeFromString(ListSerializerFolders, it) }

    fun saveFolders(folders: List<Folder>) = writeAtomically(foldersFile, json.encodeToString(ListSerializerFolders, folders))

    fun loadRevisions(): List<NoteRevision> =
        readList(revisionsFile) { json.decodeFromString(ListSerializerRevisions, it) }

    fun saveRevisions(list: List<NoteRevision>) =
        writeAtomically(revisionsFile, json.encodeToString(ListSerializerRevisions, list))

    fun loadSettings(): AppSettings =
        runCatching { json.decodeFromString(AppSettings.serializer(), settingsFile.readText()) }.getOrElse { AppSettings() }

    fun saveSettings(settings: AppSettings) =
        writeAtomically(settingsFile, json.encodeToString(AppSettings.serializer(), settings))

    fun exportJson(): String =
        json.encodeToString(
            NoteBackupFile.serializer(),
            NoteBackupFile(notes = loadNotes(), folders = loadFolders()),
        )

    fun importJson(text: String): NoteBackupFile =
        json.decodeFromString(NoteBackupFile.serializer(), text)

    /** 导出设置（备份用）。 */
    fun exportSettingsJson(settings: AppSettings): String =
        json.encodeToString(AppSettings.serializer(), settings)

    /** 解析设置（恢复用；解析失败返回 null）。 */
    fun importSettingsJson(text: String): AppSettings? =
        runCatching { json.decodeFromString(AppSettings.serializer(), text) }.getOrNull()

    // ---------- 图片附件 ----------

    fun imageFile(name: String): File = File(imagesDir, name)

    fun listImageFiles(): List<File> = imagesDir.listFiles()?.toList().orEmpty()

    /** 从相册导入一张图片，返回内部文件名。 */
    fun importImage(open: InputStream, extensionHint: String?): String? = runCatching {
        val ext = extensionHint
            ?.substringAfterLast('/', "")
            ?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp", "heic", "gif", "bmp") }
            ?: "jpg"
        val name = "img-${UUID.randomUUID().toString().take(12)}.$ext"
        val target = File(imagesDir, name)
        open.use { input -> target.outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun writeImage(name: String, bytes: ByteArray): Boolean = runCatching {
        File(imagesDir, name).writeBytes(bytes)
        true
    }.getOrDefault(false)

    fun deleteImage(name: String) {
        runCatching { File(imagesDir, name).delete() }
    }

    // ---------- 自定义字体 ----------

    fun listFonts(): List<String> =
        fontsDir.listFiles()?.filter { it.isFile }?.map { it.name }?.sorted().orEmpty()

    fun fontFile(name: String): File = File(fontsDir, name)

    // ---------- 录音附件 ----------

    fun audioFile(name: String): File = File(audiosDir, name)

    fun listAudioFiles(): List<File> = audiosDir.listFiles()?.toList().orEmpty()

    /** 把一段录音（临时文件）搬进附件目录，返回内部文件名。 */
    fun importAudio(source: File, extensionHint: String? = "m4a"): String? = runCatching {
        val ext = extensionHint
            ?.lowercase()
            ?.takeIf { it in setOf("m4a", "aac", "mp3", "wav", "ogg", "amr") }
            ?: "m4a"
        val name = "audio-${UUID.randomUUID().toString().take(12)}.$ext"
        val target = File(audiosDir, name)
        source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun deleteAudio(name: String) {
        runCatching { File(audiosDir, name).delete() }
    }

    /** 导入 .ttf / .otf / .ttc 字体文件，返回内部文件名（重名会自动加序号）。 */
    fun importFont(open: InputStream, displayName: String): String? = runCatching {
        val rawExt = displayName.substringAfterLast('.', "").lowercase()
        val ext = if (rawExt in setOf("ttf", "otf", "ttc")) rawExt else "ttf"
        val base = displayName.substringBeforeLast('.').trim().ifBlank { "font" }
        var name = "$base.$ext"
        var index = 1
        while (File(fontsDir, name).exists()) {
            name = "$base-$index.$ext"
            index++
        }
        val target = File(fontsDir, name)
        open.use { input -> target.outputStream().use { input.copyTo(it) } }
        name
    }.getOrNull()

    fun deleteFont(name: String) {
        runCatching { File(fontsDir, name).delete() }
    }

    private inline fun <T> readList(file: File, decode: (String) -> T): T =
        if (file.exists()) {
            runCatching { decode(file.readText()) }.getOrElse { emptyList<T>() as T }
        } else {
            emptyList<T>() as T
        }

    private fun writeAtomically(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        if (file.exists()) file.delete()
        tmp.renameTo(file)
    }
}

val ListSerializerNotes get() = kotlinx.serialization.builtins.ListSerializer(Note.serializer())
val ListSerializerFolders get() = kotlinx.serialization.builtins.ListSerializer(Folder.serializer())
val ListSerializerRevisions get() = kotlinx.serialization.builtins.ListSerializer(NoteRevision.serializer())
