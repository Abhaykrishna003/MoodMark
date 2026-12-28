package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SongInfoDialog(
    song: Song,
    onDismiss: () -> Unit
) {
    val file = try { File(song.uri.path ?: "") } catch (e: Exception) { null }
    val fileSize = if (file != null && file.exists()) "${file.length() / (1024 * 1024)} MB" else "Unknown"
    val dateAddedStr = if (song.dateAdded > 0) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(song.dateAdded * 1000L))
    } else {
        "Unknown"
    }
    val primaryColor = LocalMoodMarkColors.current.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Song Information", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Title", song.title, primaryColor)
                InfoRow("Artist", song.artist, primaryColor)
                InfoRow("Album", song.album, primaryColor)
                InfoRow("Duration", "${song.duration / 1000} seconds", primaryColor)
                InfoRow("File Path", song.uri.toString(), primaryColor)
                InfoRow("File Size", fileSize, primaryColor)
                InfoRow("Date Added", dateAddedStr, primaryColor)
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
fun InfoRow(label: String, value: String, accentColor: Color) {
    Column {
        Text(text = label, color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(text = value, color = Color.White, fontSize = 14.sp)
    }
}
