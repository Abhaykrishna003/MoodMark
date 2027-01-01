package com.abhaykrishna.moodmark.playback

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.abhaykrishna.moodmark.data.model.Song
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaControllerLifecycleTest {

    private class FakePlaybackController : PlaybackControllerConnection {
        var connected = false
        var released = false
        val listeners = mutableSetOf<Player.Listener>()

        override val isConnected: Boolean
            get() = connected

        override val isReleased: Boolean
            get() = released

        override val controller: MediaController?
            get() = null

        override fun addListener(listener: Player.Listener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners.remove(listener)
        }

        override fun release() {
            released = true
            connected = false
        }

        override fun observeConnection(onConnected: () -> Unit, onDisconnected: () -> Unit, onFailed: () -> Unit) {
            if (connected) onConnected()
        }

        fun connect() {
            connected = true
        }

        fun disconnect() {
            connected = false
        }
    }

    @Test
    fun testRepeatedReleaseIsIdempotentAndSafe() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = FakePlaybackController())

        playerManager.release()
        playerManager.release()
        playerManager.release()
        assertFalse(playerManager.isAdHocActive())
    }

    @Test
    fun testAttachAReplaceWithBPostConnectionARemovedBRemains() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController().apply { connect() }
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        playerManager.setPlaybackListener { }
        assertEquals(1, fakeConn.listeners.size)
        val listenerA = fakeConn.listeners.first()

        playerManager.setPlaybackListener { }
        assertEquals(1, fakeConn.listeners.size)
        val listenerB = fakeConn.listeners.first()

        assertNotEquals(listenerA, listenerB)

        playerManager.release()
        assertEquals(0, fakeConn.listeners.size)
    }

    @Test
    fun testReleaseBeforeConnectionCompletionNoAttachment() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController() // disconnected
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        playerManager.setPlaybackListener { }
        playerManager.release()

         fakeConn.connect()
        assertEquals(0, fakeConn.listeners.size)
    }

    @Test
    fun testDisconnectionLeavesNoStaleListeners() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queueManager = QueueManager<QueueItem<Song>>()
        val fakeConn = FakePlaybackController().apply { connect() }
        val playerManager = MusicPlayerManager(context, queueManager, injectedConnection = fakeConn)

        playerManager.setPlaybackListener { }
        assertEquals(1, fakeConn.listeners.size)

        fakeConn.disconnect()
        playerManager.release()
        assertEquals(0, fakeConn.listeners.size)
    }
}
