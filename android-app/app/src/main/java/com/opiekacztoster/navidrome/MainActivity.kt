package com.opiekacztoster.navidrome

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.C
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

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
                coverArtUri = model::coverArtUri,
                onLoadPlaylists = model::loadPlaylists,
                onOpenPlaylist = model::openPlaylist,
                onBackToPlaylists = model::backToPlaylists,
                onCreatePlaylist = model::createPlaylist,
                onRenamePlaylist = model::renamePlaylist,
                onDeletePlaylist = model::deletePlaylist,
                onAddSongToPlaylist = model::addSongToPlaylist,
                onRemoveSongFromPlaylist = model::removeSongFromPlaylist,
                onSearchPlaylistSongs = model::searchPlaylistSongs,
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
    coverArtUri: (String?) -> android.net.Uri?,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddSongToPlaylist: (String, Song) -> Unit,
    onRemoveSongFromPlaylist: (String, Int) -> Unit,
    onSearchPlaylistSongs: (String) -> Unit,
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
                    coverArtUri = coverArtUri,
                    onLoadPlaylists = onLoadPlaylists,
                    onOpenPlaylist = onOpenPlaylist,
                    onBackToPlaylists = onBackToPlaylists,
                    onCreatePlaylist = onCreatePlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onAddSongToPlaylist = onAddSongToPlaylist,
                    onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
                    onSearchPlaylistSongs = onSearchPlaylistSongs,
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
    coverArtUri: (String?) -> android.net.Uri?,
    onLoadPlaylists: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddSongToPlaylist: (String, Song) -> Unit,
    onRemoveSongFromPlaylist: (String, Int) -> Unit,
    onSearchPlaylistSongs: (String) -> Unit,
) {
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showPlaylists by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var adaptiveTransitions by remember {
        mutableStateOf(PlaybackPreferences.adaptiveTransitionsEnabled(context))
    }
    var transitionScale by remember {
        mutableStateOf(PlaybackPreferences.transitionScale(context))
    }
    var currentItem by remember(controller) { mutableStateOf(controller?.currentMediaItem) }
    var isPlaying by remember(controller) { mutableStateOf(controller?.isPlaying == true) }
    var shuffleEnabled by remember(controller) { mutableStateOf(controller?.shuffleModeEnabled == true) }
    var queueItems by remember(controller) {
        mutableStateOf(
            controller?.let { player ->
                List(player.mediaItemCount) { player.getMediaItemAt(it) }
            }.orEmpty(),
        )
    }
    var currentItemIndex by remember(controller) {
        mutableStateOf(controller?.currentMediaItemIndex ?: C.INDEX_UNSET)
    }
    var playbackPositionMs by remember(controller) { mutableStateOf(controller?.currentPosition ?: 0L) }
    var playbackDurationMs by remember(controller) {
        mutableStateOf(controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L)
    }
    val miniPlayerItem = queueItems.getOrNull(currentItemIndex)
        ?: currentItem
        ?: queueItems.firstOrNull()
    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        fun refreshPlaybackState() {
            currentItem = controller.currentMediaItem
            isPlaying = controller.isPlaying
            shuffleEnabled = controller.shuffleModeEnabled
            queueItems = List(controller.mediaItemCount) { controller.getMediaItemAt(it) }
            currentItemIndex = controller.currentMediaItemIndex
            playbackPositionMs = controller.currentPosition
            playbackDurationMs = controller.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        }
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                refreshPlaybackState()
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffleEnabled = shuffleModeEnabled
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                refreshPlaybackState()
            }

            override fun onEvents(player: Player, events: Player.Events) {
                refreshPlaybackState()
            }
        }
        controller.addListener(listener)
        refreshPlaybackState()
        onDispose { controller.removeListener(listener) }
    }
    LaunchedEffect(controller, showFullPlayer) {
        while (showFullPlayer) {
            controller?.let { player ->
                playbackPositionMs = player.currentPosition
                playbackDurationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            }
            delay(500)
        }
    }
    BackHandler(enabled = showFullPlayer) {
        showFullPlayer = false
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!showFullPlayer) {
                Column {
                    miniPlayerItem?.let {
                        MiniPlayer(
                            item = it,
                            isPlaying = isPlaying,
                            controller = controller,
                            coverArt = it.mediaMetadata.artworkUri,
                            shuffleEnabled = shuffleEnabled,
                            onShuffleClick = {
                                controller?.let { player ->
                                    player.shuffleModeEnabled = !player.shuffleModeEnabled
                                }
                            },
                            onShowQueue = {
                                showQueue = true
                                showFullPlayer = false
                            },
                            onOpenPlayer = { showFullPlayer = true },
                        )
                    }
                    NavigationBar(containerColor = Color(0xFF101010)) {
                        NavigationBarItem(
                            selected = !showSettings && !showPlaylists,
                            onClick = {
                                showSettings = false
                                showQueue = false
                                showPlaylists = false
                            },
                            icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                            label = { Text("Biblioteka") },
                        )
                        NavigationBarItem(
                            selected = showPlaylists && !showSettings,
                            onClick = {
                                showSettings = false
                                showQueue = false
                                showPlaylists = true
                                onLoadPlaylists()
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            label = { Text("Playlisty") },
                        )
                        NavigationBarItem(
                            selected = showSettings,
                            onClick = {
                                showSettings = true
                                showQueue = false
                                showPlaylists = false
                            },
                            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            label = { Text("Ustawienia") },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (showFullPlayer) {
            FullPlayerContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                item = miniPlayerItem,
                isPlaying = isPlaying,
                positionMs = playbackPositionMs,
                durationMs = playbackDurationMs,
                shuffleEnabled = shuffleEnabled,
                controller = controller,
                onBack = { showFullPlayer = false },
                onShowQueue = {
                    showFullPlayer = false
                    showQueue = true
                },
                onShuffleClick = {
                    controller?.let { player ->
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                    }
                },
            )
        } else if (showSettings) {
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
        } else if (showQueue) {
            QueueContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                items = queueItems,
                currentItemIndex = currentItemIndex,
                controller = controller,
                onBack = { showQueue = false },
                onOpenPlayer = { showFullPlayer = true },
            )
        } else if (showPlaylists) {
            PlaylistContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = state,
                controller = controller,
                api = state.credentials?.let(::NavidromeApi),
                coverArtUri = coverArtUri,
                onOpenPlaylist = onOpenPlaylist,
                onBackToPlaylists = onBackToPlaylists,
                onCreatePlaylist = onCreatePlaylist,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onAddSongToPlaylist = onAddSongToPlaylist,
                onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
                onSearchPlaylistSongs = onSearchPlaylistSongs,
                onShowPlayer = { showFullPlayer = true },
            )
        } else {
            LibraryContent(
                modifier = Modifier.fillMaxSize().padding(padding),
                state = state,
                controller = controller,
                onOpenAlbum = onOpenAlbum,
                onBack = onBack,
                onSearch = onSearch,
                coverArtUri = coverArtUri,
                onShowPlayer = { showFullPlayer = true },
                onAddSongToQueue = { songs ->
                    addSongsToQueue(
                        controller,
                        state.credentials?.let(::NavidromeApi),
                        songs,
                    )
                },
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
    onSearch: (String) -> Unit,
    coverArtUri: (String?) -> android.net.Uri?,
    onShowPlayer: () -> Unit,
    onAddSongToQueue: (List<Song>) -> Unit,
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
                    state.songs.firstOrNull()?.let { first ->
                        playSongs(
                            controller,
                            state.credentials?.let(::NavidromeApi),
                            state.songs,
                            first,
                        )
                        onShowPlayer()
                    }
                },
                enabled = state.songs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Odtwórz album")
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = { onAddSongToQueue(state.songs) },
                    enabled = state.songs.isNotEmpty(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Dodaj do kolejki")
                }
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
                    SongRow(
                        song = song,
                        coverArt = coverArtUri(song.coverArtId),
                        onClick = {
                            playSongs(
                                controller,
                                state.credentials?.let(::NavidromeApi),
                                songs,
                                song,
                            )
                            onShowPlayer()
                        },
                        onAddToQueue = { onAddSongToQueue(listOf(song)) },
                    )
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
    controller: MediaController?,
    api: NavidromeApi?,
    coverArtUri: (String?) -> android.net.Uri?,
    onOpenPlaylist: (Playlist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddSongToPlaylist: (String, Song) -> Unit,
    onRemoveSongFromPlaylist: (String, Int) -> Unit,
    onSearchPlaylistSongs: (String) -> Unit,
    onShowPlayer: () -> Unit,
) {
    var playlistName by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var showAddSongsDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        val selectedPlaylist = state.selectedPlaylist
        if (selectedPlaylist == null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Playlisty", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${state.playlists.size} playlist",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(onClick = {
                    playlistName = ""
                    showCreateDialog = true
                }) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Utwórz playlistę")
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (state.loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(20.dp))
            }
            if (state.playlists.isEmpty() && !state.loading) {
                Text(
                    "Nie masz jeszcze żadnych playlist.",
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(state.playlists, key = { it.id }) { playlist ->
                        var menuExpanded by remember(playlist.id) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onOpenPlaylist(playlist) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Artwork(coverArtUri(playlist.coverArtId), playlist.name, Modifier.size(52.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text(
                                    listOf(
                                        "${playlist.songCount ?: 0} utworów",
                                        playlist.owner,
                                    ).filterNotNull().joinToString(" · "),
                                    color = MaterialTheme.colorScheme.secondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    enabled = !state.loading,
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Opcje playlisty: ${playlist.name}")
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edytuj") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        onClick = {
                                            playlistName = playlist.name
                                            playlistToRename = playlist
                                            menuExpanded = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Usuń") },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                        onClick = {
                                            playlistToDelete = playlist
                                            menuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackToPlaylists) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć do playlist")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selectedPlaylist.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${selectedPlaylist.songCount ?: selectedPlaylist.songs.size} utworów",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(
                    onClick = {
                        playlistName = selectedPlaylist.name
                        playlistToRename = selectedPlaylist
                    },
                    enabled = !state.loading,
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Zmień nazwę playlisty")
                }
                IconButton(
                    onClick = { playlistToDelete = selectedPlaylist },
                    enabled = !state.loading,
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Usuń playlistę")
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp))
            }
            Button(
                onClick = {
                    if (selectedPlaylist.songs.isNotEmpty()) {
                        playSongList(controller, api, selectedPlaylist.songs, startIndex = 0)
                        onShowPlayer()
                    }
                },
                enabled = selectedPlaylist.songs.isNotEmpty() && !state.loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Odtwórz playlistę")
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onSearchPlaylistSongs("")
                        showAddSongsDialog = true
                    },
                    enabled = !state.loading,
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Dodaj utwory")
                }
                if (state.loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }
            if (selectedPlaylist.songs.isEmpty()) {
                Text(
                    "Ta playlista nie zawiera utworów.",
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    itemsIndexed(
                        selectedPlaylist.songs,
                        key = { index, song -> "${song.id}-$index" },
                    ) { index, song ->
                        var songMenuExpanded by remember(song.id, index) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    playSongList(controller, api, selectedPlaylist.songs, startIndex = index)
                                    onShowPlayer()
                                }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Artwork(coverArtUri(song.coverArtId), song.title, Modifier.size(48.dp))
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
                            Box {
                                IconButton(
                                    onClick = { songMenuExpanded = true },
                                    enabled = !state.loading,
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Opcje utworu: ${song.title}")
                                }
                                DropdownMenu(
                                    expanded = songMenuExpanded,
                                    onDismissRequest = { songMenuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Usuń z playlisty") },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                        enabled = !state.loading,
                                        onClick = {
                                            onRemoveSongFromPlaylist(selectedPlaylist.id, index)
                                            songMenuExpanded = false
                                        },
                                    )
                                }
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
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Nazwa playlisty") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreatePlaylist(playlistName)
                        showCreateDialog = false
                    },
                    enabled = playlistName.isNotBlank() && !state.loading,
                ) { Text("Utwórz") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Anuluj") }
            },
        )
    }

    playlistToRename?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Zmień nazwę playlisty") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Nazwa playlisty") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenamePlaylist(playlist.id, playlistName)
                        playlistToRename = null
                    },
                    enabled = playlistName.isNotBlank() && playlistName.trim() != playlist.name && !state.loading,
                ) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToRename = null }) { Text("Anuluj") }
            },
        )
    }

    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Usuń playlistę?") },
            text = { Text("Playlisty „${playlist.name}” nie będzie można odzyskać.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlist.id)
                        playlistToDelete = null
                    },
                    enabled = !state.loading,
                ) { Text("Usuń", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Anuluj") }
            },
        )
    }

    if (showAddSongsDialog) {
        AlertDialog(
            onDismissRequest = { showAddSongsDialog = false },
            title = { Text("Dodaj utwory") },
            text = {
                Column {
                    OutlinedTextField(
                        value = state.playlistSearchQuery,
                        onValueChange = onSearchPlaylistSongs,
                        label = { Text("Szukaj utworów") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                        items(state.playlistSearchResults, key = { it.id }) { song ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Artwork(coverArtUri(song.coverArtId), song.title, Modifier.size(40.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        song.artist,
                                        color = MaterialTheme.colorScheme.secondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        state.selectedPlaylist?.let { onAddSongToPlaylist(it.id, song) }
                                    },
                                    enabled = !state.loading && state.selectedPlaylist != null,
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Dodaj utwór")
                                }
                            }
                        }
                    }
                    state.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddSongsDialog = false }) { Text("Gotowe") }
            },
        )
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
    onClick: () -> Unit,
    onAddToQueue: () -> Unit,
) {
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
        IconButton(onClick = onAddToQueue) {
            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Dodaj do kolejki: ${song.title}")
        }
    }
}

