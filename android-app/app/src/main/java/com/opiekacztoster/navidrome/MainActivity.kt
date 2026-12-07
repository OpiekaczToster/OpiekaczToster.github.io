package com.opiekacztoster.navidrome

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import com.opiekacztoster.navidrome.data.Album
import com.opiekacztoster.navidrome.data.NavidromeApi
import com.opiekacztoster.navidrome.data.Playlist
import com.opiekacztoster.navidrome.data.Song
import com.opiekacztoster.navidrome.playback.PlaybackPreferences
import com.opiekacztoster.navidrome.playback.MusicPlaybackService
import com.opiekacztoster.navidrome.ui.LibraryState
import com.opiekacztoster.navidrome.ui.NavidromeViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener(
                { controller = runCatching { future.get() }.getOrNull() },
                ContextCompat.getMainExecutor(this),
            )
        }
        setContent {
            val model: NavidromeViewModel = viewModel()
            val state by model.state.collectAsState()
            NavidromeApp(
                state = state,
                controller = controller,
                onConnect = model::connect,
                onDisconnect = model::disconnect,
                onOpenAlbum = model::openAlbum,
                onBack = model::backToCollection,
                onLoadAlbums = model::loadAlbums,
                onLoadPlaylists = model::loadPlaylists,
                onOpenPlaylist = model::openPlaylist,
                onShowOffline = model::showOffline,
                onSearch = model::setQuery,
                onDownloadSongs = model::downloadSongs,
                onDownloadSong = model::downloadSong,
                onRemoveDownloadedSong = model::removeDownloadedSong,
                coverArtUri = model::coverArtUri,
                offlineSongUri = model::offlineSongUri,
            )
        }
    }

    override fun onDestroy() {
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun NavidromeApp(
    state: LibraryState,
    controller: MediaController?,
    onConnect: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onBack: () -> Unit,
    onLoadAlbums: () -> Unit,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onShowOffline: () -> Unit,
    onSearch: (String) -> Unit,
    onDownloadSongs: (List<Song>) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownloadedSong: (Song) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    offlineSongUri: (String) -> android.net.Uri?,
) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF1ED760),
            secondary = Color(0xFFB3B3B3),
            background = Color(0xFF101010),
            surface = Color(0xFF191919),
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (state.credentials == null && state.offlineSongs.isEmpty()) {
                ConnectScreen(state.loading, state.error, onConnect)
            } else {
                LibraryScreen(
                    state = state,
                    controller = controller,
                    onDisconnect = onDisconnect,
                    onOpenAlbum = onOpenAlbum,
                    onBack = onBack,
                    onLoadAlbums = onLoadAlbums,
                    onLoadPlaylists = onLoadPlaylists,
                    onOpenPlaylist = onOpenPlaylist,
                    onShowOffline = onShowOffline,
                    onSearch = onSearch,
                    onDownloadSongs = onDownloadSongs,
                    onDownloadSong = onDownloadSong,
                    onRemoveDownloadedSong = onRemoveDownloadedSong,
                    coverArtUri = coverArtUri,
                    offlineSongUri = offlineSongUri,
                )
            }
        }
    }
}

