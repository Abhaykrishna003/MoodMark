package com.abhaykrishna.moodmark.ui.screens.moments

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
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
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.MoodMarkChip
import com.abhaykrishna.moodmark.ui.components.OpenAudioDocument
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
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
    onClearRelink: (MomentEntity) -> Unit = {},
    onUpdateMood: (MomentEntity, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var noteInput by remember { mutableStateOf("") }
    var relinkingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var isVerifyingUri by remember { mutableStateOf(false) }

    val colors = LocalMoodMarkColors.current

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
                .background(colors.background)
                .padding(20.dp)
        ) {
            Text(
                text = "Musical Journal",
                style = MoodMarkTypography.screenTitle,
                color = colors.tertiary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Moments captured in time & memory.",
                style = MoodMarkTypography.artistName,
                color = colors.secondaryText
            )

            Spacer(modifier = Modifier.height(16.dp))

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
                            color = colors.glassSurface,
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = colors.tertiary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Text(
                            text = "No Moments recorded yet",
                            style = MoodMarkTypography.sectionHeading,
                            color = colors.primaryText
                        )

                        Text(
                            text = "Bookmark meaningful parts while listening to your music.",
                            style = MoodMarkTypography.artistName,
                            color = colors.mutedText,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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

                        val currentMood = moment.moodTag

                        GlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(2.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // SECTION A – SONG INFORMATION (Compact horizontal layout)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SongArtwork(
                                        song = song,
                                        modifier = Modifier.size(64.dp),
                                        cornerRadius = 12
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = moment.songTitle,
                                                style = MoodMarkTypography.songTitle,
                                                color = colors.primaryText,
                                                maxLines = 2,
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
                                                    color = colors.primary.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Relinked",
                                                        color = colors.secondaryText,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = moment.artist,
                                            style = MoodMarkTypography.artistName,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Spacer(modifier = Modifier.height(2.dp))

                                        // Mood Chips below metadata
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            listOf("Lifts Me", "Calms Me").forEach { mood ->
                                                val isTagSelected = currentMood == mood
                                                MoodMarkChip(
                                                    text = mood,
                                                    selected = isTagSelected,
                                                    onClick = {
                                                        onUpdateMood(moment, if (isTagSelected) "" else mood)
                                                    }
                                                )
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
                                                tint = colors.secondaryText
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showMenu,
                                            onDismissRequest = { showMenu = false },
                                            containerColor = colors.glassSurface
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Edit Note", style = MoodMarkTypography.label, color = colors.primaryText) },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.secondaryText) },
                                                onClick = {
                                                    showMenu = false
                                                    noteInput = moment.note
                                                    editingMoment = moment
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Relink Song", style = MoodMarkTypography.label, color = colors.primaryText) },
                                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.secondaryText) },
                                                onClick = {
                                                    showMenu = false
                                                    relinkingMoment = moment
                                                    openAudioLauncher.launch(Unit)
                                                }
                                            )
                                            if (hasReplacement) {
                                                DropdownMenuItem(
                                                    text = { Text("Clear Relink", style = MoodMarkTypography.label, color = colors.tertiary) },
                                                    leadingIcon = { Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = colors.tertiary) },
                                                    onClick = {
                                                        showMenu = false
                                                        onClearRelink(moment)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Delete Moment", style = MoodMarkTypography.label, color = Color(0xFFFF6B6B)) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFF6B6B)) },
                                                onClick = {
                                                    showMenu = false
                                                    onDeleteMoment(moment)
                                                }
                                            )
                                        }
                                    }
                                }

                                // SECTION B – TIMESTAMP AND PLAY (Horizontal row)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        color = colors.glassSurface.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "⏱ Moment at ${formatDuration(moment.position)}",
                                            style = MoodMarkTypography.label,
                                            color = colors.tertiary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    Button(
                                        onClick = { onPlayMoment(moment) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Play",
                                            style = MoodMarkTypography.label,
                                            color = colors.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // SECTION C – JOURNAL NOTE (Distinct dark glass note container)
                                if (moment.note.isNotBlank()) {
                                    Surface(
                                        color = colors.backgroundSecondary,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(26.dp)
                                                    .background(colors.primary, RoundedCornerShape(2.dp))
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "\"${moment.note}\"",
                                                style = MoodMarkTypography.artistName,
                                                color = colors.primaryText,
                                                fontStyle = FontStyle.Italic,
                                                lineHeight = 16.sp,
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
                CircularProgressIndicator(color = colors.primary)
            }
        }
    }

    if (editingMoment != null) {
        AlertDialog(
            onDismissRequest = { editingMoment = null },
            containerColor = colors.glassSurface,
            title = { Text("Personal Journal Memory", style = MoodMarkTypography.sectionHeading, color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Note for '${editingMoment!!.songTitle}'",
                        style = MoodMarkTypography.artistName,
                        color = colors.secondaryText
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("Write your memory or note...", style = MoodMarkTypography.artistName, color = colors.mutedText) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.glassBorder,
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            cursorColor = colors.primary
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
                            Text("Clear Note", style = MoodMarkTypography.label, color = colors.tertiary)
                        }
                    }
                    Button(
                        onClick = {
                            val target = editingMoment!!
                            val updatedNote = noteInput.trim()
                            editingMoment = null
                            onUpdateNote(target, updatedNote)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save", style = MoodMarkTypography.label, color = colors.onPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMoment = null }) {
                    Text("Cancel", style = MoodMarkTypography.label, color = colors.secondaryText)
                }
            }
        )
    }
}
