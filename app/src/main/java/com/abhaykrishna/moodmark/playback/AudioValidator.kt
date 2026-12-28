package com.abhaykrishna.moodmark.playback

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Validates whether a given URI points to readable, decodable audio using a temporary ExoPlayer instance.
 * Lines 1-76.
 */
suspend fun validateAudioUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.Main) {
    val tempPlayer = ExoPlayer.Builder(context).build()
    tempPlayer.volume = 0f
    val isReleased = AtomicBoolean(false)

    fun safeRelease(listener: Player.Listener?) {
        if (isReleased.compareAndSet(false, true)) {
            val mainHandler = Handler(Looper.getMainLooper())
            val releaseAction = Runnable {
                try {
                    listener?.let { tempPlayer.removeListener(it) }
                    tempPlayer.release()
                } catch (_: Exception) {}
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                releaseAction.run()
            } else {
                mainHandler.post(releaseAction)
            }
        }
    }

    try {
        withTimeoutOrNull(4000L) {
            coroutineScope {
                suspendCancellableCoroutine { continuation ->
                    var activeListener: Player.Listener? = null
                    var verificationJob: Job? = null
                    var hasStartedVerification = false

                    val listener = object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY && !hasStartedVerification) {
                                hasStartedVerification = true
                                tempPlayer.play()
                                verificationJob = launch(Dispatchers.Main) {
                                    val startPos = tempPlayer.currentPosition
                                    delay(300L)
                                    val isValid = tempPlayer.currentPosition > startPos && tempPlayer.playbackState == Player.STATE_READY
                                    safeRelease(activeListener)
                                    if (continuation.isActive) {
                                        continuation.resume(isValid)
                                    }
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            verificationJob?.cancel()
                            safeRelease(activeListener)
                            if (continuation.isActive) {
                                continuation.resume(false)
                            }
                        }
                    }

                    activeListener = listener
                    tempPlayer.addListener(listener)
                    tempPlayer.setMediaItem(MediaItem.fromUri(uri))
                    tempPlayer.prepare()
                    tempPlayer.play()

                    continuation.invokeOnCancellation {
                        verificationJob?.cancel()
                        safeRelease(activeListener)
                    }
                }
            }
        } ?: false
    } catch (e: Throwable) {
        if (e is CancellationException) throw e
        false
    } finally {
        safeRelease(null)
    }
}