@Composable
private fun QueueContent(
    modifier: Modifier,
    items: List<MediaItem>,
    currentItemIndex: Int,
    controller: MediaController?,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var draggedItemIndex by remember { mutableStateOf<Int?>(null) }
    var draggedItemCenterY by remember { mutableStateOf(0f) }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć do biblioteki")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Kolejka odtwarzania", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${items.size} utworów",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
        }
        if (items.isEmpty()) {
            Text(
                "Kolejka jest pusta.",
                modifier = Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                itemsIndexed(items) { index, item ->
                    val currentIndex by rememberUpdatedState(index)
                    val isCurrent = index == currentItemIndex
                    Row(
                        modifier = Modifier
                            .offset {
                                val itemInfo = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == index }
                                val translationY = if (draggedItemIndex == index && itemInfo != null) {
                                    draggedItemCenterY - (itemInfo.offset + itemInfo.size / 2f)
                                } else {
                                    0f
                                }
                                IntOffset(0, translationY.roundToInt())
                            }
                            .pointerInput(Unit) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        val itemInfo = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIndex }
                                        draggedItemIndex = currentIndex
                                        draggedItemCenterY = itemInfo?.let { it.offset + it.size / 2f } ?: 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        draggedItemCenterY += dragAmount.y
                                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                                        val targetIndex = visibleItems.minByOrNull {
                                            kotlin.math.abs(
                                                draggedItemCenterY - (it.offset + it.size / 2f),
                                            )
                                        }?.index
                                        val fromIndex = draggedItemIndex
                                        if (fromIndex != null && targetIndex != null && targetIndex != fromIndex) {
                                            controller?.moveMediaItem(fromIndex, targetIndex)
                                            draggedItemIndex = targetIndex
                                        }
                                        val layoutInfo = listState.layoutInfo
                                        val edge = 72.dp.toPx()
                                        when {
                                            draggedItemCenterY < layoutInfo.viewportStartOffset + edge ->
                                                coroutineScope.launch { listState.scrollBy(-24f) }
                                            draggedItemCenterY > layoutInfo.viewportEndOffset - edge ->
                                                coroutineScope.launch { listState.scrollBy(24f) }
                                        }
                                    },
                                    onDragEnd = { draggedItemIndex = null },
                                    onDragCancel = { draggedItemIndex = null },
                                )
                            }
                            .fillMaxWidth()
                            .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                controller?.seekTo(index, C.TIME_UNSET)
                                controller?.play()
                                onOpenPlayer()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCurrent) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Aktualnie odtwarzany utwór",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            Spacer(Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Artwork(item.mediaMetadata.artworkUri, item.mediaMetadata.title?.toString().orEmpty(), Modifier.size(48.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.mediaMetadata.title?.toString().orEmpty(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                listOf(
                                    item.mediaMetadata.artist?.toString().orEmpty(),
                                    item.mediaMetadata.albumTitle?.toString().orEmpty(),
                                ).filter(String::isNotBlank).joinToString(" · "),
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isCurrent) {
                                Text(
                                    "TERAZ ODTWARZANE",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        IconButton(onClick = { controller?.removeMediaItem(index) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Usuń z kolejki")
                        }
                    }
                }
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
    shuffleEnabled: Boolean,
    controller: MediaController?,
    coverArt: android.net.Uri?,
    onShowQueue: () -> Unit,
    onOpenPlayer: () -> Unit,
    onShuffleClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF282828)).clickable(onClick = onOpenPlayer).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(coverArt, item.mediaMetadata.title?.toString().orEmpty(), Modifier.size(42.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
                Text(item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onShowQueue) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Otwórz kolejkę odtwarzania")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onShuffleClick) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = if (shuffleEnabled) "Wyłącz odtwarzanie losowe" else "Włącz odtwarzanie losowe",
                    tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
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
}

@Composable
private fun FullPlayerContent(
    modifier: Modifier,
    item: MediaItem?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    controller: MediaController?,
    onBack: () -> Unit,
    onShowQueue: () -> Unit,
    onShuffleClick: () -> Unit,
) {
    val title = item?.mediaMetadata?.title?.toString().orEmpty()
    val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
    val album = item?.mediaMetadata?.albumTitle?.toString().orEmpty()
    var sliderPosition by remember(item?.mediaId) { mutableStateOf(positionMs.toFloat()) }
    var isSeeking by remember(item?.mediaId) { mutableStateOf(false) }

    LaunchedEffect(positionMs, isSeeking, item?.mediaId) {
        if (!isSeeking) sliderPosition = positionMs.toFloat()
    }

    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
            }
            Text(
                "TERAZ ODTWARZANE",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            IconButton(onClick = onShowQueue) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Otwórz kolejkę")
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Artwork(item?.mediaMetadata?.artworkUri, title, Modifier.fillMaxSize())
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                title.ifBlank { "Ładowanie utworu..." },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(artist, album).filter(String::isNotBlank).joinToString(" · "),
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Slider(
            value = sliderPosition.coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
            onValueChange = {
                isSeeking = true
                sliderPosition = it
            },
            onValueChangeFinished = {
                controller?.seekTo(sliderPosition.toLong())
                isSeeking = false
            },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            enabled = durationMs > 0L,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatPlaybackTime(positionMs), style = MaterialTheme.typography.labelSmall)
            Text(formatPlaybackTime(durationMs), style = MaterialTheme.typography.labelSmall)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onShuffleClick) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = if (shuffleEnabled) {
                        "Wyłącz odtwarzanie losowe"
                    } else {
                        "Włącz odtwarzanie losowe"
                    },
                    tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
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
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Następny utwór")
            }
        }
    }
}

private fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1_000L).toInt()
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

private fun playSongs(
    controller: MediaController?,
    api: com.opiekacztoster.navidrome.data.NavidromeApi?,
    songs: List<Song>,
    selected: Song,
) {
    if (controller == null || api == null) return
    val startIndex = songs.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
    playSongList(controller, api, songs, startIndex)
}

private fun playSongList(
    controller: MediaController?,
    api: NavidromeApi?,
    songs: List<Song>,
    startIndex: Int,
) {
    if (controller == null || api == null || songs.isEmpty()) return
    val items = createMediaItems(songs, api)
    controller.setMediaItems(items, startIndex.coerceIn(0, songs.lastIndex), 0L)
    controller.prepare()
    controller.play()
}

private fun addSongsToQueue(
    controller: MediaController?,
    api: NavidromeApi?,
    songs: List<Song>,
) {
    if (controller == null || api == null || songs.isEmpty()) return
    val items = createMediaItems(songs, api)
    val currentIndex = controller.currentMediaItemIndex
    controller.addMediaItems(items)
    if (currentIndex == C.INDEX_UNSET) {
        controller.prepare()
        controller.play()
    }
}

private fun createMediaItems(songs: List<Song>, api: NavidromeApi): List<MediaItem> =
    songs.map { song ->
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(api.coverArtUri(song.coverArtId))
            .setExtras(Bundle().apply { song.bpm?.let { putInt(EXTRA_BPM, it) } })
            .build()
        MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(api.streamUri(song.id))
            .setMediaMetadata(metadata)
            .build()
    }

private const val EXTRA_BPM = "com.opiekacztoster.navidrome.BPM"
