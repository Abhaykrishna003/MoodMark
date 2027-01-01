package com.abhaykrishna.moodmark.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.abhaykrishna.moodmark.data.repository.PlaylistRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.local.PlaylistEntity
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.repository.FavoritesRepository
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import com.abhaykrishna.moodmark.data.repository.MomentsRepository
import com.abhaykrishna.moodmark.data.repository.MusicClassifier
import com.abhaykrishna.moodmark.data.repository.MusicRepository
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences
import com.abhaykrishna.moodmark.playback.MusicPlayerManager
import com.abhaykrishna.moodmark.playback.SleepTimerManager
import com.abhaykrishna.moodmark.playback.TimeFitQueueGenerator
import com.abhaykrishna.moodmark.ui.components.GlassMiniPlayer
import com.abhaykrishna.moodmark.ui.screens.history.ListeningHistoryScreen
import com.abhaykrishna.moodmark.ui.screens.home.HomeScreen
import com.abhaykrishna.moodmark.ui.screens.library.LibraryScreen
import com.abhaykrishna.moodmark.ui.screens.more.MoreScreen
import com.abhaykrishna.moodmark.ui.screens.moments.MomentsScreen
import com.abhaykrishna.moodmark.ui.screens.playlist.PlaylistDetailScreen
import com.abhaykrishna.moodmark.ui.screens.queue.QueueScreen
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.NowPlayingScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.abhaykrishna.moodmark.playback.QueueManager
import com.abhaykrishna.moodmark.playback.QueueItem

enum class MoodMarkTab(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    HOME("Home", Icons.Rounded.Home),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    MOMENTS("Moments", Icons.Rounded.Bookmark),
    MORE("More", Icons.Rounded.MoreHoriz)
}


