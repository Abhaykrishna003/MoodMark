package com.abhaykrishna.moodmark.playback

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class QueueManagerTest {

    private lateinit var queueManager: QueueManager<QueueItem<String>>

    @Before
    fun setUp() {
        queueManager = QueueManager()
    }

    @Test
    fun testInitialState() {
        assertTrue(queueManager.isEmpty())
        assertEquals(0, queueManager.size())
        assertNull(queueManager.getCurrentItem())
        assertEquals(-1, queueManager.getCurrentIndex())
        assertTrue(queueManager.getQueue().isEmpty())
    }

    @Test
    fun testSetQueue() {
        val items = listOf("Song A", "Song B", "Song C").map { QueueItem(item = it) }
        queueManager.setQueue(items, 1)

        assertFalse(queueManager.isEmpty())
        assertEquals(3, queueManager.size())
        assertEquals("Song B", queueManager.getCurrentItem()?.item)
        assertEquals(1, queueManager.getCurrentIndex())
        assertEquals(listOf("Song C"), queueManager.getUpcomingItems().map { it.item })
    }

    @Test
    fun testAddToQueue() {
        queueManager.addToQueue(QueueItem(item = "Song A"))
        queueManager.addToQueue(QueueItem(item = "Song B"))

        assertEquals(2, queueManager.size())
        assertEquals("Song A", queueManager.getCurrentItem()?.item)
        assertEquals(listOf("Song B"), queueManager.getUpcomingItems().map { it.item })
    }

    @Test
    fun testRemoveDuplicateEntry() {
        val item1 = QueueItem(item = "Song A")
        val item2 = QueueItem(item = "Song A") // duplicate song with different entryId
        val item3 = QueueItem(item = "Song B")
        queueManager.setQueue(listOf(item1, item2, item3), 0)

        assertEquals(3, queueManager.size())
        // Remove item1 by index 0
        assertTrue(queueManager.removeAt(0))
        assertEquals(2, queueManager.size())
        assertEquals("Song A", queueManager.getCurrentItem()?.item)
        assertEquals(item2.entryId, queueManager.getCurrentItem()?.entryId)
    }

    @Test
    fun testMoveItemForward() {
        val items = listOf("Song A", "Song B", "Song C", "Song D").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertTrue(queueManager.moveItem(0, 2))
        assertEquals(listOf("Song B", "Song C", "Song A", "Song D"), queueManager.getQueue().map { it.item })
    }

    @Test
    fun testMoveItemBackward() {
        val items = listOf("Song A", "Song B", "Song C", "Song D").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertTrue(queueManager.moveItem(2, 0))
        assertEquals(listOf("Song C", "Song A", "Song B", "Song D"), queueManager.getQueue().map { it.item })
    }

    @Test
    fun testMoveFirstToLast() {
        val items = listOf("Song A", "Song B", "Song C", "Song D").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertTrue(queueManager.moveItem(0, 3))
        assertEquals(listOf("Song B", "Song C", "Song D", "Song A"), queueManager.getQueue().map { it.item })
    }

    @Test
    fun testMoveLastToFirst() {
        val items = listOf("Song A", "Song B", "Song C", "Song D").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertTrue(queueManager.moveItem(3, 0))
        assertEquals(listOf("Song D", "Song A", "Song B", "Song C"), queueManager.getQueue().map { it.item })
    }

    @Test
    fun testInvalidSourceIndex() {
        val items = listOf("Song A", "Song B").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertFalse(queueManager.moveItem(-1, 1))
        assertFalse(queueManager.moveItem(5, 1))
    }

    @Test
    fun testInvalidDestinationIndex() {
        val items = listOf("Song A", "Song B").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        assertFalse(queueManager.moveItem(0, -1))
        assertFalse(queueManager.moveItem(0, 5))
    }

    @Test
    fun testDuplicateSongsWithDifferentEntryIds() {
        val item1 = QueueItem(item = "Song A")
        val item2 = QueueItem(item = "Song A")
        queueManager.setQueue(listOf(item1, item2), 0)
        assertTrue(queueManager.moveItem(0, 1))
        assertEquals(item1.entryId, queueManager.getQueue()[1].entryId)
        assertEquals(item2.entryId, queueManager.getQueue()[0].entryId)
    }

    @Test
    fun testCurrentIndexAssociationAfterMove() {
        val items = listOf("Song A", "Song B", "Song C").map { QueueItem(item = it) }
        queueManager.setQueue(items, 1) // Current is Song B at index 1
        // Move Song B (index 1) to index 2
        assertTrue(queueManager.moveItem(1, 2))
        assertEquals(2, queueManager.getCurrentIndex())
        assertEquals("Song B", queueManager.getCurrentItem()?.item)
    }

    @Test
    fun testClearUpcomingEntries() {
        val items = listOf("Song A", "Song B", "Song C").map { QueueItem(item = it) }
        queueManager.setQueue(items, 0)
        queueManager.clearUpcoming()

        assertEquals(1, queueManager.size())
        assertEquals("Song A", queueManager.getCurrentItem()?.item)
        assertEquals(0, queueManager.getCurrentIndex())
    }

    @Test
    fun testSetTimeFitUpcoming() {
        val initialItems = listOf("Song A", "Song B", "Song C").map { QueueItem(item = it) }
        queueManager.setQueue(initialItems, 0) // Current is Song A

        val newUpcoming = listOf("Song X", "Song Y").map { QueueItem(item = it) }
        queueManager.setTimeFitUpcoming(newUpcoming)

        assertEquals(3, queueManager.size())
        assertEquals("Song A", queueManager.getCurrentItem()?.item)
        assertEquals(0, queueManager.getCurrentIndex())
        assertEquals(listOf("Song X", "Song Y"), queueManager.getUpcomingItems().map { it.item })
    }

    @Test
    fun testQueuePreservedWhenNotEmpty() {
        val initialItems = listOf("Song A", "Song B", "Song C").map { QueueItem(item = it) }
        queueManager.setQueue(initialItems, 1) // Song B playing at index 1

        if (queueManager.isEmpty()) {
            queueManager.setQueue(listOf("Library Song 1", "Library Song 2").map { QueueItem(item = it) }, 0)
        }

        assertEquals(3, queueManager.size())
        assertEquals("Song B", queueManager.getCurrentItem()?.item)
        assertEquals(1, queueManager.getCurrentIndex())
    }
}
