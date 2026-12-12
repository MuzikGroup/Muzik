/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.utils.utils

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import com.muzikgroup.innertube.YouTube
import com.muzikgroup.innertube.models.SongItem

/**
 * Reads public Spotify playlists WITHOUT any Spotify account or API key.
 *
 * Spotify's playlist page (and its embed page, used as fallback) ships the
 * playlist entity inside the `__NEXT_DATA__` JSON blob. We fetch that HTML,
 * locate the first object carrying a `trackList` array and extract title,
 * artist and duration for every track. Only public playlists are readable
 * this way — which is exactly the migration use case.
 *
 * Each track is then matched to a YouTube Music song via innertube search,
 * so the import produces a regular Muzik playlist.
 */
object SpotifyPlaylistImporter {
    data class SpotifyTrack(
        val title: String,
        val artist: String,
        val durationMs: Long,
    )

    data class SpotifyPlaylist(
        val id: String,
        val title: String,
        val tracks: List<SpotifyTrack>,
    )

    data class MatchedTrack(
        val spotify: SpotifyTrack,
        val song: SongItem?,
    )

    /** Matches open.spotify.com links (incl. intl prefixes and query params) and spotify: URIs. */
    val PLAYLIST_URL_REGEX = Regex(
        pattern = """(?:https?://(?:open\.)?spotify\.com/(?:intl-[a-zA-Z]+/)?playlist/|spotify:playlist:)([A-Za-z0-9]+)""",
    )

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val client by lazy {
        HttpClient(CIO) {
            expectSuccess = true
        }
    }

    private val NEXT_DATA_REGEX = Regex(
        pattern = """<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
        options = setOf(RegexOption.DOT_MATCHES_ALL),
    )

    suspend fun fetchPlaylist(url: String): Result<SpotifyPlaylist> = runCatching {
        val id = PLAYLIST_URL_REGEX.find(url.trim())?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Not a Spotify playlist link")

        val fromPage = parsePlaylistHtml(id, fetchPage("https://open.spotify.com/playlist/$id"))
        val parsed = fromPage
            ?: parsePlaylistHtml(id, fetchPage("https://open.spotify.com/embed/playlist/$id"))
            ?: throw IllegalStateException("Could not read playlist data from Spotify")
        parsed
    }

    private suspend fun fetchPage(url: String): String =
        client.get(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Accept, "text/html,application/xhtml+xml")
        }.bodyAsText()

    fun parsePlaylistHtml(id: String, html: String): SpotifyPlaylist? {
        val jsonText = NEXT_DATA_REGEX.find(html)?.groupValues?.get(1) ?: return null
        val root = runCatching { Json.parseToJsonElement(jsonText) }.getOrNull() ?: return null

        var container: JsonObject? = null
        fun walk(element: JsonElement) {
            if (container != null) return
            when (element) {
                is JsonObject -> {
                    if (element.containsKey("trackList")) {
                        container = element
                        return
                    }
                    element.values.forEach(::walk)
                }
                is JsonArray -> element.forEach(::walk)
                else -> Unit
            }
        }
        walk(root)
        val entity = container ?: return null
        val trackList = runCatching { entity["trackList"]!!.jsonArray }.getOrNull() ?: return null

        val title = entity["title"]?.jsonPrimitive?.contentOrNull
            ?: entity["name"]?.jsonPrimitive?.contentOrNull
            ?: "Spotify playlist"

        val tracks = trackList.mapNotNull { element ->
            val track = element as? JsonObject ?: return@mapNotNull null
            val name = track["title"]?.jsonPrimitive?.contentOrNull
                ?: track["name"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val artists = (track["artists"] as? JsonArray)
                ?.mapNotNull { artist ->
                    (artist as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
                }
                .orEmpty()
            val artist = artists.joinToString(", ").ifBlank {
                track["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            }
            // The page JSON carries duration in milliseconds under "duration";
            // some shapes expose "durationMilliseconds" instead.
            val durationMs = track["duration"]?.jsonPrimitive?.longOrNull
                ?: track["duration"]?.jsonPrimitive?.doubleOrNull?.toLong()
                ?: track["durationMilliseconds"]?.jsonPrimitive?.longOrNull
                ?: 0L
            SpotifyTrack(title = name, artist = artist, durationMs = durationMs)
        }

        if (tracks.isEmpty()) return null
        return SpotifyPlaylist(id = id, title = title, tracks = tracks)
    }

    /**
     * Match every Spotify track to a YouTube Music song (best-effort, up to
     * [maxTracks], 4 requests in flight). [onProgress] reports (done, total).
     */
    suspend fun matchTracks(
        playlist: SpotifyPlaylist,
        maxTracks: Int = 200,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): List<MatchedTrack> {
        val tracks = playlist.tracks.take(maxTracks)
        val total = tracks.size
        var done = 0

        val matches = coroutineScope {
            tracks.chunked(4).flatMap { batch ->
                batch.map { track ->
                    async {
                        val song = YouTube
                            .search(
                                "${track.title} ${track.artist}".trim(),
                                YouTube.SearchFilter.FILTER_SONG,
                            )
                            .getOrNull()
                            ?.items
                            ?.filterIsInstance<SongItem>()
                            ?.firstOrNull()
                        synchronized(this@SpotifyPlaylistImporter) {
                            done++
                            onProgress(done, total)
                        }
                        MatchedTrack(spotify = track, song = song)
                    }
                }.awaitAll()
            }
        }
        return matches
    }
}