@Composable
private fun ConnectScreen(
    loading: Boolean,
    error: String?,
    onConnect: (String, String) -> Unit,
) {
    var server by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Opiekacz Player", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Twoja muzyka. Twój serwer. Twoje zasady.", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = server,
            onValueChange = { server = it },
            label = { Text("Adres Navidrome") },
            placeholder = { Text("https://muzyka.example.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Klucz API") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        if (server.trim().startsWith("http://", ignoreCase = true)) {
            Text(
                "Połączenie HTTP nie szyfruje klucza API. Użyj HTTPS poza zaufaną siecią.",
                color = Color(0xFFFFC857),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = { onConnect(server, apiKey) },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Połącz z Navidrome")
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    state: LibraryState,
    controller: MediaController?,
    onDisconnect: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onBack: () -> Unit,
    onLoadAlbums: () -> Unit,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onShowOffline: () -> Unit,
    onSearch: (String) -> Unit,
    onDownloadSongs: (List<Song>) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownloadedSong: (Song) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    offlineSongUri: (String) -> android.net.Uri?,
) {
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var adaptiveTransitions by remember {
        mutableStateOf(PlaybackPreferences.adaptiveTransitionsEnabled(context))
    }
    var transitionScale by remember {
        mutableStateOf(PlaybackPreferences.transitionScale(context))
    }
    var currentItem by remember(controller) { mutableStateOf(controller?.currentMediaItem) }
    var isPlaying by remember(controller) { mutableStateOf(controller?.isPlaying == true) }
    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentItem = mediaItem
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                currentItem?.let {
                    MiniPlayer(
                        item = it,
                        isPlaying = isPlaying,
                        controller = controller,
                        coverArt = it.mediaMetadata.artworkUri,
                    )
                }
                NavigationBar(containerColor = Color(0xFF101010)) {
                    NavigationBarItem(
                        selected = !showSettings,
                        onClick = { showSettings = false },
                        icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                        label = { Text("Biblioteka") },
                    )
                    NavigationBarItem(
                        selected = showSettings,
                        onClick = { showSettings = true },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Ustawienia") },
                    )
                }
            }
        },
    ) { padding ->
        if (showSettings) {
            SettingsContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                serverUrl = state.credentials?.baseUrl.orEmpty(),
                adaptiveTransitions = adaptiveTransitions,
                transitionScale = transitionScale,
                onAdaptiveTransitionsChange = {
                    adaptiveTransitions = it
                    PlaybackPreferences.setAdaptiveTransitionsEnabled(context, it)
                },
                onTransitionScaleChange = {
                    transitionScale = it
                    PlaybackPreferences.setTransitionScale(context, it)
                },
                onDisconnect = onDisconnect,
            )
        } else {
            LibraryContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = state,
                controller = controller,
                onOpenAlbum = onOpenAlbum,
                onBack = onBack,
                onLoadAlbums = onLoadAlbums,
                onLoadPlaylists = onLoadPlaylists,
                onOpenPlaylist = onOpenPlaylist,
                onShowOffline = onShowOffline,
                onSearch = onSearch,
                onDownloadSongs = onDownloadSongs,
                onDownloadSong = onDownloadSong,
                onRemoveDownloadedSong = onRemoveDownloadedSong,
                coverArtUri = coverArtUri,
                offlineSongUri = offlineSongUri,
            )
        }
    }
}

