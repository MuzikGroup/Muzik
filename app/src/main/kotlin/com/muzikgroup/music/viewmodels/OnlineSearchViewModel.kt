/**
 * Muzik Project (C) 2026
 * Licensed under GPL-3.0 | Built by Ignatius (lead developer) and the Pipo Team
 */

package com.muzikgroup.music.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muzikgroup.innertube.YouTube
import com.muzikgroup.innertube.models.filterExplicit
import com.muzikgroup.innertube.models.filterVideoSongs
import com.muzikgroup.innertube.models.filterYoutubeShorts
import com.muzikgroup.innertube.models.SongItem
import com.muzikgroup.innertube.pages.SearchSummaryPage
import com.muzikgroup.lrclib.LrcLib
import com.muzikgroup.music.constants.HideExplicitKey
import com.muzikgroup.music.constants.HideVideoSongsKey
import com.muzikgroup.music.constants.HideYoutubeShortsKey
import com.muzikgroup.music.models.ItemsPage
import com.muzikgroup.music.utils.SearchRoutes
import com.muzikgroup.music.utils.dataStore
import com.muzikgroup.music.utils.get
import com.muzikgroup.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnlineSearchViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val query = SearchRoutes.decodeQuery(savedStateHandle.get<String>("query").orEmpty())
    val filter = MutableStateFlow<YouTube.SearchFilter?>(null)
    var summaryPage by mutableStateOf<SearchSummaryPage?>(null)
    val viewStateMap = mutableStateMapOf<String, ItemsPage?>()

    companion object {
        /**
         * Custom "Lyrics" search filter rendered as a chip on the search screen.
         * It is NOT an innertube filter: the collector below intercepts it and
         * resolves the query through lrclib's lyric search instead.
         */
        val FILTER_LYRICS = YouTube.SearchFilter("muzik_filter_lyrics")
        private const val MAX_LYRICS_RESULTS = 12
    }

    private suspend fun loadSummaryPage() {
        if (summaryPage == null) {
                    YouTube
                        .searchSummary(query)
                        .onSuccess { page ->
                            val resolvedSummaries = page.summaries.map { summary ->
                                summary.copy(items = YouTube.resolveArtistIds(summary.items))
                            }
                            val resolvedPage = page.copy(summaries = resolvedSummaries)
                            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                            summaryPage =
                                resolvedPage.filterExplicit(hideExplicit)
                                  .filterVideoSongs(hideVideoSongs)
                                  .filterYoutubeShorts(hideYoutubeShorts)
                }.onFailure {
                    reportException(it)
                }
        }
    }

    init {
        viewModelScope.launch {
            filter.collect { filter ->
                if (filter == null) {
                    loadSummaryPage()
                } else if (filter == YouTube.SearchFilter.FILTER_EPISODE) {
                    // The FILTER_EPISODE API returns episodes in a format that differs from the
                    // summary search: playlistItemData is absent and the subtitle structure is
                    // different, making reliable isEpisode detection fail for many items.
                    // Reuse the "Episodes" section from the summary page instead — it is already
                    // parsed correctly by fromMusicResponsiveListItemRenderer and guaranteed to
                    // show the same results as the episodes section in the "All" filter.
                    if (viewStateMap[filter.value] == null) {
                        loadSummaryPage()
                        summaryPage?.let { page ->
                            val episodes = page.summaries
                                .firstOrNull { it.title == "Episodes" }
                                ?.items
                                .orEmpty()
                            viewStateMap[filter.value] = ItemsPage(episodes, null)
                        }
                    }
                } else if (filter == FILTER_LYRICS) {
                    // "Lyrics" filter: find the song behind a line you half-remember.
                    // lrclib matches the raw query against its lyric corpus, then each
                    // hit is mapped back to a YouTube Music song so the regular song
                    // list UI (menus, radio, queue) keeps working unchanged.
                    if (viewStateMap[filter.value] == null) {
                        val lyricHits = LrcLib.searchTracksByLyrics(query)
                            .filter { it.syncedLyrics != null || it.plainLyrics != null }
                            .take(MAX_LYRICS_RESULTS)
                        val matchedSongs = coroutineScope {
                            lyricHits.map { hit ->
                                async {
                                    YouTube
                                        .search(
                                            "${hit.trackName} ${hit.artistName}",
                                            YouTube.SearchFilter.FILTER_SONG,
                                        )
                                        .getOrNull()
                                        ?.items
                                        ?.filterIsInstance<SongItem>()
                                        ?.firstOrNull()
                                }
                            }.awaitAll()
                        }.filterNotNull()
                            .distinctBy { it.id }
                            .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                        viewStateMap[filter.value] = ItemsPage(matchedSongs, null)
                    }
                } else {
                    if (viewStateMap[filter.value] == null) {
                        YouTube
                            .search(query, filter)
                            .onSuccess { result ->
                                val resolvedItems = YouTube.resolveArtistIds(result.items)
                                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                                viewStateMap[filter.value] =
                                    ItemsPage(
                                        resolvedItems
                                            .distinctBy { it.id }
                                            .filterExplicit(hideExplicit)
                                            .filterVideoSongs(hideVideoSongs)
                                            .filterYoutubeShorts(hideYoutubeShorts),
                                        result.continuation,
                                    )
                            }.onFailure {
                                reportException(it)
                            }
                    }
                }
            }
        }
    }

    fun loadMore() {
        val currentFilter = filter.value
        val filterValue = currentFilter?.value ?: return
        viewModelScope.launch {
            val viewState = viewStateMap[filterValue] ?: return@launch
            val continuation = viewState.continuation ?: return@launch
            val searchResult =
                YouTube.searchContinuation(continuation).getOrNull() ?: return@launch
            val resolvedItems = YouTube.resolveArtistIds(searchResult.items)
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
            val newItems = resolvedItems
                .filterExplicit(hideExplicit)
                .filterVideoSongs(hideVideoSongs)
                .filterYoutubeShorts(hideYoutubeShorts)
            viewStateMap[filterValue] = ItemsPage(
                (viewState.items + newItems).distinctBy { it.id },
                searchResult.continuation
            )
        }
    }
}
