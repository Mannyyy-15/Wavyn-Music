package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.echo.innertube.YouTube
import com.echo.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.echo.innertube.YouTube.SearchFilter.Companion.FILTER_COMMUNITY_PLAYLIST
import com.echo.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import com.echo.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.echo.innertube.models.AlbumItem
import com.echo.innertube.models.SongItem
import com.echo.innertube.models.filterExplicit
import com.echo.innertube.models.filterVideoSongs
import com.echo.innertube.models.filterYoutubeShorts
import com.echo.innertube.pages.SearchSummaryPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.HideYoutubeShortsKey
import iad1tya.echo.music.models.ItemsPage
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.reportException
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
    val query = savedStateHandle.get<String>("query")!!
    var autoplay by mutableStateOf(savedStateHandle.get<Boolean>("autoplay") ?: false)
    private val initialFilterParam = savedStateHandle.get<String>("filter")

    // Default directly to FILTER_SONG so searches show full song results instead of sparse "All" mashups.
    val filter = MutableStateFlow<YouTube.SearchFilter?>(
        when (initialFilterParam) {
            "albums" -> FILTER_ALBUM
            "playlists", "featured_playlists" -> FILTER_FEATURED_PLAYLIST
            "community_playlists" -> FILTER_COMMUNITY_PLAYLIST
            else -> FILTER_SONG
        }
    )
    var summaryPage by mutableStateOf<SearchSummaryPage?>(null)
    val viewStateMap = mutableStateMapOf<String, ItemsPage?>()

    init {
        viewModelScope.launch {
            filter.collect { activeFilter ->
                val targetFilter = activeFilter ?: FILTER_SONG
                if (viewStateMap[targetFilter.value] == null) {
                    YouTube
                        .search(query, targetFilter)
                        .onSuccess { result ->
                            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                            val hideShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                            val filteredItems = result.items
                                .filter { item ->
                                    if (targetFilter == FILTER_SONG) item is SongItem
                                    else if (targetFilter == FILTER_ALBUM) item is AlbumItem
                                    else true
                                }
                                .distinctBy { it.id }
                                .filterExplicit(hideExplicit)
                                .filterVideoSongs(hideVideoSongs)
                                .filterYoutubeShorts(hideShorts)
                            viewStateMap[targetFilter.value] = ItemsPage(
                                filteredItems,
                                result.continuation,
                            )
                        }.onFailure {
                            reportException(it)
                        }
                }
            }
        }
    }

    fun loadMore() {
        val activeFilter = filter.value ?: FILTER_SONG
        val filterKey = activeFilter.value
        viewModelScope.launch {
            val viewState = viewStateMap[filterKey] ?: return@launch
            val continuation = viewState.continuation
            if (continuation != null) {
                val searchResult =
                    YouTube.searchContinuation(continuation).getOrNull() ?: return@launch
                val filteredNew = searchResult.items.filter { item ->
                    if (activeFilter == FILTER_SONG) item is SongItem
                    else if (activeFilter == FILTER_ALBUM) item is AlbumItem
                    else true
                }
                viewStateMap[filterKey] = ItemsPage(
                    (viewState.items + filteredNew).distinctBy { it.id },
                    searchResult.continuation
                )
            }
        }
    }
}
