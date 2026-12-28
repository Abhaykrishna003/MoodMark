package com.abhaykrishna.moodmark.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.abhaykrishna.moodmark.data.local.HistoryDao
import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class FakeHistoryDao : HistoryDao {
    private val lock = Any()
    val historyList = mutableListOf<ListeningHistoryEntity>()
    var shouldFailNext = false

    override suspend fun insertHistory(history: ListeningHistoryEntity): Long {
        synchronized(lock) {
            if (shouldFailNext) throw RuntimeException("Simulated database failure")
            val newId = (historyList.maxOfOrNull { it.id } ?: 0L) + 1L
            historyList.add(history.copy(id = newId))
            return newId
        }
    }

    override suspend fun insertAllHistory(history: List<ListeningHistoryEntity>) {
        synchronized(lock) {
            if (shouldFailNext) throw RuntimeException("Simulated database failure")
            val maxId = historyList.maxOfOrNull { it.id } ?: 0L
            var nextId = maxId
            for (h in history) {
                nextId++
                historyList.add(h.copy(id = nextId))
            }
        }
    }

    override suspend fun updateHistory(history: ListeningHistoryEntity) {
        synchronized(lock) {
            if (shouldFailNext) throw RuntimeException("Simulated database failure")
            val index = historyList.indexOfFirst { it.id == history.id }
            if (index >= 0) {
                historyList[index] = history
            } else {
                throw IllegalArgumentException("Entity with id ${history.id} not found for update")
            }
        }
    }

    override fun getAllHistory() = throw UnsupportedOperationException()
    override suspend fun deleteHistoryEntry(id: Long) {}
    override suspend fun clearHistory() { synchronized(lock) { historyList.clear() } }
    override suspend fun getHistoryForSong(songId: Long) = synchronized(lock) { historyList.filter { it.songId == songId } }
    override suspend fun getAllHistoryList() = synchronized(lock) { historyList.toList() }
}

class TestTaskScheduler : TaskScheduler {
    private val queue = mutableListOf<Runnable>()
    override fun postDelayed(runnable: Runnable, delayMillis: Long) {
        queue.add(runnable)
    }
    override fun removeCallbacks(runnable: Runnable) {
        queue.remove(runnable)
    }
    fun runPending() {
        val list = queue.toList()
        queue.clear()
        list.forEach { it.run() }
    }
}

class FakePlayer {
    var mockIsPlaying: Boolean = false
    var mockPlaybackState: Int = Player.STATE_READY
    var mockCurrentMediaItem: Any? = null
    val listeners = mutableListOf<Player.Listener>()

    val player: Player = Proxy.newProxyInstance(
        Player::class.java.classLoader,
        arrayOf(Player::class.java)
    ) { _, method, args ->
        when (method.name) {
            "isPlaying" -> mockIsPlaying
            "getPlaybackState" -> mockPlaybackState
            "getCurrentMediaItem" -> mockCurrentMediaItem
            "getApplicationLooper" -> null
            "addListener" -> {
                if (!args.isNullOrEmpty() && args[0] is Player.Listener) {
                    listeners.add(args[0] as Player.Listener)
                }
            }
            "removeListener" -> {
                if (!args.isNullOrEmpty() && args[0] is Player.Listener) {
                    listeners.remove(args[0] as Player.Listener)
                }
            }
            else -> {
                when (method.returnType) {
                    Boolean::class.java -> false
                    Int::class.java -> 0
                    Long::class.java -> 0L
                    Float::class.java -> 0f
                    else -> null
                }
            }
        }
    } as Player

    fun simulatePlay(item: Any?) {
        mockCurrentMediaItem = item
        mockIsPlaying = true
        mockPlaybackState = Player.STATE_READY
        listeners.forEach { it.onIsPlayingChanged(true) }
    }

    fun simulatePause() {
        mockIsPlaying = false
        listeners.forEach { it.onIsPlayingChanged(false) }
    }

    fun simulateBuffering() {
        mockPlaybackState = Player.STATE_BUFFERING
        listeners.forEach { it.onPlaybackStateChanged(Player.STATE_BUFFERING) }
    }

    fun simulateReady() {
        mockPlaybackState = Player.STATE_READY
        listeners.forEach { it.onPlaybackStateChanged(Player.STATE_READY) }
    }

    fun simulateSeek() {
        val oldInfo = Player.PositionInfo(null, 0, null, 0, 0, 0, 0, 0)
        val newInfo = Player.PositionInfo(null, 0, null, 0, 0, 0, 0, 0)
        listeners.forEach {
            it.onPositionDiscontinuity(oldInfo, newInfo, Player.DISCONTINUITY_REASON_SEEK)
        }
    }

    fun simulateTransition(item: Any?, reason: Int) {
        mockCurrentMediaItem = item
        listeners.forEach { it.onMediaItemTransition(item as? MediaItem, reason) }
    }

    fun simulateEnded() {
        mockPlaybackState = Player.STATE_ENDED
        listeners.forEach { it.onPlaybackStateChanged(Player.STATE_ENDED) }
    }
}

class PlaybackTrackerTest {

    private lateinit var fakeDao: FakeHistoryDao
    private lateinit var historyRepository: HistoryRepository
    private lateinit var fakePlayer: FakePlayer
    private lateinit var testScheduler: TestTaskScheduler
    private var fakeTimeMs = 1000L
    private var fakeWallClockMs = 1700000000000L
    private val sessionMap = mutableMapOf<MediaItem, ListeningSession>()

    @Before
    fun setUp() {
        fakeDao = FakeHistoryDao()
        historyRepository = HistoryRepository(fakeDao)
        fakePlayer = FakePlayer()
        testScheduler = TestTaskScheduler()
        fakeTimeMs = 1000L
        fakeWallClockMs = 1700000000000L
        sessionMap.clear()
    }

