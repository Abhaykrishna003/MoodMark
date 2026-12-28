package com.abhaykrishna.moodmark.playback

import java.util.UUID

data class QueueItem<T>(
    val entryId: String = UUID.randomUUID().toString(),
    val item: T
)
