package com.opiekacztoster.navidrome.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.opiekacztoster.navidrome.data.Album
import com.opiekacztoster.navidrome.data.CredentialsStore
import com.opiekacztoster.navidrome.data.NavidromeApi
import com.opiekacztoster.navidrome.data.ServerCredentials
import com.opiekacztoster.navidrome.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI

data class LibraryState(
    val credentials: ServerCredentials? = null,
    val albums: List<Album> = emptyList(),
    val songs: List<Song> = emptyList(),
    val searchResults: List<Song> = emptyList(),
    val selectedAlbum: Album? = null,
    val query: String = "",
    val loading: Boolean = false,
    val error: String? = null,
)

class NavidromeViewModel(application: Application) : AndroidViewModel(application) {
    private val credentialsStore = CredentialsStore(application)
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val credentials = runCatching {
                withContext(Dispatchers.IO) { credentialsStore.load() }
            }.onFailure { error ->
                _state.update {
                    it.copy(error = error.message ?: "Nie udało się odczytać zapisanych danych serwera.")
                }
            }.getOrNull()
            if (credentials != null) {
                _state.update { it.copy(credentials = credentials) }
                loadAlbums()
            }
        }
    }

    fun connect(baseUrl: String, apiKey: String) {
        val cleanedUrl = baseUrl.trim().trimEnd('/')
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isBlank()) {
            _state.update { it.copy(error = "Wpisz klucz API z Navidrome.") }
            return
        }
        val parsedUrl = runCatching { URI(cleanedUrl) }.getOrNull()
        if (
            parsedUrl == null ||
            parsedUrl.scheme?.lowercase() !in setOf("https", "http") ||
            parsedUrl.host.isNullOrBlank() ||
            parsedUrl.rawUserInfo != null ||
            parsedUrl.rawQuery != null ||
            parsedUrl.rawFragment != null ||
            parsedUrl.path.orEmpty().trimEnd('/').endsWith("/rest", ignoreCase = true)
        ) {
            _state.update { it.copy(error = "Podaj poprawny adres serwera, np. https://muzyka.example.com.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                val credentials = ServerCredentials(cleanedUrl, cleanedKey)
                withContext(Dispatchers.IO) {
                    NavidromeApi(credentials).ping()
                    credentialsStore.save(credentials)
                }
                val albums = withContext(Dispatchers.IO) {
                    NavidromeApi(credentials).newestAlbums()
                }
                _state.update {
                    it.copy(
                        credentials = credentials,
                        albums = albums,
                        songs = emptyList(),
                        selectedAlbum = null,
                        loading = false,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(loading = false, error = error.message ?: "Nie udało się połączyć z Navidrome.")
                }
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { credentialsStore.clear() } }
                .onSuccess { _state.value = LibraryState() }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Nie udało się rozłączyć.") }
                }
        }
    }

    fun loadAlbums() {
        performLibraryRequest {
            val albums = NavidromeApi(requireNotNull(_state.value.credentials)).newestAlbums()
            _state.update { it.copy(albums = albums, songs = emptyList(), selectedAlbum = null) }
        }
    }

    fun openAlbum(album: Album) {
        performLibraryRequest {
            val songs = NavidromeApi(requireNotNull(_state.value.credentials)).albumSongs(album.id)
            _state.update { it.copy(selectedAlbum = album, songs = songs) }
        }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, searchResults = emptyList(), error = null) }
        searchJob?.cancel()
        if (query.isBlank()) {
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            val credentials = _state.value.credentials ?: return@launch
            runCatching {
                withContext(Dispatchers.IO) {
                    NavidromeApi(credentials).searchSongs(query.trim())
                }
            }.onSuccess { songs ->
                _state.update {
                    if (it.query == query && it.credentials == credentials) {
                        it.copy(searchResults = songs)
                    } else {
                        it
                    }
                }
            }.onFailure { error ->
                _state.update {
                    if (it.query == query && it.credentials == credentials) {
                        it.copy(error = error.message ?: "Wyszukiwanie nie powiodło się.")
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun loadRandomSongs(onResult: (List<Song>) -> Unit) {
        val credentials = _state.value.credentials ?: run {
            onResult(emptyList())
            return
        }
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { NavidromeApi(credentials).randomSongs() }
            }.onSuccess { songs ->
                _state.update { it.copy(error = null) }
                onResult(songs)
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(error = error.message ?: "Nie udało się pobrać propozycji Smart Shuffle.")
                }
                onResult(emptyList())
            }
        }
    }

    fun coverArtUri(coverArtId: String?): Uri? {
        val credentials = _state.value.credentials ?: return null
        return NavidromeApi(credentials).coverArtUri(coverArtId)
    }

    private fun performLibraryRequest(request: suspend () -> Unit) {
        if (_state.value.credentials == null) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { withContext(Dispatchers.IO) { request() } }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Nie udało się wczytać biblioteki.",
                        )
                    }
                }
                .onSuccess { _state.update { it.copy(loading = false) } }
        }
    }
}
