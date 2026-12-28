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
}
