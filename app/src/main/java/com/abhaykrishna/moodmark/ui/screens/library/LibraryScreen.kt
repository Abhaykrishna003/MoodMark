package com.abhaykrishna.moodmark.ui.screens.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary
    val tertiaryColor = LocalMoodMarkColors.current.tertiary

    // Load playlists
    LaunchedEffect(Unit) {
        playlistRepo.getAllPlaylists().collect { list ->
            playlists = list
        }
    }

    val baseSongs = remember(songs, musicOnly, overrideTrigger) {
        if (musicOnly) {
            songs.filter { song ->
                val override = themePrefs.getSongMusicOverride(song.id)
                if (override != null) override else song.isMusic
            }
        } else {
            songs
        }
    }

    val baseFavorites = remember(favoriteSongs, musicOnly, overrideTrigger) {
        if (musicOnly) {
            favoriteSongs.filter { song ->
                val override = themePrefs.getSongMusicOverride(song.id)
                if (override != null) override else song.isMusic
            }
        } else {
            favoriteSongs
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
            .padding(16.dp)
    ) {
        // Top Bar & Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            IconButton(onClick = { showSortMenu = true }) {
                Icon(
                    imageVector = Icons.Rounded.Sort,
                    contentDescription = "Sort",
                    tint = primaryColor
                )
            }

            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                SongSortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            sortOption = option
                            showSortMenu = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search songs or artists...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search"
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear"
                        )
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primaryColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Music Only Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Music Only Filter",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB9B1C9)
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
                    checkedTrackColor = primaryColor,
                    uncheckedThumbColor = Color(0xFFB9B1C9),
                    uncheckedTrackColor = Color(0xFF211B2D)
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tabs
        val tabs = listOf("All", "Downloads", "Albums", "Playlists", "Liked")
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            contentColor = primaryColor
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
                            color = if (selectedTab == index) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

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
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(filteredSongs, key = { it.id }) { song ->
                                SongRowItem(
                                    song = song,
                                    themePrefs = themePrefs,
                                    primaryColor = primaryColor,
                                    tertiaryColor = tertiaryColor,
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
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(filteredSongs, key = { it.id }) { song ->
                                SongRowItem(
                                    song = song,
                                    themePrefs = themePrefs,
                                    primaryColor = primaryColor,
                                    tertiaryColor = tertiaryColor,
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
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 140.dp)
                        ) {
                            items(albums.entries.toList(), key = { it.key }) { (albumName, albumSongs) ->
                                GlassCard {
                                    Column {
                                        Text(
                                            text = albumName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${albumSongs.size} songs • ${albumSongs.firstOrNull()?.artist ?: "Unknown"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "New Playlist",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Playlist", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        if (playlists.isEmpty()) {
                            EmptyLibraryMessage("No playlists created yet. Tap '+ New Playlist' to create one.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 140.dp)
                            ) {
                                items(playlists, key = { it.id }) { playlist ->
                                    PlaylistCard(
                                        playlist = playlist,
                                        playlistRepo = playlistRepo,
                                        primaryColor = primaryColor,
                                        secondaryColor = secondaryColor,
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
                                    primaryColor = primaryColor,
                                    tertiaryColor = tertiaryColor,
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
            containerColor = Color(0xFF171020),
            title = { Text("Create New Playlist", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name", color = Color(0xFFB9B1C9)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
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
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Create", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel", color = Color(0xFFB9B1C9))
                }
            }
        )
    }
}

@Composable
fun SongRowItem(
    song: Song,
    themePrefs: ThemePreferences,
    primaryColor: Color,
    tertiaryColor: Color,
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
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (currentOverride != null) {
                        Surface(
                            color = (if (currentOverride) primaryColor else Color(0xFFFF6B6B)).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (currentOverride) "Manual: Music" else "Manual: Hidden",
                                color = if (currentOverride) primaryColor else Color(0xFFFF6B6B),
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
                        tint = Color(0xFFB9B1C9),
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSongMenu,
                    onDismissRequest = { showSongMenu = false },
                    containerColor = Color(0xFF211B2D)
                ) {
                    DropdownMenuItem(
                        text = { Text(if (currentOverride == true) "✓ Mark as Music" else "Mark as Music", color = Color.White) },
                        onClick = {
                            showSongMenu = false
                            themePrefs.setSongMusicOverride(song.id, true)
                            onOverrideChanged()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (currentOverride == false) "✓ Mark as Not Music" else "Mark as Not Music", color = Color(0xFFFF6B6B)) },
                        onClick = {
                            showSongMenu = false
                            themePrefs.setSongMusicOverride(song.id, false)
                            onOverrideChanged()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset to Automatic", color = tertiaryColor) },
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
    primaryColor: Color,
    secondaryColor: Color,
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
                    color = primaryColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = primaryColor,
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
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryColor
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Playlist",
                tint = primaryColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun EmptyLibraryMessage(text: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(24.dp)
        )
    }
}
