package com.abhaykrishna.moodmark.ui.screens.moments

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.playback.validateAudioUri
import com.abhaykrishna.moodmark.ui.components.OpenAudioDocument
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import kotlinx.coroutines.launch

private fun formatDuration(ms: Long): String {
    val totalSecs = ms / 1000
    val mins = totalSecs / 60
    val secs = totalSecs % 60
    return if (mins > 0) "$mins min $secs sec" else "$secs sec"
}

@Composable
fun MomentsScreen(
    moments: List<MomentEntity>,
    allSongs: List<Song>,
    onPlayMoment: (MomentEntity) -> Unit,
    onDeleteMoment: (MomentEntity) -> Unit,
    onUpdateNote: (MomentEntity, String) -> Unit = { _, _ -> },
    onRelinkMoment: (MomentEntity, String) -> Unit = { _, _ -> },
    onClearRelink: (MomentEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var noteInput by remember { mutableStateOf("") }
    var relinkingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var isVerifyingUri by remember { mutableStateOf(false) }

    // Lightweight UI state for session mood tags ("Lifts Me", "Calms Me")
    val momentMoods = remember { mutableStateMapOf<Long, String>() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary
    val tertiaryColor = LocalMoodMarkColors.current.tertiary

    val openAudioLauncher = rememberLauncherForActivityResult(
        contract = OpenAudioDocument()
    ) { (uri, flags) ->
        val moment = relinkingMoment
        relinkingMoment = null
        if (uri != null && moment != null) {
            val hasRead = (flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
            val hasPersistable = (flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0

            if (!hasRead || !hasPersistable) {
                Toast.makeText(context, "Permanent file access permission was not granted. Relink cancelled.", Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }

            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                Toast.makeText(context, "Could not persist file read permission. Relink cancelled.", Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }

            coroutineScope.launch {
                isVerifyingUri = true
                val mimeType = context.contentResolver.getType(uri)
                val isAudioMime = mimeType?.startsWith("audio/") == true
                val isValidAudio = isAudioMime && validateAudioUri(context, uri)
                isVerifyingUri = false

                if (isValidAudio) {
                    onRelinkMoment(moment, uri.toString())
                    Toast.makeText(context, "Moment relinked successfully", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Selected file is not valid or readable audio. Relink cancelled.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0912))
                .padding(20.dp)
        ) {

            Text(
                text = "Musical Journal",
                color = tertiaryColor,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Moments captured in time & memory.",
                color = Color(0xFFB9B1C9),
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (moments.isEmpty()) {

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = Color(0xFF211B2D),
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = tertiaryColor,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Text(
                            text = "No Moments recorded yet",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Bookmark meaningful parts while listening to your music.",
                            color = Color(0xFF817990),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

            } else {

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    items(
                        items = moments,
                        key = { it.id }
                    ) { moment ->

                        val isOriginalAvailable = allSongs.any { it.id == moment.songId }
                        val hasReplacement = !moment.relinkedUri.isNullOrBlank()
                        var showMenu by remember { mutableStateOf(false) }

                        val song = remember(moment) {
                            allSongs.firstOrNull { it.id == moment.songId } ?: Song(
                                id = moment.songId,
                                title = moment.songTitle,
                                artist = moment.artist,
                                albumId = moment.albumId,
                                duration = 0L,
                                uri = Uri.parse(moment.relinkedUri ?: moment.songUri)
                            )
                        }

                        val currentMood = momentMoods[moment.id]

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFF1B1525)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                // Header row: Artwork + Title/Artist + Overflow Menu
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SongArtwork(
                                        song = song,
                                        modifier = Modifier.size(52.dp),
                                        cornerRadius = 12
                                    )

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = moment.songTitle,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )

                                            if (!isOriginalAvailable && !hasReplacement) {
                                                Surface(
                                                    color = Color(0xFFFF6B6B).copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Unavailable",
                                                        color = Color(0xFFFF6B6B),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            } else if (hasReplacement) {
                                                Surface(
                                                    color = primaryColor.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Relinked",
                                                        color = secondaryColor,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        Text(
                                            text = moment.artist,
                                            color = Color(0xFFB9B1C9),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(6.dp))

                                        // Mood Tags ("Lifts Me", "Calms Me")
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf("Lifts Me", "Calms Me").forEach { mood ->
                                                val isTagSelected = currentMood == mood
                                                Surface(
                                                    color = if (isTagSelected) tertiaryColor.copy(alpha = 0.25f) else Color(0xFF2E2240),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.clickable {
                                                        momentMoods[moment.id] = if (isTagSelected) "" else mood
                                                    }
                                                ) {
                                                    Text(
                                                        text = mood,
                                                        color = if (isTagSelected) tertiaryColor else Color(0xFFB9B1C9),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Box {
                                        IconButton(
                                            onClick = { showMenu = true },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Options",
                                                tint = Color(0xFFB9B1C9)
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showMenu,
                                            onDismissRequest = { showMenu = false },
                                            containerColor = Color(0xFF211B2D)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Edit Note", color = Color.White) },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = secondaryColor) },
                                                onClick = {
                                                    showMenu = false
                                                    noteInput = moment.note
                                                    editingMoment = moment
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Relink Song", color = Color.White) },
                                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = secondaryColor) },
                                                onClick = {
                                                    showMenu = false
                                                    relinkingMoment = moment
                                                    openAudioLauncher.launch(Unit)
                                                }
                                            )
                                            if (hasReplacement) {
                                                DropdownMenuItem(
                                                    text = { Text("Clear Relink", color = tertiaryColor) },
                                                    leadingIcon = { Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = tertiaryColor) },
                                                    onClick = {
                                                        showMenu = false
                                                        onClearRelink(moment)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Delete Moment", color = Color(0xFFFF6B6B)) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFF6B6B)) },
                                                onClick = {
                                                    showMenu = false
                                                    onDeleteMoment(moment)
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Timestamp & Primary Play Button Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        color = Color(0xFF33264D).copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "⏱ Moment at ${formatDuration(moment.position)}",
                                            color = tertiaryColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }

                                    Button(
                                        onClick = { onPlayMoment(moment) },
                                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                                        shape = RoundedCornerShape(16.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Play",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                // Personal Note Section (Journal Entry Style)
                                if (moment.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Surface(
                                        color = Color(0xFF120E1A),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(32.dp)
                                                    .background(primaryColor, RoundedCornerShape(2.dp))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = "\"${moment.note}\"",
                                                color = Color(0xFFE2D9F3),
                                                fontSize = 13.sp,
                                                fontStyle = FontStyle.Italic,
                                                lineHeight = 18.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isVerifyingUri) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = primaryColor)
            }
        }
    }

    if (editingMoment != null) {
        AlertDialog(
            onDismissRequest = { editingMoment = null },
            containerColor = Color(0xFF171020),
            title = { Text("Personal Journal Memory", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Note for '${editingMoment!!.songTitle}'",
                        color = Color(0xFFB9B1C9),
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("Write your memory or note...", color = Color(0xFF817990)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = Color(0xFF33264D),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editingMoment!!.note.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val target = editingMoment!!
                                editingMoment = null
                                onUpdateNote(target, "")
                            }
                        ) {
                            Text("Clear Note", color = tertiaryColor)
                        }
                    }
                    Button(
                        onClick = {
                            val target = editingMoment!!
                            val updatedNote = noteInput.trim()
                            editingMoment = null
                            onUpdateNote(target, updatedNote)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMoment = null }) {
                    Text("Cancel", color = Color(0xFFB9B1C9))
                }
            }
        )
    }
}
