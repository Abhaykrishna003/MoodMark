package com.abhaykrishna.moodmark.playback

import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var playbackTracker: PlaybackTracker? = null
    private var historyRepository: HistoryRepository? = null

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()

        try {
            val database = MoodMarkDatabase.getDatabase(this)
            val historyDao = database.historyDao()
            val repo = HistoryRepository(historyDao)
            historyRepository = repo
            playbackTracker = PlaybackTracker(player, repo)
        } catch (e: Exception) {
            android.util.Log.e("PlaybackService", "Failed to initialize PlaybackTracker", e)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player?.playWhenReady == false || player?.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // 1. Finalize tracker first on service thread / looper (flushing qualified sessions)
        playbackTracker?.release()
        playbackTracker = null

        // 2. Safely shutdown repository asynchronously on IO without blocking main thread
        historyRepository?.let { repo ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    repo.shutdown()
                } catch (_: Exception) {}
            }
        }
        historyRepository = null

        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
