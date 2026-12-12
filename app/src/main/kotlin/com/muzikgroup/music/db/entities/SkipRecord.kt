/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

/**
 * Aggregated skip counter per song. A skip is recorded when the user manually
 * seeks to the next/previous item after 3+ seconds but before the song
 * qualifies as a full listen (HistoryDuration threshold).
 */
@Immutable
@Entity(tableName = "skip_record")
data class SkipRecord(
    @PrimaryKey val songId: String,
    val skipCount: Int,
    val lastSkipAt: LocalDateTime,
)
