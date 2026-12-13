/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.viewmodels

import android.content.Context
import com.muzikgroup.innertube.YouTube
import com.muzikgroup.innertube.models.SongItem
import com.muzikgroup.innertube.models.filterExplicit
import com.muzikgroup.innertube.models.filterVideoSongs
import com.muzikgroup.music.api.OpenRouterService
import com.muzikgroup.music.constants.HideExplicitKey
import com.muzikgroup.music.constants.HideVideoSongsKey
import com.muzikgroup.music.constants.OpenRouterApiKey
import com.muzikgroup.music.constants.OpenRouterBaseUrlKey
import com.muzikgroup.music.constants.OpenRouterDefaultBaseUrl
import com.muzikgroup.music.constants.OpenRouterDefaultModel
import com.muzikgroup.music.constants.OpenRouterModelKey
import com.muzikgroup.music.db.MusicDatabase
import com.muzikgroup.music.utils.dataStore
import com.muzikgroup.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * A one-tap radio mood. The built-in [queries] power the offline fallback;
 * [hint] steers the AI prompt when a key is configured.
 */
data class MoodPreset(
    val id: String,
    val emoji: String,
    val hint: String,
    val queries: List<String>,
)

object MoodPresets {
    val all =
        listOf(
            MoodPreset(
                id = "chill",
                emoji = "\uD83D\uDE0C", // 😌
                hint = "relaxed, low-key, comfortable",
                queries = listOf("chill lofi beats", "acoustic covers playlist", "soft indie pop", "mellow chill mix"),
            ),
            MoodPreset(
                id = "focus",
                emoji = "\uD83C\uDFAF", // 🎯
                hint = "concentration, minimal vocals, steady",
                queries = listOf("deep focus instrumental", "ambient study music", "minimal piano focus", "postrock instrumental"),
            ),
            MoodPreset(
                id = "workout",
                emoji = "\uD83D\uDCAA", // 💪
                hint = "high energy, driving, powerful",
                queries = listOf("workout hits 2026", "edm gym mix", "hard rock energy", "trap workout bangers"),
            ),
            MoodPreset(
                id = "party",
                emoji = "\uD83C\uDF89", // 🎉
                hint = "danceable, celebratory, loud",
                queries = listOf("party anthems", "dance hits", "hip hop bangers", "house party mix"),
            ),
            MoodPreset(
                id = "morning",
                emoji = "☕",
                hint = "fresh start, warm, unhurried",
                queries = listOf("morning coffee jazz", "city pop", "feel good morning songs", "soulful wake up mix"),
            ),
            MoodPreset(
                id = "sleep",
                emoji = "\uD83C\uDF19", // 🌙
                hint = "calm, quiet, soothing",
                queries = listOf("sleep ambient", "calm piano sleep", "soft rain music", "slow lullaby piano"),
            ),
            MoodPreset(
                id = "melancholy",
                emoji = "\uD83D\uDE14", // 😔
                hint = "bittersweet, introspective, rainy",
                queries = listOf("sad songs playlist", "emotional ballads", "rainy day indie", "heartbreak acoustic"),
            ),
            MoodPreset(
                id = "romantic",
                emoji = "\uD83D\uDC9E", // 💞
                hint = "tender, intimate, warm",
                queries = listOf("romantic r&b", "love songs", "slow dance classics", "soul love ballads"),
            ),
            MoodPreset(
                id = "energize",
                emoji = "⚡",
                hint = "uplifting, upbeat, bright",
                queries = listOf("feel good pop hits", "upbeat funk", "power pop", "happy indie anthems"),
            ),
            MoodPreset(
                id = "retro",
                emoji = "\uD83D\uDCFB", // 📻
                hint = "nostalgic, vintage, timeless",
                queries = listOf("80s hits playlist", "90s throwback", "classic rock legends", "70s soul funk"),
            ),
            MoodPreset(
                id = "discover",
                emoji = "\uD83E\uDDED", // 🧭
                hint = "fresh, unfamiliar, adventurous",
                queries = listOf("new music this week", "indie discoveries", "hidden gems playlist", "underrated artists"),
            ),
            MoodPreset(
                id = "evening",
                emoji = "\uD83C\uDF06", // 🌆
                hint = "winding down, cinematic, dusk",
                queries = listOf("sunset chill", "downtempo evening", "late night jazz", "night drive synthwave"),
            ),
        )
}

/**
 * Builds and runs a mood radio:
 *
 *  1. Picks search queries - AI-generated when an OpenRouter key is
 *     configured (the listener's recent top songs/artists steer the
 *     suggestions, nothing else leaves the device), otherwise a seeded
 *     mix of the mood's built-in query pool and the listener's recent
 *     artists.
 *  2. Runs the queries through YouTube Music song search.
 *  3. Dedupes, trims to [targetSize] songs and returns them.
 *
 * Falls back silently to built-in queries whenever the AI call fails,
 * so the feature never blocks on a network AI endpoint.
 */
