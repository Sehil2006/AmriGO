package dev.aums.blink.data.update

import android.content.Context
import dev.aums.blink.BuildConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Reads the latest release from GitHub Releases and downloads its APK into the
 * app cache. When the repo is private, a read-only token scoped to that repo
 * is supplied through BuildConfig from local.properties (never committed);
 * for a public repo the token can be left blank.
 */
class UpdateRepository(
    private val appContext: Context,
    private val token: String = BuildConfig.UPDATE_TOKEN,
    private val repo: String = BuildConfig.UPDATE_REPO,
) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Returns the newest published release, or null when the repo has no
     * published release yet. Failures describe why the check couldn't complete.
     */
    suspend fun fetchLatestRelease(): Result<UpdateRelease?> = withContext(Dispatchers.IO) {
        if (repo.isBlank()) {
            return@withContext Result.failure(
                IOException("Update checks aren't configured in this build."),
            )
        }
        val builder = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "AmriGO-Android")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        val request = builder.get().build()
        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> Result.success(null)
                    !response.isSuccessful -> Result.failure(
                        IOException("GitHub returned ${response.code}."),
                    )
                    else -> {
                        val release = UpdateReleaseParser.parse(response.body.string())
                        if (release == null) {
                            Result.failure(IOException("The latest release has no APK attached."))
                        } else {
                            Result.success(release)
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            Result.failure(IOException("Couldn't reach GitHub. Check your connection."))
        } catch (_: Exception) {
            Result.failure(IOException("Couldn't check for updates."))
        }
    }

    /**
     * Streams the APK to `cacheDir/updates/AmriGO-<version>.apk`; an existing
     * complete copy is reused. [onProgress] receives 0..1, or null when the
     * server didn't report a length.
     */
    suspend fun downloadApk(
        release: UpdateRelease,
        onProgress: (Float?) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        val safeVersion = release.versionName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.')
            .take(64)
            .ifBlank { "update" }
        val target = File(dir, "AmriGO-$safeVersion.apk")
        val expected = release.apkSizeBytes
        if (target.exists() && target.length() > 0L &&
            (expected == null || target.length() == expected) &&
            matchesDigest(target, release.apkSha256)
        ) {
            return@withContext Result.success(target)
        }
        val part = File(dir, "${target.name}.part")
        if (part.exists()) part.delete()
        val builder = Request.Builder()
            .url(release.apkUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "AmriGO-Android")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        val request = builder.get().build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Download failed (${response.code})."),
                    )
                }
                val body = response.body
                val total = expected?.takeIf { it > 0L } ?: body.contentLength().takeIf { it > 0L }
                var written = 0L
                var lastPercent = -1
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            if (total != null) {
                                val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent / 100f)
                                }
                            }
                        }
                    }
                }
                if (part.length() <= 0L) {
                    part.delete()
                    return@withContext Result.failure(IOException("The downloaded update was empty."))
                }
                if (!matchesDigest(part, release.apkSha256)) {
                    part.delete()
                    return@withContext Result.failure(
                        IOException("The downloaded update failed its integrity check."),
                    )
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.delete()
                    return@withContext Result.failure(IOException("Couldn't save the update."))
                }
                Result.success(target)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            part.delete()
            Result.failure(IOException("Download failed. Check your connection and try again."))
        } catch (_: Exception) {
            part.delete()
            Result.failure(IOException("Couldn't download the update."))
        }
    }

    /**
     * True when [expectedSha256] is absent (older releases) or the file's
     * SHA-256 matches it. A present digest that doesn't match is a hard fail.
     */
    private fun matchesDigest(file: File, expectedSha256: String?): Boolean {
        val expected = expectedSha256?.takeIf { it.isNotBlank() } ?: return true
        val actual = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        }.getOrNull() ?: return false
        return actual.equals(expected, ignoreCase = true)
    }
}
