package com.abhaykrishna.moodmark.ui.screens.history

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningHistoryScreen(
    onSongClick: (Song) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val historyRepo = remember {
        HistoryRepository(MoodMarkDatabase.getDatabase(context).historyDao())
    }

    val historyRecords by historyRepo.getAllHistory().collectAsState(initial = emptyList())
    var showClearDialog by remember { mutableStateOf(false) }

    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary
    val tertiaryColor = LocalMoodMarkColors.current.tertiary

    fun formatDuration(ms: Long): String {
        val totalSecs = ms / 1000
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return when {
            hours > 0 -> "$hours hr ${if (mins > 0) "$mins min" else ""}".trim()
            mins > 0 -> "$mins min ${if (secs > 0) "$secs sec" else ""}".trim()
            else -> "$secs sec"
        }
    }

    fun getDateGroupHeader(timestamp: Long): String {
        val calendar = Calendar.getInstance()
        val today = Calendar.getInstance()
        calendar.timeInMillis = timestamp

        val formatSameYear = SimpleDateFormat("MMMM d", Locale.getDefault())
        val formatDiffYear = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())

        val isToday = calendar.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                      calendar.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)

        if (isToday) return "Today"

        val yesterday = Calendar.getInstance().apply { add(Calendar.DATE, -1) }
        val isYesterday = calendar.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                          calendar.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)

        if (isYesterday) return "Yesterday"

        return if (calendar.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
            formatSameYear.format(Date(timestamp))
        } else {
            formatDiffYear.format(Date(timestamp))
        }
    }

    val totalSessions = historyRecords.size
    val totalListeningTimeMs = remember(historyRecords) {
        historyRecords.sumOf { it.actualPlayTimeMs }
    }
    val uniqueSongsCount = remember(historyRecords) {
        historyRecords.map { it.songId }.toSet().size
    }

    val groupedHistory = remember(historyRecords) {
        historyRecords.groupBy { getDateGroupHeader(it.playedAt) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0912))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // TOP BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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

                    Column {
                        Text(
                            text = "Listening History",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your musical journey",
                            color = Color(0xFFB9B1C9),
                            fontSize = 12.sp
                        )
                    }
                }

                if (historyRecords.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tertiaryColor.copy(alpha = 0.15f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Clear History",
                            tint = tertiaryColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // LISTENING OVERVIEW SUMMARY CARD
            GlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$totalSessions",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sessions",
                            color = Color(0xFFB9B1C9),
                            fontSize = 11.sp
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier
                            .height(24.dp)
                            .width(1.dp),
                        color = Color.White.copy(alpha = 0.1f)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatDuration(totalListeningTimeMs),
                            color = secondaryColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Total Time",
                            color = Color(0xFFB9B1C9),
                            fontSize = 11.sp
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier
                            .height(24.dp)
                            .width(1.dp),
                        color = Color.White.copy(alpha = 0.1f)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$uniqueSongsCount",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Unique Songs",
                            color = Color(0xFFB9B1C9),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (historyRecords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Empty History",
                            tint = primaryColor,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Your musical journey starts here.",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Songs you listen to will appear here. Come back to revisit your listening history.",
                            color = Color(0xFF817990),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    groupedHistory.forEach { (dateHeader, records) ->
                        item(key = "header_$dateHeader") {
                            Text(
                                text = dateHeader,
                                color = secondaryColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }

                        items(records, key = { it.id }) { item ->
                            val song = Song(
                                id = item.songId,
                                title = item.songTitle,
                                artist = item.artist,
                                albumId = item.albumId,
                                duration = item.duration,
                                uri = Uri.parse(item.songUri)
                            )

                            GlassCard(
                                onClick = { onSongClick(song) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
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
                                        Text(
                                            text = item.songTitle,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.artist,
                                            color = Color(0xFFB9B1C9),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = timeFormat.format(Date(item.playedAt)),
                                            color = Color(0xFF817990),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = if (item.completedPlay) primaryColor.copy(alpha = 0.2f) else tertiaryColor.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (item.completedPlay) "Completed" else "Incomplete",
                                                color = if (item.completedPlay) secondaryColor else tertiaryColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = formatDuration(item.actualPlayTimeMs),
                                            color = secondaryColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = Color(0xFF171020),
            title = { Text("Clear Listening History", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to clear all listening history? This cannot be undone.",
                    color = Color(0xFFB9B1C9),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        coroutineScope.launch {
                            historyRepo.clearHistory()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tertiaryColor),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Clear All", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = Color(0xFFB9B1C9))
                }
            }
        )
    }
}
