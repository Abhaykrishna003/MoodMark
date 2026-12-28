package com.abhaykrishna.moodmark.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SongArtwork(
    song: Song,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 16
) {
    val context = LocalContext.current
    val primaryColor = LocalMoodMarkColors.current.primary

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
                    retriever.setDataSource(
                        context,
                        song.uri
                    )

                    val embeddedArtwork =
                        retriever.embeddedPicture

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
                    } catch (_: Exception) {
                    }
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
                        primaryColor.copy(alpha = 0.35f),
                        Color(0xFF171020)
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
                tint = primaryColor,
                modifier = Modifier.size(42.dp)
            )
        }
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

    val cardModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.09f),
                    Color.White.copy(alpha = 0.04f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.06f)
                )
            ),
            shape = shape
        )
        .let {
            if (onClick != null) {
                it.clickable(onClick = onClick)
            } else {
                it
            }
        }

    Box(modifier = cardModifier) {

        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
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
    val primaryColor = LocalMoodMarkColors.current.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary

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
                        Color(0xFF211B2D).copy(alpha = 0.94f),
                        Color(0xFF171020).copy(alpha = 0.96f)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.6f),
                        Color.White.copy(alpha = 0.18f)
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
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = song.artist,
                    color = secondaryColor,
                    fontSize = 11.sp,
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
                    color = primaryColor.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isPlaying) "Ⅱ" else "▶",
                            color = primaryColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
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
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
