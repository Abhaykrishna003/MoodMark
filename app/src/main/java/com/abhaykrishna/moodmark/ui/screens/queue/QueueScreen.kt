package com.abhaykrishna.moodmark.ui.screens.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.playback.QueueItem
import com.abhaykrishna.moodmark.ui.components.AddSongsDialog
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.SongArtwork
import com.abhaykrishna.moodmark.ui.components.TimeFitDialog
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import kotlinx.coroutines.delay

@Composable
fun QueueScreen(
    queueItems: List<QueueItem<Song>>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    allSongs: List<Song>,
    onBack: () -> Unit,
    onSongClick: (String) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onClearUpcoming: () -> Unit,
    onAddSongs: (List<Song>) -> Unit,
    onTimeFitGenerate: (Int) -> Boolean,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    var showAddSongsDialog by remember { mutableStateOf(false) }
    var showTimeFitDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val primaryColor = LocalMoodMarkColors.current.primary
    val secondaryColor = LocalMoodMarkColors.current.secondary

    // Use rememberUpdatedState to prevent stale closures in pointerInput
    val currentQueueItems by rememberUpdatedState(queueItems)
    val currentIndexState by rememberUpdatedState(currentIndex)
    val onMoveItemState by rememberUpdatedState(onMoveItem)

    val currentQueueItem = currentQueueItems.getOrNull(currentIndexState)
    val currentSong = currentQueueItem?.item

    val upcomingItems = if (currentIndexState >= 0 && currentIndexState < currentQueueItems.size) {
        currentQueueItems.drop(currentIndexState + 1)
    } else {
        emptyList()
    }

    var draggedEntryId by remember { mutableStateOf<String?>(null) }
    var totalDragOffset by remember { mutableStateOf(0f) }
    var scrollDirection by remember { mutableStateOf(0) }

    LaunchedEffect(scrollDirection) {
        if (scrollDirection != 0) {
            while (true) {
                listState.scrollBy(scrollDirection * 18f)
                delay(16)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0912))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // TOP BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Text(
                    text = "Playing Queue",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleEnabled) primaryColor else Color(0xFFB9B1C9)
                        )
                    }
                    IconButton(onClick = onToggleRepeat) {
                        Icon(
                            imageVector = when (repeatMode) {
                                androidx.media3.common.Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne
                                else -> Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat",
                            tint = if (repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) primaryColor else Color(0xFFB9B1C9)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Scrollable Content with bottom content padding so the final queue item remains accessible
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                // CURRENTLY PLAYING SECTION (Fixed, non-draggable, visually distinct)
                if (currentSong != null) {
                    item(key = "current_playing_header") {
                        Text(
                            text = "CURRENTLY PLAYING",
                            color = primaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF2E2240).copy(alpha = 0.8f),
                                            Color(0xFF171020).copy(alpha = 0.9f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            primaryColor,
                                            primaryColor.copy(alpha = 0.3f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(22.dp)
                                )
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongArtwork(
                                    song = currentSong,
                                    modifier = Modifier.size(56.dp),
                                    cornerRadius = 14
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = currentSong.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = currentSong.artist,
                                        color = secondaryColor,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // UPCOMING QUEUE SECTION HEADER & ACTIONS
                item(key = "upcoming_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "UPCOMING (${upcomingItems.size})",
                            color = secondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (upcomingItems.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearUpcoming,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Clear", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // TIME-FIT AND ADD SONGS BUTTONS ROW
                item(key = "queue_actions_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showTimeFitDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF211B2D)
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, primaryColor.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = secondaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Time-Fit",
                                color = secondaryColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = { showAddSongsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Add Songs",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // UPCOMING ITEMS LIST (Draggable / Reorderable)
                if (upcomingItems.isEmpty()) {
                    item(key = "empty_upcoming") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No upcoming songs in queue",
                                color = Color(0xFF817990),
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(
                        items = upcomingItems,
                        key = { it.entryId }
                    ) { queueItem ->
                        val itemIndex = currentQueueItems.indexOfFirst { it.entryId == queueItem.entryId }
                        val isDragged = queueItem.entryId == draggedEntryId

                        val cardModifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                if (isDragged) {
                                    mod.background(primaryColor.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                                } else {
                                    mod
                                }
                            }

                        GlassCard(
                            modifier = cardModifier,
                            onClick = {
                                if (draggedEntryId == null) {
                                    onSongClick(queueItem.entryId)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(queueItem.entryId) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggedEntryId = queueItem.entryId
                                                totalDragOffset = 0f
                                            },
                                            onDragEnd = {
                                                draggedEntryId = null
                                                totalDragOffset = 0f
                                                scrollDirection = 0
                                            },
                                            onDragCancel = {
                                                draggedEntryId = null
                                                totalDragOffset = 0f
                                                scrollDirection = 0
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                totalDragOffset += dragAmount.y

                                                val currentList = currentQueueItems
                                                val currentIndexAtStart = currentList.indexOfFirst { it.entryId == queueItem.entryId }

                                                if (currentIndexAtStart != -1) {
                                                    val approxItemHeightPx = 80 * android.content.res.Resources.getSystem().displayMetrics.density
                                                    val calculatedTargetIndex = (currentIndexAtStart + (totalDragOffset / approxItemHeightPx).toInt())
                                                        .coerceIn(currentIndexState + 1, currentList.size - 1)

                                                    if (calculatedTargetIndex != currentIndexAtStart) {
                                                        onMoveItemState(currentIndexAtStart, calculatedTargetIndex)
                                                        totalDragOffset = 0f
                                                    }
                                                }

                                                // Auto scroll bounds
                                                val y = change.position.y
                                                val containerHeight = size.height
                                                scrollDirection = when {
                                                    y < containerHeight * 0.15f -> -1
                                                    y > containerHeight * 0.85f -> 1
                                                    else -> 0
                                                }
                                            }
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongArtwork(
                                    song = queueItem.item,
                                    modifier = Modifier.size(46.dp),
                                    cornerRadius = 10
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = queueItem.item.title,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = queueItem.item.artist,
                                        color = secondaryColor,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (itemIndex != -1) {
                                            onRemoveItem(itemIndex)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove from Queue",
                                        tint = Color(0xFF817990),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Reorder",
                                    tint = if (isDragged) primaryColor else Color(0xFF817990),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSongsDialog) {
        AddSongsDialog(
            allSongs = allSongs,
            existingQueue = currentQueueItems.map { it.item },
            onAddSongs = onAddSongs,
            onDismiss = { showAddSongsDialog = false }
        )
    }

    if (showTimeFitDialog) {
        TimeFitDialog(
            onGenerate = onTimeFitGenerate,
            onDismiss = { showTimeFitDialog = false }
        )
    }
}
