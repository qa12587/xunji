package com.xunji.note.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RemoteFile(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: String,
)

/** 极简 WebDAV 客户端，够用即可：坚果云 / 群晖 / Nextcloud 均兼容。 */
class WebDavClient(
    server: String,
    private val user: String,
    private val password: String,
) {
    private val baseUrl: String = if (server.trim().endsWith("/")) server.trim() else server.trim() + "/"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    private fun encodedUrl(path: String): String {
        val segments = path.trim().trim('/').split("/").filter { it.isNotEmpty() }
        return baseUrl + segments.joinToString("/") { enc(it) }
    }

    private fun enc(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun authHeader(): String = Credentials.basic(user, password, Charsets.UTF_8)

    private fun request(url: String, method: String) = Request.Builder()
        .url(url)
        .header("Authorization", authHeader())

    suspend fun testConnection(): String = withContext(Dispatchers.IO) {
        try {
            val req = request(baseUrl, "PROPFIND")
                .header("Depth", "0")
                .method("PROPFIND", "".toRequestBody("application/xml".toMediaType()))
                .build()
            client.newCall(req).execute().use { r ->
                when {
                    r.isSuccessful || r.code == 207 -> "连接成功（HTTP ${r.code}）"
                    r.code == 401 -> "认证失败：请检查账号 / 应用密码（401）"
                    r.code == 403 -> "无权限（403）：坚果云请填写邮箱作为账号、应用密码作为密码"
                    r.code == 404 -> "服务器地址不正确（404）"
                    r.code == 405 -> "服务器不支持 PROPFIND（405），可能不是 WebDAV 地址"
                    else -> "连接异常（HTTP ${r.code}）"
                }
            }
        } catch (e: Exception) {
            "无法连接：${e.message ?: e.javaClass.simpleName}"
        }
    }

    /** 逐级创建目录（已存在时忽略 405）。 */
    suspend fun ensureDir(path: String): Boolean = withContext(Dispatchers.IO) {
        val segments = path.trim().trim('/').split("/").filter { it.isNotEmpty() }
        var current = ""
        for (seg in segments) {
            current = if (current.isEmpty()) seg else "$current/$seg"
            val url = encodedUrl(current)
            try {
                val req = request(url, "MKCOL").method("MKCOL", null).build()
                client.newCall(req).execute().use { r ->
                    if (!(r.isSuccessful || r.code == 405 || r.code == 301 || r.code == 302)) {
                        // 已存在或父目录缺失时返回 409，尝试继续
                        if (r.code != 409) return@withContext false
                    }
                }
            } catch (e: IOException) {
                return@withContext false
            }
        }
        true
    }

    suspend fun upload(path: String, file: java.io.File): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = request(encodedUrl(path), "PUT")
                .put(file.asRequestBody("application/octet-stream".toMediaType()))
                .build()
            client.newCall(req).execute().use { r -> r.isSuccessful }
        } catch (e: IOException) {
            false
        }
    }

    /** 流式下载到本地文件，避免整份备份驻留内存。 */
    suspend fun downloadTo(path: String, target: java.io.File): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = request(encodedUrl(path), "GET").get().build()
            client.newCall(req).execute().use { r ->
                val body = r.body ?: return@use false
                if (!r.isSuccessful) return@use false
                target.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
                true
            }
        } catch (e: IOException) {
            false
        }
    }

    suspend fun delete(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = request(encodedUrl(path), "DELETE").delete().build()
            client.newCall(req).execute().use { r -> r.isSuccessful || r.code == 404 }
        } catch (e: IOException) {
            false
        }
    }

    /** 列目录（Depth: 1），返回其中的文件。 */
    suspend fun list(path: String): List<RemoteFile> = withContext(Dispatchers.IO) {
        try {
            val dirUrl = encodedUrl(path)
            val req = request(dirUrl, "PROPFIND")
                .header("Depth", "1")
                .method("PROPFIND", "".toRequestBody("application/xml".toMediaType()))
                .build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful && r.code != 207) return@withContext emptyList<RemoteFile>()
                val xml = r.body?.string().orEmpty()
                parseListXml(xml, path)
            }
        } catch (e: IOException) {
            emptyList()
        }
    }

    private fun parseListXml(xml: String, dir: String): List<RemoteFile> {
        val out = mutableListOf<RemoteFile>()
        val responseBlocks = Regex("<[A-Za-z0-9]*:?response[^>]*>(.*?)</[A-Za-z0-9]*:?response>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
        for (block in responseBlocks) {
            val body = block.groupValues[1]
            val href = Regex("<[A-Za-z0-9]*:?href[^>]*>(.*?)</[A-Za-z0-9]*:?href>", RegexOption.DOT_MATCHES_ALL)
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            if (href.isEmpty()) continue
            val decoded = java.net.URLDecoder.decode(href, "UTF-8").trimEnd('/')
            val name = decoded.substringAfterLast('/')
            if (name.isEmpty()) continue
            if (decoded.endsWith(dir.trim('/'))) continue
            val isCollection = body.contains("collection")
            if (isCollection) continue
            val size = Regex("<[A-Za-z0-9]*:?getcontentlength[^>]*>(.*?)</", RegexOption.DOT_MATCHES_ALL)
                .find(body)?.groupValues?.get(1)?.trim()?.toLongOrNull() ?: 0L
            val modified = Regex("<[A-Za-z0-9]*:?getlastmodified[^>]*>(.*?)</", RegexOption.DOT_MATCHES_ALL)
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            val filePath = dir.trim('/') + "/" + name
            out.add(RemoteFile(name = name, path = filePath, size = size, lastModified = modified))
        }
        return out
    }
}
