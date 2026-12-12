/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muzikgroup.music.constants.HideVideoSongsKey
import com.muzikgroup.music.db.MusicDatabase
import com.muzikgroup.music.db.entities.SmartPlaylistConfig
import com.muzikgroup.music.db.entities.SmartPlaylistEntity
import com.muzikgroup.music.db.entities.SmartPlaylistEvaluator
import com.muzikgroup.music.db.entities.SongStatsSnapshot
import com.muzikgroup.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SmartPlaylistViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    private val database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val playlistId = savedStateHandle.get<String>("playlistId")!!

    val playlist = database.playlist(playlistId)
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val config = database.smartPlaylistConfig(playlistId)
        .map { it?.config() ?: SmartPlaylistConfig() }
        .stateIn(viewModelScope, SharingStarted.Lazily, SmartPlaylistConfig())

    /**
     * Live result set. Room flows re-emit on any library / listen-history /
     * skip-record change, so the playlist updates itself like Spotify mixes.
     */
    val songs = combine(
        database.smartPlaylistConfig(playlistId),
        database.songsByRowIdAsc(),
        database.songEventAggregates(),
        database.skipRecords(),
        context.dataStore.data.map { it[HideVideoSongsKey] ?: false }.distinctUntilChanged(),
    ) { configEntity, librarySongs, eventAggregates, skipRecords, hideVideoSongs ->
        val stats = SongStatsSnapshot(
            playCounts = eventAggregates.associate { it.songId to it.playCount },
            lastPlayed = eventAggregates.associate { it.songId to it.lastPlayed },
            skipCounts = skipRecords.associate { it.songId to it.skipCount },
        )
        val evaluated = SmartPlaylistEvaluator.evaluate(
            configEntity?.config() ?: SmartPlaylistConfig(),
            stats,
            librarySongs.filterNot { it.song.isEpisode },
        )
        if (hideVideoSongs) evaluated.filterNot { it.song.isVideo } else evaluated
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    /** Persists edited rules; the song list re-evaluates automatically. */
    fun updateConfig(config: SmartPlaylistConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            database.query {
                insert(SmartPlaylistEntity.of(playlistId, config))
            }
        }
    }

    /** Deletes the playlist row and its rule config, then runs [onDeleted] on main. */
    fun delete(onDeleted: () -> Unit) {
        val row = playlist.value?.playlist
        viewModelScope.launch(Dispatchers.IO) {
            row?.let { playlistRow ->
                database.query {
                    delete(playlistRow)
                }
            }
            withContext(Dispatchers.Main) { onDeleted() }
        }
    }
}
