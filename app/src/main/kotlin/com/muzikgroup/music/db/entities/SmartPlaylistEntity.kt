/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Rule definition for a smart playlist row. Stored as JSON in
 * [SmartPlaylistEntity.configJson]; evaluated in memory by SmartPlaylistEvaluator
 * against the library + listening history, so it always reflects current stats.
 */
@Serializable
enum class SmartPlaylistField {
    /** Number of qualifying listens (listen-history events) for the song. */
    PLAYS,

    /** Lifetime listening time in minutes (song.totalPlayTime). */
    LISTEN_TIME,

    /** Days since the song was added to the library. */
    ADDED_ON,

    /** Days since the song was last listened to. Never-played songs report -1. */
    LAST_PLAYED,

    /** Number of recorded skips for the song. */
    SKIPS,
}

@Serializable
enum class SmartPlaylistOperator {
    GREATER_THAN,
    LESS_THAN,
    EQUALS,
    NOT_EQUALS,
    IN_LAST_DAYS,
}

@Serializable
enum class SmartPlaylistSort {
    RECENTLY_ADDED,
    RECENTLY_PLAYED,
    MOST_PLAYED,
    TITLE,
}

@Serializable
data class SmartPlaylistRule(
    val field: SmartPlaylistField,
    val operator: SmartPlaylistOperator,
    /**
     * Comparison value. Natural units per field:
     * PLAYS/SKIPS = listens, LISTEN_TIME = minutes,
     * ADDED_ON/LAST_PLAYED = days.
     */
    val value: Double,
)

@Serializable
data class SmartPlaylistConfig(
    val rules: List<SmartPlaylistRule> = emptyList(),
    /** true = all rules must match (AND), false = any rule matches (OR). */
    val matchAll: Boolean = true,
    /** Maximum songs in the result, 0 = unlimited. */
    val limitCount: Int = 0,
    val sortBy: SmartPlaylistSort = SmartPlaylistSort.RECENTLY_ADDED,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun decode(encoded: String): SmartPlaylistConfig =
            runCatching { json.decodeFromString<SmartPlaylistConfig>(encoded) }
                .getOrDefault(SmartPlaylistConfig())
    }

    fun encode(): String = Json.encodeToString(this)
}

@Immutable
@Entity(tableName = "smart_playlist")
data class SmartPlaylistEntity(
    /** References playlist.id; the playlist row holds the display name. */
    @PrimaryKey val playlistId: String,
    val configJson: String,
) {
    fun config(): SmartPlaylistConfig = SmartPlaylistConfig.decode(configJson)

    companion object {
        fun of(playlistId: String, config: SmartPlaylistConfig) =
            SmartPlaylistEntity(playlistId = playlistId, configJson = config.encode())
    }
}

/**
 * Denormalized listening snapshot used to evaluate smart playlists without
 * per-song queries. Built from the event / skip_record tables.
 */
data class SongStatsSnapshot(
    val playCounts: Map<String, Int> = emptyMap(),
    val lastPlayed: Map<String, LocalDateTime> = emptyMap(),
    val skipCounts: Map<String, Int> = emptyMap(),
)

/**
 * A playlist row paired with its live-evaluated result set, used by the
 * library screen to show real song counts and thumbnails for smart playlists.
 */
@Immutable
data class SmartPlaylistSummary(
    val playlist: Playlist,
    val config: SmartPlaylistConfig,
    val songs: List<Song>,
)

object SmartPlaylistEvaluator {

