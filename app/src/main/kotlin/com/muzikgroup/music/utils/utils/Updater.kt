/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.muzikgroup.music.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val description: String,
    val releaseDate: String,
    val assets: List<ReleaseAsset>,
    val checksumUrl: String? = null,
)

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
    val architecture: String,
    val variant: String,
)

object Updater {
    private val client = HttpClient()
    var lastCheckTime = -1L
        private set
    private var cachedReleaseInfo: ReleaseInfo? = null
    private var cachedAllReleases: List<ReleaseInfo> = emptyList()

    private const val CHECK_INTERVAL_MILLIS = 2 * 60 * 60 * 1000L
    private const val GITHUB_API_BASE = "https://api.github.com/repos/MuzikGroup/Muzik"
    private const val KMP_RELEASES_URL = "https://api.github.com/repos/MuzikGroup/Muzik/releases?per_page=30"
    const val KMP_APK_NAME = "Muzik.apk"
    private val VERSION_IN_TEXT = Regex("""[0-9]+\.[0-9]+\.[0-9]+""")

    fun compareVersions(v1: String, v2: String): Int {
        val a = v1.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val b = v2.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrNull(i) ?: 0
            val y = b.getOrNull(i) ?: 0
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isUpdateAvailable(currentVersion: String, latestVersion: String) =
        compareVersions(latestVersion, currentVersion) > 0

    private suspend fun apiRequest(url: String) = client.get(url) {
        header("Accept", "application/vnd.github+json")
        header("User-Agent", "Muzik-Updater/${BuildConfig.VERSION_NAME}")
        header("X-GitHub-Api-Version", "2022-11-28")
    }

    fun parseVersionName(title: String?, tagName: String?): String =
        VERSION_IN_TEXT.find(title.orEmpty())?.value
            ?: tagName?.removePrefix("v")?.trim().orEmpty()

    private fun getCurrentAppVariant(): Pair<String, String> =
        BuildConfig.ARCHITECTURE to if (BuildConfig.CAST_AVAILABLE) "gms" else "foss"

    private fun parseAssets(assetsArray: JSONArray): List<ReleaseAsset> = buildList {
        for (i in 0 until assetsArray.length()) {
            val asset = assetsArray.getJSONObject(i)
            val name = asset.optString("name")
            if (!name.endsWith(".apk")) continue
            val parsed = when {
                name == "Muzik.apk" -> "universal" to "foss"
                name == "Muzik-with-Google-Cast.apk" -> "universal" to "gms"
                name.startsWith("app-") && name.endsWith("-release.apk") ->
                    name.removePrefix("app-").removeSuffix("-release.apk") to "foss"
                name.startsWith("app-") && name.endsWith("-with-Google-Cast.apk") ->
                    name.removePrefix("app-").removeSuffix("-with-Google-Cast.apk") to "gms"
                else -> null
            } ?: continue
            add(ReleaseAsset(name, asset.optString("browser_download_url"), asset.optLong("size"), parsed.first, parsed.second))
        }
    }

    internal fun parseRelease(json: JSONObject): ReleaseInfo {
        val tagName = json.optString("tag_name").trim()
        if (tagName.isEmpty() || tagName == "null") {
            val message = json.optString("message").trim()
            val status = json.optString("status").trim()
            val detail = listOf(message.takeIf { it.isNotEmpty() && it != "null" }, status.takeIf { it.isNotEmpty() && it != "null" })
                .filterNotNull().joinToString(" ") { if (it == status) "(HTTP $it)" else it }
            throw IllegalStateException(if (detail.isNotEmpty()) "GitHub could not provide the latest Muzik release: $detail" else "GitHub returned an invalid release response (missing tag_name)")
        }
        val assets = json.optJSONArray("assets") ?: JSONArray()
        val checksumUrl = (0 until assets.length()).asSequence()
            .map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name") == "SHA256SUMS" }
            ?.optString("browser_download_url")?.takeIf { it.isNotBlank() }
        return ReleaseInfo(tagName, parseVersionName(json.optString("name"), tagName), json.optString("body"), json.optString("published_at"), parseAssets(assets), checksumUrl)
    }

    suspend fun getLatestRelease(forceRefresh: Boolean = false): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (cachedReleaseInfo != null && !forceRefresh) return@runCatching cachedReleaseInfo!!
            val release = parseRelease(JSONObject(apiRequest("$GITHUB_API_BASE/releases/latest").bodyAsText()))
            cachedReleaseInfo = release
            lastCheckTime = System.currentTimeMillis()
            release
        }
    }

    suspend fun getAllReleases(forceRefresh: Boolean = false): Result<List<ReleaseInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            if (cachedAllReleases.isNotEmpty() && !forceRefresh) return@runCatching cachedAllReleases
            val releases = mutableListOf<ReleaseInfo>()
            for (page in 1..10) {
                val pageJson = JSONArray(apiRequest("$GITHUB_API_BASE/releases?page=$page&per_page=30").bodyAsText())
                if (pageJson.length() == 0) break
                for (i in 0 until pageJson.length()) releases += parseRelease(pageJson.getJSONObject(i))
            }
            cachedAllReleases = releases
            releases
        }
    }

    suspend fun getLatestKmpRelease(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val releases = JSONArray(apiRequest(KMP_RELEASES_URL).bodyAsText())
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                val parsed = parseRelease(release)
                if (parsed.assets.any { it.name == KMP_APK_NAME }) return@runCatching parsed
            }
            null
        }
    }

    fun getDownloadUrlForCurrentVariant(releaseInfo: ReleaseInfo): String? {
        val (arch, variant) = getCurrentAppVariant()
        return releaseInfo.assets.firstOrNull { it.architecture == arch && it.variant == variant }?.downloadUrl
            ?: releaseInfo.assets.firstOrNull { it.architecture == "universal" && it.variant == variant }?.downloadUrl
    }

    fun getAllDownloadUrls(releaseInfo: ReleaseInfo) = releaseInfo.assets.associate { "${it.architecture}-${it.variant}" to it.downloadUrl }

    suspend fun checkForUpdate(forceRefresh: Boolean = false): Result<Pair<ReleaseInfo?, Boolean>> = withContext(Dispatchers.IO) {
        runCatching {
            val shouldFetch = forceRefresh || cachedReleaseInfo == null || System.currentTimeMillis() - lastCheckTime > CHECK_INTERVAL_MILLIS
            val release = if (shouldFetch) getLatestRelease(true).getOrThrow() else cachedReleaseInfo!!
            release to isUpdateAvailable(BuildConfig.VERSION_NAME, release.versionName)
        }
    }

    fun getLatestDownloadUrl() = cachedReleaseInfo?.let(::getDownloadUrlForCurrentVariant)
    fun getCachedLatestRelease() = cachedReleaseInfo

    suspend fun downloadUpdate(context: Context, releaseInfo: ReleaseInfo, onProgress: (Long, Long) -> Unit = { _, _ -> }): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val (arch, variant) = getCurrentAppVariant()
            val asset = releaseInfo.assets.firstOrNull { it.architecture == arch && it.variant == variant }
                ?: releaseInfo.assets.firstOrNull { it.architecture == "universal" && it.variant == variant }
                ?: error("No APK is published for this device variant")
            val target = File(context.cacheDir, "muzik-update-${releaseInfo.tagName}.apk")
            if (target.exists() && target.length() == asset.size && target.length() > 0) return@runCatching target
            val connection = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 20_000; readTimeout = 60_000
                setRequestProperty("User-Agent", "Muzik-Updater/${BuildConfig.VERSION_NAME}")
            }
            try {
                check(connection.responseCode in 200..299) { "Download failed (HTTP ${connection.responseCode})" }
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: asset.size
                val partial = File(target.path + ".part").also { it.delete() }
                var downloaded = 0L
                connection.inputStream.use { input -> FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) { val count = input.read(buffer); if (count < 0) break; output.write(buffer, 0, count); downloaded += count; onProgress(downloaded, total) }
                } }
                check(asset.size <= 0 || downloaded == asset.size) { "Downloaded APK size does not match the release asset" }
                releaseInfo.checksumUrl?.let { url ->
                    val sums = URL(url).openStream().bufferedReader().use { it.readText() }
                    val expected = sums.lineSequence().firstOrNull { it.trim().endsWith(" ${asset.name}") || it.trim().endsWith("*${asset.name}") }
                        ?.trim()?.substringBefore(" ")?.substringBefore("*")
                    if (!expected.isNullOrBlank()) check(sha256(partial).equals(expected, true)) { "Downloaded APK checksum does not match the release checksum" }
                }
                check(partial.renameTo(target)) { "Could not finalize downloaded update" }
                target
            } finally { connection.disconnect() }
        }
    }

    fun createInstallIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
