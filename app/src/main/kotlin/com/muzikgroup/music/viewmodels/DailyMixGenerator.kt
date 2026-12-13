/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.viewmodels

import com.muzikgroup.music.db.MusicDatabase
import com.muzikgroup.music.db.entities.Song
import com.muzikgroup.music.extensions.filterVideoSongs
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * An on-device Daily Mix: a fixed-size, per-day-deterministic blend of the
 * listener's most-played artists. Everything is computed from the local
 * listen-history tables, so no server round-trip is involved.
 */
data class DailyMix(
    val index: Int,
    val songs: List<Song>,
) {
    /** Up to four distinct album covers for the collage-style card. */
    val artworks: List<String?>
        get() =
            songs
                .mapNotNull { it.thumbnailUrl }
                .distinct()
                .take(4)
}

/**
 * Generates up to [mixCount] Daily Mixes from the last [windowDays] of
 * listening history:
 *
 *  1. Rank artists by total play time in the window.
 *  2. Seed each mix with the seed artist's most-played songs.
 *  3. Top short pools up with the artist's in-library songs, then with
 *     songs from other top artists, so every mix stays album-diverse.
 *  4. Shuffle each mix with a seed derived from the date + artist, which
 *     keeps a mix stable for the whole day but rotates it overnight —
 *     the same behaviour Spotify's Daily Mixes are known for.
 *
 * Deterministic, offline, privacy-first: no server, no account, no AI key.
 */
object DailyMixGenerator {
    suspend fun generate(
        database: MusicDatabase,
        hideVideoSongs: Boolean,
        hideExplicit: Boolean = false,
        windowDays: Long = 90,
        mixCount: Int = 6,
        maxSongsPerMix: Int = 25,
        minSongsPerMix: Int = 10,
    ): List<DailyMix> {
        val to = LocalDateTime.now()
        val from = to.minusDays(windowDays)

        val topArtists = database.topArtistsByPlays(from, to, mixCount + 2).first()
        if (topArtists.isEmpty()) return emptyList()

        fun List<Song>.scrub() =
            filterVideoSongs(hideVideoSongs)
                .let { if (hideExplicit) it.filter { song -> !song.song.explicit } else it }

        val pools = topArtists.associate { artist ->
            artist.artistId to
                database.mostPlayedSongsByArtist(artist.artistId, from, to).first().scrub()
        }

        val today = LocalDate.now().toString()
        val mixes = mutableListOf<DailyMix>()
        val usedSongIds = mutableSetOf<String>()

        topArtists.take(mixCount).forEachIndexed { mixIndex, artist ->
            val seed = (today + artist.artistId + mixIndex).hashCode()
            val random = Random(seed)

            val own = pools[artist.artistId].orEmpty()
            val picked = mutableListOf<Song>()
            val pickedIds = mutableSetOf<String>()

            fun addAll(candidates: List<Song>, limit: Int) {
                for (song in candidates) {
                    if (picked.size >= limit) return
                    if (song.id in usedSongIds || song.id in pickedIds) continue
                    picked += song
                    pickedIds += song.id
                }
            }

            // 1. The seed artist's most-played songs first.
            addAll(own, maxSongsPerMix)

            // 2. Short pool: top up with the artist's in-library songs.
            if (picked.size < minSongsPerMix) {
                val library = database.artistSongsInLibrary(artist.artistId, limit = 100).first().scrub()
                addAll(library.shuffled(random), maxSongsPerMix)
            }

            // 3. Still short: borrow from other top artists' pools.
            if (picked.size < minSongsPerMix) {
                val borrowed =
                    topArtists
                        .filter { it.artistId != artist.artistId }
                        .flatMap { pools[it.artistId].orEmpty() }
                addAll(borrowed.shuffled(random), maxSongsPerMix)
            }

            if (picked.size >= minSongsPerMix) {
                usedSongIds += pickedIds
                mixes += DailyMix(index = mixIndex + 1, songs = picked.shuffled(random))
            }
        }

        return mixes
    }
}