@Composable
fun MoodMarkNavigation() {

    val context = LocalContext.current

    // Music repository
    val repository = remember {
        MusicRepository()
    }

    // Room database
    val database = remember(context) {
        MoodMarkDatabase.getDatabase(context)
    }

    // Moments repository
    val momentsRepository = remember(database) {
        MomentsRepository(database.momentDao())
    }

    // Favorites repository
    val favoritesRepository = remember(database) {
        FavoritesRepository(database.favoriteDao())
    }

    // Playlist repository
    val playlistRepository = remember(database) {
        PlaylistRepository(database.playlistDao())
    }
    val playlists by playlistRepository.getAllPlaylists().collectAsState(initial = emptyList())

    // Observe saved Moments
    val moments by momentsRepository
        .getAllMoments()
        .collectAsState(initial = emptyList())

    // Observe favourite songs
    val favorites by favoritesRepository
        .getAllFavorites()
        .collectAsState(initial = emptyList())


    // Central queue manager
    val queueManager = remember {
        QueueManager<QueueItem<Song>>()
    }

    // Music player
    val playerManager = remember(context, queueManager) {
        MusicPlayerManager(context, queueManager)
    }

    val queue by playerManager.getQueueFlow().collectAsState(initial = emptyList())
    val queueItems by playerManager.getQueueItemsFlow().collectAsState(initial = emptyList())
    val currentIndex by playerManager.getCurrentIndexFlow().collectAsState(initial = -1)

    val sleepTimerManager = remember {
        SleepTimerManager {
            playerManager.pause()
        }
    }
    val isSleepTimerRunning by sleepTimerManager.isTimerRunning.collectAsState()

    // Coroutine scope
    val coroutineScope = rememberCoroutineScope()


    // Navigation states (converted to rememberSaveable for rotation restoration)
    var selectedTab by rememberSaveable {
        mutableStateOf(MoodMarkTab.HOME)
    }

    var libraryInitialTab by rememberSaveable {
        mutableStateOf(0)
    }

    var selectedPlaylistId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }
    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    var showListeningHistory by rememberSaveable {
        mutableStateOf(false)
    }

    var showListeningInsights by rememberSaveable {
        mutableStateOf(false)
    }

    // Complete music library
    var songs by remember {
        mutableStateOf<List<Song>>(emptyList())
    }

    // History repository
    val historyRepo = remember(database) {
        HistoryRepository(database.historyDao())
    }
    val historyRecords by historyRepo.getAllHistory().collectAsState(initial = emptyList())
    val themePrefs = remember { ThemePreferences.getInstance(context) }

    val recentlyPlayedSongs = remember(historyRecords, songs) {
        val uniqueSongIds = mutableSetOf<Long>()
        val result = mutableListOf<Song>()

        for (item in historyRecords) {
            if (uniqueSongIds.contains(item.songId)) continue
            uniqueSongIds.add(item.songId)

            val matchedSong = songs.firstOrNull { it.id == item.songId } ?: continue

            if (themePrefs.isSongBlocked(matchedSong.id)) continue

            val override = themePrefs.getSongMusicOverride(matchedSong.id)
            val isM = override ?: matchedSong.isMusic

            val isGenuine = MusicClassifier.isGenuineMusic(
                title = matchedSong.title,
                artist = matchedSong.artist,
                album = matchedSong.album,
                displayName = matchedSong.uri.lastPathSegment ?: "",
                mimeType = "",
                relativePath = "",
                dataUriPath = matchedSong.uri.toString(),
                isMusicFlag = isM,
                duration = matchedSong.duration,
                manualOverride = override
            )

            val isEligible = when (override) {
                true -> true
                false -> false
                null -> isGenuine
            }

            if (isEligible) {
                result.add(matchedSong)
            }
            if (result.size >= 10) break
        }
        result
    }

    // Convert saved FavoriteEntity objects into Song objects.
    // Only songs currently available in the local library are included.
    val favoriteSongs = remember(favorites, songs) {
        favorites.mapNotNull { favorite ->
            songs.firstOrNull { it.id == favorite.songId }
        }
    }

    var currentSong by remember {
        mutableStateOf<Song?>(null)
    }

    var isPlaying by remember {
        mutableStateOf(false)
    }

    var currentPosition by remember {
        mutableLongStateOf(0L)
    }

    var totalDuration by remember {
        mutableLongStateOf(0L)
    }

    var showNowPlaying by remember {
        mutableStateOf(false)
    }

    var showQueue by remember {
        mutableStateOf(false)
    }

    var shuffleEnabled by remember {
        mutableStateOf(false)
    }

    var repeatMode by remember {
        mutableIntStateOf(0)
    }

    // Intelligent scroll-aware bottom navigation expansion state
    var isNavExpanded by remember { mutableStateOf(true) }
    val navScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -12f) {
                    isNavExpanded = false
                } else if (available.y > 12f) {
                    isNavExpanded = true
                }
                return Offset.Zero
            }
        }
    }


    // Favourite status of current song
    val isFavorite = favorites.any {
        it.songId == currentSong?.id
    }


    // Audio permission
    val audioPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                audioPermission
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permissionLauncher.launch(audioPermission)
        }
    }


    // Load music library
    LaunchedEffect(permissionGranted) {

        if (permissionGranted) {

            songs = withContext(Dispatchers.IO) {
                repository.getAllSongs(context)
            }

            playerManager.setPlaylist(songs)
        }
    }


    // Player listeners
    DisposableEffect(playerManager) {

        playerManager.setCurrentSongListener { song ->
            currentSong = song
            currentPosition = 0L
            totalDuration = song?.duration ?: 0L
        }

        playerManager.setPlaybackListener { playing ->
            isPlaying = playing
        }

        onDispose {
            playerManager.release()
        }
    }


    // Update playback position
    LaunchedEffect(playerManager, isPlaying) {

        while (isPlaying) {

            currentPosition = playerManager.getCurrentPosition()

            val duration = playerManager.getDuration()

            if (duration > 0) {
                totalDuration = duration
            }

            delay(500)
        }
    }


    // Android Back button and swipe gesture
    BackHandler(enabled = showListeningInsights) {
        showListeningInsights = false
    }

    BackHandler(enabled = showListeningHistory) {
        showListeningHistory = false
    }

    BackHandler(enabled = selectedPlaylistId != null) {
        selectedPlaylistId = null
    }

    BackHandler(enabled = showQueue) {
        showQueue = false
    }

    BackHandler(enabled = showNowPlaying && !showQueue) {
        showNowPlaying = false
    }


    // QUEUE SCREEN (takes precedence when opened from Now Playing)
    if (showQueue) {

        QueueScreen(
            queueItems = queueItems,
            currentIndex = currentIndex,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            allSongs = songs,
            onBack = { showQueue = false },
            onSongClick = { entryId ->
                playerManager.playQueueItem(entryId)
                showQueue = false
            },
            onToggleShuffle = {
                playerManager.toggleShuffle()
                shuffleEnabled = playerManager.isShuffleEnabled()
            },
            onToggleRepeat = {
                playerManager.cycleRepeatMode()
                repeatMode = playerManager.getRepeatMode()
            },
            onClearUpcoming = {
                playerManager.clearUpcomingQueue()
            },
            onAddSongs = { songsToAdd ->
                songsToAdd.forEach { playerManager.addToQueue(it) }
            },
            onTimeFitGenerate = { minutes ->
                Log.d("MOODMARK_TIMEFIT_DEBUG", "onTimeFitGenerate invoked with minutes=$minutes, songs.size=${songs.size}")
                val result = TimeFitQueueGenerator.generateQueue(songs, minutes)
                Log.d("MOODMARK_TIMEFIT_DEBUG", "generateQueue result=${result}, songsCount=${result?.songs?.size}")
                val success = if (result != null && result.songs.isNotEmpty()) {
                    playerManager.setTimeFitQueue(result.songs)
                    Toast.makeText(context, "Time-Fit queue generated (${result.songs.size} songs)", Toast.LENGTH_SHORT).show()
                    true
                } else {
                    Toast.makeText(context, "No suitable combination found within ±2 minutes of $minutes minutes", Toast.LENGTH_LONG).show()
                    false
                }
                Log.d("MOODMARK_TIMEFIT_DEBUG", "onTimeFitGenerate returning success=$success")
                success
            },
            onMoveItem = { from, to ->
                playerManager.moveQueueItem(from, to)
            },
            onRemoveItem = { index ->
                playerManager.removeFromQueue(index)
            }
        )

    } else if (showNowPlaying && currentSong != null) {

        val isAdHoc = playerManager.isAdHocActive()

        NowPlayingScreen(
            song = currentSong!!,
            isPlaying = isPlaying,

            onBack = {
                showNowPlaying = false
            },

            onPlayPause = {
                if (isPlaying) {
                    playerManager.pause()
                } else {
                    playerManager.resume()
                }
            },

            onNext = if (isAdHoc) { {} } else { { playerManager.next() } },

            onPrevious = if (isAdHoc) { {} } else { { playerManager.previous() } },

            currentPosition = currentPosition,
            totalDuration = totalDuration,

            onSeek = { position ->
                playerManager.seekTo(position.toLong())
                currentPosition = position.toLong()
            },

            // Shuffle
            onToggleShuffle = {
                playerManager.toggleShuffle()
                shuffleEnabled = playerManager.isShuffleEnabled()
            },

            shuffleEnabled = shuffleEnabled,

            // Repeat
            onToggleRepeat = {
                playerManager.cycleRepeatMode()
                repeatMode = playerManager.getRepeatMode()
            },

            repeatMode = repeatMode,

            // Bookmark Moment
            onBookmark = {
                coroutineScope.launch {

                    val songToBookmark = currentSong

                    if (songToBookmark != null) {
                        momentsRepository.saveMoment(
                            song = songToBookmark,
                            position = playerManager.getCurrentPosition()
                        )
                    }
                }
            },

            // Persistent Favourite
            isFavorite = isFavorite,

            onToggleFavorite = {
                currentSong?.let { song ->
                    coroutineScope.launch {
                        favoritesRepository.toggleFavorite(song)
                    }
                }
            },

            audioSessionId = playerManager.getAudioSessionId(),
            onStartSleepTimer = { duration -> sleepTimerManager.startTimer(duration) },
            onCancelSleepTimer = { sleepTimerManager.cancelTimer() },
            isSleepTimerRunning = isSleepTimerRunning,
            onOpenQueue = { showQueue = true },
            onNotNow = {
                currentSong?.let { song ->
                    Log.d("MoodMarkDiagnostic", "Not Now callback invoked for song: ${song.title} (${song.id})")
                    Toast.makeText(context, "Song excluded for 24 hours", Toast.LENGTH_SHORT).show()
                    playerManager.blockSongAndRemoveFromQueue(song.id, isNever = false)
                }
            },
            onNever = {
                currentSong?.let { song ->
                    Log.d("MoodMarkDiagnostic", "Never callback invoked for song: ${song.title} (${song.id})")
                    Toast.makeText(context, "Song blocked permanently", Toast.LENGTH_SHORT).show()
                    playerManager.blockSongAndRemoveFromQueue(song.id, isNever = true)
                }
            }
        )

    } else {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0912))
                .nestedScroll(navScrollConnection)
        ) {
            // 1. Main screen content area with bottom padding so content scrolls behind floating components
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (currentSong != null) 150.dp else 90.dp)
            ) {

                if (showListeningInsights) {
                    val momentsRepo = remember(database) {
                        MomentsRepository(database.momentDao())
                    }
                    val insightsRepo = remember(historyRepo, momentsRepo) {
                        com.abhaykrishna.moodmark.data.analytics.ListeningInsightsRepository(
                            historyRepository = historyRepo,
                            momentsRepository = momentsRepo
                        )
                    }
                    val viewModelStore = remember { androidx.lifecycle.ViewModelStore() }
                    DisposableEffect(viewModelStore) {
                        onDispose {
                            viewModelStore.clear()
                        }
                    }
                    val factory = remember(insightsRepo) {
                        object : androidx.lifecycle.ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                                return com.abhaykrishna.moodmark.data.analytics.ListeningInsightsViewModel(insightsRepo) as T
                            }
                        }
                    }
                    val insightsViewModel = androidx.lifecycle.ViewModelProvider(viewModelStore, factory)[com.abhaykrishna.moodmark.data.analytics.ListeningInsightsViewModel::class.java]

                    com.abhaykrishna.moodmark.ui.screens.insights.ListeningInsightsScreen(
                        viewModel = insightsViewModel,
                        onBack = { showListeningInsights = false }
                    )
                } else if (showListeningHistory) {

                    ListeningHistoryScreen(
                        onSongClick = { song ->
                            playerManager.play(song)
                        },
                        onBack = { showListeningHistory = false }
                    )

                } else if (selectedPlaylist != null) {

                    PlaylistDetailScreen(
                        playlist = selectedPlaylist!!,
                        playerManager = playerManager,
                        allSongs = songs,
                        onBack = { selectedPlaylistId = null }
                    )

                } else {

                    when (selectedTab) {

                        // HOME
                        MoodMarkTab.HOME -> {

                            HomeScreen(
                                songs = songs,
                                recentlyPlayedSongs = recentlyPlayedSongs,
                                moments = moments,
                                onSongClick = { song ->
                                    playerManager.play(song)
                                },
                                onNavigateTab = { tab ->
                                    selectedTab = tab
                                },
                                onNavigateLibraryTab = { index ->
                                    libraryInitialTab = index
                                    selectedTab = MoodMarkTab.LIBRARY
                                },
                                onNavigateHistory = {
                                    showListeningHistory = true
                                },
                                onPlayMoment = { moment ->
                                    val effectiveUri = if (!moment.relinkedUri.isNullOrBlank()) {
                                        Uri.parse(moment.relinkedUri)
                                    } else {
                                        val song = songs.firstOrNull { it.id == moment.songId }
                                        song?.uri ?: Uri.parse(moment.songUri)
                                    }
                                    playerManager.playMomentAdHoc(moment, effectiveUri, moment.position)
                                    showNowPlaying = true
                                }
                            )
                        }


                        // LIBRARY
                        MoodMarkTab.LIBRARY -> {

                            LibraryScreen(
                                songs = songs,
                                favoriteSongs = favoriteSongs,
                                initialTab = libraryInitialTab,
                                onSongClick = { song ->
                                    playerManager.play(song)
                                },
                                onPlaylistClick = { playlist ->
                                    selectedPlaylistId = playlist.id
                                },
                                onMusicOnlyChanged = { musicOnlyEnabled ->
                                    if (musicOnlyEnabled) {
                                        playerManager.pruneQueueForMusicOnly()
                                    } else {
                                        playerManager.setPlaylist(songs)
                                    }
                                }
                            )
                        }


                        // MOMENTS
                        MoodMarkTab.MOMENTS -> {

                            MomentsScreen(
                                moments = moments,
                                allSongs = songs,

                                onPlayMoment = { moment ->
                                    val effectiveUri = if (!moment.relinkedUri.isNullOrBlank()) {
                                        Uri.parse(moment.relinkedUri)
                                    } else {
                                        val song = songs.firstOrNull { it.id == moment.songId }
                                        song?.uri ?: Uri.parse(moment.songUri)
                                    }
                                    playerManager.playMomentAdHoc(moment, effectiveUri, moment.position)
                                    showNowPlaying = true
                                },

                                onDeleteMoment = { moment ->
                                    coroutineScope.launch {
                                        momentsRepository.deleteMoment(moment)
                                    }
                                },

                                onUpdateNote = { moment, newNote ->
                                    coroutineScope.launch {
                                        momentsRepository.updateMomentNote(moment, newNote)
                                    }
                                },

                                onRelinkMoment = { moment, relinkedUri ->
                                    coroutineScope.launch {
                                        momentsRepository.updateMomentRelink(moment, relinkedUri)
                                    }
                                },

                                onClearRelink = { moment ->
                                    coroutineScope.launch {
                                        momentsRepository.updateMomentRelink(moment, null)
                                        Toast.makeText(context, "Relink cleared", Toast.LENGTH_SHORT).show()
                                    }
                                },

                                onUpdateMood = { moment, mood ->
                                    coroutineScope.launch {
                                        momentsRepository.updateMomentMood(moment, mood)
                                    }
                                }
                            )
                        }


                        // MORE
                        MoodMarkTab.MORE -> {
                            MoreScreen(
                                onNavigateToHistory = {
                                    showListeningHistory = true
                                },
                                onNavigateToInsights = {
                                    showListeningInsights = true
                                }
                            )
                        }
                    }
                }
            }

            // 2. Genuinely Floating Glass Overlay Region anchored at bottom (MiniPlayer + Bottom Navigation without opaque backgrounds)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                ) {

                    // Floating Mini Player (Translucent Glass)
                    currentSong?.let { song ->

                        GlassMiniPlayer(
                            song = song,
                            isPlaying = isPlaying,

                            onPlayPause = {
                                if (isPlaying) {
                                    playerManager.pause()
                                } else {
                                    playerManager.resume()
                                }
                            },

                            onNext = if (playerManager.isAdHocActive()) { {} } else { { playerManager.next() } },

                            onClick = {
                                showNowPlaying = true
                            }
                        )
                    }


                    // Floating Bottom Navigation Pill (Translucent Glass)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp,
                                vertical = 8.dp
                            )
                            .clip(RoundedCornerShape(32.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF211B2D).copy(alpha = 0.85f),
                                        Color(0xFF171020).copy(alpha = 0.90f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.18f),
                                        Color.White.copy(alpha = 0.05f)
                                    )
                                ),
                                shape = RoundedCornerShape(32.dp)
                            )
                            .padding(vertical = 4.dp)
                    ) {

                        NavigationBar(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            tonalElevation = 0.dp
                        ) {

                            MoodMarkTab.entries.forEach { tab ->

                                NavigationBarItem(
                                    selected = selectedTab == tab && selectedPlaylistId == null && !showListeningHistory && !showListeningInsights,

                                    onClick = {
                                        if (tab == MoodMarkTab.LIBRARY) {
                                            libraryInitialTab = 0
                                        }
                                        selectedTab = tab
                                        selectedPlaylistId = null
                                        showListeningHistory = false
                                        showListeningInsights = false
                                    },

                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.title
                                        )
                                    },

                                    label = if (isNavExpanded) {
                                        { Text(tab.title) }
                                    } else {
                                        null
                                    },

                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = LocalMoodMarkColors.current.primary,
                                        selectedTextColor = LocalMoodMarkColors.current.secondary,
                                        indicatorColor = LocalMoodMarkColors.current.navIndicator
                                            .copy(alpha = 0.5f),
                                        unselectedIconColor = Color(0xFFB9B1C9),
                                        unselectedTextColor = Color(0xFFB9B1C9)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
