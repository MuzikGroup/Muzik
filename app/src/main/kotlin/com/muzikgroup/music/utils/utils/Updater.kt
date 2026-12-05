/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.utils

import com.muzikgroup.music.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val description: String,
    val releaseDate: String,
    val assets: List<ReleaseAsset>
)

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
    val architecture: String,
    val variant: String // "foss" or "gms"
)

object Updater {
    private val client = HttpClient()
    var lastCheckTime = -1L
        private set
    
    private var cachedReleaseInfo: ReleaseInfo? = null
    private var cachedAllReleases: List<ReleaseInfo> = emptyList()
    
    private const val CHECK_INTERVAL_MILLIS = 2 * 60 * 60 * 1000L // 2 hours
    private const val GITHUB_API_BASE = "https://api.github.com/repos/MuzikGroup/Muzik"
    // The migration APK ships with every stable Muzik release; the old
    // Muzik-KMP repository is gone (404), so query the current one.
    private const val KMP_RELEASES_URL = "https://api.github.com/repos/MuzikGroup/Muzik/releases?per_page=30"
    const val KMP_APK_NAME = "Muzik.apk"

    /**
     * Compares two version strings.
     * Returns: 1 if v1 > v2, -1 if v1 < v2, 0 if equal
     */
    fun compareVersions(v1: String, v2: String): Int {
        val v1Parts = v1.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val v2Parts = v2.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLength = maxOf(v1Parts.size, v2Parts.size)
        
        for (i in 0 until maxLength) {
            val part1 = v1Parts.getOrNull(i) ?: 0
            val part2 = v2Parts.getOrNull(i) ?: 0
            when {
                part1 > part2 -> return 1
                part1 < part2 -> return -1
            }
        }
        return 0
    }

    /**
     * Checks if the latest version is newer than the current version.
     * Returns true if an update is available (latestVersion > currentVersion)
     */
    fun isUpdateAvailable(currentVersion: String, latestVersion: String): Boolean {
        return compareVersions(latestVersion, currentVersion) > 0
    }

    private val VERSION_IN_TEXT = Regex("""[0-9]+\.[0-9]+\.[0-9]+""")

    private suspend fun apiRequest(url: String) = client.get(url) {
        header("Accept", "application/vnd.github+json")
        header("User-Agent", "Muzik-Updater/${BuildConfig.VERSION_NAME}")
        header("X-GitHub-Api-Version", "2022-11-28")
    }

    /**
     * Extracts a bare MAJOR.MINOR.PATCH version from a release title such as
     * "Muzik v8.1.1", falling back to the tag name. Everything downstream
     * compares dotted versions only: a decorated title used to be matched
     * against the installed version as a raw string, which kept the
     * "update available" banner alive even on the latest release.
     */
    fun parseVersionName(title: String?, tagName: String?): String {
        VERSION_IN_TEXT.find(title.orEmpty())?.value?.let { return it }
        return tagName?.removePrefix("v")?.trim().orEmpty()
    }

    /**
     * Get the current app's architecture and variant
     */
    private fun getCurrentAppVariant(): Pair<String, String> {
        val architecture = BuildConfig.ARCHITECTURE
        val variant = if (BuildConfig.CAST_AVAILABLE) "gms" else "foss"
        return architecture to variant
    }

    /**
     * Parse release assets from GitHub API response
     */
    private fun parseAssets(assetsArray: JSONArray): List<ReleaseAsset> {
        val assets = mutableListOf<ReleaseAsset>()
        
        for (i in 0 until assetsArray.length()) {
            val asset = assetsArray.getJSONObject(i)
            val name = asset.getString("name")
            
            // Skip non-APK files
            if (!name.endsWith(".apk")) continue
            
            val downloadUrl = asset.getString("browser_download_url")
            val size = asset.getLong("size")
            
            // Parse architecture and variant from filename
            val (arch, variant) = when {
                name == "Muzik.apk" -> "universal" to "foss"
                name == "Muzik-with-Google-Cast.apk" -> "universal" to "gms"
                name.startsWith("app-") && name.endsWith("-release.apk") -> {
                    val arch = name.removePrefix("app-").removeSuffix("-release.apk")
                    arch to "foss"
                }
                name.startsWith("app-") && name.endsWith("-with-Google-Cast.apk") -> {
                    val arch = name.removePrefix("app-").removeSuffix("-with-Google-Cast.apk")
                    arch to "gms"
                }
                else -> null to null
            }
            
            if (arch != null && variant != null) {
                assets.add(ReleaseAsset(name, downloadUrl, size, arch, variant))
            }
        }
        
        return assets
    }

