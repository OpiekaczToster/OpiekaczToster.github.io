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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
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
import com.opiekacztoster.navidrome.playback.ShuffleQueuePlanner
import com.opiekacztoster.navidrome.playback.SmartShufflePlanner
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
                onBack = model::loadAlbums,
                onSearch = model::setQuery,
                onLoadRandomSongs = model::loadRandomSongs,
                onLoadPlaylists = model::loadPlaylists,
                onOpenPlaylist = model::openPlaylist,
                onCreatePlaylist = model::createPlaylist,
                onUpdatePlaylist = model::updatePlaylist,
                onDeletePlaylist = model::deletePlaylist,
                coverArtUri = model::coverArtUri,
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
    onSearch: (String) -> Unit,
    onLoadRandomSongs: ((List<Song>) -> Unit) -> Unit,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onUpdatePlaylist: (String, String, String, List<Song>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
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
            if (state.credentials == null) {
                ConnectScreen(state.loading, state.error, onConnect)
            } else {
                LibraryScreen(
                    state = state,
                    controller = controller,
                    onDisconnect = onDisconnect,
                    onOpenAlbum = onOpenAlbum,
                    onBack = onBack,
                    onSearch = onSearch,
                    onLoadRandomSongs = onLoadRandomSongs,
                    onLoadPlaylists = onLoadPlaylists,
                    onOpenPlaylist = onOpenPlaylist,
                    onCreatePlaylist = onCreatePlaylist,
                    onUpdatePlaylist = onUpdatePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    coverArtUri = coverArtUri,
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
    onSearch: (String) -> Unit,
    onLoadRandomSongs: ((List<Song>) -> Unit) -> Unit,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onUpdatePlaylist: (String, String, String, List<Song>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(MainTab.LIBRARY) }
    var adaptiveTransitions by remember {
        mutableStateOf(PlaybackPreferences.adaptiveTransitionsEnabled(context))
    }
    var transitionScale by remember {
        mutableStateOf(PlaybackPreferences.transitionScale(context))
    }
    var smartShuffleRecommendations by remember {
        mutableStateOf(PlaybackPreferences.smartShuffleRecommendationsEnabled(context))
    }
    var shuffleMode by remember(controller) { mutableStateOf(ShuffleMode.OFF) }
    var queuedSongs by remember(controller) { mutableStateOf(emptyList<Song>()) }
    var recommendationSongs by remember(controller) { mutableStateOf(emptyList<Song>()) }
    var playedSongIds by remember(controller) { mutableStateOf(emptySet<String>()) }
    var currentItem by remember(controller) { mutableStateOf(controller?.currentMediaItem) }
    var isPlaying by remember(controller) { mutableStateOf(controller?.isPlaying == true) }

    fun applyShuffleMode(mode: ShuffleMode, recommendations: List<Song> = recommendationSongs) {
        val player = controller ?: return
        val currentId = player.currentMediaItem?.mediaId ?: return
        val currentSong = (queuedSongs + recommendationSongs).firstOrNull { it.id == currentId } ?: return
        val remainingBaseSongs = queuedSongs.filter {
            it.id != currentId && it.id !in playedSongIds
        }
        val baseQueue = (listOf(currentSong) + remainingBaseSongs).distinctBy(Song::id)
        val extraSongs = if (mode == ShuffleMode.SMART && smartShuffleRecommendations) {
            recommendations.filter { it.id != currentId && it.id !in playedSongIds }
        } else {
            emptyList()
        }
        val orderedSongs = when (mode) {
            ShuffleMode.OFF -> baseQueue
            ShuffleMode.SHUFFLE -> ShuffleQueuePlanner.order(baseQueue, currentId)
            ShuffleMode.SMART -> SmartShufflePlanner.order(baseQueue + extraSongs, currentId)
        }
        val api = state.credentials?.let(::NavidromeApi) ?: return
        val items = orderedSongs.map { song -> song.toMediaItem(api) }
        val shouldResume = player.playWhenReady
        val position = player.currentPosition
        player.setMediaItems(items, 0, position)
        player.shuffleModeEnabled = false
        player.prepare()
        if (shouldResume) player.play() else player.pause()
        queuedSongs = baseQueue
        recommendationSongs = recommendations
        shuffleMode = mode
    }

    fun requestShuffleMode(mode: ShuffleMode) {
        if (
            mode == ShuffleMode.SMART &&
            smartShuffleRecommendations &&
            recommendationSongs.isEmpty()
        ) {
            val currentId = controller?.currentMediaItem?.mediaId ?: return
            onLoadRandomSongs { songs ->
                if (controller?.currentMediaItem?.mediaId == currentId) {
                    applyShuffleMode(mode, songs)
                }
            }
        } else {
            applyShuffleMode(mode)
        }
    }

    fun setSmartShuffleRecommendations(enabled: Boolean) {
        smartShuffleRecommendations = enabled
        PlaybackPreferences.setSmartShuffleRecommendationsEnabled(context, enabled)
        if (shuffleMode != ShuffleMode.SMART) return
        if (enabled && recommendationSongs.isEmpty()) {
            val currentId = controller?.currentMediaItem?.mediaId ?: return
            onLoadRandomSongs { songs ->
                if (controller?.currentMediaItem?.mediaId == currentId) {
                    applyShuffleMode(ShuffleMode.SMART, songs)
                }
            }
        } else {
            applyShuffleMode(
                ShuffleMode.SMART,
                if (enabled) recommendationSongs else emptyList(),
            )
        }
    }

    fun cycleShuffleMode() {
        val nextMode = when (shuffleMode) {
            ShuffleMode.OFF -> ShuffleMode.SHUFFLE
            ShuffleMode.SHUFFLE -> ShuffleMode.SMART
            ShuffleMode.SMART -> ShuffleMode.OFF
        }
        requestShuffleMode(nextMode)
    }

    fun startPlayback(songs: List<Song>, selected: Song) {
        val api = state.credentials?.let(::NavidromeApi) ?: return
        playSongs(controller, api, songs, selected) { queue ->
            queuedSongs = queue
            recommendationSongs = emptyList()
            playedSongIds = emptySet()
            shuffleMode = ShuffleMode.OFF
            currentItem = queue.firstOrNull()?.toMediaItem(api)
        }
    }

    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val previousId = currentItem?.mediaId
                if (previousId != null && previousId != mediaItem?.mediaId) {
                    playedSongIds = playedSongIds + previousId
                }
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
                        shuffleMode = shuffleMode,
                        onShuffleClick = ::cycleShuffleMode,
                    )
                }
                NavigationBar(containerColor = Color(0xFF101010)) {
                    NavigationBarItem(
                        selected = selectedTab == MainTab.LIBRARY,
                        onClick = { selectedTab = MainTab.LIBRARY },
                        icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                        label = { Text("Biblioteka") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == MainTab.PLAYLISTS,
                        onClick = {
                            selectedTab = MainTab.PLAYLISTS
                            onLoadPlaylists()
                        },
                        icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        label = { Text("Playlisty") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == MainTab.SETTINGS,
                        onClick = { selectedTab = MainTab.SETTINGS },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Ustawienia") },
                    )
                }
            }
        },
    ) { padding ->
        when (selectedTab) {
            MainTab.SETTINGS -> SettingsContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                serverUrl = state.credentials?.baseUrl.orEmpty(),
                error = state.error,
                adaptiveTransitions = adaptiveTransitions,
                transitionScale = transitionScale,
                smartShuffleRecommendations = smartShuffleRecommendations,
                onAdaptiveTransitionsChange = {
                    adaptiveTransitions = it
                    PlaybackPreferences.setAdaptiveTransitionsEnabled(context, it)
                },
                onTransitionScaleChange = {
                    transitionScale = it
                    PlaybackPreferences.setTransitionScale(context, it)
                },
                onSmartShuffleRecommendationsChange = ::setSmartShuffleRecommendations,
                onDisconnect = onDisconnect,
            )
            MainTab.PLAYLISTS -> PlaylistContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = state,
                onLoadPlaylists = onLoadPlaylists,
                onOpenPlaylist = onOpenPlaylist,
                onCreatePlaylist = onCreatePlaylist,
                onUpdatePlaylist = onUpdatePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onSearch = onSearch,
                coverArtUri = coverArtUri,
                onStartPlayback = ::startPlayback,
            )
            MainTab.LIBRARY -> LibraryContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = state,
                onOpenAlbum = onOpenAlbum,
                onBack = onBack,
                onSearch = onSearch,
                coverArtUri = coverArtUri,
                onStartPlayback = ::startPlayback,
            )
        }
    }
}

