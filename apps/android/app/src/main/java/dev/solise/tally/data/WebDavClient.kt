package dev.solise.tally.data

import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class WebDavEntry(
    val name: String,
    val isCollection: Boolean,
    val etag: String? = null,
    val lastModified: String? = null,
)

data class WebDavTestResult(
    val ok: Boolean,
    val status: Int? = null,
    val message: String,
)

data class WebDavTextResponse(
    val status: Int,
    val text: String?,
    val etag: String?,
)

class WebDavClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build(),
) {
    fun testConnection(
        baseUrl: String,
        remotePath: String,
        username: String,
        password: String,
    ): WebDavTestResult {
        val targetUrl = buildUrl(baseUrl, remotePath, emptyList(), trailingSlash = true)
            ?: return WebDavTestResult(false, message = "请输入有效的 http:// 或 https:// WebDAV 地址")

        return try {
            val req = buildPropfindRequest(targetUrl, username, password, depth = "0")
            http.newCall(req).execute().use { res ->
                when (res.code) {
                    200, 207 -> WebDavTestResult(true, res.code, "连接成功，同步目录可正常访问")
                    401, 403 -> WebDavTestResult(
                        false,
                        res.code,
                        "认证失败（HTTP ${res.code}），请检查账号密码（坚果云需使用应用专用密码）",
                    )
                    404 -> {
                        val rootUrl = buildUrl(baseUrl, "", emptyList(), trailingSlash = true)
                        if (rootUrl != null && rootUrl != targetUrl) {
                            val rootReq = buildPropfindRequest(rootUrl, username, password, depth = "0")
                            http.newCall(rootReq).execute().use { rootRes ->
                                when (rootRes.code) {
                                    200, 207 -> WebDavTestResult(
                                        true,
                                        rootRes.code,
                                        "连接成功，但远端目录尚无数据，请先在电脑端 Tally 执行一次同步",
                                    )
                                    401, 403 -> WebDavTestResult(
                                        false,
                                        rootRes.code,
                                        "认证失败（HTTP ${rootRes.code}），请检查账号密码",
                                    )
                                    else -> WebDavTestResult(
                                        false,
                                        rootRes.code,
                                        "WebDAV 根目录访问失败（HTTP ${rootRes.code}）",
                                    )
                                }
                            }
                        } else {
                            WebDavTestResult(false, 404, "目标 WebDAV 目录不存在（HTTP 404）")
                        }
                    }
                    else -> WebDavTestResult(false, res.code, "WebDAV 返回异常状态（HTTP ${res.code}）")
                }
            }
        } catch (e: Exception) {
            WebDavTestResult(false, message = "无法连接服务器：${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun listDirectory(
        baseUrl: String,
        remotePath: String,
        relativeSegments: List<String>,
        username: String,
        password: String,
    ): List<WebDavEntry> {
        val url = buildUrl(baseUrl, remotePath, relativeSegments, trailingSlash = true)
            ?: throw IllegalArgumentException("无效的 WebDAV 地址")
        val req = buildPropfindRequest(url, username, password, depth = "1")
        http.newCall(req).execute().use { res ->
            if (res.code == 404) return emptyList()
            if (res.code == 401 || res.code == 403) {
                throw IllegalStateException("WebDAV 认证失败（HTTP ${res.code}）")
            }
            if (res.code != 207 && res.code != 200) {
                throw IllegalStateException("列举 WebDAV 目录失败（HTTP ${res.code}）")
            }
            val xml = res.body?.string().orEmpty()
            return parsePropfindXml(xml, url)
        }
    }

    fun getText(
        baseUrl: String,
        remotePath: String,
        relativeSegments: List<String>,
        username: String,
        password: String,
    ): WebDavTextResponse {
        val url = buildUrl(baseUrl, remotePath, relativeSegments, trailingSlash = false)
            ?: throw IllegalArgumentException("无效的 WebDAV 地址")
        val builder = Request.Builder().url(url).get()
        applyAuth(builder, username, password)
        http.newCall(builder.build()).execute().use { res ->
            if (res.code == 404) return WebDavTextResponse(404, null, null)
            if (res.code == 401 || res.code == 403) {
                throw IllegalStateException("WebDAV 认证失败（HTTP ${res.code}）")
            }
            if (!res.isSuccessful) {
                throw IllegalStateException("下载 ${relativeSegments.joinToString("/")} 失败（HTTP ${res.code}）")
            }
            return WebDavTextResponse(res.code, res.body?.string().orEmpty(), res.header("ETag"))
        }
    }

    private fun buildPropfindRequest(
        url: String,
        username: String,
        password: String,
        depth: String,
    ): Request {
        val builder = Request.Builder()
            .url(url)
            .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE))
            .header("Depth", depth)
        applyAuth(builder, username, password)
        return builder.build()
    }

    private fun applyAuth(builder: Request.Builder, username: String, password: String) {
        if (username.isNotEmpty() || password.isNotEmpty()) {
            builder.header("Authorization", Credentials.basic(username, password, StandardCharsets.UTF_8))
        }
    }

    companion object {
        private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()

        private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:">
  <d:prop>
    <d:resourcetype/>
    <d:getetag/>
    <d:getlastmodified/>
  </d:prop>
</d:propfind>"""

        private val RESPONSE_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?response\\b[^>]*>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?response>",
            RegexOption.IGNORE_CASE,
        )
        private val HREF_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?href\\b[^>]*>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?href>",
            RegexOption.IGNORE_CASE,
        )
        private val RESOURCETYPE_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?resourcetype\\b[^>]*>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?resourcetype>",
            RegexOption.IGNORE_CASE,
        )
        private val COLLECTION_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?collection\\b",
            RegexOption.IGNORE_CASE,
        )
        private val ETAG_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?getetag\\b[^>]*>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?getetag>",
            RegexOption.IGNORE_CASE,
        )
        private val LAST_MOD_RE = Regex(
            "<(?:[a-zA-Z0-9_-]+:)?getlastmodified\\b[^>]*>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?getlastmodified>",
            RegexOption.IGNORE_CASE,
        )

        fun normalizeRemotePath(raw: String?): String {
            return (raw ?: "tally-usage")
                .trim()
                .replace('\\', '/')
                .trim('/')
                .split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .joinToString("/")
        }

        fun buildUrl(
            baseUrl: String,
            remotePath: String,
            relativeSegments: List<String>,
            trailingSlash: Boolean,
        ): String? {
            val parsed = baseUrl.trim().toHttpUrlOrNull() ?: return null
            if (parsed.scheme != "http" && parsed.scheme != "https") return null
            val builder = parsed.newBuilder().query(null).fragment(null)

            // Clear trailing empty segment before appending
            val existing = parsed.pathSegments.filter { it.isNotEmpty() }
            val extra = buildList {
                normalizeRemotePath(remotePath)
                    .split('/')
                    .filter { it.isNotEmpty() }
                    .forEach { add(it) }
                relativeSegments.filter { it.isNotEmpty() }.forEach { add(it) }
            }
            builder.encodedPath("/")
            (existing + extra).forEach { builder.addPathSegment(it) }
            if (trailingSlash) {
                builder.addPathSegment("")
            }
            return builder.build().toString()
        }

        private fun decodeXml(value: String): String = value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")

        private fun normalizePathname(href: String): String {
            var path = href.trim()
            if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
                path = path.toHttpUrlOrNull()?.encodedPath ?: path
            }
            val qIdx = path.indexOf('?')
            if (qIdx >= 0) path = path.substring(0, qIdx)
            path = try {
                URLDecoder.decode(path, StandardCharsets.UTF_8.name())
            } catch (_: Exception) {
                path
            }
            val trimmed = path.trimEnd('/')
            return if (trimmed.isEmpty()) "/" else trimmed
        }

        fun parsePropfindXml(xml: String, collectionUrl: String): List<WebDavEntry> {
            val targetPath = normalizePathname(collectionUrl)
            val prefix = if (targetPath == "/") "/" else "$targetPath/"
            val entries = mutableListOf<WebDavEntry>()
            val seen = mutableSetOf<String>()

            for (match in RESPONSE_RE.findAll(xml)) {
                val block = match.groupValues[1]
                val rawHref = decodeXml(HREF_RE.find(block)?.groupValues?.get(1) ?: continue)
                val entryPath = normalizePathname(rawHref)
                if (entryPath == targetPath || !entryPath.startsWith(prefix)) continue
                val remainder = entryPath.removePrefix(prefix)
                if (remainder.isEmpty() || '/' in remainder || !seen.add(remainder)) continue

                val resType = RESOURCETYPE_RE.find(block)?.groupValues?.get(1).orEmpty()
                val isCollection = COLLECTION_RE.containsMatchIn(resType) || rawHref.trim().endsWith("/")
                val etag = ETAG_RE.find(block)?.groupValues?.get(1)?.let { decodeXml(it).trim() }?.ifEmpty { null }
                val lastMod = LAST_MOD_RE.find(block)?.groupValues?.get(1)?.let { decodeXml(it).trim() }?.ifEmpty { null }
                entries.add(WebDavEntry(remainder, isCollection, etag, lastMod))
            }
            return entries
        }
    }
}
