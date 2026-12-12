/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.db.entities

import java.time.LocalDateTime

/** Aggregated listen-history stats per song, projected from the event table. */
data class SongEventAggregate(
    val songId: String,
    val playCount: Int,
    val lastPlayed: LocalDateTime,
)
