package dev.aums.blink.data.update

import java.net.URI
import java.util.Locale
import org.json.JSONObject

/** A published AmriGO release from GitHub Releases. */
data class UpdateRelease(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val publishedAt: String?,
    val releaseUrl: String?,
    /** GitHub API asset URL; requires the read-only token for a private repo. */
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long?,
    /** Lowercase hex SHA-256 from the GitHub asset `digest`, when published. */
    val apkSha256: String? = null,
)

data class UpdateUiState(
    val currentVersion: String,
    val isChecking: Boolean = false,
    val available: UpdateRelease? = null,
    val checkError: String? = null,
    val checkedAt: Long? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadedPath: String? = null,
    val downloadedVersion: String? = null,
    val downloadError: String? = null,
) {
    val isDownloaded: Boolean
        get() {
            val release = available ?: return false
            return downloadedPath != null && downloadedVersion == release.versionName
        }
}

/** Short human-readable APK size for the update cards, e.g. `2.3 MB`. */
fun formatApkSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 0.1) String.format(Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
}

/** Semantic-ish version comparison for `0.6.12` / `v0.6.13` tags. */
object UpdateVersion {

    fun normalize(raw: String): String = raw.trim().trimStart('v', 'V').substringBefore('-')

    fun isNewer(candidate: String, current: String): Boolean {
        val next = parse(candidate)
        val installed = parse(current)
        val size = maxOf(next.size, installed.size)
        for (index in 0 until size) {
            val a = next.getOrElse(index) { 0 }
            val b = installed.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parse(raw: String): List<Int> =
        normalize(raw)
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

/** Parses the GitHub "latest release" payload, picking the `.apk` asset. */
object UpdateReleaseParser {

    fun parse(json: String): UpdateRelease? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val tag = root.optString("tag_name").trim()
        if (tag.isBlank()) return null
        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize: Long? = null
        var apkSha256: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val url = asset.optString("url").takeIf { isAllowedGitHubUrl(it) }
                ?: asset.optString("browser_download_url").takeIf { isAllowedGitHubUrl(it) }
                ?: continue
            apkUrl = url
            apkName = name
            apkSize = asset.optLong("size").takeIf { it > 0L }
            apkSha256 = asset.optString("digest")
                .trim()
                .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.lowercase()
                ?.takeIf { it.length == 64 }
            break
        }
        if (apkUrl == null || apkName == null) return null
        return UpdateRelease(
            tagName = tag,
            versionName = UpdateVersion.normalize(tag),
            title = root.optString("name").trim().ifBlank { tag },
            notes = root.optString("body").trim(),
            publishedAt = root.optString("published_at").takeIf { it.isNotBlank() },
            releaseUrl = root.optString("html_url").takeIf { it.isNotBlank() },
            apkUrl = apkUrl,
            apkName = apkName,
            apkSizeBytes = apkSize,
            apkSha256 = apkSha256,
        )
    }
    /** Only HTTPS GitHub asset URLs are accepted; never send the update token elsewhere. */
    private fun isAllowedGitHubUrl(raw: String): Boolean {
        val parsed = runCatching { URI(raw) }.getOrNull() ?: return false
        if (!parsed.scheme.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase(Locale.US) ?: return false
        return host == "api.github.com" || host == "github.com"
    }

}