@Composable
private fun LibraryContent(
    modifier: Modifier,
    state: LibraryState,
    onOpenAlbum: (Album) -> Unit,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    onStartPlayback: (List<Song>, Song) -> Unit,
) {
    val isSearching = state.query.isNotBlank()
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
                    state.credentials?.baseUrl.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = onSearch,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Szukaj utworów") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
        )
        Spacer(Modifier.height(12.dp))
        if (state.selectedAlbum != null && !isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onBack).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                Spacer(Modifier.width(8.dp))
                Text("Wróć do albumów", fontWeight = FontWeight.Medium)
            }
            AlbumHeader(state.selectedAlbum, coverArtUri(state.selectedAlbum.coverArtId))
            Button(
                onClick = {
                    state.songs.firstOrNull()?.let { first -> onStartPlayback(state.songs, first) }
                },
                enabled = state.songs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Odtwórz album")
            }
        } else {
            Text(
                if (isSearching) "Wyniki wyszukiwania" else "Ostatnio dodane",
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
        val songs = if (isSearching) state.searchResults else state.songs
        if (songs.isNotEmpty()) {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(songs, key = { it.id }) { song ->
                    SongRow(song, coverArtUri(song.coverArtId)) {
                        onStartPlayback(songs, song)
                    }
                }
            }
        } else if (state.selectedAlbum == null && !isSearching) {
            if (state.albums.isNotEmpty()) {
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
            } else if (!state.loading) {
                Text(
                    "Biblioteka nie zawiera albumów.",
                    modifier = Modifier.padding(20.dp).weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        } else if (!state.loading) {
            Text(
                if (isSearching) "Nic tu nie znaleziono." else "Ten album nie zawiera utworów.",
                modifier = Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun PlaylistContent(
    modifier: Modifier,
    state: LibraryState,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onUpdatePlaylist: (String, String, String, List<Song>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onSearch: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    onStartPlayback: (List<Song>, Song) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val selectedPlaylist = state.selectedPlaylist

    if (selectedPlaylist != null) {
        PlaylistDetailContent(
            modifier = modifier,
            state = state,
            playlist = selectedPlaylist,
            onBack = onLoadPlaylists,
            onUpdatePlaylist = onUpdatePlaylist,
            onDeletePlaylist = onDeletePlaylist,
            onSearch = onSearch,
            coverArtUri = coverArtUri,
            onStartPlayback = onStartPlayback,
        )
    } else {
        Column(modifier = modifier) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Playlisty",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = {
                        newPlaylistName = ""
                        showCreateDialog = true
                    },
                ) {
                    Text("Nowa playlista")
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (state.loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(20.dp))
            } else if (state.playlists.isEmpty()) {
                Text(
                    "Nie masz jeszcze żadnych playlist.",
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.playlists, key = Playlist::id) { playlist ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPlaylist(playlist.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(playlist.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${playlist.songCount ?: 0} utworów",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                playlist.comment?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showCreateDialog) {
            AlertDialog(
                onDismissRequest = { showCreateDialog = false },
                title = { Text("Nowa playlista") },
                text = {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        label = { Text("Nazwa") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = newPlaylistName.isNotBlank() && !state.loading,
                        onClick = {
                            onCreatePlaylist(newPlaylistName)
                            showCreateDialog = false
                        },
                    ) {
                        Text("Utwórz")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateDialog = false }) { Text("Anuluj") }
                },
            )
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    modifier: Modifier,
    state: LibraryState,
    playlist: Playlist,
    onBack: () -> Unit,
    onUpdatePlaylist: (String, String, String, List<Song>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onSearch: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    onStartPlayback: (List<Song>, Song) -> Unit,
) {
    var editing by remember(playlist.id) { mutableStateOf(false) }
    var editedName by remember(playlist.id, playlist.name) { mutableStateOf(playlist.name) }
    var editedComment by remember(playlist.id, playlist.comment) { mutableStateOf(playlist.comment.orEmpty()) }
    var editedSongs by remember(playlist.id, playlist.songs) { mutableStateOf(playlist.songs) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.padding(horizontal = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("‹ Playlisty") }
            Text(
                playlist.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (editing) {
            OutlinedTextField(
                value = editedName,
                onValueChange = { editedName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nazwa playlisty") },
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = editedComment,
                onValueChange = { editedComment = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Opis (opcjonalnie)") },
                singleLine = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        editedName = playlist.name
                        editedComment = playlist.comment.orEmpty()
                        editedSongs = playlist.songs
                        editing = false
                    },
                ) {
                    Text("Anuluj")
                }
                Button(
                    enabled = editedName.isNotBlank() && !state.loading,
                    onClick = {
                        onUpdatePlaylist(playlist.id, editedName, editedComment, editedSongs)
                        editing = false
                    },
                ) {
                    Text("Zapisz")
                }
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onSearch,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Szukaj utworów do dodania") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    enabled = playlist.songs.isNotEmpty(),
                    onClick = {
                        playlist.songs.firstOrNull()?.let { onStartPlayback(playlist.songs, it) }
                    },
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("Odtwórz")
                }
                TextButton(onClick = { editing = true }) { Text("Edytuj") }
                TextButton(onClick = { showDeleteDialog = true }) { Text("Usuń") }
            }
            playlist.comment?.takeIf(String::isNotBlank)?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
        Text(
            if (editing) "Utwory (${editedSongs.size})" else "Utwory (${playlist.songs.size})",
            modifier = Modifier.padding(vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            val displayedSongs = if (editing) editedSongs else playlist.songs
            itemsIndexed(displayedSongs, key = { index, song -> "$index:${song.id}" }) { index, song ->
                if (editing) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(song.artist, song.album).filter(String::isNotBlank).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        TextButton(
                            onClick = {
                                editedSongs = editedSongs.toMutableList().also { it.removeAt(index) }
                            },
                        ) {
                            Text("Usuń")
                        }
                    }
                } else {
                    SongRow(song, coverArtUri(song.coverArtId)) {
                        onStartPlayback(playlist.songs, song)
                    }
                }
            }
            if (editing && state.searchResults.isNotEmpty()) {
                item {
                    Text(
                        "Wyniki wyszukiwania",
                        modifier = Modifier.padding(vertical = 10.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                items(
                    state.searchResults.filterNot { result -> editedSongs.any { it.id == result.id } },
                    key = Song::id,
                ) { song ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(song.artist, song.album).filter(String::isNotBlank).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        TextButton(onClick = { editedSongs = editedSongs + song }) { Text("Dodaj") }
                    }
                }
            }
        }
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Usunąć playlistę?") },
            text = { Text("„${playlist.name}” zostanie trwale usunięta.") },
            confirmButton = {
                TextButton(
                    enabled = !state.loading,
                    onClick = {
                        showDeleteDialog = false
                        onDeletePlaylist(playlist.id)
                    },
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Anuluj") }
            },
        )
    }
}

@Composable
private fun SettingsContent(
    modifier: Modifier,
    serverUrl: String,
    error: String?,
    adaptiveTransitions: Boolean,
    transitionScale: Float,
    smartShuffleRecommendations: Boolean,
    onAdaptiveTransitionsChange: (Boolean) -> Unit,
    onTransitionScaleChange: (Float) -> Unit,
    onSmartShuffleRecommendationsChange: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
) {
    var sliderScale by remember(transitionScale) { mutableStateOf(transitionScale) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Ustawienia", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Dostosuj sposób, w jaki Opiekacz Player miesza Twoją muzykę.", color = MaterialTheme.colorScheme.secondary)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dodawaj propozycje", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Smart Shuffle dołączy do 20 losowych utworów z biblioteki Navidrome",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Switch(
                        checked = smartShuffleRecommendations,
                        onCheckedChange = onSmartShuffleRecommendationsChange,
                    )
                }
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
private fun SongRow(song: Song, coverArt: android.net.Uri?, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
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
    shuffleMode: ShuffleMode,
    onShuffleClick: () -> Unit,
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
        IconButton(onClick = onShuffleClick) {
            Icon(
                imageVector = if (shuffleMode == ShuffleMode.SMART) {
                    Icons.Default.AutoAwesome
                } else {
                    Icons.Default.Shuffle
                },
                contentDescription = when (shuffleMode) {
                    ShuffleMode.OFF -> "Włącz odtwarzanie losowe"
                    ShuffleMode.SHUFFLE -> "Włącz inteligentne odtwarzanie losowe"
                    ShuffleMode.SMART -> "Wyłącz odtwarzanie losowe"
                },
                tint = if (shuffleMode == ShuffleMode.OFF) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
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
    api: NavidromeApi,
    songs: List<Song>,
    selected: Song,
    onQueueStarted: (List<Song>) -> Unit,
) {
    if (controller == null) return
    val startIndex = songs.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
    val queue = songs.drop(startIndex).distinctBy(Song::id)
    onQueueStarted(queue)
    val items = queue.map { it.toMediaItem(api) }
    controller.shuffleModeEnabled = false
    controller.setMediaItems(items, 0, 0L)
    controller.prepare()
    controller.play()
}

private fun Song.toMediaItem(api: NavidromeApi): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(api.coverArtUri(coverArtId))
        .setExtras(Bundle().apply { bpm?.let { putInt(EXTRA_BPM, it) } })
        .build()
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(api.streamUri(id))
        .setMediaMetadata(metadata)
        .build()
}

private enum class MainTab {
    LIBRARY,
    PLAYLISTS,
    SETTINGS,
}

private enum class ShuffleMode {
    OFF,
    SHUFFLE,
    SMART,
}

private const val EXTRA_BPM = "com.opiekacztoster.navidrome.BPM"
