package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors

@Composable
fun NowPlayingMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSongInfo: () -> Unit,
    onShare: () -> Unit,
    onAudioDetails: () -> Unit,
    onSleepTimer: () -> Unit,
    onEqualizer: () -> Unit,
    onNotNow: () -> Unit,
    onNever: () -> Unit
) {
    val primaryColor = LocalMoodMarkColors.current.primary
    var showNeverConfirm by remember { mutableStateOf(false) }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(Color(0xFF211B2D))
    ) {
        DropdownMenuItem(
            text = { Text("Add to Playlist", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )
        DropdownMenuItem(
            text = { Text("Song Information", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onSongInfo()
            }
        )
        DropdownMenuItem(
            text = { Text("Share Song", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onShare()
            }
        )
        DropdownMenuItem(
            text = { Text("Audio Details", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onAudioDetails()
            }
        )
        DropdownMenuItem(
            text = { Text("Not Now (Exclude 24h)", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFFFFB454)) },
            onClick = {
                onDismiss()
                onNotNow()
            }
        )
        DropdownMenuItem(
            text = { Text("Never (Block Song)", color = Color(0xFFFF6B6B)) },
            leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = Color(0xFFFF6B6B)) },
            onClick = {
                showNeverConfirm = true
            }
        )
        DropdownMenuItem(
            text = { Text("Sleep Timer", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onSleepTimer()
            }
        )
        DropdownMenuItem(
            text = { Text("Equalizer", color = Color.White) },
            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = primaryColor) },
            onClick = {
                onDismiss()
                onEqualizer()
            }
        )
    }

    if (showNeverConfirm) {
        AlertDialog(
            onDismissRequest = { showNeverConfirm = false },
            containerColor = Color(0xFF171020),
            title = { Text("Block Song Permanently", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to block this song from playing automatically? You can unblock it anytime from the More screen.", color = Color(0xFFB9B1C9)) },
            confirmButton = {
                Button(
                    onClick = {
                        showNeverConfirm = false
                        onDismiss()
                        onNever()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Block", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNeverConfirm = false }) {
                    Text("Cancel", color = Color(0xFFB9B1C9))
                }
            }
        )
    }
}
