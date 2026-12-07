package com.opiekacztoster.navidrome.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.opiekacztoster.navidrome.data.Album
import com.opiekacztoster.navidrome.data.CredentialsStore
import com.opiekacztoster.navidrome.data.NavidromeApi
import com.opiekacztoster.navidrome.data.OfflineMusicStore
import com.opiekacztoster.navidrome.data.Playlist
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
    val playlists: List<Playlist> = emptyList(),
    val songs: List<Song> = emptyList(),
    val offlineSongs: List<Song> = emptyList(),
    val downloadingSongIds: Set<String> = emptySet(),
    val searchResults: List<Song> = emptyList(),
    val selectedAlbum: Album? = null,
    val selectedPlaylist: Playlist? = null,
    val showingPlaylists: Boolean = false,
    val offlineMode: Boolean = false,
    val query: String = "",
    val loading: Boolean = false,
    val error: String? = null,
)

class NavidromeViewModel(application: Application) : AndroidViewModel(application) {
    private val credentialsStore = CredentialsStore(application)
    private val offlineMusicStore = OfflineMusicStore(application)
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { offlineMusicStore.songs() } }
                .onSuccess { songs -> _state.update { it.copy(offlineSongs = songs) } }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Nie udało się odczytać pobranej muzyki.") }
                }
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
                        selectedPlaylist = null,
                        showingPlaylists = false,
                        offlineMode = false,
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
                .onSuccess {
                    _state.update {
                        LibraryState(
                            offlineSongs = it.offlineSongs,
                            offlineMode = it.offlineSongs.isNotEmpty(),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Nie udało się rozłączyć.") }
                }
        }
    }

    fun loadAlbums() {
        clearSearch()
        performLibraryRequest {
            val albums = NavidromeApi(requireNotNull(_state.value.credentials)).newestAlbums()
            _state.update {
                it.copy(
                    albums = albums,
                    songs = emptyList(),
                    selectedAlbum = null,
                    selectedPlaylist = null,
                    showingPlaylists = false,
                    offlineMode = false,
                )
            }
        }
    }

    fun openAlbum(album: Album) {
        performLibraryRequest {
            val songs = NavidromeApi(requireNotNull(_state.value.credentials)).albumSongs(album.id)
            _state.update {
                it.copy(
                    selectedAlbum = album,
                    selectedPlaylist = null,
                    showingPlaylists = false,
                    songs = songs,
                    offlineMode = false,
                )
            }
        }
    }

    fun loadPlaylists() {
        clearSearch()
        performLibraryRequest {
            val playlists = NavidromeApi(requireNotNull(_state.value.credentials)).playlists()
            _state.update {
                it.copy(
                    playlists = playlists,
                    songs = emptyList(),
                    selectedAlbum = null,
                    selectedPlaylist = null,
                    showingPlaylists = true,
                    offlineMode = false,
                )
            }
        }
    }

    fun openPlaylist(playlist: Playlist) {
        performLibraryRequest {
            val songs = NavidromeApi(requireNotNull(_state.value.credentials)).playlistSongs(playlist.id)
            _state.update {
                it.copy(
                    selectedPlaylist = playlist,
                    selectedAlbum = null,
                    showingPlaylists = true,
                    songs = songs,
                    offlineMode = false,
                )
            }
        }
    }

    fun backToCollection() {
        if (_state.value.selectedPlaylist != null) {
            loadPlaylists()
        } else {
            loadAlbums()
        }
    }

    fun showOffline() {
        searchJob?.cancel()
        _state.update {
            it.copy(
                offlineMode = true,
                selectedAlbum = null,
                selectedPlaylist = null,
                showingPlaylists = false,
                songs = emptyList(),
                query = "",
                searchResults = emptyList(),
                error = null,
            )
        }
    }

    fun downloadSong(song: Song) {
        downloadSongs(listOf(song))
    }

    fun downloadSongs(songs: List<Song>) {
        val credentials = _state.value.credentials
        if (credentials == null) {
            _state.update { it.copy(error = "Połącz się z serwerem, aby pobierać muzykę.") }
            return
        }
        val songsToDownload = songs.distinctBy(Song::id)
            .filterNot { song -> _state.value.offlineSongs.any { it.id == song.id } }
        if (songsToDownload.isEmpty()) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    downloadingSongIds = it.downloadingSongIds + songsToDownload.map(Song::id),
                    error = null,
                )
            }
            val api = NavidromeApi(credentials)
            val failures = mutableListOf<String>()
            for (song in songsToDownload) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        offlineMusicStore.download(song, api.downloadUri(song.id))
                    }
                }.onFailure { failures += song.title }
                val offlineSongs = runCatching {
                    withContext(Dispatchers.IO) { offlineMusicStore.songs() }
                }.getOrElse { error ->
                    _state.update {
                        it.copy(error = error.message ?: "Nie udało się odświeżyć pobranej muzyki.")
                    }
                    emptyList()
                }
                _state.update {
                    it.copy(
                        offlineSongs = offlineSongs,
                        downloadingSongIds = it.downloadingSongIds - song.id,
                    )
                }
            }
            if (failures.isNotEmpty()) {
                _state.update {
                    it.copy(error = "Nie udało się pobrać: ${failures.joinToString(", ")}.")
                }
            }
        }
    }

    fun removeDownloadedSong(song: Song) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    offlineMusicStore.remove(song.id)
                    offlineMusicStore.songs()
                }
            }.onSuccess { offlineSongs ->
                _state.update { it.copy(offlineSongs = offlineSongs, error = null) }
            }.onFailure { error ->
                _state.update {
                    it.copy(error = error.message ?: "Nie udało się usunąć pobranego utworu.")
                }
            }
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

    fun coverArtUri(coverArtId: String?): Uri? {
        val credentials = _state.value.credentials ?: return null
        return NavidromeApi(credentials).coverArtUri(coverArtId)
    }

    fun offlineSongUri(songId: String): Uri? = offlineMusicStore.songUri(songId)

    override fun onCleared() {
        offlineMusicStore.close()
        super.onCleared()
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

    private fun clearSearch() {
        searchJob?.cancel()
        searchJob = null
        _state.update { it.copy(query = "", searchResults = emptyList()) }
    }
}