@Composable
private fun LibraryContent(
    modifier: Modifier,
    state: LibraryState,
    controller: MediaController?,
    onOpenAlbum: (Album) -> Unit,
    onBack: () -> Unit,
    onLoadAlbums: () -> Unit,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onShowOffline: () -> Unit,
    onSearch: (String) -> Unit,
    onDownloadSongs: (List<Song>) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownloadedSong: (Song) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    offlineSongUri: (String) -> android.net.Uri?,
) {
    val isSearching = state.query.isNotBlank() && !state.offlineMode
    val api = state.credentials?.let(::NavidromeApi)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Opiekacz Player", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    state.credentials?.baseUrl ?: "Pobrana muzyka dostępna offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onLoadAlbums, enabled = state.credentials != null) { Text("Albumy") }
            TextButton(onClick = onLoadPlaylists, enabled = state.credentials != null) { Text("Playlisty") }
            TextButton(onClick = onShowOffline) { Text("Offline / Pobrane") }
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = onSearch,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            enabled = state.credentials != null && !state.offlineMode,
            placeholder = { Text("Szukaj utworów") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
        )
        Spacer(Modifier.height(12.dp))
        if (state.offlineMode) {
            Text(
                "Offline / Pobrane",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        } else if (state.selectedAlbum != null && !isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onBack).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                Spacer(Modifier.width(8.dp))
                Text("Wróć do albumów", fontWeight = FontWeight.Medium)
            }
            AlbumHeader(state.selectedAlbum, coverArtUri(state.selectedAlbum.coverArtId))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        state.songs.firstOrNull()?.let { first ->
                            playSongs(controller, api, state.songs, first, offlineSongUri)
                        }
                    },
                    enabled = state.songs.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Odtwórz")
                }
                TextButton(
                    onClick = { onDownloadSongs(state.songs) },
                    enabled = state.songs.isNotEmpty() && state.credentials != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pobierz album")
                }
            }
        } else if (state.selectedPlaylist != null && !isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onBack).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                Spacer(Modifier.width(8.dp))
                Text("Wróć do playlist", fontWeight = FontWeight.Medium)
            }
            Text(
                state.selectedPlaylist.name,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        state.songs.firstOrNull()?.let { first ->
                            playSongs(controller, api, state.songs, first, offlineSongUri)
                        }
                    },
                    enabled = state.songs.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Odtwórz")
                }
                TextButton(
                    onClick = { onDownloadSongs(state.songs) },
                    enabled = state.songs.isNotEmpty() && state.credentials != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pobierz playlistę")
                }
            }
        } else {
            Text(
                when {
                    isSearching -> "Wyniki wyszukiwania"
                    state.showingPlaylists -> "Twoje playlisty"
                    else -> "Ostatnio dodane"
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        }
        if (state.loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(20.dp))
        }
        val songs = when {
            state.offlineMode -> state.offlineSongs
            isSearching -> state.searchResults
            else -> state.songs
        }
        if (songs.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(songs, key = { it.id }) { song ->
                    val downloaded = state.offlineSongs.any { it.id == song.id }
                    SongRow(
                        song = song,
                        coverArt = coverArtUri(song.coverArtId),
                        downloaded = downloaded,
                        downloading = song.id in state.downloadingSongIds,
                        onClick = { playSongs(controller, api, songs, song, offlineSongUri) },
                        onDownload = {
                            if (downloaded) onRemoveDownloadedSong(song) else onDownloadSong(song)
                        },
                    )
                }
            }
        } else if (state.offlineMode) {
            if (!state.loading) {
                Text(
                    "Nie ma jeszcze pobranych utworów.",
                    modifier = Modifier.padding(20.dp).weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        } else if (state.selectedAlbum == null && state.selectedPlaylist == null && !isSearching) {
            if (state.showingPlaylists) {
                if (state.playlists.isEmpty() && !state.loading) {
                    Text(
                        "Nie masz jeszcze żadnych playlist.",
                        modifier = Modifier.padding(20.dp).weight(1f),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(state.playlists, key = { it.id }) { playlist ->
                            PlaylistRow(playlist) { onOpenPlaylist(playlist) }
                        }
                    }
                }
            } else if (state.albums.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.albums, key = { it.id }) { album ->
                        AlbumTile(album, coverArtUri(album.coverArtId)) { onOpenAlbum(album) }
                    }
                }
            } else if (!state.loading && state.credentials != null) {
                Text(
                    "Biblioteka nie zawiera albumów.",
                    modifier = Modifier.padding(20.dp).weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        } else if (!state.loading) {
            Text(
                if (isSearching) "Nic tu nie znaleziono." else "Ta kolekcja nie zawiera utworów.",
                modifier = Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun SettingsContent(
    modifier: Modifier,
    serverUrl: String,
    adaptiveTransitions: Boolean,
    transitionScale: Float,
    onAdaptiveTransitionsChange: (Boolean) -> Unit,
    onTransitionScaleChange: (Float) -> Unit,
    onDisconnect: () -> Unit,
) {
    var sliderScale by remember(transitionScale) { mutableStateOf(transitionScale) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Ustawienia", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Dostosuj sposób, w jaki Opiekacz Player miesza Twoją muzykę.", color = MaterialTheme.colorScheme.secondary)
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Inteligentne przejścia", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Dopasuj nakładanie do tempa utworów",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Switch(
                        checked = adaptiveTransitions,
                        onCheckedChange = onAdaptiveTransitionsChange,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Długość przejścia · ${String.format(Locale.getDefault(), "%.1f×", sliderScale)}", fontWeight = FontWeight.Medium)
                Slider(
                    value = sliderScale,
                    onValueChange = { sliderScale = it },
                    valueRange = 0.5f..1.5f,
                    steps = 9,
                    enabled = adaptiveTransitions,
                    onValueChangeFinished = { onTransitionScaleChange(sliderScale) },
                )
                Text(
                    "Mnożnik skaluje długość dobraną z BPM. Przy braku BPM używany jest domyślny czas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Połączony serwer", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(serverUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onDisconnect) { Text("Zmień serwer") }
            }
        }
    }
}

@Composable
private fun AlbumTile(album: Album, coverArt: android.net.Uri?, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Artwork(coverArt, album.name, Modifier.fillMaxWidth().height(150.dp))
        Spacer(Modifier.height(10.dp))
        Text(album.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(3.dp))
        Text(
            album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumHeader(album: Album, coverArt: android.net.Uri?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(coverArt, album.name, Modifier.size(76.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(album.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(album.artist, color = MaterialTheme.colorScheme.secondary)
            album.year?.let { Text(it.toString(), style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    coverArt: android.net.Uri?,
    downloaded: Boolean,
    downloading: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(coverArt, song.title, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(
                    listOf(song.artist, song.album).filter(String::isNotBlank).joinToString(" · "),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (downloading) {
            CircularProgressIndicator(modifier = Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
        } else {
            IconButton(onClick = onDownload) {
                Icon(
                    if (downloaded) Icons.Default.Delete else Icons.Default.Download,
                    contentDescription = if (downloaded) "Usuń pobrany utwór" else "Pobierz utwór",
                    tint = if (downloaded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(playlist: Playlist, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(playlist.name, fontWeight = FontWeight.Medium)
            playlist.songCount?.let {
                Text("$it utworów", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun Artwork(uri: android.net.Uri?, title: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = uri,
        contentDescription = "Okładka: $title",
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF282828)),
    )
}

@Composable
private fun MiniPlayer(
    item: MediaItem,
    isPlaying: Boolean,
    controller: MediaController?,
    coverArt: android.net.Uri?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF282828)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(coverArt, item.mediaMetadata.title?.toString().orEmpty(), Modifier.size(42.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge)
            Text(item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
        IconButton(onClick = { controller?.seekToPreviousMediaItem() }) {
            Icon(Icons.Default.SkipPrevious, contentDescription = "Poprzedni utwór")
        }
        IconButton(onClick = { if (isPlaying) controller?.pause() else controller?.play() }) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pauza" else "Odtwórz",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = { controller?.seekToNextMediaItem() }) {
            Icon(Icons.Default.SkipNext, contentDescription = "Następny utwór")
        }
    }
}

private fun playSongs(
    controller: MediaController?,
    api: NavidromeApi?,
    songs: List<Song>,
    selected: Song,
    offlineSongUri: (String) -> android.net.Uri?,
) {
    if (controller == null) return
    val items = songs.mapNotNull { song ->
        val uri = offlineSongUri(song.id) ?: api?.streamUri(song.id) ?: return@mapNotNull null
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(api?.coverArtUri(song.coverArtId))
            .setExtras(Bundle().apply { song.bpm?.let { putInt(EXTRA_BPM, it) } })
            .build()
        MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
    if (items.isEmpty()) return
    val startIndex = items.indexOfFirst { it.mediaId == selected.id }.coerceAtLeast(0)
    controller.setMediaItems(items, startIndex, 0L)
    controller.prepare()
    controller.play()
}

private const val EXTRA_BPM = "com.opiekacztoster.navidrome.BPM"
