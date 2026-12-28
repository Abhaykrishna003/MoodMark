package com.abhaykrishna.moodmark.playback

class QueuePermissionCoordinator {
    private val manualTargetEntryIds = mutableSetOf<String>()

    fun addManualTarget(entryId: String) {
        manualTargetEntryIds.add(entryId)
    }

    fun removeTarget(entryId: String) {
        manualTargetEntryIds.remove(entryId)
    }

    fun removeTargets(entryIds: Collection<String>) {
        manualTargetEntryIds.removeAll(entryIds.toSet())
    }

    fun clear() {
        manualTargetEntryIds.clear()
    }

    fun shouldBypassEligibility(entryId: String): Boolean {
        if (manualTargetEntryIds.contains(entryId)) {
            manualTargetEntryIds.remove(entryId)
            return true
        }
        return false
    }

    fun hasPendingTargets(): Boolean = manualTargetEntryIds.isNotEmpty()

    fun getPendingTargets(): Set<String> = manualTargetEntryIds.toSet()
}
