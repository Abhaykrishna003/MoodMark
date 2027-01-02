package com.abhaykrishna.moodmark.playback

import android.net.Uri
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.repository.MusicClassifier
import java.util.UUID

sealed class UserPlaybackOperation {
    val operationId: String = UUID.randomUUID().toString()

    data class AddToQueue(val song: Song) : UserPlaybackOperation()
    data class PlayNext(val song: Song) : UserPlaybackOperation()
    data class RemoveFromQueue(val index: Int) : UserPlaybackOperation()
    object ClearUpcoming : UserPlaybackOperation()
    data class SetTimeFitQueue(val songs: List<Song>) : UserPlaybackOperation()
    data class SetPlaylist(val songs: List<Song>) : UserPlaybackOperation()
    object ClearQueue : UserPlaybackOperation()
    data class MoveQueueItem(val from: Int, val to: Int) : UserPlaybackOperation()
    data class PlaySong(val song: Song) : UserPlaybackOperation()
    data class PlayQueueEntry(val entryId: String) : UserPlaybackOperation()
}

enum class OperationStatus {
    PENDING, COMPLETED, FAILED, REJECTED
}

data class QueuedOperation(
    val id: String = UUID.randomUUID().toString(),
    val operation: UserPlaybackOperation,
    var status: OperationStatus = OperationStatus.PENDING,
    var failureReason: String? = null
)

enum class InitializationState {
    WAITING_FOR_CONTROLLER,
    RESTORING_FROM_SERVICE,
    TIMELINE_RECONSTRUCTION_FAILED,
    INITIALIZING_LIBRARY,
    READY
}

class PlaybackInitializationCoordinator(
    private val musicClassifier: (title: String, artist: String, album: String, uriStr: String, duration: Long) -> Boolean = { title, artist, album, uriStr, duration ->
        val parsed = try { Uri.parse(uriStr) } catch (e: Exception) { null }
        MusicClassifier.isGenuineMusic(
            title = title,
            artist = artist,
            album = album,
            displayName = parsed?.lastPathSegment ?: "",
            mimeType = "",
            relativePath = "",
            dataUriPath = uriStr,
            isMusicFlag = true, // Pass true for missing metadata so classifier can inspect genuine keyword/path rules
            duration = duration,
            manualOverride = null
        )
    }
) {
    var state: InitializationState = InitializationState.WAITING_FOR_CONTROLLER
        private set

    private val pendingOperations = mutableListOf<QueuedOperation>()

    fun bufferOperation(operation: UserPlaybackOperation) {
        if (state != InitializationState.TIMELINE_RECONSTRUCTION_FAILED) {
            // Allow identical intentional operations (unique QueuedOperation instances preserve them independently)
            pendingOperations.add(QueuedOperation(operation = operation))
        }
    }

    fun getPendingOperations(): List<QueuedOperation> {
        return pendingOperations.filter { it.status == OperationStatus.PENDING }
    }

    fun markOperationCompleted(queuedOp: QueuedOperation) {
        queuedOp.status = OperationStatus.COMPLETED
    }

    fun markOperationFailed(queuedOp: QueuedOperation, reason: String) {
        queuedOp.status = OperationStatus.FAILED
        queuedOp.failureReason = reason
    }

    fun clearPendingOperations() {
        pendingOperations.clear()
    }

    data class ReconstructedTimelineResult(
        val items: List<QueueItem<Song>>,
        val currentIndex: Int,
        val success: Boolean,
        val isAdHocMomentOnly: Boolean = false,
        val failureReason: String? = null
    )

    fun validateAndReconstructTimeline(
        mediaItemCount: Int,
        currentMediaItemIndex: Int,
        mediaItemProvider: (Int) -> MediaItemInfo
    ): ReconstructedTimelineResult {
        if (mediaItemCount <= 0) {
            return ReconstructedTimelineResult(emptyList(), -1, false, false, "Empty timeline")
        }

        val reconstructed = mutableListOf<QueueItem<Song>>()
        val seenEntryIds = mutableSetOf<String>()
        var resolvedCurrentIndex = -1
        var allAreAdHoc = true

        for (i in 0 until mediaItemCount) {
            val info = mediaItemProvider(i)

            if (info.isAdHocMoment) {
                continue
            } else {
                allAreAdHoc = false
            }

            // Validate Entry ID: non-blank and unique across queue
            if (info.entryId.isBlank() || !seenEntryIds.add(info.entryId)) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Invalid or duplicate entryId: ${info.entryId}")
            }

            // Validate Song ID: must be positive (> 0)
            if (info.songId <= 0L) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Invalid songId: ${info.songId}")
            }

            // Validate URI: non-blank, valid scheme structure supporting content, file, or android.resource
            if (info.uriStr.isBlank()) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Blank URI for songId: ${info.songId}")
            }
            val parsedUri = try {
                Uri.parse(info.uriStr)
            } catch (e: Exception) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Malformed URI: ${info.uriStr}")
            }
            val scheme = parsedUri.scheme?.lowercase()
            if (scheme == null || (scheme != "content" && scheme != "file" && scheme != "android.resource")) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Unsupported or missing URI scheme: ${info.uriStr}")
            }

            // Required metadata: title and artist according to app requirements
            val title = info.title
            val artist = info.artist
            if (title.isBlank() || artist.isBlank()) {
                return ReconstructedTimelineResult(emptyList(), -1, false, false, "Missing required title or artist for songId: ${info.songId}")
            }

            // Music classification: strictly distinguish explicit true, explicit false, and missing classification metadata
            val isMusic = when (info.isMusic) {
                true -> true
                false -> false
                null -> musicClassifier(title, artist, info.album, info.uriStr, info.duration)
            }

            val song = Song(
                id = info.songId,
                title = title,
                artist = artist,
                album = info.album,
                albumId = info.albumId,
                duration = info.duration,
                uri = parsedUri,
                isMusic = isMusic
            )

            reconstructed.add(QueueItem(entryId = info.entryId, item = song))

            if (i == currentMediaItemIndex) {
                resolvedCurrentIndex = reconstructed.size - 1
            }
        }

        if (allAreAdHoc) {
            return ReconstructedTimelineResult(emptyList(), -1, true, true, "Active timeline is an ad-hoc moment")
        }

        // Validate current index mapping: exact match required without arbitrary fallback/clamping
        if (resolvedCurrentIndex == -1 || resolvedCurrentIndex >= reconstructed.size) {
            return ReconstructedTimelineResult(emptyList(), -1, false, false, "Current media item could not be identified or mapped accurately")
        }

        return ReconstructedTimelineResult(reconstructed, resolvedCurrentIndex, true, false)
    }

    fun setState(newState: InitializationState) {
        state = newState
    }
}

data class MediaItemInfo(
    val entryId: String,
    val songId: Long,
    val uriStr: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val isMusic: Boolean?,
    val isAdHocMoment: Boolean = false
)
