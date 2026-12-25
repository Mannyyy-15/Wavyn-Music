package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.echo.innertube.YouTube
import com.echo.innertube.models.AlbumItem
import com.echo.innertube.models.SongItem
import com.echo.innertube.models.YTItem
import com.echo.innertube.models.filterExplicit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.SearchHistory
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    private val database: MusicDatabase,
) : ViewModel() {
    val query = MutableStateFlow("")
    private val _viewState = MutableStateFlow(SearchSuggestionViewState())
    val viewState = _viewState.asStateFlow()

    init {
        viewModelScope.launch {
            query
                .flatMapLatest { q ->
                    if (q.isEmpty()) {
                        database.searchHistory().map { history ->
                            SearchSuggestionViewState(
                                history = history.distinctBy { it.query.lowercase() }.take(15),
                            )
                        }
                    } else {
                        // Clear stale results immediately so old tracks never flash for the new query.
                        _viewState.value = SearchSuggestionViewState(isLoading = true)
                        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                        val (suggestionResult, songSearchResult, albumSearchResult) = coroutineScope {
                            val suggestionsDeferred = async(Dispatchers.IO) {
                                YouTube.searchSuggestions(q).getOrNull()
                            }
                            val songsDeferred = async(Dispatchers.IO) {
                                YouTube.search(q, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                            }
                            val albumsDeferred = async(Dispatchers.IO) {
                                YouTube.search(q, YouTube.SearchFilter.FILTER_ALBUM).getOrNull()
                            }
                            Triple(
                                suggestionsDeferred.await(),
                                songsDeferred.await(),
                                albumsDeferred.await(),
                            )
                        }

                        val textSuggestions = suggestionResult?.queries
                            .orEmpty()
                            .distinct()
                            .take(5)

                        val songs = songSearchResult?.items
                            .orEmpty()
                            .filterIsInstance<SongItem>()
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .take(8)

                        val albums = albumSearchResult?.items
                            .orEmpty()
                            .filterIsInstance<AlbumItem>()
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit)
                            .take(3)

                        flowOf(
                            SearchSuggestionViewState(
                                suggestions = textSuggestions,
                                items = songs + albums,
                                isLoading = false,
                            )
                        )
                    }
                }
                .flowOn(Dispatchers.IO)
                .collect {
                    _viewState.value = it
                }
        }
    }

    fun deleteHistory(item: SearchHistory) {
        viewModelScope.launch(Dispatchers.IO) {
            database.query {
                delete(item)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            database.query {
                clearSearchHistory()
            }
        }
    }
}

data class SearchSuggestionViewState(
    val history: List<SearchHistory> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val items: List<YTItem> = emptyList(),
    val isLoading: Boolean = false,
)
