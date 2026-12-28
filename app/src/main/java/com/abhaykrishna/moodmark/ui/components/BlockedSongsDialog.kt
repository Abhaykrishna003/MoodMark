package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences

@Composable
fun BlockedSongsDialog(
    allSongs: List<Song>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val themePrefs = remember { ThemePreferences.getInstance(context) }
    var blockedIds by remember { mutableStateOf(themePrefs.getBlockedSongIds()) }
    val secondaryColor = LocalMoodMarkColors.current.secondary

    val blockedSongs = remember(blockedIds, allSongs) {
        allSongs.filter { blockedIds.contains(it.id) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Blocked Songs (${blockedSongs.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
            ) {
                if (blockedSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No songs currently blocked.", color = Color(0xFF817990), fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(blockedSongs, key = { it.id }) { song ->
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SongArtwork(
                                            song = song,
                                            modifier = Modifier.size(44.dp),
                                            cornerRadius = 10
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = song.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = song.artist,
                                                color = secondaryColor,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            themePrefs.unblockSong(song.id)
                                            blockedIds = themePrefs.getBlockedSongIds()
                                        }
                                    ) {
                                        Text("Unblock", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}
