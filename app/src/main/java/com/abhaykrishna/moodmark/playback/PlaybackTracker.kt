package com.abhaykrishna.moodmark.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.abhaykrishna.moodmark.data.repository.HistoryRepository

interface TaskScheduler {
    fun postDelayed(runnable: Runnable, delayMillis: Long)
    fun removeCallbacks(runnable: Runnable)
}

class AndroidTaskScheduler(looper: Looper) : TaskScheduler {
    private val handler = Handler(looper)
    override fun postDelayed(runnable: Runnable, delayMillis: Long) {
        handler.postDelayed(runnable, delayMillis)
    }
    override fun removeCallbacks(runnable: Runnable) {
        handler.removeCallbacks(runnable)
    }
}

class PlaybackTracker(
    private val player: Player,
    private val historyRepository: HistoryRepository,
    private val timeProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClockProvider: () -> Long = { System.currentTimeMillis() },
    private val taskScheduler: TaskScheduler = run {
        val looper = player.applicationLooper
            ?: throw IllegalStateException("Production PlaybackTracker requires a non-null player.applicationLooper")
        AndroidTaskScheduler(looper)
    },
    private val metadataExtractor: (Any?) -> ListeningSession? = { item ->
        when (item) {
            is ListeningSession -> item
            is MediaItem -> {
                val extras = item.mediaMetadata.extras
                if (extras == null) {
                    null
                } else {
                    val songId = extras.getLong("song_id", -1L)
                    if (songId == -1L) {
                        null
                    } else {
                        val title = extras.getString("song_title") ?: item.mediaMetadata.title?.toString() ?: "Unknown"
                        val artist = extras.getString("song_artist") ?: item.mediaMetadata.artist?.toString() ?: "Unknown"
                        val album = extras.getString("song_album") ?: item.mediaMetadata.albumTitle?.toString() ?: "Unknown"
                        val albumId = extras.getLong("song_album_id", 0L)
                        val uriStr = extras.getString("song_uri") ?: ""
                        val duration = extras.getLong("song_duration", 0L)

                        ListeningSession(
                            songId = songId,
                            songTitle = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            songUri = uriStr,
                            duration = duration,
                            startTime = System.currentTimeMillis()
                        )
                    }
                }
            }
            else -> null
        }
    }
) : Player.Listener {

    private var currentSession: ListeningSession? = null
    private var lastTickRealtime: Long = 0L
    private var timeSinceLastSave: Long = 0L
    private var isFinalized: Boolean = false
    private var wasPlaying: Boolean = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            tick()
            if (wasPlaying && !isFinalized) {
                taskScheduler.postDelayed(this, 1000L)
            }
        }
    }

    private fun checkLooper() {
        val looper = player.applicationLooper ?: return
        val current = Looper.myLooper() ?: return
        if (current != looper) {
            throw IllegalStateException("ExoPlayer property access / tracker state mutation must occur on player application looper")
        }
    }

    init {
        checkLooper()
        player.addListener(this)
        wasPlaying = player.isPlaying
        if (wasPlaying && player.playbackState == Player.STATE_READY) {
            startSessionForCurrentItem(completed = false)
        }
    }

    private fun startSessionForCurrentItem(completed: Boolean) {
        checkLooper()
        flushCurrentSession(completed)
        isFinalized = false
        val mediaItem = player.currentMediaItem
        val rawSession = metadataExtractor(mediaItem)
        if (rawSession != null) {
            currentSession = ListeningSession(
                songId = rawSession.songId,
                songTitle = rawSession.songTitle,
                artist = rawSession.artist,
                album = rawSession.album,
                albumId = rawSession.albumId,
                songUri = rawSession.songUri,
                duration = rawSession.duration,
                startTime = wallClockProvider()
            )
            lastTickRealtime = timeProvider()
            timeSinceLastSave = 0L
            if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                startTicker()
            }
        }
    }

    private fun startTicker() {
        checkLooper()
        taskScheduler.removeCallbacks(tickRunnable)
        if (wasPlaying && !isFinalized) {
            taskScheduler.postDelayed(tickRunnable, 1000L)
        }
    }

    private fun stopTicker() {
        taskScheduler.removeCallbacks(tickRunnable)
    }

    fun tick() {
        checkLooper()
        if (isFinalized) return
        if (!wasPlaying) return
        val now = timeProvider()
        val delta = now - lastTickRealtime
        lastTickRealtime = now

        if (delta > 0) {
            val wasQualifiedBefore = currentSession?.checkRecentlyPlayedEligibility() == true
            currentSession?.addPlaybackTime(delta)
            timeSinceLastSave += delta

            val isQualifiedNow = currentSession?.checkRecentlyPlayedEligibility() == true

            // Immediately persist when 3-second Recently Played threshold is crossed, or every 10s of periodic play
            if ((!wasQualifiedBefore && isQualifiedNow) || timeSinceLastSave >= 10_000L) {
                if (timeSinceLastSave >= 10_000L) {
                    timeSinceLastSave = 0L
                }
                currentSession?.let { session ->
                    if (!isFinalized && session.checkRecentlyPlayedEligibility()) {
                        historyRepository.saveOrUpdateSession(session)
                    }
                }
            }
        }
    }

    fun flushCurrentSession(completed: Boolean) {
        checkLooper()
        stopTicker()
        tick() // Accumulate final valid playback interval BEFORE handling pause/stop/transition
        val session = currentSession ?: return
        if (isFinalized) {
            currentSession = null
            timeSinceLastSave = 0L
            return
        }

        if (completed) {
            session.completedPlay = true
        }

        if (session.checkRecentlyPlayedEligibility()) {
            isFinalized = true
            historyRepository.saveOrUpdateSession(session)
        }
        currentSession = null
        timeSinceLastSave = 0L
    }

    fun release() {
        checkLooper()
        player.removeListener(this)
        flushCurrentSession(completed = false)
        stopTicker()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        checkLooper()
        if (wasPlaying) {
            tick()
        }
        wasPlaying = isPlaying
        lastTickRealtime = timeProvider()

        if (isPlaying && player.playbackState == Player.STATE_READY) {
            if (currentSession == null) {
                startSessionForCurrentItem(completed = false)
            } else {
                startTicker()
            }
        } else {
            stopTicker()
            currentSession?.let { session ->
                if (!isFinalized && session.checkRecentlyPlayedEligibility()) {
                    historyRepository.saveOrUpdateSession(session)
                }
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        checkLooper()
        if (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE) {
            if (wasPlaying) {
                tick()
            }
            lastTickRealtime = timeProvider()
            return
        }

        if (playbackState == Player.STATE_READY) {
            lastTickRealtime = timeProvider()
            return
        }

        if (wasPlaying) {
            tick()
        }
        lastTickRealtime = timeProvider()

        when (playbackState) {
            Player.STATE_ENDED -> {
                if (!isFinalized) {
                    currentSession?.let { session ->
                        session.completedPlay = true
                        if (session.checkRecentlyPlayedEligibility()) {
                            isFinalized = true
                            historyRepository.saveOrUpdateSession(session)
                        }
                    }
                }
            }
            else -> {}
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        checkLooper()
        if (wasPlaying) {
            tick()
        }
        lastTickRealtime = timeProvider()
        if (isFinalized) {
            startSessionForCurrentItem(completed = false)
            return
        }

        val completed = (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                         reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        startSessionForCurrentItem(completed = completed)
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        checkLooper()
        if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            if (wasPlaying) {
                tick()
            }
            // Preserve pre-seek listening time while resetting reference time to exclude seek jump duration
            lastTickRealtime = timeProvider()
        }
    }
}