object MoodRadioGenerator {
    private const val SYSTEM_PROMPT =
        "You are a music radio DJ inside a music player app. " +
            "You always reply with a single valid JSON array of strings and nothing else."

    suspend fun generate(
        context: Context,
        database: MusicDatabase,
        mood: MoodPreset,
        targetSize: Int = 25,
        random: Random = Random.Default,
    ): List<SongItem> =
        withContext(Dispatchers.IO) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)

            val recentSongs =
                database.mostPlayedSongs(
                    fromTimeStamp = LocalDateTime.now().minusDays(90),
                    limit = 6,
                    toTimeStamp = LocalDateTime.now(),
                ).first()

            val queries = buildQueries(context, database, mood, recentSongs, random)
            val songs = LinkedHashMap<String, SongItem>()

            for (query in queries) {
                if (songs.size >= targetSize) break
                val found =
                    YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                        .getOrNull()
                        ?.items
                        ?.filterIsInstance<SongItem>()
                        ?.filterExplicit(hideExplicit)
                        ?.filterVideoSongs(hideVideoSongs)
                        .orEmpty()
                for (song in found) {
                    if (songs.size >= targetSize) break
                    songs.putIfAbsent(song.id, song)
                }
            }

            songs.values.toList()
        }

    /** Visible for tests / callers that want just the query plan. */
    suspend fun buildQueries(
        context: Context,
        database: MusicDatabase,
        mood: MoodPreset,
        recentSongs: List<com.muzikgroup.music.db.entities.Song>,
        random: Random = Random.Default,
    ): List<String> {
        val apiKey = context.dataStore.get(OpenRouterApiKey, "")
        val baseUrl = context.dataStore.get(OpenRouterBaseUrlKey, OpenRouterDefaultBaseUrl)
        val model = context.dataStore.get(OpenRouterModelKey, OpenRouterDefaultModel)

        if (apiKey.isNotBlank()) {
            val aiQueries =
                generateAiQueries(mood, recentSongs, apiKey, baseUrl, model, random)
            if (aiQueries.isNotEmpty()) return aiQueries
        }

        // Offline fallback: built-in pool for the mood, seeded per tap so
        // two taps on the same mood feel different, plus a couple of
        // artist-flavoured queries from recent history.
        val recentArtists =
            recentSongs
                .flatMap { it.orderedArtists.take(1) }
                .map { it.name }
                .distinct()
                .take(2)

        val pool = mood.queries.toMutableList()
        pool.shuffle(random)
        val queries = pool.take(4).toMutableList()
        recentArtists.forEach { artist ->
            queries += "$artist ${mood.id} songs"
        }
        return queries
    }

    private suspend fun generateAiQueries(
        mood: MoodPreset,
        recentSongs: List<com.muzikgroup.music.db.entities.Song>,
        apiKey: String,
        baseUrl: String,
        model: String,
        random: Random,
    ): List<String> {
        val listeningContext =
            if (recentSongs.isEmpty()) {
                "No listening history yet."
            } else {
                val songs =
                    recentSongs.joinToString("; ") { song ->
                        "${song.title} by ${song.orderedArtists.joinToString(", ") { it.name }}"
                    }
                "Their recent favourites: $songs"
            }

        val userPrompt =
            """
            Build a radio for the mood "${mood.hint}".
            $listeningContext

            Suggest 8 diverse YouTube Music search queries (2-5 words each).
            Mix a few familiar artists with fresh picks that fit the mood.
            Keep queries generic enough to match songs (no "playlist video" filler words).

            Reply ONLY with a JSON array of strings, e.g. ["query one", "query two", ...].
            """.trimIndent()

        val content =
            OpenRouterService.chat(
                systemPrompt = SYSTEM_PROMPT,
                userPrompt = userPrompt,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                maxTokens = 400,
                temperature = 0.95,
            ).getOrElse { return emptyList() }

        return parseQueryList(content).shuffled(random).take(8)
    }

    /** Tolerant JSON array parsing: direct, fenced, or bracket-substring. */
    private fun parseQueryList(content: String): List<String> {
        val strategies =
            listOf(
                { text: String -> text },
                { text: String -> text.replace("```json", "").replace("```", "").trim() },
                { text: String ->
                    val start = text.indexOf('[')
                    val end = text.lastIndexOf(']')
                    if (start != -1 && end > start) text.substring(start, end + 1) else text
                },
            )
        for (strategy in strategies) {
            try {
                val array = org.json.JSONArray(strategy(content))
                val queries = (0 until array.length()).mapNotNull { value ->
                    array.optString(value).trim().takeIf { it.isNotEmpty() }
                }
                if (queries.isNotEmpty()) return queries
            } catch (_: Exception) {
            }
        }
        return emptyList()
    }
}