    /**
     * Parses one GitHub release object. GitHub returns a different JSON shape
     * for API errors (for example rate limits and 404s), so never use
     * JSONObject.getString for required release fields without explaining the
     * actual API failure to the user.
     */
    internal fun parseRelease(json: JSONObject): ReleaseInfo {
        val tagName = json.optString("tag_name").trim()
        if (tagName.isEmpty() || tagName == "null") {
            val apiMessage = json.optString("message").trim()
            val status = json.optString("status").trim()
            val detail = buildString {
                if (apiMessage.isNotEmpty() && apiMessage != "null") append(apiMessage)
                if (status.isNotEmpty() && status != "null") {
                    if (isNotEmpty()) append(" ")
                    append("(HTTP ").append(status).append(")")
                }
            }
            throw IllegalStateException(
                if (detail.isNotEmpty()) {
                    "GitHub could not provide the latest Muzik release: $detail"
                } else {
                    "GitHub returned an invalid release response (missing tag_name)"
                },
            )
        }

        return ReleaseInfo(
            tagName = tagName,
            versionName = parseVersionName(json.optString("name"), tagName),
            description = json.optString("body"),
            releaseDate = json.optString("published_at"),
            assets = parseAssets(json.optJSONArray("assets") ?: JSONArray()),
        )
    }

    /**
     * Fetch latest release from GitHub API
     */
    suspend fun getLatestRelease(forceRefresh: Boolean = false): Result<ReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Return cached if available and not forcing refresh
                if (cachedReleaseInfo != null && !forceRefresh) {
                    return@runCatching cachedReleaseInfo!!
                }
                
                val response = apiRequest("$GITHUB_API_BASE/releases/latest").bodyAsText()
                val releaseInfo = parseRelease(JSONObject(response))
                
                cachedReleaseInfo = releaseInfo
                lastCheckTime = System.currentTimeMillis()
                releaseInfo
            }
        }

    /**
     * Fetch all releases from GitHub API (paginated)
     */
    suspend fun getAllReleases(forceRefresh: Boolean = false): Result<List<ReleaseInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cachedAllReleases.isNotEmpty() && !forceRefresh) {
                    return@runCatching cachedAllReleases
                }
                
                val releases = mutableListOf<ReleaseInfo>()
                var page = 1
                var hasMore = true
                
                while (hasMore && page <= 10) { // Limit to 10 pages
                    val response = apiRequest("$GITHUB_API_BASE/releases?page=$page&per_page=30").bodyAsText()
                    val json = JSONArray(response)
                    
                    if (json.length() == 0) {
                        hasMore = false
                        break
                    }
                    
                    for (i in 0 until json.length()) {
                        releases.add(parseRelease(json.getJSONObject(i)))
                    }
                    
                    page++
                }
                
                cachedAllReleases = releases
                releases
            }
        }

    /**
     * Returns the newest KMP release that provides the migration APK.
     */
    suspend fun getLatestKmpRelease(): Result<ReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val releases = JSONArray(apiRequest(KMP_RELEASES_URL).bodyAsText())

                for (i in 0 until releases.length()) {
                    val release = releases.getJSONObject(i)
                    val assets = parseAssets(release.getJSONArray("assets"))
                    if (assets.none { it.name == KMP_APK_NAME }) continue

                    return@runCatching parseRelease(release).copy(assets = assets)
                }

                null
            }
        }

    /**
     * Get the download URL for the correct app variant
     */
    fun getDownloadUrlForCurrentVariant(releaseInfo: ReleaseInfo): String? {
        val (currentArch, currentVariant) = getCurrentAppVariant()
        
        return releaseInfo.assets
            .find { it.architecture == currentArch && it.variant == currentVariant }
            ?.downloadUrl
    }

    /**
     * Get all available download URLs for a release
     */
    fun getAllDownloadUrls(releaseInfo: ReleaseInfo): Map<String, String> {
        return releaseInfo.assets.associate { "${it.architecture}-${it.variant}" to it.downloadUrl }
    }

    /**
     * Check if update is needed (respects 2-hour cache)
     */
    suspend fun checkForUpdate(forceRefresh: Boolean = false): Result<Pair<ReleaseInfo?, Boolean>> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Check if we should fetch (2 hour interval)
                val shouldFetch = forceRefresh || 
                    (System.currentTimeMillis() - lastCheckTime) > CHECK_INTERVAL_MILLIS
                
                if (!shouldFetch && cachedReleaseInfo != null) {
                    val hasUpdate = isUpdateAvailable(
                        BuildConfig.VERSION_NAME,
                        cachedReleaseInfo!!.versionName
                    )
                    return@runCatching cachedReleaseInfo!! to hasUpdate
                }
                
                val result = getLatestRelease(forceRefresh = true)
                if (result.isSuccess) {
                    val releaseInfo = result.getOrThrow()
                    val hasUpdate = isUpdateAvailable(
                        BuildConfig.VERSION_NAME,
                        releaseInfo.versionName
                    )
                    releaseInfo to hasUpdate
                } else {
                    throw result.exceptionOrNull() ?: Exception("Unknown error")
                }
            }
        }

    /**
     * Get the download URL for the correct app variant
     * Returns null if no matching asset is found
     */
    fun getLatestDownloadUrl(): String? {
        return cachedReleaseInfo?.let { getDownloadUrlForCurrentVariant(it) }
    }
    
    /**
     * Get the latest release info (cached)
     */
    fun getCachedLatestRelease(): ReleaseInfo? = cachedReleaseInfo
}
