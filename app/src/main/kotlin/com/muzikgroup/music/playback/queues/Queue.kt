/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.playback.queues

import androidx.media3.common.MediaItem
import com.muzikgroup.music.extensions.metadata
import com.muzikgroup.music.models.MediaMetadata

interface Queue {
    val preloadItem: MediaMetadata?

    suspend fun getInitialStatus(): Status

    fun hasNextPage(): Boolean

    suspend fun nextPage(): List<MediaItem>

    data class Status(
        val title: String?,
        val items: List<MediaItem>,
        val mediaItemIndex: Int,
        val position: Long = 0L,
    ) {
        fun filterExplicit(enabled: Boolean = true) =
            if (enabled) {
                copy(
                    items = items.filterExplicit(),
                )
            } else {
                this
            }

        fun filterVideoSongs(disableVideos: Boolean = false) =
            if (disableVideos) {
                copy(
                    items = items.filterVideoSongs(true),
                )
            } else {
                this
            }
    }
}

fun List<MediaItem>.filterExplicit(enabled: Boolean = true) =
    if (enabled) {
        filterNot {
            it.metadata?.explicit == true
        }
    } else {
        this
    }

fun List<MediaItem>.filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) {
        filterNot { it.metadata?.isVideoSong == true }
    } else {
        this
    }

/**
 * Keeps a persisted or filtered queue position inside the current queue.
 *
 * Queue contents can change between sessions (for example after filtering
 * explicit/video items or refreshing a remote playlist). A stale index must
 * never be allowed to reach Media3 list/subList operations.
 */
fun normalizeMediaItemIndex(index: Int, itemCount: Int): Int =
    when {
        itemCount <= 0 -> 0
        index < 0 -> 0
        index >= itemCount -> itemCount - 1
        else -> index
    }
