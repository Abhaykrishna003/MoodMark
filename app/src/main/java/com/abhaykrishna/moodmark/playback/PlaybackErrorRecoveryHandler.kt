package com.abhaykrishna.moodmark.playback

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

class PlaybackErrorRecoveryHandler(
    private val maxConsecutiveSkips: Int = 3
) {
    init {
        require(maxConsecutiveSkips > 0) { "maxConsecutiveSkips must be greater than 0" }
    }

    private var consecutiveSkips = 0

    fun isRecoverableError(errorCode: Int): Boolean {
        return when (errorCode) {
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> true
            else -> false
        }
    }

    fun recordSuccessfulPlayback() {
        consecutiveSkips = 0
    }

    data class RecoveryResult(
        val shouldSkip: Boolean,
        val stopPlayback: Boolean,
        val targetIndex: Int,
        val message: String
    )

    fun calculateRecoveryTargetIndex(
        hasNextItem: Boolean,
        repeatMode: Int,
        currentIndex: Int,
        queueSize: Int
    ): Int {
        if (queueSize <= 0) return -1
        if (hasNextItem) {
            return (currentIndex + 1).coerceAtMost(queueSize - 1)
        } else if (repeatMode == Player.REPEAT_MODE_ALL) {
            return 0
        }
        return -1
    }

    fun handlePlaybackError(
        errorCode: Int,
        hasNextItem: Boolean,
        repeatMode: Int,
        currentIndex: Int,
        queueSize: Int
    ): RecoveryResult {
        if (!isRecoverableError(errorCode)) {
            consecutiveSkips = 0
            return RecoveryResult(shouldSkip = false, stopPlayback = true, targetIndex = -1, message = "Non-recoverable playback error")
        }

        if (queueSize <= 0) {
            consecutiveSkips = 0
            return RecoveryResult(shouldSkip = false, stopPlayback = true, targetIndex = -1, message = "Empty queue")
        }

        if (queueSize == 1) {
            consecutiveSkips = 0
            return RecoveryResult(shouldSkip = false, stopPlayback = true, targetIndex = -1, message = "Single-item queue cannot advance")
        }

        consecutiveSkips++
        if (consecutiveSkips > maxConsecutiveSkips) {
            consecutiveSkips = 0
            return RecoveryResult(shouldSkip = false, stopPlayback = true, targetIndex = -1, message = "Too many consecutive playback errors, stopping")
        }

        val target = calculateRecoveryTargetIndex(hasNextItem, repeatMode, currentIndex, queueSize)
        if (target != -1) {
            return RecoveryResult(
                shouldSkip = true,
                stopPlayback = false,
                targetIndex = target,
                message = if (hasNextItem) "Skipping unplayable file (attempt $consecutiveSkips/$maxConsecutiveSkips)" else "Repeat All wrap-around after error at last item"
            )
        } else {
            consecutiveSkips = 0
            return RecoveryResult(shouldSkip = false, stopPlayback = true, targetIndex = -1, message = "No next item with Repeat Off")
        }
    }

    fun getConsecutiveSkips(): Int = consecutiveSkips
}
