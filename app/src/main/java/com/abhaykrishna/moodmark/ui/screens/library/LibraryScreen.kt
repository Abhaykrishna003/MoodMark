package com.abhaykrishna.moodmark.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.local.PlaylistEntity
import com.abhaykrishna.moodmark.data.repository.PlaylistRepository
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

enum class SongSortOption(val label: String) {
    RECENTLY_ADDED("Recently Added"),
    TITLE_ASC("Title (A-Z)"),
    TITLE_DESC("Title (Z-A)"),
    ARTIST_ASC("Artist (A-Z)"),
    DURATION_SHORTEST("Shortest Duration"),
    DURATION_LONGEST("Longest Duration")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    songs: List<Song>,
    favoriteSongs: List<Song>,
    initialTab: Int = 0,
    onSongClick: (Song) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit = {},
    onMusicOnlyChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val themePrefs = remember { ThemePreferences.getInstance(context) }
    var musicOnly by remember { mutableStateOf(themePrefs.isMusicOnly) }
    var overrideTrigger by remember { mutableIntStateOf(0) }

    val playlistRepo = remember {
        PlaylistRepository(MoodMarkDatabase.getDatabase(context).playlistDao())
    }

    var playlists by remember {
        mutableStateOf<List<PlaylistEntity>>(emptyList())
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var sortOption by remember { mutableStateOf(SongSortOption.RECENTLY_ADDED) }
    var showSortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val listState0 = rememberLazyListState()
    val listState1 = rememberLazyListState()
    val listState2 = rememberLazyListState()
    val listState3 = rememberLazyListState()
    val listState4 = rememberLazyListState()

    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val colors = LocalMoodMarkColors.current

    // Load playlists
    LaunchedEffect(Unit) {
        playlistRepo.getAllPlaylists().collect { list ->
            playlists = list
        }
    }

    val nonBlockedSongs = remember(songs, themePrefs, overrideTrigger) {
        songs.filter { !themePrefs.isSongBlocked(it.id) }
    }

    val nonBlockedFavorites = remember(favoriteSongs, themePrefs, overrideTrigger) {
        favoriteSongs.filter { !themePrefs.isSongBlocked(it.id) }
    }

    val baseSongs = remember(nonBlockedSongs, musicOnly, overrideTrigger) {
        if (musicOnly) {
            nonBlockedSongs.filter { song ->
                val override = themePrefs.getSongMusicOverride(song.id)
                if (override != null) override else song.isMusic
            }
        } else {
            nonBlockedSongs
        }
    }

    val baseFavorites = remember(nonBlockedFavorites, musicOnly, overrideTrigger) {
        if (musicOnly) {
            nonBlockedFavorites.filter { song ->
                val override = themePrefs.getSongMusicOverride(song.id)
                if (override != null) override else song.isMusic
            }
        } else {
            nonBlockedFavorites
        }
    }

    val filteredSongs = remember(baseSongs, searchQuery, sortOption) {
        val filtered = if (searchQuery.isBlank()) {
            baseSongs
        } else {
            baseSongs.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true)
            }
        }
        when (sortOption) {
            SongSortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.id }
            SongSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SongSortOption.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            SongSortOption.ARTIST_ASC -> filtered.sortedBy { it.artist.lowercase() }
            SongSortOption.DURATION_SHORTEST -> filtered.sortedBy { it.duration }
            SongSortOption.DURATION_LONGEST -> filtered.sortedByDescending { it.duration }
        }
    }

    val filteredFavorites = remember(baseFavorites, searchQuery, sortOption) {
        val filtered = if (searchQuery.isBlank()) {
            baseFavorites
        } else {
            baseFavorites.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true)
            }
        }
        when (sortOption) {
            SongSortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.id }
            SongSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SongSortOption.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            SongSortOption.ARTIST_ASC -> filtered.sortedBy { it.artist.lowercase() }
            SongSortOption.DURATION_SHORTEST -> filtered.sortedBy { it.duration }
            SongSortOption.DURATION_LONGEST -> filtered.sortedByDescending { it.duration }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(16.dp)
    ) {
        // Top Bar & Search (Optimized spacing: ~25-30% reduction in vertical space)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                style = MoodMarkTypography.screenTitle,
                color = colors.primaryText
            )

            IconButton(onClick = { showSortMenu = true }) {
                Icon(
                    imageVector = Icons.Rounded.Sort,
                    contentDescription = "Sort library",
                    tint = colors.primary
                )
            }

            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false },
                containerColor = colors.glassSurface
            ) {
                SongSortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label, style = MoodMarkTypography.label, color = colors.primaryText) },
                        onClick = {
                            sortOption = option
                            showSortMenu = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            placeholder = { Text("Search songs or artists...", style = MoodMarkTypography.artistName, color = colors.mutedText) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = colors.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.glassBorder,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText,
                cursorColor = colors.primary,
                focusedPlaceholderColor = colors.mutedText,
                unfocusedPlaceholderColor = colors.mutedText
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Music Only Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Music Only Filter",
                style = MoodMarkTypography.artistName,
                color = colors.secondaryText
            )
            Switch(
                checked = musicOnly,
                onCheckedChange = {
                    musicOnly = it
                    themePrefs.isMusicOnly = it
                    onMusicOnlyChanged(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = colors.primary,
                    uncheckedThumbColor = colors.secondaryText,
                    uncheckedTrackColor = colors.glassSurface
                ),
                modifier = Modifier.scale(0.85f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Tabs
        val tabs = listOf("All", "Downloads", "Albums", "Playlists", "Liked")
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            contentColor = colors.primary
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = when (index) {
                                0 -> "All (${filteredSongs.size})"
                                1 -> "Downloads (${filteredSongs.size})"
                                2 -> "Albums"
                                3 -> "Playlists (${playlists.size})"
                                4 -> "Liked (${filteredFavorites.size})"
                                else -> title
                            },
                            style = MoodMarkTypography.label,
                            color = if (selectedTab == index) colors.primary else colors.secondaryText
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tab Content
        Box(modifier = Modifier
            .weight(1f)
            .fillMaxWidth()) {
            when (selectedTab) {

                // ALL SONGS
                0 -> {
                    if (filteredSongs.isEmpty()) {
                        EmptyLibraryMessage(
                            if (musicOnly) "No music files match 'Music Only' filter. Disable filter to view all audio."
                            else "No music files found on device."
                        )
                    } else {
                        LazyColumn(
                            state = listState0,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(filteredSongs, key = { it.id }) { song ->
                                SongRowItem(
                                    song = song,
                                    themePrefs = themePrefs,
                                    colors = colors,
                                    onSongClick = { onSongClick(song) },
                                    onOverrideChanged = { overrideTrigger++ }
                                )
                            }
                        }
                    }
                }

                // DOWNLOADS
                1 -> {
                    if (filteredSongs.isEmpty()) {
                        EmptyLibraryMessage(
                            if (musicOnly) "No downloaded music matches 'Music Only' filter."
                            else "No downloaded songs."
                        )
                    } else {
                        LazyColumn(
                            state = listState1,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(filteredSongs, key = { it.id }) { song ->
                                SongRowItem(
                                    song = song,
                                    themePrefs = themePrefs,
                                    colors = colors,
                                    onSongClick = { onSongClick(song) },
                                    onOverrideChanged = { overrideTrigger++ }
                                )
                            }
                        }
                    }
                }

                // ALBUMS
                2 -> {
                    val albums = filteredSongs.groupBy { it.album }
                    if (albums.isEmpty()) {
                        EmptyLibraryMessage("No albums found.")
                    } else {
                        LazyColumn(
                            state = listState2,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(albums.entries.toList(), key = { it.key }) { (albumName, albumSongs) ->
                                GlassCard {
                                    Column {
                                        Text(
                                            text = albumName,
                                            style = MoodMarkTypography.songTitle,
                                            color = colors.primaryText
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${albumSongs.size} songs • ${albumSongs.firstOrNull()?.artist ?: "Unknown"}",
                                            style = MoodMarkTypography.artistName,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // PLAYLISTS
                3 -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Button(
                            onClick = {
                                newPlaylistName = ""
                                showNewPlaylistDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New Playlist",
                                tint = colors.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Playlist", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                        }

                        if (playlists.isEmpty()) {
                            EmptyLibraryMessage("No playlists created yet. Tap '+ New Playlist' to create one.")
                        } else {
                            LazyColumn(
                                state = listState3,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 140.dp)
                            ) {
                                items(playlists, key = { it.id }) { playlist ->
                                    PlaylistCard(
                                        playlist = playlist,
                                        playlistRepo = playlistRepo,
                                        colors = colors,
                                        onClick = { onPlaylistClick(playlist) }
                                    )
                                }
                            }
                        }
                    }
                }

                // LIKED SONGS
                4 -> {
                    if (filteredFavorites.isEmpty()) {
                        EmptyLibraryMessage(
                            if (musicOnly) "No liked music matches 'Music Only' filter."
                            else "No liked songs yet. Tap the heart while listening."
                        )
                    } else {
                        LazyColumn(
                            state = listState4,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(
                                filteredFavorites,
                                key = { it.id }
                            ) { song ->
                                SongRowItem(
                                    song = song,
                                    themePrefs = themePrefs,
                                    colors = colors,
                                    onSongClick = { onSongClick(song) },
                                    onOverrideChanged = { overrideTrigger++ }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            containerColor = colors.glassSurface,
            title = { Text("Create New Playlist", style = MoodMarkTypography.sectionHeading, color = colors.primaryText) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name", style = MoodMarkTypography.artistName, color = colors.mutedText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.glassBorder,
                        focusedTextColor = colors.primaryText,
                        unfocusedTextColor = colors.primaryText,
                        cursorColor = colors.primary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            val name = newPlaylistName.trim()
                            showNewPlaylistDialog = false
                            coroutineScope.launch {
                                val newId = playlistRepo.createPlaylist(name)
                                val all = playlistRepo.getAllPlaylists().firstOrNull() ?: emptyList()
                                val created = all.find { it.id == newId } ?: all.firstOrNull()
                                if (created != null) {
                                    onPlaylistClick(created)
                                }
                            }
                        }
                    },
                    enabled = newPlaylistName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Create", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel", style = MoodMarkTypography.label, color = colors.secondaryText)
                }
            }
        )
    }
}

@Composable
fun EmptyLibraryMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MoodMarkTypography.artistName,
            color = LocalMoodMarkColors.current.secondaryText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SongRowItem(
    song: Song,
    themePrefs: ThemePreferences,
    colors: com.abhaykrishna.moodmark.ui.theme.MoodMarkColors,
    onSongClick: () -> Unit,
    onOverrideChanged: () -> Unit
) {
    var showSongMenu by remember { mutableStateOf(false) }
    val currentOverride = themePrefs.getSongMusicOverride(song.id)

    GlassCard(onClick = onSongClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongArtwork(
                song = song,
                modifier = Modifier.size(52.dp),
                cornerRadius = 10
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = song.title,
                    style = MoodMarkTypography.songTitle,
                    color = colors.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = song.artist,
                        style = MoodMarkTypography.artistName,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (currentOverride != null) {
                        Surface(
                            color = (if (currentOverride) colors.primary else Color(0xFFFF6B6B)).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (currentOverride) "Manual: Music" else "Manual: Hidden",
                                color = if (currentOverride) colors.primary else Color(0xFFFF6B6B),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(onClick = { showSongMenu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Song Options",
                        tint = colors.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSongMenu,
                    onDismissRequest = { showSongMenu = false },
                    containerColor = colors.glassSurface
                ) {
                    DropdownMenuItem(
                        text = { Text(if (currentOverride == true) "✓ Mark as Music" else "Mark as Music", style = MoodMarkTypography.label, color = colors.primaryText) },
                        onClick = {
                            showSongMenu = false
                            themePrefs.setSongMusicOverride(song.id, true)
                            onOverrideChanged()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (currentOverride == false) "✓ Mark as Not Music" else "Mark as Not Music", style = MoodMarkTypography.label, color = Color(0xFFFF6B6B)) },
                        onClick = {
                            showSongMenu = false
                            themePrefs.setSongMusicOverride(song.id, false)
                            onOverrideChanged()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset to Automatic", style = MoodMarkTypography.label, color = colors.tertiary) },
                        onClick = {
                            showSongMenu = false
                            themePrefs.clearSongMusicOverride(song.id)
                            onOverrideChanged()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistCard(
    playlist: PlaylistEntity,
    playlistRepo: PlaylistRepository,
    colors: com.abhaykrishna.moodmark.ui.theme.MoodMarkColors,
    onClick: () -> Unit
) {
    val songs by playlistRepo.getSongsForPlaylist(playlist.id).collectAsState(initial = emptyList())
    val firstSong = songs.firstOrNull()
    val songCount = songs.size

    val displaySong = remember(firstSong) {
        firstSong?.let { ps ->
            Song(
                id = ps.songId,
                title = ps.songTitle,
                artist = ps.artist,
                albumId = ps.albumId,
                duration = ps.duration,
                uri = android.net.Uri.parse(ps.songUri)
            )
        }
    }

    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (displaySong != null) {
                SongArtwork(
                    song = displaySong,
                    modifier = Modifier.size(56.dp),
                    cornerRadius = 12
                )
            } else {
                Surface(
                    color = colors.primary.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = playlist.name,
                    style = MoodMarkTypography.songTitle,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                    style = MoodMarkTypography.artistName,
                    color = colors.secondaryText
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Playlist",
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
