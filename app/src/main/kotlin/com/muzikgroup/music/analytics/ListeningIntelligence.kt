package com.muzikgroup.music.analytics

import kotlin.math.roundToInt

data class ListeningSample(
    val songId: String,
    val artistId: String,
    val artistName: String,
    val albumId: String?,
    val albumName: String?,
    val playedAtEpochMs: Long,
    val playTimeMs: Long,
    val durationMs: Long,
    val completed: Boolean,
)

data class ListeningInsight(
    val id: String,
    val name: String,
    val plays: Int,
    val minutes: Int,
    val completionRate: Int,
    val uniqueSongs: Int,
    val lastPlayedAtEpochMs: Long,
)

object ListeningIntelligence {
    fun artists(samples: Iterable<ListeningSample>): List<ListeningInsight> =
        aggregate(samples) { it.artistId to it.artistName }

    fun albums(samples: Iterable<ListeningSample>): List<ListeningInsight> =
        aggregate(samples.filter { it.albumId != null && it.albumName != null }) { it.albumId!! to it.albumName!! }

    private fun aggregate(
        samples: Iterable<ListeningSample>,
        key: (ListeningSample) -> Pair<String, String>,
    ): List<ListeningInsight> = samples.groupBy(key).map { (key, group) ->
        val completed = group.count { it.completed }
        val validDurations = group.count { it.durationMs > 0 }
        ListeningInsight(
            id = key.first,
            name = key.second,
            plays = group.size,
            minutes = (group.sumOf { it.playTimeMs.coerceAtLeast(0L) } / 60_000L).toInt(),
            completionRate = if (validDurations == 0) 0 else (completed * 100f / validDurations).roundToInt(),
            uniqueSongs = group.map { it.songId }.toSet().size,
            lastPlayedAtEpochMs = group.maxOf { it.playedAtEpochMs },
        )
    }.sortedWith(compareByDescending<ListeningInsight> { it.minutes }.thenByDescending { it.plays }.thenBy { it.name })
}
