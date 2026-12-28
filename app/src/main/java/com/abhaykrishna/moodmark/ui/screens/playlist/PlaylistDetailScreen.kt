package com.abhaykrishna.moodmark.ui.screens.playlist

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.local.PlaylistEntity
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.repository.PlaylistRepository
import com.abhaykrishna.moodmark.playback.MusicPlayerManager
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import kotlinx.coroutines.launch

enum class PlaylistSongSortOption(val label: String) {
    MANUAL("Manual Order"),
    RECENTLY_ADDED("Recently Added"),
    TITLE_ASC("Title (A-Z)"),
    TITLE_DESC("Title (Z-A)"),
    ARTIST_ASC("Artist (A-Z)"),
    DURATION_SHORTEST("Shortest Duration"),
    DURATION_LONGEST("Longest Duration")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity,
    playerManager: MusicPlayerManager,
    allSongs: List<Song>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val playlistRepo = remember {
        PlaylistRepository(MoodMarkDatabase.getDatabase(context).playlistDao())
    }

    val playlistSongs by playlistRepo.getSongsForPlaylist(playlist.id).collectAsState(initial = emptyList())

    var sortOption by remember { mutableStateOf(PlaylistSongSortOption.MANUAL) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember(playlist.name) { mutableStateOf(playlist.name) }
    var showAddSongsDialog by remember { mutableStateOf(false) }
    var selectedSongIdsToInclude by remember { mutableStateOf(setOf<Long>()) }
    var addSongsSearchQuery by remember { mutableStateOf("") }

    var draggedSongId by remember { mutableStateOf<Long?>(null) }
    var totalDragOffset by remember { mutableStateOf(0f) }

    val primaryColor = LocalMoodMarkColors.current.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary

    val songs = remember(playlistSongs, sortOption) {
        val mapped = playlistSongs.map { ps ->
            Song(
                id = ps.songId,
                title = ps.songTitle,
                artist = ps.artist,
                album = "",
                albumId = ps.albumId,
                duration = ps.duration,
                uri = Uri.parse(ps.songUri),
                dateAdded = ps.addedAt
            )
        }
        when (sortOption) {
            PlaylistSongSortOption.MANUAL -> mapped.sortedBy { playlistSongs.find { ps -> ps.songId == it.id }?.sortOrder ?: 0 }
            PlaylistSongSortOption.RECENTLY_ADDED -> mapped.sortedByDescending { it.dateAdded }
            PlaylistSongSortOption.TITLE_ASC -> mapped.sortedBy { it.title.lowercase() }
            PlaylistSongSortOption.TITLE_DESC -> mapped.sortedByDescending { it.title.lowercase() }
            PlaylistSongSortOption.ARTIST_ASC -> mapped.sortedBy { it.artist.lowercase() }
            PlaylistSongSortOption.DURATION_SHORTEST -> mapped.sortedBy { it.duration }
            PlaylistSongSortOption.DURATION_LONGEST -> mapped.sortedByDescending { it.duration }
        }
    }

    val availableSongs = remember(allSongs, playlistSongs) {
        val existingIds = playlistSongs.map { it.songId }.toSet()
        allSongs.filter { !existingIds.contains(it.id) }
    }

    val filteredAvailableSongs = remember(availableSongs, addSongsSearchQuery) {
        if (addSongsSearchQuery.isBlank()) {
            availableSongs
        } else {
            availableSongs.filter {
                it.title.contains(addSongsSearchQuery, ignoreCase = true) ||
                        it.artist.contains(addSongsSearchQuery, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0912))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // TOP BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = playlist.name,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            tint = Color.White
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        PlaylistSongSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    sortOption = option
                                    showSortMenu = false
                                }
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Playlist Options",
                                tint = Color.White
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = Color(0xFF211B2D)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename Playlist", color = Color.White) },
                                onClick = {
                                    showMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Playlist", color = Color(0xFFFF6B6B)) },
                                onClick = {
                                    showMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }

                    if (songs.isNotEmpty()) {
                        Button(
                            onClick = {
                                playerManager.setPlaylist(songs)
                                playerManager.play(songs.first())
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play All",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Play All", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ADD SONGS BUTTON & SONG COUNT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${songs.size} songs",
                    color = secondaryColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Button(
                    onClick = { showAddSongsDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF211B2D)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, primaryColor.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Songs",
                        tint = secondaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Songs", color = secondaryColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "This playlist is empty. Tap 'Add Songs' to build your playlist.",
                        color = Color(0xFF817990),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    items(
                        items = songs,
                        key = { it.id }
                    ) { song ->
                        val itemIndex = songs.indexOf(song)
                        val isDragged = song.id == draggedSongId

                        val cardModifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                if (isDragged) {
                                    mod.background(primaryColor.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                                } else {
                                    mod
                                }
                            }

                        GlassCard(
                            modifier = cardModifier,
                            onClick = {
                                if (draggedSongId == null) {
                                    playerManager.setPlaylist(songs)
                                    playerManager.play(song)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { mod ->
                                        if (sortOption == PlaylistSongSortOption.MANUAL) {
                                            mod.pointerInput(song.id) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggedSongId = song.id
                                                        totalDragOffset = 0f
                                                    },
                                                    onDragEnd = {
                                                        draggedSongId = null
                                                        totalDragOffset = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggedSongId = null
                                                        totalDragOffset = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        totalDragOffset += dragAmount.y

                                                        val currentList = songs
                                                        val currentIndexAtStart = currentList.indexOfFirst { it.id == song.id }

                                                        if (currentIndexAtStart != -1) {
                                                            val approxItemHeightPx = 70 * android.content.res.Resources.getSystem().displayMetrics.density
                                                            val calculatedTargetIndex = (currentIndexAtStart + (totalDragOffset / approxItemHeightPx).toInt())
                                                                .coerceIn(0, currentList.size - 1)

                                                            if (calculatedTargetIndex != currentIndexAtStart) {
                                                                val mutableList = currentList.toMutableList()
                                                                val movedItem = mutableList.removeAt(currentIndexAtStart)
                                                                mutableList.add(calculatedTargetIndex, movedItem)
                                                                val orders = mutableList.mapIndexed { idx, s -> s.id to idx }
                                                                coroutineScope.launch {
                                                                    playlistRepo.updateSongOrder(playlist.id, orders)
                                                                }
                                                                totalDragOffset = 0f
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
                                            mod
                                        }
                                    },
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
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = song.artist,
                                        color = secondaryColor,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (sortOption == PlaylistSongSortOption.MANUAL) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Reorder",
                                        tint = if (isDragged) primaryColor else Color(0xFF817990),
                                        modifier = Modifier.size(20.dp).padding(horizontal = 4.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            playlistRepo.removeSongFromPlaylist(playlist.id, song.id)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove from Playlist",
                                        tint = Color(0xFFFF6B6B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = Color(0xFF171020),
            title = { Text("Rename Playlist", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist Name") },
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
                            val updatedName = newPlaylistName.trim()
                            showRenameDialog = false
                            coroutineScope.launch {
                                playlistRepo.updatePlaylistName(playlist.id, updatedName)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = secondaryColor)
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = Color(0xFF171020),
            title = { Text("Delete Playlist", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to delete '${playlist.name}'? This does not delete the original audio files.",
                    color = Color(0xFFB9B1C9),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        coroutineScope.launch {
                            playlistRepo.deletePlaylist(playlist.id)
                            onBack()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = secondaryColor)
                }
            }
        )
    }

    if (showAddSongsDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddSongsDialog = false
                selectedSongIdsToInclude = emptySet()
                addSongsSearchQuery = ""
            },
            containerColor = Color(0xFF171020),
            title = { Text("Add Songs to Playlist", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                ) {
                    OutlinedTextField(
                        value = addSongsSearchQuery,
                        onValueChange = { addSongsSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search songs...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredAvailableSongs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No songs available to add", color = Color(0xFF817990), fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredAvailableSongs, key = { it.id }) { song ->
                                val isSelected = selectedSongIdsToInclude.contains(song.id)

                                GlassCard(
                                    onClick = {
                                        selectedSongIdsToInclude = if (isSelected) {
                                            selectedSongIdsToInclude - song.id
                                        } else {
                                            selectedSongIdsToInclude + song.id
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedSongIdsToInclude = if (checked) {
                                                    selectedSongIdsToInclude + song.id
                                                } else {
                                                    selectedSongIdsToInclude - song.id
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = primaryColor)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = song.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(text = song.artist, color = secondaryColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToAdd = selectedSongIdsToInclude
                        showAddSongsDialog = false
                        selectedSongIdsToInclude = emptySet()
                        addSongsSearchQuery = ""
                        if (idsToAdd.isNotEmpty()) {
                            val songsToAdd = availableSongs.filter { idsToAdd.contains(it.id) }
                            coroutineScope.launch {
                                playlistRepo.addSongsToPlaylist(playlist.id, songsToAdd)
                            }
                        }
                    },
                    enabled = selectedSongIdsToInclude.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Add (${selectedSongIdsToInclude.size})", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddSongsDialog = false
                    selectedSongIdsToInclude = emptySet()
                    addSongsSearchQuery = ""
                }) {
                    Text("Cancel", color = secondaryColor)
                }
            }
        )
    }
}
