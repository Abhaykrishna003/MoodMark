package com.abhaykrishna.moodmark.ui.components

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors

@Composable
fun AudioDetailsDialog(
    song: Song,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var bitrate by remember { mutableStateOf("Unknown") }
    var sampleRate by remember { mutableStateOf("Unknown") }
    var mimeType by remember { mutableStateOf("Unknown") }
    val primaryColor = LocalMoodMarkColors.current.primary

    LaunchedEffect(song.id) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, song.uri)
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.let { "${it.toInt() / 1000} kbps" } ?: "Unknown"
            sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE) ?: "Unknown"
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "audio/mpeg"
        } catch (e: Exception) {
            // metadata extraction error handled gracefully
        } finally {
            try { retriever.release() } catch (e: Exception) {}
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Audio Technical Details", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioInfoRow("MIME Type", mimeType, primaryColor)
                AudioInfoRow("Bitrate", bitrate, primaryColor)
                AudioInfoRow("Sample Rate", if (sampleRate != "Unknown") "$sampleRate Hz" else sampleRate, primaryColor)
                AudioInfoRow("Format", "Local Audio File", primaryColor)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = primaryColor)
            }
        }
    )
}

@Composable
fun AudioInfoRow(label: String, value: String, accentColor: Color) {
    Column {
        Text(text = label, color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(text = value, color = Color.White, fontSize = 14.sp)
    }
}
