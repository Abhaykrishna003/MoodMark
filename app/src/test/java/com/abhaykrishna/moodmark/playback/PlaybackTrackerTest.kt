package com.abhaykrishna.moodmark.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.abhaykrishna.moodmark.data.local.HistoryDao
import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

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
                    listeners.remove(args[0])
                }
            }
            else -> null
        }
    } as Player

    fun simulatePlay(item: Any?) {
        mockCurrentMediaItem = item
        mockIsPlaying = true
        listeners.forEach { it.onIsPlayingChanged(true) }
    }

    fun simulatePause() {
        mockIsPlaying = false
        listeners.forEach { it.onIsPlayingChanged(false) }
    }

    fun simulateSeek(positionMs: Long) {
        val oldInfo = Player.PositionInfo(null, 0, null, 0, 0, 0, 0, 0)
        val newInfo = Player.PositionInfo(null, 0, null, 0, 0, positionMs, 0, 0)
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
    private val songDataMap = mutableMapOf<MediaItem, Triple<Long, String, Long>>()

    @Before
    fun setUp() {
        fakeDao = FakeHistoryDao()
        historyRepository = HistoryRepository(fakeDao)
        fakePlayer = FakePlayer()
        testScheduler = TestTaskScheduler()
        fakeTimeMs = 1000L
        fakeWallClockMs = 1700000000000L
        songDataMap.clear()
    }

    private fun createTestMediaItemAndSession(songId: Long, duration: Long, mediaIdSuffix: String = ""): Pair<MediaItem, ListeningSession> {
        val mediaItem = MediaItem.Builder()
            .setMediaId("entry_$songId$mediaIdSuffix")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Title $songId")
                    .build()
            )
            .build()
        songDataMap[mediaItem] = Triple(songId, "Title $songId", duration)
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
                val mediaItem = item as? MediaItem
                val data = songDataMap[mediaItem]
                if (data != null) {
                    ListeningSession(
                        songId = data.first,
                        songTitle = data.second,
                        artist = "Artist",
                        album = "Album",
                        albumId = 100L,
                        songUri = "content://media/${data.first}",
                        duration = data.third,
                        startTime = fakeWallClockMs
                    )
                } else null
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
    fun testPauseAndResumeAccumulation() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(101L, 200_000L)

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 10_000L
        tracker.tick()

        fakePlayer.simulatePause()
        fakeTimeMs += 50_000L // time passes while paused, should not accumulate

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 25_000L
        tracker.tick()

        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(35_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testSeekDiscontinuityHandling() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(102L, 200_000L)

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 10_000L
        tracker.tick()

        fakePlayer.simulateSeek(120_000L)
        fakeTimeMs += 15_000L
        tracker.tick()

        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(25_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testMediaItemTransitionFlushesPreviousAndStartsNew() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(103L, 200_000L, "_1")
        val (item2, _) = createTestMediaItemAndSession(104L, 200_000L, "_2")

        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 35_000L
        tracker.tick()

        fakePlayer.simulateTransition(item2, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        fakeTimeMs += 40_000L
        tracker.tick()
        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(2, list.size)
            assertEquals(103L, list[0].songId)
            assertEquals(35_000L, list[0].actualPlayTimeMs)
            assertEquals(104L, list[1].songId)
            assertEquals(40_000L, list[1].actualPlayTimeMs)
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

    @Test
    fun testRecentlyPlayedEligibilityAndAnalyticsSeparation() {
        val sessionShort = ListeningSession(
            songId = 1L,
            songTitle = "Short",
            artist = "A",
            album = "Album",
            albumId = 0L,
            songUri = "",
            duration = 200_000L
        )
        sessionShort.addPlaybackTime(3_500L) // 3.5 seconds

        assertTrue("Recently Played eligibility should pass at 3.5s", sessionShort.checkRecentlyPlayedEligibility())
        assertFalse("Analytics qualification should fail at 3.5s (requires 30s)", sessionShort.checkQualification())

        val sessionLong = ListeningSession(
            songId = 1L,
            songTitle = "Long",
            artist = "A",
            album = "Album",
            albumId = 0L,
            songUri = "",
            duration = 200_000L
        )
        sessionLong.addPlaybackTime(35_000L) // 35 seconds
        assertTrue("Analytics qualification should pass at 35s", sessionLong.checkQualification())
    }

    @Test
    fun testImmediatePersistenceAtThreeSeconds() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(77L, 200_000L)
        fakePlayer.mockCurrentMediaItem = item

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 3_500L // 3.5 seconds
        tracker.tick()

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals("Should be persisted immediately at 3.5s without waiting for 10s tick", 1, list.size)
            assertEquals(3_500L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testPeriodicDurationUpdates() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(88L, 200_000L)
        fakePlayer.mockCurrentMediaItem = item

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 12_000L // crosses 3s and 10s tick
        tracker.tick()

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(12_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testPausePersistence() {
        val tracker = createTracker()
        val (item, _) = createTestMediaItemAndSession(89L, 200_000L)
        fakePlayer.mockCurrentMediaItem = item

        fakePlayer.simulatePlay(item)
        fakeTimeMs += 4_000L
        tracker.tick()
        fakePlayer.simulatePause()
        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertEquals(1, list.size)
            assertEquals(4_000L, list[0].actualPlayTimeMs)
        }
        tracker.release()
    }

    @Test
    fun testTrackTransitionPersistence() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(90L, 200_000L, "_1")
        val (item2, _) = createTestMediaItemAndSession(91L, 200_000L, "_2")
        fakePlayer.mockCurrentMediaItem = item1

        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 4_000L
        tracker.tick()
        fakePlayer.simulateTransition(item2, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            assertTrue(list.any { it.songId == 90L })
        }
        tracker.release()
    }

    @Test
    fun testReplayOrderingAndDuplicateHandling() {
        val tracker = createTracker()
        val (item1, _) = createTestMediaItemAndSession(92L, 200_000L, "_1")
        fakePlayer.mockCurrentMediaItem = item1

        // Play song 92L first time
        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 5_000L
        tracker.tick()
        fakePlayer.simulatePause()
        tracker.flushCurrentSession(completed = false)

        // Replay song 92L second time
        fakeTimeMs += 10_000L
        fakePlayer.simulatePlay(item1)
        fakeTimeMs += 5_000L
        tracker.tick()
        fakePlayer.simulatePause()
        tracker.flushCurrentSession(completed = false)

        runBlocking {
            historyRepository.shutdown()
            val list = fakeDao.getAllHistoryList()
            // Replaying creates separate history sessions which HomeScreen de-duplicates by songId, showing latest played at top
            assertEquals(2, list.size)
            assertEquals(92L, list[0].songId)
            assertEquals(92L, list[1].songId)
        }
        tracker.release()
    }

    @Test
    fun testInvalidDurationHandling() {
        val sessionZero = ListeningSession(
            songId = 1L, songTitle = "Zero", artist = "A", album = "", albumId = 0L, songUri = "", duration = 0L
        )
        sessionZero.addPlaybackTime(5_000L)
        assertFalse("Zero duration should not automatically qualify for analytics", sessionZero.checkQualification())
        assertTrue("Zero duration qualifies for recently played if played >= 3s", sessionZero.checkRecentlyPlayedEligibility())
    }
}
