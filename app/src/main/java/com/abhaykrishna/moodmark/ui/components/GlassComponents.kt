package com.abhaykrishna.moodmark.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SongArtwork(
    song: Song,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 16
) {
    val context = LocalContext.current
    val colors = LocalMoodMarkColors.current

    val artwork by produceState<Bitmap?>(initialValue = null, song.id) {
        value = withContext(Dispatchers.IO) {
            var bitmap: Bitmap? = null

            // 1. Try Android MediaStore album artwork
            if (song.albumId > 0L) {
                try {
                    context.contentResolver
                        .openInputStream(song.albumArtUri)
                        ?.use { stream ->
                            bitmap = BitmapFactory.decodeStream(stream)
                        }
                } catch (_: Exception) {
                    bitmap = null
                }
            }

            // 2. Try artwork embedded inside the audio file
            if (bitmap == null) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, song.uri)
                    val embeddedArtwork = retriever.embeddedPicture
                    if (embeddedArtwork != null) {
                        bitmap = BitmapFactory.decodeByteArray(
                            embeddedArtwork,
                            0,
                            embeddedArtwork.size
                        )
                    }
                } catch (_: Exception) {
                    bitmap = null
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {}
                }
            }

            bitmap
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.35f),
                        colors.artworkPlaceholder
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork!!.asImageBitmap(),
                contentDescription = "${song.title} artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Default music artwork",
                tint = colors.primary,
                modifier = Modifier.size(42.dp)
            )
        }
    }
}


// --------------------------------------------------
// GLASS SURFACE & CONTAINER
// --------------------------------------------------

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalMoodMarkColors.current
    val surfaceModifier = modifier
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    colors.primaryText.copy(alpha = 0.10f),
                    colors.primaryText.copy(alpha = 0.03f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    colors.primary.copy(alpha = 0.3f),
                    colors.primaryText.copy(alpha = 0.08f)
                )
            ),
            shape = shape
        )
        .let {
            if (onClick != null) it.clickable(onClick = onClick) else it
        }

    Box(modifier = surfaceModifier, content = content)
}

@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    GlassSurface(modifier = modifier, shape = shape) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}


// --------------------------------------------------
// GLASS CARD
// --------------------------------------------------

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}


// --------------------------------------------------
// DESIGN SYSTEM BUTTONS & CHIPS
// --------------------------------------------------

@Composable
fun MoodMarkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true
) {
    val colors = LocalMoodMarkColors.current
    val containerColor = if (isPrimary) colors.primary else colors.primaryText.copy(alpha = 0.1f)
    val contentColor = if (isPrimary) colors.onPrimary else colors.primaryText

    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(
            text = text,
            style = MoodMarkTypography.songTitle,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MoodMarkChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoodMarkColors.current

    Surface(
        color = if (selected) colors.chipSelected else colors.chipUnselected,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) colors.tertiary.copy(alpha = 0.5f) else colors.glassBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MoodMarkTypography.label,
            color = if (selected) colors.tertiary else colors.secondaryText,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = LocalMoodMarkColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MoodMarkTypography.sectionHeading
        )
        if (actionText != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionText,
                    style = MoodMarkTypography.label,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}


// --------------------------------------------------
// GLASS MINI PLAYER
// --------------------------------------------------

@Composable
fun GlassMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val colors = LocalMoodMarkColors.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 6.dp
            )
            .height(72.dp)
            .clip(shape)
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        colors.miniPlayerSurface,
                        colors.backgroundSecondary
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.6f),
                        colors.glassBorder
                    )
                ),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),

        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Album artwork
            SongArtwork(
                song = song,
                modifier = Modifier.size(48.dp),
                cornerRadius = 10
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Song information
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                Text(
                    text = song.title,
                    style = MoodMarkTypography.songTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = song.artist,
                    style = MoodMarkTypography.artistName,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Playback controls
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier.size(40.dp)
            ) {
                Surface(
                    color = colors.primary.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next song",
                    tint = colors.primaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
