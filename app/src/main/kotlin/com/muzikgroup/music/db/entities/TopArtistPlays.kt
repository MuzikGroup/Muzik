/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.db.entities

/**
 * Lightweight aggregate row: how much an artist has been listened to in a
 * time window. Drives the on-device Daily Mix selection.
 */
data class TopArtistPlays(
    val artistId: String,
    val playCount: Int,
    val playTime: Long,
)