    /** Evaluates [config] against the library [songs] and stats snapshot. */
    fun evaluate(
        config: SmartPlaylistConfig,
        stats: SongStatsSnapshot,
        songs: List<Song>,
        now: LocalDateTime = LocalDateTime.now(),
    ): List<Song> {
        if (config.rules.isEmpty()) return emptyList()

        val matched = songs.filter { song -> matches(song, stats, config, now) }

        val sorted = when (config.sortBy) {
            SmartPlaylistSort.RECENTLY_ADDED ->
                matched.sortedByDescending { it.song.inLibrary }
            SmartPlaylistSort.RECENTLY_PLAYED ->
                matched.sortedByDescending { stats.lastPlayed[it.id] }
            SmartPlaylistSort.MOST_PLAYED ->
                matched.sortedByDescending { stats.playCounts[it.id] ?: 0 }
            SmartPlaylistSort.TITLE ->
                matched.sortedBy { it.song.title.lowercase() }
        }

        return if (config.limitCount > 0) sorted.take(config.limitCount) else sorted
    }

    fun matches(
        song: Song,
        stats: SongStatsSnapshot,
        config: SmartPlaylistConfig,
        now: LocalDateTime = LocalDateTime.now(),
    ): Boolean {
        if (config.rules.isEmpty()) return false
        val results = config.rules.map { rule -> ruleMatches(song, stats, rule, now) }
        return if (config.matchAll) results.all { it } else results.any { it }
    }

    private fun ruleMatches(
        song: Song,
        stats: SongStatsSnapshot,
        rule: SmartPlaylistRule,
        now: LocalDateTime,
    ): Boolean {
        val metric = when (rule.field) {
            SmartPlaylistField.PLAYS -> (stats.playCounts[song.id] ?: 0).toDouble()
            SmartPlaylistField.SKIPS -> (stats.skipCounts[song.id] ?: 0).toDouble()
            SmartPlaylistField.LISTEN_TIME -> song.song.totalPlayTime / 60000.0 // minutes
            SmartPlaylistField.ADDED_ON -> song.song.inLibrary?.daysSince(now) ?: -1.0
            SmartPlaylistField.LAST_PLAYED -> stats.lastPlayed[song.id]?.daysSince(now) ?: -1.0
        }
        return when (rule.operator) {
            SmartPlaylistOperator.GREATER_THAN -> metric > rule.value
            SmartPlaylistOperator.LESS_THAN -> metric < rule.value
            SmartPlaylistOperator.EQUALS -> abs(metric - rule.value) < 1e-9
            SmartPlaylistOperator.NOT_EQUALS -> abs(metric - rule.value) >= 1e-9
            SmartPlaylistOperator.IN_LAST_DAYS -> metric >= 0.0 && metric <= rule.value
        }
    }

    private fun LocalDateTime.daysSince(now: LocalDateTime): Double =
        ChronoUnit.MINUTES.between(this, now) / 1440.0

    // One-tap templates used by the creation dialog.
    fun templateAllTimeFavorites() = SmartPlaylistConfig(
        rules = listOf(SmartPlaylistRule(SmartPlaylistField.PLAYS, SmartPlaylistOperator.GREATER_THAN, 9.0)),
        sortBy = SmartPlaylistSort.MOST_PLAYED,
        limitCount = 50,
    )

    fun templateOnRepeat() = SmartPlaylistConfig(
        rules = listOf(
            SmartPlaylistRule(SmartPlaylistField.LAST_PLAYED, SmartPlaylistOperator.IN_LAST_DAYS, 30.0),
        ),
        sortBy = SmartPlaylistSort.MOST_PLAYED,
        limitCount = 30,
    )

    fun templateFreshFinds() = SmartPlaylistConfig(
        rules = listOf(
            SmartPlaylistRule(SmartPlaylistField.ADDED_ON, SmartPlaylistOperator.IN_LAST_DAYS, 30.0),
        ),
        sortBy = SmartPlaylistSort.RECENTLY_ADDED,
        limitCount = 0,
    )

    fun templateNeverSkipped() = SmartPlaylistConfig(
        rules = listOf(
            SmartPlaylistRule(SmartPlaylistField.PLAYS, SmartPlaylistOperator.GREATER_THAN, 0.0),
            SmartPlaylistRule(SmartPlaylistField.SKIPS, SmartPlaylistOperator.EQUALS, 0.0),
        ),
        sortBy = SmartPlaylistSort.MOST_PLAYED,
        limitCount = 50,
    )
}
