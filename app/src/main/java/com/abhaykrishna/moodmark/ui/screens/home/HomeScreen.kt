package com.abhaykrishna.moodmark.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.GlassContainer
import com.abhaykrishna.moodmark.ui.components.SectionHeader
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.navigation.MoodMarkTab
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
import java.util.Calendar

private fun formatDuration(ms: Long): String {
    val totalSecs = ms / 1000
    val mins = totalSecs / 60
    val secs = totalSecs % 60
    return if (mins > 0) "$mins min $secs sec" else "$secs sec"
}

@Composable
fun HomeScreen(
    songs: List<Song>,
    recentlyPlayedSongs: List<Song> = emptyList(),
    moments: List<MomentEntity> = emptyList(),
    onSongClick: (Song) -> Unit,
    onNavigateTab: (MoodMarkTab) -> Unit = {},
    onNavigateLibraryTab: (Int) -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onPlayMoment: (MomentEntity) -> Unit = {}
) {
    val colors = LocalMoodMarkColors.current

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 150.dp)
    ) {
        // 1. GREETING AND SUBTITLE
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = greeting,
                    style = MoodMarkTypography.screenTitle,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your music, your moments.",
                    style = MoodMarkTypography.artistName,
                    color = colors.secondaryText
                )
            }
        }

        // 2. QUICK SHORTCUTS (Responsive 2 × 2 Grid)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessCard(
                        title = "Favourite",
                        icon = Icons.Rounded.Favorite,
                        tint = colors.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateLibraryTab(4) }
                    )
                    QuickAccessCard(
                        title = "Playlists",
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        tint = colors.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateLibraryTab(3) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessCard(
                        title = "Moments",
                        icon = Icons.Rounded.Bookmark,
                        tint = colors.tertiary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(MoodMarkTab.MOMENTS) }
                    )
                    QuickAccessCard(
                        title = "History",
                        icon = Icons.Rounded.History,
                        tint = colors.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateHistory
                    )
                }
            }
        }

        // 3. RECENTLY PLAYED
        if (recentlyPlayedSongs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Recently Played")

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentlyPlayedSongs.take(10), key = { it.id }) { song ->
                            GlassCard(
                                modifier = Modifier.width(150.dp),
                                onClick = { onSongClick(song) }
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SongArtwork(
                                        song = song,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                        cornerRadius = 16
                                    )
                                    Column {
                                        Text(
                                            text = song.title,
                                            style = MoodMarkTypography.songTitle,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = song.artist,
                                            style = MoodMarkTypography.artistName,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. MADE FOR YOUR MOMENTS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Made for Your Moments",
                    actionText = "View All",
                    onActionClick = { onNavigateTab(MoodMarkTab.MOMENTS) }
                )

                if (moments.isEmpty()) {
                    GlassContainer {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                color = colors.tertiary.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = "Capture memory",
                                        tint = colors.tertiary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Capture Your Memories",
                                    style = MoodMarkTypography.songTitle,
                                    color = colors.primaryText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap the bookmark icon while playing any song to save a special moment.",
                                    style = MoodMarkTypography.artistName,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        moments.take(3).forEach { moment ->
                            GlassCard(
                                onClick = { onPlayMoment(moment) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = moment.songTitle,
                                            style = MoodMarkTypography.songTitle,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = moment.artist,
                                            style = MoodMarkTypography.artistName,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Moment at ${formatDuration(moment.position)}",
                                            style = MoodMarkTypography.label,
                                            color = colors.tertiary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(
                                        onClick = { onPlayMoment(moment) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play Moment",
                                            tint = colors.primary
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
}

@Composable
fun QuickAccessCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Surface(
                color = tint.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MoodMarkTypography.songTitle,
                color = LocalMoodMarkColors.current.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
