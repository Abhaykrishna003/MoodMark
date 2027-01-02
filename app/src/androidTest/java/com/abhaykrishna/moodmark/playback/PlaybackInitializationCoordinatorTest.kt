package com.abhaykrishna.moodmark.playback

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.model.Song
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackInitializationCoordinatorTest {

    private val testCoordinator = PlaybackInitializationCoordinator(
        musicClassifier = { _, _, _, uriStr, _ -> !uriStr.contains("voice") }
    )

    @Test
    fun testValidTimelineReconstructionAndIndexMapping() {
        val items = listOf(
            MediaItemInfo("entry_1", 1L, "content://media/1", "Song 1", "Artist A", "Album", 100L, 200000L, true),
            MediaItemInfo("entry_2", 2L, "content://media/2", "Song 2", "Artist B", "Album", 100L, 180000L, true),
            MediaItemInfo("entry_3", 3L, "content://media/3", "Song 3", "Artist C", "Album", 100L, 220000L, true)
        )

        val result = testCoordinator.validateAndReconstructTimeline(3, 1) { index -> items[index] }

        assertTrue(result.success)
        assertEquals(3, result.items.size)
        assertEquals(1, result.currentIndex)
        assertEquals("entry_2", result.items[1].entryId)
        assertEquals(2L, result.items[1].item.id)
    }

    @Test
    fun testPartiallyInvalidTimelineFailsReconstruction() {
        val items = listOf(
            MediaItemInfo("entry_1", 1L, "content://media/1", "Song 1", "Artist A", "Album", 100L, 200000L, true),
            MediaItemInfo("entry_2", -1L, "content://media/2", "Invalid Song", "Artist B", "Album", 100L, 180000L, true) // invalid songId
        )

        val result = testCoordinator.validateAndReconstructTimeline(2, 0) { index -> items[index] }

        assertFalse(result.success)
        assertNotNull(result.failureReason)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun testDuplicateEntryIdsFailReconstruction() {
        val items = listOf(
            MediaItemInfo("entry_dup", 1L, "content://media/1", "Song 1", "Artist A", "Album", 100L, 200000L, true),
            MediaItemInfo("entry_dup", 2L, "content://media/2", "Song 2", "Artist B", "Album", 100L, 180000L, true) // duplicate entryId
        )

        val result = testCoordinator.validateAndReconstructTimeline(2, 0) { index -> items[index] }

        assertFalse(result.success)
        assertTrue(result.failureReason?.contains("duplicate entryId") == true)
    }

    @Test
    fun testMalformedOrUnsupportedUriFailsReconstruction() {
        val itemsMalformed = listOf(
            MediaItemInfo("entry_1", 1L, "malformed_uri_without_scheme", "Song 1", "Artist A", "Album", 100L, 200000L, true)
        )
        val resultMalformed = testCoordinator.validateAndReconstructTimeline(1, 0) { index -> itemsMalformed[index] }
        assertFalse(resultMalformed.success)

        val itemsUnsupported = listOf(
            MediaItemInfo("entry_2", 1L, "http://streaming.com/song.mp3", "Song 1", "Artist A", "Album", 100L, 200000L, true)
        )
        val resultUnsupported = testCoordinator.validateAndReconstructTimeline(1, 0) { index -> itemsUnsupported[index] }
        assertFalse(resultUnsupported.success)
    }

    @Test
    fun testInvalidCurrentIndexFailsReconstruction() {
        val items = listOf(
            MediaItemInfo("entry_1", 1L, "content://media/1", "Song 1", "Artist A", "Album", 100L, 200000L, true)
        )

        val result = testCoordinator.validateAndReconstructTimeline(1, 5) { index -> items[index] } // out of bounds current index

        assertFalse(result.success)
        assertNotNull(result.failureReason)
    }

    @Test
    fun testMissingVsFalseClassificationDistinction() {
        val itemsMissing = listOf(
            MediaItemInfo("entry_1", 1L, "content://media/1", "Voice Recording", "Artist A", "Album", 100L, 5000L, isMusic = null)
        )
        val resultMissing = testCoordinator.validateAndReconstructTimeline(1, 0) { index -> itemsMissing[index] }
        assertTrue(resultMissing.success)
        assertFalse("Voice recording should be classified as false (non-music) by classifier heuristic", resultMissing.items[0].item.isMusic)
    }

    @Test
    fun testPreConnectionOperationBufferingAndReplayPolicy() {
        val coordinator = PlaybackInitializationCoordinator()
        assertEquals(InitializationState.WAITING_FOR_CONTROLLER, coordinator.state)

        val song = Song(
            id = 1L, title = "T", artist = "A", duration = 100L, uri = Uri.parse("content://1"), isMusic = true
        )

        coordinator.bufferOperation(UserPlaybackOperation.AddToQueue(song))
        assertEquals(1, coordinator.getPendingOperations().size)

        coordinator.clearPendingOperations()
        assertTrue(coordinator.getPendingOperations().isEmpty())
    }
}
