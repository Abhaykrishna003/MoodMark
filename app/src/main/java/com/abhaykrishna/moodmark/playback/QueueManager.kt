package com.abhaykrishna.moodmark.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class QueueManager<T> {

    private val queue = mutableListOf<T>()
    private var currentIndex = -1

    private val _queueFlow = MutableStateFlow<List<T>>(emptyList())
    val queueFlow: StateFlow<List<T>> = _queueFlow.asStateFlow()

    private val _currentIndexFlow = MutableStateFlow(-1)
    val currentIndexFlow: StateFlow<Int> = _currentIndexFlow.asStateFlow()

    private fun emitState() {
        _queueFlow.value = queue.toList()
        _currentIndexFlow.value = currentIndex
    }

    init {
        emitState()
    }

    // Current queue
    fun getQueue(): List<T> {
        return queue.toList()
    }

    // Current song
    fun getCurrentItem(): T? {
        return queue.getOrNull(currentIndex)
    }

    // Current index
    fun getCurrentIndex(): Int {
        return currentIndex
    }

    // Upcoming songs
    fun getUpcomingItems(): List<T> {
        if (currentIndex < 0) {
            return queue.toList()
        }

        return queue.drop(currentIndex + 1)
    }

    // Load a new queue
    fun setQueue(items: List<T>, startIndex: Int = 0) {
        queue.clear()
        queue.addAll(items)

        currentIndex = when {
            queue.isEmpty() -> -1
            startIndex in queue.indices -> startIndex
            else -> 0
        }
        emitState()
    }

    // Update current playing index
    fun setCurrentIndex(index: Int): Boolean {
        if (index !in queue.indices) {
            return false
        }

        currentIndex = index
        emitState()
        return true
    }

    // Add song at the end
    fun addToQueue(item: T) {
        queue.add(item)

        if (currentIndex == -1) {
            currentIndex = 0
        }
        emitState()
    }

    // Insert song immediately after current song
    fun playNext(item: T) {
        if (currentIndex == -1) {
            queue.add(item)
            currentIndex = 0
        } else {
            queue.add(currentIndex + 1, item)
        }
        emitState()
    }

    // Remove a song by queue position
    fun removeAt(index: Int): Boolean {
        if (index !in queue.indices) {
            return false
        }

        queue.removeAt(index)

        when {
            queue.isEmpty() -> currentIndex = -1

            index < currentIndex -> currentIndex--

            index == currentIndex -> {
                currentIndex = minOf(currentIndex, queue.lastIndex)
            }
        }

        emitState()
        return true
    }

    // Reorder queue items
    fun moveItem(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex !in queue.indices || toIndex !in queue.indices) {
            return false
        }
        val item = queue.removeAt(fromIndex)
        queue.add(toIndex, item)

        when {
            currentIndex == fromIndex -> currentIndex = toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex--
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex++
        }

        emitState()
        return true
    }

    // Clear upcoming songs without stopping current song
    fun clearUpcoming() {
        if (currentIndex < 0) {
            queue.clear()
        } else {
            val currentItem = queue[currentIndex]
            queue.clear()
            queue.add(currentItem)
            currentIndex = 0
        }
        emitState()
    }

    // Clear entire queue
    fun clearQueue() {
        queue.clear()
        currentIndex = -1
        emitState()
    }

    // Set time-fit upcoming queue preserving current item
    fun setTimeFitUpcoming(items: List<T>) {
        if (currentIndex < 0) {
            setQueue(items, 0)
        } else {
            val currentItem = queue[currentIndex]
            queue.clear()
            queue.add(currentItem)
            queue.addAll(items)
            currentIndex = 0
            emitState()
        }
    }

    // Queue size
    fun size(): Int {
        return queue.size
    }

    // Check whether queue is empty
    fun isEmpty(): Boolean {
        return queue.isEmpty()
    }
}
