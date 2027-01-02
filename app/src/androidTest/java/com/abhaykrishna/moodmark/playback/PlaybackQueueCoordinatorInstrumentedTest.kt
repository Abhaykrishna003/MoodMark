package com.abhaykrishna.moodmark.playback

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.model.Song
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackQueueCoordinatorInstrumentedTest {

    @Test
    fun testFilterEligibleSongsDirectlyWithDependencies() {
        val coordinator = PlaybackQueueCoordinator(
            isBlocked = { songId -> songId == 3L },
            musicOnly = { true },
            songMusicOverride = { songId ->
                if (songId == 2L) true else null
            }
        )

        val dummyUri = Uri.parse("content://media/audio/1")

        val song1 = Song(id = 1L, title = "Music Track", artist = "A", duration = 200000L, uri = dummyUri, isMusic = true)
        val song2 = Song(id = 2L, title = "VoiceNote Override", artist = "B", duration = 5000L, uri = dummyUri, isMusic = false)
        val song3 = Song(id = 3L, title = "Blocked Track", artist = "C", duration = 180000L, uri = dummyUri, isMusic = true)
        val song4 = Song(id = 4L, title = "VoiceNote Normal", artist = "D", duration = 4000L, uri = dummyUri, isMusic = false)

        val input = listOf(song1, song2, song3, song4)
        val filtered = coordinator.filterEligibleSongs(input)

        assertEquals("filterEligibleSongs should return exactly 2 eligible items", 2, filtered.size)
        assertEquals(listOf(1L, 2L), filtered.map { it.id })
    }
}
