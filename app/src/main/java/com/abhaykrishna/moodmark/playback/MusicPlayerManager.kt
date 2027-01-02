package com.abhaykrishna.moodmark.playback

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import java.util.UUID

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.ui.theme.ThemePreferences

class MusicPlayerManager(
    context: Context,
    private val queueManager: QueueManager<QueueItem<Song>>
) {

    private val appContext = context.applicationContext

    private var mediaController: MediaController? = null
    private val controllerFuture: ListenableFuture<MediaController>

    private val pendingActions = mutableListOf<() -> Unit>()
    private val registeredListeners = mutableSetOf<Player.Listener>()
    private var isReleased = false

    val permissionCoordinator = QueuePermissionCoordinator()
    val queueCoordinator = PlaybackQueueCoordinator(appContext)
    val errorRecoveryHandler = PlaybackErrorRecoveryHandler()

    private var savedNormalQueue: List<QueueItem<Song>> = emptyList()
    private var savedNormalIndex: Int = 0

    private val playerListener = object : Player.Listener {

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_IDLE -> Log.d("MoodMarkPlayer", "Player idle")
                Player.STATE_BUFFERING -> Log.d("MoodMarkPlayer", "Buffering audio...")
                Player.STATE_READY -> {
                    mediaController?.let { controller ->
                        if (controller.isPlaying) {
                            errorRecoveryHandler.recordSuccessfulPlayback()
                        }
                    }
                    Log.d("MoodMarkPlayer", "Audio ready")
                }
                Player.STATE_ENDED -> {
                    exitAdHocMomentAndRestoreNormalQueue()
                    Log.d("MoodMarkPlayer", "Playback completed")
                }
            }
        }

        override fun onMediaItemTransition(
            mediaItem: MediaItem?,
            reason: Int
        ) {
            val entryId = mediaItem?.mediaId
            if (entryId == null) {
                Log.d("MoodMarkPlayer", "onMediaItemTransition: mediaId is null")
                return
            }

            if (permissionCoordinator.shouldBypassEligibility(entryId)) {
                val queue = queueManager.getQueue()
                val index = queue.indexOfFirst { it.entryId == entryId }
                if (index >= 0) {
                    queueManager.setCurrentIndex(index)
                }
                return
            }

            val queue = queueManager.getQueue()
            val index = queue.indexOfFirst { it.entryId == entryId }
            if (index >= 0) {
                val song = queue[index].item
                val themePrefs = ThemePreferences.getInstance(appContext)
                val isBlocked = themePrefs.isSongBlocked(song.id)
                val isEligible = queueCoordinator.isSongEligible(song)

                if (isBlocked || !isEligible) {
                    Log.w("MoodMarkPlayer", "Transitioned to ineligible song ${song.title} (blocked=$isBlocked, eligible=$isEligible). Skipping automatically...")
                    val controller = mediaController
                    if (controller != null) {
                        if (controller.hasNextMediaItem()) {
                            controller.seekToNextMediaItem()
                            controller.play()
                        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
                            controller.seekTo(0, 0L)
                            controller.play()
                        } else {
                            controller.stop()
                            Toast.makeText(appContext, "No eligible songs remaining in queue", Toast.LENGTH_SHORT).show()
                        }
                    }
                    return
                }

                queueManager.setCurrentIndex(index)
            } else {
                Log.w("MoodMarkPlayer", "onMediaItemTransition: Unknown mediaId $entryId")
            }
        }

        override fun onPlayerError(
            error: androidx.media3.common.PlaybackException
        ) {
            Log.e("MoodMarkPlayer", "Manager Player.Listener onPlayerError: errorCode=${error.errorCodeName}, message=${error.message}", error)
            if (isAdHocActive()) {
                Log.w("MoodMarkPlayer", "Ignoring queue error recovery during ad-hoc moment playback")
                Toast.makeText(appContext, "Playback error during moment: ${error.errorCodeName}", Toast.LENGTH_LONG).show()
                return
            }

            val controller = mediaController
            val hasNext = controller?.hasNextMediaItem() == true
            val repeatMode = controller?.repeatMode ?: 0
            val queueSize = queueManager.size()
            val currentIndex = queueManager.getCurrentIndex()

            val result = errorRecoveryHandler.handlePlaybackError(
                error.errorCode,
                hasNext,
                repeatMode,
                currentIndex,
                queueSize
            )

            Toast.makeText(appContext, result.message, if (result.shouldSkip) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()

            if (result.shouldSkip) {
                if (controller != null) {
                    if (result.targetIndex >= 0 && result.targetIndex < queueSize) {
                        queueManager.setCurrentIndex(result.targetIndex)
                        controller.seekTo(result.targetIndex, 0L)
                        controller.play()
                    } else if (hasNext) {
                        controller.seekToNextMediaItem()
                        controller.play()
                    } else if (repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
                        queueManager.setCurrentIndex(0)
                        controller.seekTo(0, 0L)
                        controller.play()
                    }
                }
            } else if (result.stopPlayback) {
                if (_isAdHocPlaybackActiveFlow.value) {
                    _isAdHocPlaybackActiveFlow.value = false
                }
                controller?.stop()
            }
        }
    }

    init {
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture.addListener({
            synchronized(this) {
                if (isReleased) {
                    try {
                        controllerFuture.get()?.release()
                    } catch (e: Exception) {}
                    return@addListener
                }
                try {
                    val controller = controllerFuture.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    registeredListeners.add(playerListener)

                    // Coordinated path: queue synchronization is driven explicitly by setPlaylist / playQueueItem / session restoration

                    val actions = pendingActions.toList()
                    pendingActions.clear()
                    actions.forEach { it() }
                    Log.d("MoodMarkPlayer", "MediaController connected and ready successfully.")
                } catch (e: Exception) {
                    Log.e("MoodMarkPlayer", "Failed to connect MediaController", e)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    private fun runWhenReady(action: () -> Unit) {
        synchronized(this) {
            if (isReleased) return
            val controller = mediaController
            if (controller != null) {
                action()
            } else {
                pendingActions.add(action)
            }
        }
    }

    private fun createMediaItem(queueItem: QueueItem<Song>): MediaItem {
        val song = queueItem.item
        val extras = android.os.Bundle().apply {
            putLong("song_id", song.id)
            putString("song_title", song.title)
            putString("song_artist", song.artist)
            putString("song_album", song.album)
            putLong("song_album_id", song.albumId)
            putString("song_uri", song.uri.toString())
            putLong("song_duration", song.duration)
            putBoolean("song_is_music", song.isMusic)
        }
        return MediaItem.Builder()
            .setUri(song.uri)
            .setMediaId(queueItem.entryId)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setArtworkUri(song.albumArtUri)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun syncPlayerQueuePreservingState() {
        val controller = mediaController ?: return
        val currentQueueItem = queueManager.getCurrentItem()
        val currentPos = controller.currentPosition.coerceAtLeast(0L)
        val wasPlaying = controller.isPlaying

        val queueItems = queueManager.getQueue()
        val mediaItems = queueItems.map { createMediaItem(it) }

        val targetIndex = queueItems.indexOfFirst { it.entryId == currentQueueItem?.entryId }.coerceAtLeast(0)
        controller.setMediaItems(mediaItems, targetIndex, if (currentPos > 0) currentPos else C.TIME_UNSET)
        controller.prepare()
        if (wasPlaying) {
            controller.play()
        }
    }

    fun setPlaylist(songs: List<Song>) {
        permissionCoordinator.clear()
        if (_isAdHocPlaybackActiveFlow.value) {
            _isAdHocPlaybackActiveFlow.value = false
        }
        val eligibleSongs = queueCoordinator.filterEligibleSongs(songs)
        val queueItems = eligibleSongs.map { QueueItem(item = it) }
        queueManager.setQueue(queueItems)
        runWhenReady {
            syncPlayerQueuePreservingState()
        }
        Log.d("MoodMarkPlayer", "Queue loaded: ${eligibleSongs.size} songs (${songs.size - eligibleSongs.size} excluded/blocked)")
    }

    fun pruneQueueForMusicOnly() {
        val queue = queueManager.getQueue()
        if (queue.isEmpty()) return

        val currentIndex = queueManager.getCurrentIndex()
        val updatedItems = queue.filterIndexed { index, qi ->
            if (index == currentIndex) return@filterIndexed true
            queueCoordinator.isSongEligible(qi.item)
        }

        if (updatedItems.size != queue.size) {
            val currentItem = queueManager.getCurrentItem()
            val removedEntryIds = queue.map { it.entryId }.toSet() - updatedItems.map { it.entryId }.toSet()
            permissionCoordinator.removeTargets(removedEntryIds)

            val newIndex = updatedItems.indexOfFirst { it.entryId == currentItem?.entryId }
            if (newIndex >= 0) {
                queueManager.setQueue(updatedItems)
                queueManager.setCurrentIndex(newIndex)
            } else {
                Log.e("MoodMarkPlayer", "pruneQueueForMusicOnly: currentItem not found in updated items - sync failure")
                return
            }

            runWhenReady {
                val controller = mediaController ?: return@runWhenReady
                for (entryId in removedEntryIds) {
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == entryId) {
                            controller.removeMediaItem(i)
                            break
                        }
                    }
                }
            }
            Log.d("MoodMarkPlayer", "Pruned queue for Music Only change: ${updatedItems.size} items remaining, removed ${removedEntryIds.size} ineligible items")
        }
    }

    fun addToQueue(song: Song) {
        val themePrefs = ThemePreferences.getInstance(appContext)
        if (themePrefs.isSongBlocked(song.id)) return
        if (!queueCoordinator.isSongEligible(song)) return

        val queueItem = QueueItem(item = song)
        queueManager.addToQueue(queueItem)
        runWhenReady {
            val mediaItem = createMediaItem(queueItem)
            mediaController?.addMediaItem(mediaItem)
        }
        Log.d("MoodMarkPlayer", "Added to queue: ${song.title}")
    }

    fun playNext(song: Song) {
        val themePrefs = ThemePreferences.getInstance(appContext)
        if (themePrefs.isSongBlocked(song.id)) return

        val queueItem = QueueItem(item = song)
        permissionCoordinator.addManualTarget(queueItem.entryId)
        queueManager.playNext(queueItem)
        runWhenReady {
            try {
                val controller = mediaController ?: run {
                    permissionCoordinator.removeTarget(queueItem.entryId)
                    return@runWhenReady
                }
                val mediaItem = createMediaItem(queueItem)
                val insertIndex = if (controller.shuffleModeEnabled) {
                    val nextIdx = controller.nextMediaItemIndex
                    if (nextIdx != C.INDEX_UNSET) nextIdx else (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
                } else {
                    queueManager.getCurrentIndex() + 1
                }
                controller.addMediaItem(insertIndex.coerceAtMost(controller.mediaItemCount), mediaItem)
            } catch (e: Exception) {
                permissionCoordinator.removeTarget(queueItem.entryId)
                Log.e("MoodMarkPlayer", "Failed in playNext", e)
            }
        }
        Log.d("MoodMarkPlayer", "Playing next: ${song.title}")
    }

    fun blockSongAndRemoveFromQueue(songId: Long, isNever: Boolean) {
        val themePrefs = ThemePreferences.getInstance(appContext)
        if (isNever) {
            themePrefs.blockSongNever(songId)
        } else {
            themePrefs.blockSongNotNow(songId)
        }

        runWhenReady {
            val controller = mediaController ?: return@runWhenReady
            val queue = queueManager.getQueue()
            queue.forEach { qi ->
                if (qi.item.id == songId) {
                    permissionCoordinator.removeTarget(qi.entryId)
                }
            }

            val currentSong = getCurrentSong()
            val currentSongId = currentSong?.id

            if (currentSongId == songId) {
                val currentIndex = queueManager.getCurrentIndex()
                val currentQueueItem = queueManager.getCurrentItem()
                val entryIdToRemove = currentQueueItem?.entryId

                var nextEligibleIndex = -1
                for (i in (currentIndex + 1) until queue.size) {
                    if (queueCoordinator.isSongEligible(queue[i].item)) {
                        nextEligibleIndex = i
                        break
                    }
                }

                if (nextEligibleIndex == -1 && controller.repeatMode == Player.REPEAT_MODE_ALL) {
                    for (i in 0 until currentIndex) {
                        if (queueCoordinator.isSongEligible(queue[i].item)) {
                            nextEligibleIndex = i
                            break
                        }
                    }
                }

                if (entryIdToRemove != null) {
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == entryIdToRemove) {
                            controller.removeMediaItem(i)
                            break
                        }
                    }
                }

                queueManager.removeAt(currentIndex)

                if (nextEligibleIndex != -1) {
                    val adjustedIndex = if (nextEligibleIndex > currentIndex) nextEligibleIndex - 1 else nextEligibleIndex
                    val targetEntryId = queue.getOrNull(adjustedIndex)?.entryId ?: queue.getOrNull(0)?.entryId

                    var targetTimelineIndex = -1
                    if (targetEntryId != null) {
                        for (i in 0 until controller.mediaItemCount) {
                            if (controller.getMediaItemAt(i).mediaId == targetEntryId) {
                                targetTimelineIndex = i
                                break
                            }
                        }
                    }

                    if (targetTimelineIndex >= 0) {
                        controller.seekTo(targetTimelineIndex, 0L)
                        controller.play()
                    } else if (controller.hasNextMediaItem()) {
                        controller.seekToNextMediaItem()
                        controller.play()
                    } else {
                        controller.stop()
                        Toast.makeText(appContext, "No eligible songs remaining in queue", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    controller.stop()
                    queueManager.clearQueue()
                    syncPlayerQueuePreservingState()
                    Toast.makeText(appContext, "No eligible songs remaining in queue", Toast.LENGTH_SHORT).show()
                }
            } else {
                val indicesToRemove = mutableListOf<Int>()
                queue.forEachIndexed { idx, qi ->
                    if (qi.item.id == songId) {
                        indicesToRemove.add(idx)
                    }
                }
                if (indicesToRemove.isNotEmpty()) {
                    indicesToRemove.sortedDescending().forEach { idx ->
                        val itemToRemove = queue.getOrNull(idx)
                        if (queueManager.removeAt(idx)) {
                            for (i in 0 until controller.mediaItemCount) {
                                if (controller.getMediaItemAt(i).mediaId == itemToRemove?.entryId) {
                                    controller.removeMediaItem(i)
                                    break
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun removeFromQueue(index: Int) {
        val itemToRemove = queueManager.getQueue().getOrNull(index)
        itemToRemove?.let { permissionCoordinator.removeTarget(it.entryId) }
        if (queueManager.removeAt(index)) {
            runWhenReady {
                mediaController?.let { controller ->
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == itemToRemove?.entryId) {
                            controller.removeMediaItem(i)
                            break
                        }
                    }
                }
            }
        }
    }

    fun clearUpcomingQueue() {
        val upcoming = queueManager.getUpcomingItems()
        upcoming.forEach { permissionCoordinator.removeTarget(it.entryId) }
        queueManager.clearUpcoming()
        runWhenReady {
            mediaController?.let { controller ->
                val currentIdx = controller.currentMediaItemIndex
                val count = controller.mediaItemCount
                if (currentIdx >= 0 && count > currentIdx + 1) {
                    controller.removeMediaItems(currentIdx + 1, count)
                }
            }
        }
    }

    fun setTimeFitQueue(songs: List<Song>) {
        val eligibleSongs = queueCoordinator.filterEligibleSongs(songs)
        val queueItems = eligibleSongs.map { QueueItem(item = it) }
        val currentPlayingEntry = queueManager.getCurrentItem()

        val oldUpcoming = queueManager.getUpcomingItems()
        oldUpcoming.forEach { permissionCoordinator.removeTarget(it.entryId) }

        queueManager.setTimeFitUpcoming(queueItems)

        runWhenReady {
            try {
                val controller = mediaController ?: return@runWhenReady
                if (!controller.availableCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
                    Log.e("MoodMarkPlayer", "COMMAND_CHANGE_MEDIA_ITEMS not available")
                    Toast.makeText(appContext, "Cannot update queue: Operation not allowed", Toast.LENGTH_SHORT).show()
                    return@runWhenReady
                }

                val currentEntryId = currentPlayingEntry?.entryId
                if (currentEntryId != null && controller.mediaItemCount > 0) {
                    var currIndex = -1
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == currentEntryId) {
                            currIndex = i
                            break
                        }
                    }

                    if (currIndex >= 0) {
                        if (currIndex > 0) {
                            controller.removeMediaItems(0, currIndex)
                        }
                        if (controller.mediaItemCount > 1) {
                            controller.removeMediaItems(1, controller.mediaItemCount)
                        }
                        val newUpcomingMediaItems = queueItems.map { createMediaItem(it) }
                        if (newUpcomingMediaItems.isNotEmpty()) {
                            controller.addMediaItems(newUpcomingMediaItems)
                        }
                        return@runWhenReady
                    }
                }
                syncPlayerQueuePreservingState()
            } catch (e: Exception) {
                Log.e("MoodMarkPlayer", "Exception in setTimeFitQueue", e)
                Toast.makeText(appContext, "Error updating queue", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun clearQueue() {
        permissionCoordinator.clear()
        if (_isAdHocPlaybackActiveFlow.value) {
            _isAdHocPlaybackActiveFlow.value = false
        }
        PlaybackService.adHocNormalQueueBackup = null
        queueManager.clearQueue()
        runWhenReady {
            mediaController?.clearMediaItems()
        }
    }

    private var isReordering = false

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (isReordering) return
        val initialQueue = queueManager.getQueue()
        val itemToMove = initialQueue.getOrNull(fromIndex) ?: return
        val targetItem = initialQueue.getOrNull(toIndex) ?: return
        if (fromIndex == toIndex) return

        isReordering = true
        runWhenReady {
            try {
                val controller = mediaController ?: run {
                    isReordering = false
                    return@runWhenReady
                }

                if (!controller.availableCommands.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS)) {
                    Log.e("MoodMarkPlayer", "COMMAND_CHANGE_MEDIA_ITEMS not available")
                    Toast.makeText(appContext, "Cannot reorder queue: Operation not allowed", Toast.LENGTH_SHORT).show()
                    isReordering = false
                    return@runWhenReady
                }

                val currentQueue = queueManager.getQueue()
                val currentFromIndex = currentQueue.indexOfFirst { it.entryId == itemToMove.entryId }
                val currentToIndex = currentQueue.indexOfFirst { it.entryId == targetItem.entryId }

                if (currentFromIndex < 0 || currentToIndex < 0 || currentFromIndex == currentToIndex) {
                    Log.w("MoodMarkPlayer", "Stale move operation rejected")
                    isReordering = false
                    return@runWhenReady
                }

                if (controller.mediaItemCount != currentQueue.size) {
                    Log.w("MoodMarkPlayer", "Pre-move timeline mismatch: controller size (${controller.mediaItemCount}) != queue size (${currentQueue.size})")
                    isReordering = false
                    return@runWhenReady
                }

                var timelineFrom = -1
                var timelineTo = -1
                for (i in 0 until controller.mediaItemCount) {
                    val mediaId = controller.getMediaItemAt(i).mediaId
                    if (mediaId == itemToMove.entryId) {
                        timelineFrom = i
                    }
                    if (mediaId == targetItem.entryId) {
                        timelineTo = i
                    }
                }

                if (timelineFrom < 0 || timelineTo < 0) {
                    Log.e("MoodMarkPlayer", "EntryIds not found in MediaController timeline")
                    Toast.makeText(appContext, "Failed to update playback timeline", Toast.LENGTH_SHORT).show()
                    isReordering = false
                    return@runWhenReady
                }

                val originalShuffle = controller.shuffleModeEnabled
                val originalRepeat = controller.repeatMode
                val currentMediaId = controller.currentMediaItem?.mediaId
                val currentPos = controller.currentPosition.coerceAtLeast(0L)
                val wasPlaying = controller.playWhenReady

                if (originalShuffle) {
                    controller.shuffleModeEnabled = false
                    Toast.makeText(appContext, "Shuffle disabled to preserve your custom queue order.", Toast.LENGTH_SHORT).show()
                }

                val moved = queueManager.moveItem(currentFromIndex, currentToIndex)
                if (!moved) {
                    Log.e("MoodMarkPlayer", "Failed to update logical queue via QueueManager")
                    Toast.makeText(appContext, "Failed to reorder queue", Toast.LENGTH_SHORT).show()
                    if (originalShuffle) controller.shuffleModeEnabled = true
                    isReordering = false
                    return@runWhenReady
                }

                controller.moveMediaItem(timelineFrom, timelineTo)

                if (controller.currentMediaItem?.mediaId != currentMediaId && currentMediaId != null) {
                    var targetIdx = -1
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == currentMediaId) {
                            targetIdx = i
                            break
                        }
                    }
                    if (targetIdx >= 0) {
                        controller.seekTo(targetIdx, currentPos)
                    }
                } else if (currentPos > 0 && kotlin.math.abs(controller.currentPosition - currentPos) > 500L) {
                    controller.seekTo(controller.currentMediaItemIndex, currentPos)
                }

                if (controller.playWhenReady != wasPlaying) {
                    controller.playWhenReady = wasPlaying
                }

                if (controller.repeatMode != originalRepeat) {
                    controller.repeatMode = originalRepeat
                }

                val updatedQueue = queueManager.getQueue()
                var timelineMatched = (controller.mediaItemCount == updatedQueue.size)
                if (timelineMatched) {
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId != updatedQueue[i].entryId) {
                            timelineMatched = false
                            break
                        }
                    }
                }

                if (!timelineMatched) {
                    Log.e("MoodMarkPlayer", "MediaController timeline verification failed after reorder")
                    Toast.makeText(appContext, "Queue synchronization warning: timeline mismatch", Toast.LENGTH_SHORT).show()
                } else {
                    Log.d("MoodMarkPlayer", "Successfully reordered queue and verified timeline synchronization")
                }
            } catch (e: Exception) {
                Log.e("MoodMarkPlayer", "Exception during moveQueueItem", e)
                Toast.makeText(appContext, "Error reordering queue", Toast.LENGTH_SHORT).show()
            } finally {
                isReordering = false
            }
        }
    }

    fun getQueue(): List<Song> = queueManager.getQueue().map { it.item }
    fun getQueueItems(): List<QueueItem<Song>> = queueManager.getQueue()
    fun getQueueItemsFlow() = queueManager.queueFlow
    fun getQueueFlow() = queueManager.queueFlow.map { list -> list.map { it.item } }
    fun getCurrentIndexFlow() = queueManager.currentIndexFlow

    fun getCurrentQueueIndex(): Int = queueManager.getCurrentIndex()

    fun getCurrentSong(): Song? = queueManager.getCurrentItem()?.item

    private val _isAdHocPlaybackActiveFlow = MutableStateFlow(false)
    val isAdHocPlaybackActiveFlow: StateFlow<Boolean> = _isAdHocPlaybackActiveFlow.asStateFlow()

    fun isAdHocActive(): Boolean = _isAdHocPlaybackActiveFlow.value

    internal fun resolveCurrentSongFromMediaItem(mediaItem: MediaItem?): Song? {
        if (mediaItem == null) return null
        val entryId = mediaItem.mediaId
        val queue = queueManager.getQueue()
        val index = queue.indexOfFirst { it.entryId == entryId }
        if (index >= 0) {
            return queue[index].item
        }

        val extras = mediaItem.mediaMetadata.extras
        val isAdHoc = extras?.getBoolean("is_ad_hoc_moment", false) == true || _isAdHocPlaybackActiveFlow.value
        if (isAdHoc && extras != null) {
            val songId = extras.getLong("song_id", 0L)
            if (songId <= 0L) return null

            val title = extras.getString("song_title") ?: mediaItem.mediaMetadata.title?.toString() ?: return null
            val artist = extras.getString("song_artist") ?: mediaItem.mediaMetadata.artist?.toString() ?: "Unknown"
            if (title.isBlank() || artist.isBlank()) return null

            val album = extras.getString("song_album") ?: mediaItem.mediaMetadata.albumTitle?.toString() ?: "Unknown Album"
            val albumId = extras.getLong("song_album_id", 0L)
            val uriStr = extras.getString("song_uri") ?: ""
            if (uriStr.isBlank()) return null
            val parsedUri = try {
                Uri.parse(uriStr)
            } catch (e: Exception) {
                return null
            }
            if (parsedUri.scheme.isNullOrBlank()) return null

            val duration = extras.getLong("song_duration", 0L)

            val isMusic = if (extras.containsKey("song_is_music")) {
                extras.getBoolean("song_is_music")
            } else {
                true
            }

            val artworkUri = mediaItem.mediaMetadata.artworkUri
            val standardAlbumArtUri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val customArt = if (artworkUri != null && artworkUri != standardAlbumArtUri) artworkUri else null

            return Song(
                id = songId,
                title = title,
                artist = artist,
                album = album,
                albumId = albumId,
                duration = duration,
                uri = parsedUri,
                isMusic = isMusic,
                customArtworkUri = customArt
            )
        }
        return null
    }

    fun exitAdHocMomentAndRestoreNormalQueue() {
        if (_isAdHocPlaybackActiveFlow.value) {
            _isAdHocPlaybackActiveFlow.value = false
            PlaybackService.adHocNormalQueueBackup = null
            if (savedNormalQueue.isNotEmpty()) {
                queueManager.setQueue(savedNormalQueue, savedNormalIndex)
                runWhenReady {
                    syncPlayerQueuePreservingState()
                }
            }
        }
    }

    fun playMomentAdHoc(moment: MomentEntity, song: Song?, uri: Uri, position: Long) {
        playMomentAdHoc(moment, uri, position)
    }

    fun playMomentAdHoc(moment: MomentEntity, uri: Uri, position: Long) {
        Log.d("MoodMarkPlayer", "Playing ad-hoc moment for song: ${moment.songTitle}")
        runWhenReady {
            try {
                val controller = mediaController ?: return@runWhenReady
                if (!_isAdHocPlaybackActiveFlow.value) {
                    savedNormalQueue = queueManager.getQueue()
                    savedNormalIndex = queueManager.getCurrentIndex()
                    PlaybackService.adHocNormalQueueBackup = Pair(savedNormalQueue, savedNormalIndex)
                }
                _isAdHocPlaybackActiveFlow.value = true

                val extras = android.os.Bundle().apply {
                    putLong("song_id", moment.songId)
                    putString("song_title", moment.songTitle)
                    putString("song_artist", moment.artist)
                    putString("song_album", "")
                    putLong("song_album_id", moment.albumId)
                    putString("song_uri", uri.toString())
                    putLong("song_duration", 0L)
                    putBoolean("is_ad_hoc_moment", true)
                }

                val mediaItem = MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(UUID.randomUUID().toString())
                    .setMediaMetadata(
                        androidx.media3.common.MediaMetadata.Builder()
                            .setTitle(moment.songTitle)
                            .setArtist(moment.artist)
                            .setArtworkUri(ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), moment.albumId))
                            .setExtras(extras)
                            .build()
                    )
                    .build()

                controller.setMediaItem(mediaItem)
                controller.prepare()
                controller.seekTo(position.coerceAtLeast(0L))
                controller.play()
            } catch (exception: Exception) {
                _isAdHocPlaybackActiveFlow.value = false
                PlaybackService.adHocNormalQueueBackup = null
                Log.e("MoodMarkPlayer", "Unable to start moment playback", exception)
                Toast.makeText(appContext, "Unable to play this moment", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun play(song: Song) {
        val themePrefs = ThemePreferences.getInstance(appContext)
        if (themePrefs.isSongBlocked(song.id)) {
            Log.w("MoodMarkPlayer", "Attempted to play blocked song: ${song.title}")
            Toast.makeText(appContext, "This song is blocked", Toast.LENGTH_SHORT).show()
            return
        }
        Log.d("MoodMarkPlayer", "play(song) invoked: title='${song.title}', id=${song.id}, uri='${song.uri}'")
        exitAdHocMomentAndRestoreNormalQueue()

        runWhenReady {
            var newItemEntryId: String? = null
            try {
                val controller = mediaController ?: run {
                    Log.e("MoodMarkPlayer", "play(song) aborted: mediaController is null")
                    return@runWhenReady
                }
                val queue = queueManager.getQueue()
                val queueItem = queue.firstOrNull { it.item.id == song.id }

                if (queueItem == null) {
                    val newItem = QueueItem(item = song)
                    newItemEntryId = newItem.entryId
                    permissionCoordinator.addManualTarget(newItem.entryId)
                    queueManager.addToQueue(newItem)
                    controller.addMediaItem(createMediaItem(newItem))
                    val timelineIndex = controller.mediaItemCount - 1
                    queueManager.setCurrentIndex(queueManager.size() - 1)
                    controller.seekTo(timelineIndex, 0L)
                } else {
                    playQueueItem(queueItem.entryId)
                    return@runWhenReady
                }
                controller.prepare()
                controller.play()
            } catch (exception: Exception) {
                newItemEntryId?.let { permissionCoordinator.removeTarget(it) }
                Log.e("MoodMarkPlayer", "Exception in play(song): ${exception.message}", exception)
                Toast.makeText(appContext, "Unable to play this song: ${exception.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun playQueueItem(entryId: String) {
        exitAdHocMomentAndRestoreNormalQueue()
        permissionCoordinator.addManualTarget(entryId)
        runWhenReady {
            try {
                val controller = mediaController ?: run {
                    permissionCoordinator.removeTarget(entryId)
                    return@runWhenReady
                }
                val queue = queueManager.getQueue()
                val index = queue.indexOfFirst { it.entryId == entryId }
                if (index >= 0) {
                    val song = queue[index].item
                    val themePrefs = ThemePreferences.getInstance(appContext)
                    if (themePrefs.isSongBlocked(song.id)) {
                        permissionCoordinator.removeTarget(entryId)
                        Log.w("MoodMarkPlayer", "Attempted to play blocked queue item: ${song.title}")
                        Toast.makeText(appContext, "This song is blocked", Toast.LENGTH_SHORT).show()
                        return@runWhenReady
                    }
                    queueManager.setCurrentIndex(index)
                    var timelineIndex = -1
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId == entryId) {
                            timelineIndex = i
                            break
                        }
                    }
                    if (timelineIndex >= 0) {
                        controller.seekTo(timelineIndex, 0L)
                    } else {
                        controller.seekTo(index.coerceAtLeast(0), 0L)
                    }
                    controller.prepare()
                    controller.play()
                } else {
                    permissionCoordinator.removeTarget(entryId)
                    Log.w("MoodMarkPlayer", "playQueueItem: entryId $entryId no longer exists in queue")
                }
            } catch (e: Exception) {
                permissionCoordinator.removeTarget(entryId)
                Log.e("MoodMarkPlayer", "Failed to play queue item", e)
            }
        }
    }

    fun playQueueItemAtPosition(entryId: String, position: Long) {
        playQueueItemAtPosition(entryId, position, true)
    }

    fun playQueueItemAtPosition(entryId: String, position: Long, isPlaying: Boolean) {
        exitAdHocMomentAndRestoreNormalQueue()
        permissionCoordinator.addManualTarget(entryId)
        runWhenReady {
            try {
                val controller = mediaController ?: run {
                    permissionCoordinator.removeTarget(entryId)
                    return@runWhenReady
                }
                val queue = queueManager.getQueue()
                val index = queue.indexOfFirst { it.entryId == entryId }
                if (index < 0) {
                    permissionCoordinator.removeTarget(entryId)
                    Log.w("MoodMarkPlayer", "playQueueItemAtPosition: entryId $entryId no longer exists in queue")
                    return@runWhenReady
                }

                val song = queue[index].item
                val themePrefs = ThemePreferences.getInstance(appContext)
                if (themePrefs.isSongBlocked(song.id)) {
                    permissionCoordinator.removeTarget(entryId)
                    Log.w("MoodMarkPlayer", "Attempted to play blocked queue item: ${song.title}")
                    Toast.makeText(appContext, "This song is blocked", Toast.LENGTH_SHORT).show()
                    return@runWhenReady
                }

                queueManager.setCurrentIndex(index)

                val expectedQueue = queueManager.getQueue()
                var isTimelineSynced = controller.mediaItemCount == expectedQueue.size
                if (isTimelineSynced) {
                    for (i in 0 until controller.mediaItemCount) {
                        if (controller.getMediaItemAt(i).mediaId != expectedQueue[i].entryId) {
                            isTimelineSynced = false
                            break
                        }
                    }
                }

                if (!isTimelineSynced && expectedQueue.isNotEmpty()) {
                    Log.d("MoodMarkPlayer", "playQueueItemAtPosition: Controller timeline empty or inconsistent with queue, synchronizing...")
                    val mediaItems = expectedQueue.map { createMediaItem(it) }
                    controller.setMediaItems(mediaItems, index, C.TIME_UNSET)
                }

                var timelineIndex = -1
                for (i in 0 until controller.mediaItemCount) {
                    if (controller.getMediaItemAt(i).mediaId == entryId) {
                        timelineIndex = i
                        break
                    }
                }

                if (timelineIndex < 0) {
                    permissionCoordinator.removeTarget(entryId)
                    Log.e("MoodMarkPlayer", "playQueueItemAtPosition: entryId $entryId not found in MediaController timeline")
                    return@runWhenReady
                }

                val targetPos = position.coerceAtLeast(0L)
                controller.playWhenReady = isPlaying

                var hasRestored = false
                val readinessListener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (!hasRestored && playbackState == Player.STATE_READY) {
                            if (controller.currentMediaItem?.mediaId == entryId) {
                                hasRestored = true
                                synchronized(this@MusicPlayerManager) {
                                    controller.removeListener(this)
                                    registeredListeners.remove(this)
                                }
                                controller.seekTo(timelineIndex, targetPos)
                            }
                        }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        if (!hasRestored && mediaItem?.mediaId == entryId) {
                            if (controller.playbackState == Player.STATE_READY) {
                                hasRestored = true
                                synchronized(this@MusicPlayerManager) {
                                    controller.removeListener(this)
                                    registeredListeners.remove(this)
                                }
                                controller.seekTo(timelineIndex, targetPos)
                            }
                        }
                    }
                }

                synchronized(this) {
                    registeredListeners.add(readinessListener)
                    controller.addListener(readinessListener)
                }

                controller.seekTo(timelineIndex, C.TIME_UNSET)
                controller.prepare()

                if (controller.playbackState == Player.STATE_READY && controller.currentMediaItem?.mediaId == entryId) {
                    if (!hasRestored) {
                        hasRestored = true
                        synchronized(this) {
                            controller.removeListener(readinessListener)
                            registeredListeners.remove(readinessListener)
                        }
                        controller.seekTo(timelineIndex, targetPos)
                    }
                }
            } catch (e: Exception) {
                permissionCoordinator.removeTarget(entryId)
                Log.e("MoodMarkPlayer", "Failed to play queue item at position", e)
            }
        }
    }

    fun pause() {
        runWhenReady {
            mediaController?.pause()
        }
    }

    fun resume() {
        runWhenReady {
            mediaController?.play()
        }
    }

    fun next() {
        if (_isAdHocPlaybackActiveFlow.value) return
        runWhenReady {
            mediaController?.let { controller ->
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                    controller.play()
                }
            }
        }
    }

    fun previous() {
        if (_isAdHocPlaybackActiveFlow.value) return
        runWhenReady {
            mediaController?.let { controller ->
                if (controller.hasPreviousMediaItem()) {
                    controller.seekToPreviousMediaItem()
                    controller.play()
                } else {
                    controller.seekTo(0L)
                }
            }
        }
    }

    fun isPlaying(): Boolean {
        return mediaController?.isPlaying == true
    }

    fun getCurrentPosition(): Long {
        return mediaController?.currentPosition ?: 0L
    }

    fun getDuration(): Long {
        return mediaController?.duration ?: C.TIME_UNSET
    }

    fun seekTo(position: Long) {
        runWhenReady {
            mediaController?.seekTo(position)
        }
    }

    fun toggleShuffle() {
        runWhenReady {
            mediaController?.let { controller ->
                controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            }
        }
    }

    fun isShuffleEnabled(): Boolean {
        return mediaController?.shuffleModeEnabled == true
    }

    fun cycleRepeatMode() {
        runWhenReady {
            mediaController?.let { controller ->
                controller.repeatMode = when (controller.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
    }

    fun getRepeatMode(): Int {
        return mediaController?.repeatMode ?: Player.REPEAT_MODE_OFF
    }

    @androidx.annotation.OptIn(
        androidx.media3.common.util.UnstableApi::class
    )
    fun getAudioSessionId(): Int {
        return mediaController?.audioSessionId ?: 0
    }

    fun release() {
        synchronized(this) {
            if (isReleased) return
            isReleased = true
            _isAdHocPlaybackActiveFlow.value = false
            permissionCoordinator.clear()
            pendingActions.clear()
            mediaController?.let { controller ->
                registeredListeners.forEach { controller.removeListener(it) }
            }
            registeredListeners.clear()
            MediaController.releaseFuture(controllerFuture)
            mediaController = null
        }
    }

    fun setPlaybackListener(
        onPlayingChanged: (Boolean) -> Unit
    ) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlayingChanged(isPlaying)
            }
        }
        synchronized(this) {
            if (isReleased) return
            registeredListeners.add(listener)
            mediaController?.addListener(listener) ?: run {
                pendingActions.add {
                    if (!isReleased) {
                        mediaController?.addListener(listener)
                    }
                }
            }
        }
    }

    fun setCurrentSongListener(
        onSongChanged: (Song?) -> Unit
    ) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                onSongChanged(resolveCurrentSongFromMediaItem(mediaItem))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    mediaController?.let { controller ->
                        onSongChanged(resolveCurrentSongFromMediaItem(controller.currentMediaItem))
                    }
                }
            }
        }
        synchronized(this) {
            if (isReleased) return
            registeredListeners.add(listener)
            mediaController?.addListener(listener) ?: run {
                pendingActions.add {
                    if (!isReleased) {
                        mediaController?.addListener(listener)
                    }
                }
            }
        }
    }
}
