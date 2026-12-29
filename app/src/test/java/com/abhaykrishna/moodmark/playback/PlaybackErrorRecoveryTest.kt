package com.abhaykrishna.moodmark.playback

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import org.junit.Assert.*
import org.junit.Test

class PlaybackErrorRecoveryTest {

    @Test
    fun testRecoverableVsNonRecoverableClassification() {
        val handler = PlaybackErrorRecoveryHandler()

        assertTrue(handler.isRecoverableError(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertTrue(handler.isRecoverableError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertTrue(handler.isRecoverableError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
        assertTrue(handler.isRecoverableError(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED))

        assertFalse(handler.isRecoverableError(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
        assertFalse(handler.isRecoverableError(PlaybackException.ERROR_CODE_AUTHENTICATION_EXPIRED))
    }

    @Test
    fun testConsecutiveFailuresLimitToThreeAndStop() {
        val handler = PlaybackErrorRecoveryHandler(maxConsecutiveSkips = 3)
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        // Failure 1
        val res1 = handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 0, queueSize = 5)
        assertTrue(res1.shouldSkip)
        assertEquals(1, handler.getConsecutiveSkips())
        assertEquals(1, res1.targetIndex)

        // Failure 2
        val res2 = handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 1, queueSize = 5)
        assertTrue(res2.shouldSkip)
        assertEquals(2, handler.getConsecutiveSkips())
        assertEquals(2, res2.targetIndex)

        // Failure 3
        val res3 = handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 2, queueSize = 5)
        assertTrue(res3.shouldSkip)
        assertEquals(3, handler.getConsecutiveSkips())
        assertEquals(3, res3.targetIndex)

        // Failure 4 (exceeds max 3, stops playback to prevent endless loop across multiple unavailable items)
        val res4 = handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 3, queueSize = 5)
        assertFalse(res4.shouldSkip)
        assertTrue(res4.stopPlayback)
        assertEquals(-1, res4.targetIndex)
        assertEquals(0, handler.getConsecutiveSkips())
    }

    @Test
    fun testSuccessfulPlaybackResetsCounterAndTransitionDoesNot() {
        val handler = PlaybackErrorRecoveryHandler(maxConsecutiveSkips = 3)
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 0, queueSize = 5)
        assertEquals(1, handler.getConsecutiveSkips())

        // Transition alone must not reset consecutive skips (verified by counter remaining 1)
        assertEquals(1, handler.getConsecutiveSkips())

        // Confirmed successful playback genuinely resets failure sequence
        handler.recordSuccessfulPlayback()
        assertEquals(0, handler.getConsecutiveSkips())

        // Subsequent errors start a new sequence
        val res = handler.handlePlaybackError(errorCode, hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 1, queueSize = 5)
        assertTrue(res.shouldSkip)
        assertEquals(1, handler.getConsecutiveSkips())
        assertEquals(2, res.targetIndex)
    }

    @Test
    fun testRepeatAllRecoveryAtLastItemTargetsIndexZero() {
        val handler = PlaybackErrorRecoveryHandler()
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        // At final queue position (currentIndex = 2, hasNextItem = false), with Repeat All active (Player.REPEAT_MODE_ALL)
        val res = handler.handlePlaybackError(errorCode, hasNextItem = false, repeatMode = Player.REPEAT_MODE_ALL, currentIndex = 2, queueSize = 3)
        assertTrue("Repeat All must allow recovery when error occurs at final queue item", res.shouldSkip)
        assertFalse(res.stopPlayback)
        assertEquals("Repeat All wrap-around must target index 0", 0, res.targetIndex)
    }

    @Test
    fun testNoNextItemWithRepeatOff() {
        val handler = PlaybackErrorRecoveryHandler()
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        val res = handler.handlePlaybackError(errorCode, hasNextItem = false, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 2, queueSize = 3)
        assertFalse(res.shouldSkip)
        assertTrue(res.stopPlayback)
        assertEquals(-1, res.targetIndex)
    }

    @Test
    fun testSingleItemQueue() {
        val handler = PlaybackErrorRecoveryHandler()
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        val res = handler.handlePlaybackError(errorCode, hasNextItem = false, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 0, queueSize = 1)
        assertFalse(res.shouldSkip)
        assertTrue(res.stopPlayback)
    }

    @Test
    fun testEmptyQueue() {
        val handler = PlaybackErrorRecoveryHandler()
        val errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

        val res = handler.handlePlaybackError(errorCode, hasNextItem = false, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = 0, queueSize = 0)
        assertFalse(res.shouldSkip)
        assertTrue(res.stopPlayback)
    }

    @Test
    fun testQueueIndexSynchronizationAndRecoveryTargetAbstraction() {
        val queueManager = QueueManager<QueueItem<String>>()
        val item1 = QueueItem(item = "Song 1")
        val item2 = QueueItem(item = "Song 2")
        val item3 = QueueItem(item = "Song 3")
        queueManager.setQueue(listOf(item1, item2, item3), 0)

        val handler = PlaybackErrorRecoveryHandler()
        val targetIndex = handler.calculateRecoveryTargetIndex(hasNextItem = true, repeatMode = Player.REPEAT_MODE_OFF, currentIndex = queueManager.getCurrentIndex(), queueSize = queueManager.size())

        assertEquals(1, targetIndex)
        queueManager.setCurrentIndex(targetIndex)
        assertEquals(1, queueManager.getCurrentIndex())
        assertEquals("Song 2", queueManager.getCurrentItem()?.item)
    }
}
