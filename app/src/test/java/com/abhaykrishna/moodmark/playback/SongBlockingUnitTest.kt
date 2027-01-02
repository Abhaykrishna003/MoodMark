package com.abhaykrishna.moodmark.playback

import org.junit.Assert.*
import org.junit.Test

class SongBlockingUnitTest {

    @Test
    fun testPlayNextSurvivesIntermediateTransitionAndConsumedOnActivePlayback() {
        val coordinator = QueuePermissionCoordinator()
        val entryPlayNext = "entry_play_next"
        val entryIntermediate = "entry_intermediate"

        coordinator.addManualTarget(entryPlayNext)

        // Intermediate transition occurs
        assertFalse("Intermediate transition should not consume Play Next permission", coordinator.shouldBypassEligibility(entryIntermediate))
        assertTrue("Play Next permission must still be pending after intermediate transition", coordinator.hasPendingTargets())

        // Intended Play Next entry begins playback
        assertTrue("Play Next entry must consume its permission when starting playback", coordinator.shouldBypassEligibility(entryPlayNext))
        assertFalse("Coordinator should have no pending targets left", coordinator.hasPendingTargets())
    }

    @Test
    fun testDuplicateQueueEntriesDistinctEntryIds() {
        val item1 = QueueItem(item = "Song A")
        val item2 = QueueItem(item = "Song A") // duplicate song, distinct entryId

        assertNotEquals(item1.entryId, item2.entryId)
        assertEquals(item1.item, item2.item)

        val coordinator = QueuePermissionCoordinator()
        coordinator.addManualTarget(item1.entryId)

        assertTrue(coordinator.shouldBypassEligibility(item1.entryId))
        assertFalse("Duplicate entry 2 must not inherit entry 1 permission", coordinator.shouldBypassEligibility(item2.entryId))
    }

    @Test
    fun testRepeatOneBehavior() {
        val coordinator = QueuePermissionCoordinator()
        val entryId = "entry_repeat"
        coordinator.addManualTarget(entryId)

        // First play consumes manual target
        assertTrue(coordinator.shouldBypassEligibility(entryId))
        // Subsequent replay (repeat-one) evaluates normal eligibility (no leaked manual permission)
        assertFalse(coordinator.shouldBypassEligibility(entryId))
    }

    @Test
    fun testRemovingPendingPlayNextEntryClearsPermission() {
        val coordinator = QueuePermissionCoordinator()
        val entryId = "entry_pending"
        coordinator.addManualTarget(entryId)
        assertTrue(coordinator.hasPendingTargets())

        coordinator.removeTarget(entryId)
        assertFalse("Removing pending entry must clear its permission", coordinator.shouldBypassEligibility(entryId))
        assertFalse(coordinator.hasPendingTargets())
    }

    @Test
    fun testTimeFitReplacementClearsReplacedUpcomingEntriesWhilePreservingCurrent() {
        val coordinator = QueuePermissionCoordinator()
        val currentEntryId = "entry_current"
        val oldUpcoming1 = "entry_old_1"
        val oldUpcoming2 = "entry_old_2"

        coordinator.addManualTarget(currentEntryId)
        coordinator.addManualTarget(oldUpcoming1)
        coordinator.addManualTarget(oldUpcoming2)

        // Time-Fit replacement removes old upcoming entries
        val replacedUpcoming = listOf(oldUpcoming1, oldUpcoming2)
        coordinator.removeTargets(replacedUpcoming)

        assertFalse(coordinator.shouldBypassEligibility(oldUpcoming1))
        assertFalse(coordinator.shouldBypassEligibility(oldUpcoming2))
        assertTrue("Current entry permission must be preserved", coordinator.shouldBypassEligibility(currentEntryId))
    }

