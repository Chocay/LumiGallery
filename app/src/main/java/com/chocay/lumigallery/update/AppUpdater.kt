package com.chocay.lumigallery.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.chocay.lumigallery.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * GitHub Releases 应用更新检查器：
 * - 基于 `https://api.github.com/repos/Chocay/LumiGallery/releases/latest` 的 `tag_name` 做数字语义化比对；
 * - 按设备 ABI 优先挑选对应 `.apk` 下载直链，交由系统浏览器下载与安装（零额外安装权限）。
 */
object AppUpdater {

    const val GITHUB_OWNER = "Chocay"
    const val GITHUB_REPO = "LumiGallery"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val PREFS = "app_updater"
    private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    private const val KEY_IGNORED_TAG = "ignored_tag"
    private const val KEY_CACHED_LATEST_TAG = "cached_latest_tag"
    private const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    data class ApkAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long
    )

    data class ReleaseInfo(
        val tagName: String,
        val versionName: String,
        val releaseTitle: String,
        val body: String,
        val htmlUrl: String,
        val apkUrl: String?,
        val apkName: String?,
        val apkSizeBytes: Long
    )

    sealed interface CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult
        data object UpToDate : CheckResult
        data class Error(val message: String) : CheckResult
    }

    /** 将 `v1.2.374`、`1.2.374-arm64` 等版本串解析为纯整数段；非法格式返回 null */
    internal fun parseVersionParts(version: String): List<Int>? {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return null
        val rawSegments = cleaned.split('.')
        if (rawSegments.isEmpty()) return null
        val out = ArrayList<Int>(rawSegments.size)
        for (seg in rawSegments) {
            if (seg.isEmpty() || !seg.all { it.isDigit() }) return null
            val num = seg.toIntOrNull() ?: return null
            out.add(num)
        }
        return out
    }

    /** 仅当 [remoteTag] 严格高于 [currentVersion] 时返回 true */
    internal fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseVersionParts(remoteTag) ?: return false
        val local = parseVersionParts(currentVersion) ?: return false
        val maxLen = maxOf(remote.size, local.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val l = local.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    /** 按设备 ABI 从 Release assets 中优先挑选 `.apk` 安装包 */
    internal fun pickApkAsset(
        assets: List<Map<String, Any?>>?,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS
    ): ApkAsset? {
        if (assets.isNullOrEmpty()) return null
        val apks = ArrayList<ApkAsset>()
        for (obj in assets) {
            val name = (obj["name"] as? String)?.trim().orEmpty()
            val url = (obj["browser_download_url"] as? String)?.trim().orEmpty()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                val size = (obj["size"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
                apks.add(ApkAsset(name = name, downloadUrl = url, sizeBytes = size))
            }
        }
        if (apks.isEmpty()) return null
        return selectPreferredApk(apks, supportedAbis)
    }

    private fun selectPreferredApk(
        apks: List<ApkAsset>,
        supportedAbis: Array<String>
    ): ApkAsset? {
        if (apks.isEmpty()) return null
        val preferArm64 = supportedAbis.any { it.contains("arm64", ignoreCase = true) }
        if (preferArm64) {
            apks.firstOrNull { it.name.contains("arm64", ignoreCase = true) }?.let { return it }
        }
        val preferArm32 = supportedAbis.any { it.contains("armeabi", ignoreCase = true) }
        if (preferArm32) {
            apks.firstOrNull {
                it.name.contains("armeabi", ignoreCase = true) ||
                    it.name.contains("arm32", ignoreCase = true)
            }?.let { return it }
        }
        return apks.firstOrNull {
            it.name.contains("universal", ignoreCase = true)
        } ?: apks.first()
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseLatestRelease(
        jsonText: String,
        currentVersion: String,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS
    ): ReleaseInfo? {
        val obj = parseJsonObject(jsonText) ?: return null
        if (obj["draft"] == true || obj["prerelease"] == true) {
            return null
        }
        val tagName = (obj["tag_name"] as? String)?.trim().orEmpty()
        if (tagName.isEmpty() || !isNewerVersion(tagName, currentVersion)) {
            return null
        }
        val cleanVer = tagName.removePrefix("v").removePrefix("V")
        val title = (obj["name"] as? String)?.trim().orEmpty().ifEmpty { tagName }
        val body = (obj["body"] as? String)?.trim().orEmpty()
        val htmlUrl = (obj["html_url"] as? String)?.trim().orEmpty().ifEmpty { RELEASES_PAGE_URL }
        val rawAssets = (obj["assets"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }
        val apk = pickApkAsset(rawAssets, supportedAbis)
        return ReleaseInfo(
            tagName = tagName,
            versionName = cleanVer,
            releaseTitle = title,
            body = body,
            htmlUrl = htmlUrl,
            apkUrl = apk?.downloadUrl,
            apkName = apk?.name,
            apkSizeBytes = apk?.sizeBytes ?: 0L
        )
    }

    private val WEB_APK_HREF_REGEX = Regex(
        """href\s*=\s*["']([^"']*?/releases/download/[^"']+\.apk(?:\?[^"']*)?)["']""",
        RegexOption.IGNORE_CASE
    )
    private val WEB_TITLE_REGEX = Regex(
        """<title>\s*Release\s+(.+?)\s+·\s+[^<]+</title>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val WEB_MARKDOWN_BODY_REGEX = Regex(
        """<div[^>]*class=["'][^"']*markdown-body[^"']*["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")

    /** 清洗 Release 正文中的常见 Markdown 标记，便于原生抽屉阅读 */
    fun formatReleaseNotes(raw: String): String {
        if (raw.isBlank()) return ""
        val lines = raw.replace("\r\n", "\n").split('\n').map { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#") -> trimmed.dropWhile { it == '#' }.trim()
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> "• ${trimmed.substring(2).trim()}"
                else -> line.trimEnd()
            }
        }
        return lines.joinToString("\n")
            .replace("**", "")
            .replace("`", "")
            .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    internal fun parseWebReleaseMetadata(pageHtml: String, fallbackTag: String): Pair<String, String> {
        if (pageHtml.isBlank()) return fallbackTag to ""
        val rawTitle = WEB_TITLE_REGEX.find(pageHtml)?.groupValues?.getOrNull(1)
            ?.let(::decodeHtmlEntities)
            ?.trim()
            .orEmpty()
        val title = rawTitle.ifEmpty { fallbackTag }
        val rawBodyHtml = WEB_MARKDOWN_BODY_REGEX.find(pageHtml)?.groupValues?.getOrNull(1).orEmpty()
        val body = if (rawBodyHtml.isBlank()) {
            ""
        } else {
            val withNewlines = rawBodyHtml
                .replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "• ")
                .replace(Regex("""<br\s*/?>|</p>|</li>|</h[1-6]>""", RegexOption.IGNORE_CASE), "\n")
            decodeHtmlEntities(HTML_TAG_REGEX.replace(withNewlines, ""))
                .lines()
                .joinToString("\n") { it.trim() }
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
        }
        return title to body
    }

    /** 网页兜底解析（当 api.github.com 触发限流 403/429 时使用） */
    internal fun parseWebFallbackRelease(
        tagName: String,
        assetsHtml: String,
        currentVersion: String,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS,
        pageHtml: String = ""
    ): ReleaseInfo? {
        val cleanTag = tagName.trim()
        if (cleanTag.isEmpty() || !isNewerVersion(cleanTag, currentVersion)) {
            return null
        }
        val seenUrls = LinkedHashSet<String>()
        val apks = ArrayList<ApkAsset>()
        for (match in WEB_APK_HREF_REGEX.findAll(assetsHtml)) {
            val rawHref = match.groupValues[1].trim()
            val fullUrl = if (rawHref.startsWith("http", ignoreCase = true)) {
                rawHref
            } else {
                "https://github.com${if (rawHref.startsWith("/")) rawHref else "/$rawHref"}"
            }
            if (!seenUrls.add(fullUrl)) continue
            val name = fullUrl.substringBefore('?').substringAfterLast('/')
            if (name.endsWith(".apk", ignoreCase = true)) {
                apks.add(ApkAsset(name = name, downloadUrl = fullUrl, sizeBytes = 0L))
            }
        }
        val apk = selectPreferredApk(apks, supportedAbis)
        val cleanVer = cleanTag.removePrefix("v").removePrefix("V")
        val (title, body) = parseWebReleaseMetadata(pageHtml, cleanTag)
        return ReleaseInfo(
            tagName = cleanTag,
            versionName = cleanVer,
            releaseTitle = title,
            body = body,
            htmlUrl = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/tag/$cleanTag",
            apkUrl = apk?.downloadUrl,
            apkName = apk?.name,
            apkSizeBytes = 0L
        )
    }

    private fun parseJsonObject(text: String): Map<String, Any?>? {
        var i = 0
        val n = text.length
        fun skipWs() {
            while (i < n && text[i].isWhitespace()) i++
        }
        fun parseString(): String {
            i++ // skip '"'
            val sb = StringBuilder()
            while (i < n) {
                val c = text[i++]
                if (c == '"') return sb.toString()
                if (c == '\\' && i < n) {
                    when (val esc = text[i++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> if (i + 4 <= n) {
                            sb.append(text.substring(i, i + 4).toInt(16).toChar())
                            i += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }
        fun parseValue(): Any? {
            skipWs()
            if (i >= n) return null
            return when (text[i]) {
                '{' -> {
                    i++
                    val map = LinkedHashMap<String, Any?>()
                    skipWs()
                    if (i < n && text[i] == '}') { i++; return map }
                    while (i < n) {
                        skipWs()
                        if (i >= n || text[i] != '"') break
                        val key = parseString()
                        skipWs()
                        if (i < n && text[i] == ':') i++
                        map[key] = parseValue()
                        skipWs()
                        if (i < n && text[i] == ',') { i++; continue }
                        if (i < n && text[i] == '}') { i++; break }
                        break
                    }
                    map
                }
                '[' -> {
                    i++
                    val list = ArrayList<Any?>()
                    skipWs()
                    if (i < n && text[i] == ']') { i++; return list }
                    while (i < n) {
                        list.add(parseValue())
                        skipWs()
                        if (i < n && text[i] == ',') { i++; continue }
                        if (i < n && text[i] == ']') { i++; break }
                        break
                    }
                    list
                }
                '"' -> parseString()
                't' -> { i += 4; true }
                'f' -> { i += 5; false }
                'n' -> { i += 4; null }
                else -> {
                    val start = i
                    while (i < n && text[i] !in charArrayOf(',', '}', ']', ' ', '\t', '\r', '\n')) i++
                    val tok = text.substring(start, i)
                    tok.toLongOrNull() ?: tok.toDoubleOrNull()
                }
            }
        }
        return runCatching { parseValue() as? Map<String, Any?> }.getOrNull()
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun shouldAutoCheck(ctx: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
        return nowMs - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun recordAutoCheck(ctx: Context, nowMs: Long = System.currentTimeMillis()) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_AUTO_CHECK_MS, nowMs)
            .apply()
    }

    fun isVersionIgnored(ctx: Context, tagName: String): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_IGNORED_TAG, null) == tagName

    fun ignoreVersion(ctx: Context, tagName: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IGNORED_TAG, tagName)
            .apply()
    }

    fun getCachedLatestTag(
        ctx: Context,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): String? {
        val cached = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CACHED_LATEST_TAG, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        // 若本地版本已高于缓存版本，则视为过期缓存
        if (isNewerVersion(currentVersion, cached)) return null
        return cached
    }

    fun cacheLatestTag(ctx: Context, tagName: String) {
        val cleaned = tagName.trim()
        if (cleaned.isEmpty()) return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_LATEST_TAG, cleaned)
            .apply()
    }

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): CheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "$GITHUB_REPO-Android/$currentVersion")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@withContext CheckResult.UpToDate
            }
            if (code == 403 || code == 429) {
                checkViaWebFallback(currentVersion)?.let { return@withContext it }
            }
            if (code !in 200..299) {
                return@withContext CheckResult.Error("检查更新失败（HTTP $code）")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parseLatestRelease(body, currentVersion)
            if (info != null) {
                CheckResult.UpdateAvailable(info)
            } else {
                CheckResult.UpToDate
            }
        } catch (e: Exception) {
            CheckResult.Error("无法连接 GitHub，请检查网络或代理设置")
        } finally {
            conn?.disconnect()
        }
    }

    private fun checkViaWebFallback(currentVersion: String): CheckResult? {
        var pageConn: HttpURLConnection? = null
        var assetsConn: HttpURLConnection? = null
        return try {
            pageConn = (URL(RELEASES_PAGE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "$GITHUB_REPO-Android/$currentVersion")
            }
            val code = pageConn.responseCode
            if (code !in 200..299) return null
            val resolvedUrl = pageConn.url.toString()
            if (!resolvedUrl.contains("/releases/tag/")) {
                return if (resolvedUrl.endsWith("/releases")) CheckResult.UpToDate else null
            }
            val tagName = resolvedUrl.substringAfter("/releases/tag/")
                .substringBefore('?')
                .substringBefore('#')
                .trim()
            if (tagName.isEmpty()) return null
            if (!isNewerVersion(tagName, currentVersion)) {
                return CheckResult.UpToDate
            }
            val pageHtml = pageConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val assetsUrl = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/expanded_assets/$tagName"
            assetsConn = (URL(assetsUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "$GITHUB_REPO-Android/$currentVersion")
            }
            val assetsHtml = if (assetsConn.responseCode in 200..299) {
                assetsConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                ""
            }
            val info = parseWebFallbackRelease(
                tagName = tagName,
                assetsHtml = assetsHtml,
                currentVersion = currentVersion,
                pageHtml = pageHtml
            )
            if (info != null) CheckResult.UpdateAvailable(info) else CheckResult.UpToDate
        } catch (_: Exception) {
            null
        } finally {
            pageConn?.disconnect()
            assetsConn?.disconnect()
        }
    }

    /** 使用手机系统浏览器打开 APK 下载直链（或 Release 页面） */
    fun openInBrowser(ctx: Context, release: ReleaseInfo, preferPage: Boolean = false): Boolean {
        val target = if (preferPage) release.htmlUrl else (release.apkUrl ?: release.htmlUrl)
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