    private fun createTestMediaItemAndSession(songId: Long, duration: Long, mediaIdSuffix: String = ""): Pair<MediaItem, ListeningSession> {
        val session = ListeningSession(
            songId = songId,
            songTitle = "Title $songId",
            artist = "Artist",
            album = "Album",
            albumId = 100L,
            songUri = "content://media/$songId",
            duration = duration,
            startTime = fakeWallClockMs
        )
        val mediaItem = MediaItem.Builder()
            .setMediaId("entry_$songId$mediaIdSuffix")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Title $songId")
                    .build()
            )
            .build()
        sessionMap[mediaItem] = session
        return Pair(mediaItem, session)
    }

    private fun createTracker(): PlaybackTracker {
        return PlaybackTracker(
            player = fakePlayer.player,
            historyRepository = historyRepository,
            timeProvider = { fakeTimeMs },
            wallClockProvider = { fakeWallClockMs },
            taskScheduler = testScheduler,
            metadataExtractor = { item ->
                sessionMap[item as? MediaItem]
            }
        )
    }

    @Test
    fun testPeriodicTrackingViaScheduler() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(50L, 200_000L)

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 35_000L
        testScheduler.runPending()

        tracker.flushCurrentSession(completed = true)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(35_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testWallClockTimestampVerification() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(100L, 200_000L)

        fakeWallClockMs = 1700000123456L
        fakePlayer.simulatePlay(item)
        fakeTimeMs += 35_000L
        tracker.tick()
        tracker.flushCurrentSession(completed = true)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(1700000123456L, list[0].playedAt)
        }
        tracker.release()
    }

    @Test
    fun testActiveForwardSeekPreservesPreSeekTime() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(1L, 200_000L)

        // Play for 20 seconds
        fakePlayer.simulatePlay(item)
        fakeTimeMs += 20_000L
        tracker.tick()

        // Seek forward
        fakePlayer.simulateSeek()

        // Play for another 20 seconds (total active = 40 seconds -> qualifies)
        fakeTimeMs += 20_000L
        tracker.tick()

        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(40_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testBufferingExclusion() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(2L, 200_000L)

        // Play for 15s
        fakePlayer.simulatePlay(item)
        fakeTimeMs += 15_000L
        tracker.tick()

        // Enter buffering for 30s
        fakePlayer.simulateBuffering()
        fakeTimeMs += 30_000L

        // Return to ready, play for 20s (total active = 35s >= 30s)
        fakePlayer.simulateReady()
        fakeTimeMs += 20_000L
        tracker.tick()

        tracker.flushCurrentSession(completed = true)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(35_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testConcurrentSavesAndShutdownBarrierRace() {
        val tracker = createTracker()
        val (_, session) = createTestMediaItemAndSession(3L, 200_000L)

        val latch = CountDownLatch(2)
        runBlocking {
            withContext(Dispatchers.Default) {
                launch {
                    latch.countDown()
                    latch.await(2, TimeUnit.SECONDS)
                    historyRepository.saveOrUpdateSession(session)
                }
                launch {
                    latch.countDown()
                    latch.await(2, TimeUnit.SECONDS)
                    historyRepository.shutdown()
                }
            }
        }

        runBlocking {
            val list = fakeDao.getAllHistoryList()
            assertTrue(list.size <= 1)
        }
        tracker.release()
    }

    @Test
    fun testServiceShutdownAfterNaturalCompletion() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(4L, 200_000L)

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 40_000L
        tracker.tick()

        fakePlayer.simulateEnded()

        runBlocking {
            historyRepository.shutdown()
        }

        runBlocking {
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertTrue(list[0].completedPlay)
        }
        tracker.release()
    }

    @Test
    fun testManualSkipAndStopIncomplete() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(6L, 200_000L, "_1")
        val (item2, _) = createTestMediaItemAndSession(7L, 200_000L, "_2")

        // Manual skip (PLAYLIST_CHANGED) after 35s
        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 35_000L
        tracker.tick()
        fakePlayer.simulateTransition(item2, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)

        // Manual stop after 35s
        fakeTimeMs += 35_000L
        tracker.tick()
        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(2, list.size)
            assertFalse(list[0].completedPlay)
            assertFalse(list[1].completedPlay)
        }
        tracker.release()
    }

    @Test
    fun testRepeatOneAndNaturalCompletionWithTransition() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(8L, 200_000L, "_1")
        val (item2, _) = createTestMediaItemAndSession(8L, 200_000L, "_2")

        // Repeat one repetition
        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 35_000L
        tracker.tick()
        fakePlayer.simulateTransition(item1, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)

        // Natural completion followed by transition
        fakeTimeMs += 35_000L
        tracker.tick()
        fakePlayer.simulateEnded()
        fakePlayer.simulateTransition(item2, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(2, list.size)
            assertTrue(list[0].completedPlay)
            assertTrue(list[1].completedPlay)
        }
        tracker.release()
    }

    @Test
    fun testDuplicateQueueEntriesProduceSeparateSessions() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(5L, 200_000L, "_1")
        val (item2, _) = createTestMediaItemAndSession(5L, 200_000L, "_2")

        // Play first entry for 35s, transition via AUTO
        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 35_000L
        tracker.tick()
        fakePlayer.simulateTransition(item2, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)

        // Play second entry for 35s, end naturally
        fakeTimeMs += 35_000L
        tracker.tick()
        fakePlayer.simulateEnded()

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(2, list.size)
            assertEquals(1L, list[0].id)
            assertEquals(2L, list[1].id)
        }
        tracker.release()
    }
}
