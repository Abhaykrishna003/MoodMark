package com.abhaykrishna.moodmark.playback

import org.junit.Assert.*
import org.junit.Test

class PlaybackQueueCoordinatorTest {

    @Test
    fun testMusicOnlyEnabledExcludesNonMusic() {
        val coordinator = PlaybackQueueCoordinator(
            isBlocked = { false },
            musicOnly = { true },
            songMusicOverride = { null }
        )

        assertFalse("Music Only ON should exclude non-music audio", coordinator.isSongEligible(1L, songIsMusic = false))
        assertTrue("Music Only ON should include music audio", coordinator.isSongEligible(2L, songIsMusic = true))
    }

    @Test
    fun testMusicOnlyDisabledIncludesAllAudio() {
        val coordinator = PlaybackQueueCoordinator(
            isBlocked = { false },
            musicOnly = { false },
            songMusicOverride = { null }
        )

        assertTrue("Music Only OFF should include non-music audio", coordinator.isSongEligible(1L, songIsMusic = false))
        assertTrue("Music Only OFF should include music audio", coordinator.isSongEligible(2L, songIsMusic = true))
    }

    @Test
    fun testBlockedSongsAreAlwaysExcluded() {
        val coordinator = PlaybackQueueCoordinator(
            isBlocked = { songId -> songId == 1L },
            musicOnly = { false },
            songMusicOverride = { null }
        )

        assertFalse("Blocked songs must always be excluded", coordinator.isSongEligible(1L, songIsMusic = true))
    }

    @Test
    fun testManualMusicOverrides() {
        val coordinator = PlaybackQueueCoordinator(
            isBlocked = { false },
            musicOnly = { true },
            songMusicOverride = { songId ->
                when (songId) {
                    1L -> true  // Mark as Music override
                    2L -> false // Mark as Not Music override
                    else -> null
                }
            }
        )

        assertTrue("Manual Mark as Music override should include non-music audio", coordinator.isSongEligible(1L, songIsMusic = false))
        assertFalse("Manual Mark as Not Music override should exclude music audio", coordinator.isSongEligible(2L, songIsMusic = true))
    }
}
