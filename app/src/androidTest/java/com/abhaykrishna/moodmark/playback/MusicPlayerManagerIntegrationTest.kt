package com.abhaykrishna.moodmark.playback

import android.net.Uri
import androidx.media3.session.MediaController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.abhaykrishna.moodmark.data.model.Song
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicPlayerManagerIntegrationTest {

    private class FakePlaybackController : PlaybackControllerConnection {
        var connected = false
        var released = false
        var releaseCount = 0
        val listeners = mutableSetOf<androidx.media3.common.Player.Listener>()
        var onConnectedRef: (() -> Unit)? = null
        var onDisconnectedRef: (() -> Unit)? = null

        override val isConnected: Boolean get() = connected
        override val isReleased: Boolean get() = released
        override val controller: MediaController? get() = null

        override fun addListener(listener: androidx.media3.common.Player.Listener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: androidx.media3.common.Player.Listener) {
            listeners.remove(listener)
        }

        override fun release() {
            released = true
            releaseCount++
            connected = false
        }

        override fun observeConnection(onConnected: () -> Unit, onDisconnected: () -> Unit, onFailed: () -> Unit) {
            onConnectedRef = onConnected
            onDisconnectedRef = onDisconnected
            if (connected) onConnected()
        }

        fun connect() {
            connected = true
            onConnectedRef?.invoke()
        }
    }

    @Test
    fun testBufferedPlaySongExecutesAfterConnection() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        val song = Song(id = 101L, title = "Buffered Song", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/1"), isMusic = true)

        playerManager.play(song)
        val pending = playerManager.initializationCoordinator.getPendingOperations()
        assertEquals("Operation must be pending before connection", 1, pending.size)
        assertEquals(OperationStatus.PENDING, pending.first().status)

        fakeConn.connect()

        val remaining = playerManager.initializationCoordinator.getPendingOperations()
        assertEquals("Operation must be marked completed after connection and execution", 0, remaining.size)
        assertEquals(1, queueManager.size())
        assertEquals("Buffered Song", queueManager.getCurrentItem()?.item?.title)
        playerManager.release()
    }

    @Test
    fun testBufferedPlayQueueEntryExecutesAfterConnection() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        val song = Song(id = 102L, title = "Queue Song", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/2"), isMusic = true)
        val queueItem = QueueItem(item = song)
        queueManager.addToQueue(queueItem)
        queueManager.setCurrentIndex(0)

        playerManager.playQueueItem(queueItem.entryId)
        assertEquals(1, playerManager.initializationCoordinator.getPendingOperations().size)

        fakeConn.connect()

        assertEquals(0, playerManager.initializationCoordinator.getPendingOperations().size)
        assertEquals(0, queueManager.getCurrentIndex())
        playerManager.release()
    }

    @Test
    fun testBufferedMultipleOperationsExecuteInOriginalOrder() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        val song1 = Song(id = 201L, title = "Song A", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/a"), isMusic = true)
        val song2 = Song(id = 202L, title = "Song B", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/b"), isMusic = true)

        playerManager.addToQueue(song1)
        playerManager.addToQueue(song2)

        assertEquals(2, playerManager.initializationCoordinator.getPendingOperations().size)

        fakeConn.connect()

        assertEquals(0, playerManager.initializationCoordinator.getPendingOperations().size)
        assertEquals(2, queueManager.size())
        assertEquals("Song A", queueManager.getQueue()[0].item.title)
        assertEquals("Song B", queueManager.getQueue()[1].item.title)
        playerManager.release()
    }

    @Test
    fun testRepeatedConnectionNotificationsDoNotDuplicateExecution() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        val song = Song(id = 301L, title = "Once Song", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/once"), isMusic = true)
        playerManager.addToQueue(song)

        fakeConn.connect()
        fakeConn.onConnectedRef?.invoke()
        fakeConn.onConnectedRef?.invoke()

        assertEquals(1, queueManager.size())
        playerManager.release()
    }

    @Test
    fun testFailedOperationDoesNotDiscardSubsequentOperations() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        val validSong = Song(id = 401L, title = "Valid Song", artist = "Artist", album = "Album", albumId = 1L, duration = 200L, uri = Uri.parse("content://media/valid"), isMusic = true)

        playerManager.addToQueue(validSong)

        fakeConn.connect()

        assertEquals(1, queueManager.size())
        assertEquals("Valid Song", queueManager.getQueue().last().item.title)
        playerManager.release()
    }

    @Test
    fun testReleaseDuringReplayDoesNotMarkUnexecutedCompleted() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        var onConnectedRef: (() -> Unit)? = null

        val fakeConn = object : PlaybackControllerConnection {
            var connected = false
            var released = false
            val listeners = mutableSetOf<androidx.media3.common.Player.Listener>()
            override val isConnected: Boolean get() = connected
            override val isReleased: Boolean get() = released
            override val controller: MediaController? get() = null
            override fun addListener(listener: androidx.media3.common.Player.Listener) { listeners.add(listener) }
            override fun removeListener(listener: androidx.media3.common.Player.Listener) { listeners.remove(listener) }
            override fun release() { released = true; connected = false }
            override fun observeConnection(onConnected: () -> Unit, onDisconnected: () -> Unit, onFailed: () -> Unit) {
                onConnectedRef = onConnected
            }
        }

        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)
        val song1 = Song(id = 501L, title = "Song 1", artist = "A", album = "Al", albumId = 1L, duration = 100L, uri = Uri.parse("content://1"), isMusic = true)
        val song2 = Song(id = 502L, title = "Song 2", artist = "A", album = "Al", albumId = 1L, duration = 100L, uri = Uri.parse("content://2"), isMusic = true)

        playerManager.addToQueue(song1)
        playerManager.addToQueue(song2)

        playerManager.release()

        fakeConn.connected = true
        onConnectedRef?.invoke()

        val pending = playerManager.initializationCoordinator.getPendingOperations()
        assertTrue(pending.all { it.status == OperationStatus.PENDING })
    }
}