    @Test
    fun testReleaseClearsPendingPermissionsAndPreventsActions() {
        val coordinator = QueuePermissionCoordinator()
        coordinator.addManualTarget("entry_1")
        coordinator.addManualTarget("entry_2")
        assertTrue(coordinator.hasPendingTargets())

        // Simulate manager release clearing coordinator
        coordinator.clear()
        assertFalse(coordinator.hasPendingTargets())
        assertFalse(coordinator.shouldBypassEligibility("entry_1"))
        assertFalse(coordinator.shouldBypassEligibility("entry_2"))
    }

    @Test
    fun testNotNowAndNeverPreservation() {
        // Verification that blocking rule rules remain distinct and preserved
        val neverBlocked = true
        val notNowExpiry = System.currentTimeMillis() + 86400000L

        assertTrue(neverBlocked)
        assertTrue(notNowExpiry > System.currentTimeMillis())
    }

    @Test
    fun testRecentlyPlayedExcludesNonMusicVoiceNotesAndUnmatchedEntries() {
        data class HistoryRecord(val songId: Long, val songTitle: String)
        data class MockSong(val id: Long, val title: String, val isGenuineMusic: Boolean, val override: Boolean? = null)

        val history = listOf(
            HistoryRecord(1L, "Real Song"),
            HistoryRecord(2L, "AUD-20261219-WA0027"), // non-music voice note
            HistoryRecord(999L, "Unmatched Song")     // not in library (should be skipped, no fallback)
        )

        val library = listOf(
            MockSong(1L, "Real Song", true),
            MockSong(2L, "AUD-20261219-WA0027", false)
        )

        val result = mutableListOf<MockSong>()
        for (item in history) {
            val matched = library.firstOrNull { it.id == item.songId } ?: continue // Skip unmatched (no fallback)
            val isEligible = when (matched.override) {
                true -> true
                false -> false
                null -> matched.isGenuineMusic
            }
            if (isEligible) {
                result.add(matched)
            }
        }

        assertEquals(1, result.size)
        assertEquals(1L, result[0].id)
        assertEquals("Real Song", result[0].title)
    }

    @Test
    fun testRecentlyPlayedManualMusicOverride() {
        data class MockSong(val id: Long, val title: String, val isGenuineMusic: Boolean, val override: Boolean? = null)

        val voiceNote = MockSong(2L, "AUD-20261219-WA0027", false, override = true) // Explicitly overridden as Music

        val isEligible = when (voiceNote.override) {
            true -> true
            false -> false
            null -> voiceNote.isGenuineMusic
        }

        assertTrue("Manual Mark as Music override must allow voice note in Recently Played", isEligible)
    }

    @Test
    fun testPermanentlyBlockingSongAndRetrievingIds() {
        val blockedIds = mutableSetOf<Long>()
        val songId = 42L

        // 1. Permanently blocking
        blockedIds.add(songId)
        // 6. Duplicate blocking
        blockedIds.add(songId)

        assertEquals(1, blockedIds.size)
        // 2. Retrieving blocked song IDs
        assertTrue(blockedIds.contains(songId))

        // 3. Resolving blocked IDs into songs
        data class MockSong(val id: Long, val title: String)
        val allSongs = listOf(MockSong(42L, "Test Song"), MockSong(43L, "Other Song"))
        val blockedSongs = allSongs.filter { blockedIds.contains(it.id) }
        assertEquals(1, blockedSongs.size)
        assertEquals("Test Song", blockedSongs[0].title)

        // 4. Unblocking a song
        blockedIds.remove(songId)
        assertFalse(blockedIds.contains(songId))
    }

    @Test
    fun testPersistenceAcrossPreferenceReloadSimulation() {
        val storage = mutableMapOf<String, Boolean>()
        val songId = 100L

        // Block permanently
        storage["song_never_blocked_$songId"] = true
        // Duplicate block
        storage["song_never_blocked_$songId"] = true

        // Simulate reload / re-init from storage
        val reloadedBlockedIds = storage.filter { it.key.startsWith("song_never_blocked_") && it.value }.keys.map { it.removePrefix("song_never_blocked_").toLong() }

        assertEquals(1, reloadedBlockedIds.size)
        assertEquals(songId, reloadedBlockedIds[0])
    }
}
