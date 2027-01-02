package com.abhaykrishna.moodmark.data.analytics

import com.abhaykrishna.moodmark.data.local.HistoryDao
import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.data.local.MomentDao
import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import com.abhaykrishna.moodmark.data.repository.MomentsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.util.*

private class FakeHistoryDao(initial: List<ListeningHistoryEntity> = emptyList()) : HistoryDao {
    val flow = MutableStateFlow(initial)
    override fun getAllHistory(): Flow<List<ListeningHistoryEntity>> = flow
    override suspend fun insertHistory(history: ListeningHistoryEntity): Long = 0L
    override suspend fun insertAllHistory(history: List<ListeningHistoryEntity>) {}
    override suspend fun updateHistory(history: ListeningHistoryEntity) {}
    override suspend fun deleteHistoryEntry(id: Long) {}
    override suspend fun clearHistory() { flow.value = emptyList() }
    override suspend fun getHistoryForSong(songId: Long) = emptyList<ListeningHistoryEntity>()
    override suspend fun getAllHistoryList() = flow.value
}

private class FakeMomentDao(initial: List<MomentEntity> = emptyList()) : MomentDao {
    val flow = MutableStateFlow(initial)
    override fun getAllMoments(): Flow<List<MomentEntity>> = flow
    override suspend fun insertMoment(moment: MomentEntity) {}
    override suspend fun insertMoments(moments: List<MomentEntity>) {}
    override suspend fun updateMoment(moment: MomentEntity) {}
    override suspend fun getAllMomentsList() = flow.value
    override suspend fun deleteMoment(moment: MomentEntity) {}
    override suspend fun deleteAllMoments() { flow.value = emptyList() }
}

class ListeningInsightsRepositoryTest {

    private val referenceNowMs = 1781524800000L // 2026-06-15 12:00:00 UTC
    private val calculator = ListeningInsightsCalculator(
        timeProvider = { referenceNowMs },
        timeZone = TimeZone.getTimeZone("UTC")
    )

    @Test
    fun testA_EmptyHistoryAndMoments(): Unit = runBlocking {
        val historyRepo = HistoryRepository(FakeHistoryDao())
        val momentsRepo = MomentsRepository(FakeMomentDao())
        val repo = ListeningInsightsRepository(historyRepo, momentsRepo, calculator)

        val insights = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(0L, insights.totalListeningTimeMs)
        assertEquals(0, insights.recordedSessions)
        assertTrue(insights.topSongs.isEmpty())
    }

    @Test
    fun testB_HistoryOnlyData(): Unit = runBlocking {
        val historyDao = FakeHistoryDao(
            listOf(
                ListeningHistoryEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", duration = 200000, playedAt = 1000L, actualPlayTimeMs = 150000, completedPlay = true)
            )
        )
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)

        val insights = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(150000L, insights.totalListeningTimeMs)
        assertEquals(1, insights.recordedSessions)
    }

    @Test
    fun testC_MomentsOnlyData(): Unit = runBlocking {
        val historyRepo = HistoryRepository(FakeHistoryDao())
        val momentDao = FakeMomentDao(
            listOf(
                MomentEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", position = 500, createdAt = 1000L, moodTag = "Lifts Me")
            )
        )
        val repo = ListeningInsightsRepository(historyRepo, MomentsRepository(momentDao), calculator)

        val insights = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(0L, insights.totalListeningTimeMs)
        assertEquals(1, insights.moodInsights.find { it.moodTag == "Lifts Me" }?.momentCount)
    }

    @Test
    fun testD_CombinedHistoryAndMoments(): Unit = runBlocking {
        val historyDao = FakeHistoryDao(
            listOf(
                ListeningHistoryEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", duration = 200000, playedAt = 1000L, actualPlayTimeMs = 60000L, completedPlay = true)
            )
        )
        val momentDao = FakeMomentDao(
            listOf(
                MomentEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", position = 500, createdAt = 1000L, moodTag = "Calms Me")
            )
        )
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(momentDao), calculator)

        val insights = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(60000L, insights.totalListeningTimeMs)
        assertEquals(1, insights.moodInsights.find { it.moodTag == "Calms Me" }?.momentCount)
    }

    @Test
    fun testE_AllTimeVsLast7Days(): Unit = runBlocking {
        val oldTimestamp = referenceNowMs - (15L * 24 * 3600 * 1000L)
        val historyDao = FakeHistoryDao(
            listOf(
                ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Old", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = oldTimestamp, actualPlayTimeMs = 10000L, completedPlay = true),
                ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Recent", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 20000L, completedPlay = true)
            )
        )
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)

        val allTime = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(2, allTime.recordedSessions)

        val last7 = withTimeout(2000L) { repo.getInsights(ListeningPeriod.LAST_7_DAYS).first() }
        assertEquals(1, last7.recordedSessions)
        assertEquals("Recent", last7.topSongs[0].title)
    }

    @Test
    fun testF_ContinuousPeriodFlowCollection(): Unit = runBlocking {
        val oldTimestamp = referenceNowMs - (15L * 24 * 3600 * 1000L)
        val historyDao = FakeHistoryDao(
            listOf(
                ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Old", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = oldTimestamp, actualPlayTimeMs = 10000L, completedPlay = true),
                ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Recent", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 20000L, completedPlay = true)
            )
        )
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)

        val periodFlow = MutableStateFlow(ListeningPeriod.ALL_TIME)
        val channel = Channel<ListeningInsights>(Channel.UNLIMITED)

        val job = launch {
            repo.getInsights(periodFlow).collect { insights ->
                channel.send(insights)
            }
        }

        try {
            val allTime = withTimeout(2000L) { channel.receive() }
            assertEquals(2, allTime.recordedSessions)

            periodFlow.value = ListeningPeriod.LAST_7_DAYS
            val last7 = withTimeout(2000L) { channel.receive() }
            assertEquals(1, last7.recordedSessions)

            periodFlow.value = ListeningPeriod.LAST_30_DAYS
            val last30 = withTimeout(2000L) { channel.receive() }
            assertEquals(2, last30.recordedSessions)
        } finally {
            job.cancel()
            job.join()
            channel.close()
        }
    }

    @Test
    fun testG_HistorySourceUpdates(): Unit = runBlocking {
        val historyDao = FakeHistoryDao()
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)

        val channel = Channel<ListeningInsights>(Channel.UNLIMITED)
        val job = launch {
            repo.getInsights(ListeningPeriod.ALL_TIME).collect { insights ->
                channel.send(insights)
            }
        }

        try {
            val initial = withTimeout(2000L) { channel.receive() }
            assertEquals(0, initial.recordedSessions)

            historyDao.flow.value = listOf(
                ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Added Song", artist = "Artist A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 5000L, completedPlay = true)
            )

            val updated = withTimeout(2000L) { channel.receive() }
            assertEquals(1, updated.recordedSessions)
            assertEquals(5000L, updated.totalListeningTimeMs)
            assertEquals("Added Song", updated.topSongs[0].title)
        } finally {
            job.cancel()
            job.join()
            channel.close()
        }
    }

    @Test
    fun testH_MomentsSourceUpdates(): Unit = runBlocking {
        val momentDao = FakeMomentDao()
        val repo = ListeningInsightsRepository(HistoryRepository(FakeHistoryDao()), MomentsRepository(momentDao), calculator)

        val channel = Channel<ListeningInsights>(Channel.UNLIMITED)
        val job = launch {
            repo.getInsights(ListeningPeriod.ALL_TIME).collect { insights ->
                channel.send(insights)
            }
        }

        try {
            val initial = withTimeout(2000L) { channel.receive() }
            assertEquals(0, initial.moodInsights.find { it.moodTag == "Lifts Me" }?.momentCount)

            momentDao.flow.value = listOf(
                MomentEntity(id = 1, songId = 1, songTitle = "S", artist = "A", albumId = 1, songUri = "u", position = 100, createdAt = referenceNowMs, moodTag = "Lifts Me")
            )

            val updated = withTimeout(2000L) { channel.receive() }
            assertEquals(1, updated.moodInsights.find { it.moodTag == "Lifts Me" }?.momentCount)
        } finally {
            job.cancel()
            job.join()
            channel.close()
        }
    }

    @Test
    fun testI_ErrorPropagation(): Unit = runBlocking {
        val errorFlow = flow {
            emit(emptyList<ListeningHistoryEntity>())
            throw RuntimeException("Database error")
        }
        val fakeDao = object : HistoryDao by FakeHistoryDao() {
            override fun getAllHistory(): Flow<List<ListeningHistoryEntity>> = errorFlow
        }
        val repo = ListeningInsightsRepository(HistoryRepository(fakeDao), MomentsRepository(FakeMomentDao()), calculator)

        var caughtError = false
        try {
            withTimeout(2000L) {
                repo.getInsights(ListeningPeriod.ALL_TIME).collect {}
            }
        } catch (e: Exception) {
            if (e.cause?.message == "Database error" || e.message == "Database error") {
                caughtError = true
            }
        }
        assertTrue(caughtError)
    }

    @Test
    fun testJ_ExplicitTimezoneHandling(): Unit = runBlocking {
        val customCalc = ListeningInsightsCalculator(
            timeProvider = { referenceNowMs },
            timeZone = TimeZone.getTimeZone("America/New_York")
        )
        val historyDao = FakeHistoryDao(
            listOf(
                ListeningHistoryEntity(id = 1, songId = 1, songTitle = "S", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 10000L, completedPlay = true)
            )
        )
        val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), customCalc)

        val insights = withTimeout(2000L) { repo.getInsights(ListeningPeriod.ALL_TIME).first() }
        assertEquals(10000L, insights.totalListeningTimeMs)
    }

    @Test
    fun testK_CancellationBehavior(): Unit = runBlocking {
        val repo = ListeningInsightsRepository(HistoryRepository(FakeHistoryDao()), MomentsRepository(FakeMomentDao()), calculator)

        val channel = Channel<ListeningInsights>(Channel.UNLIMITED)
        val job = launch {
            repo.getInsights(ListeningPeriod.ALL_TIME).collect { insights ->
                channel.send(insights)
            }
        }

        try {
            val firstEmission = withTimeout(2000L) { channel.receive() }
            assertNotNull(firstEmission)

            job.cancel()
            job.join()

            assertNull(channel.tryReceive().getOrNull())
        } finally {
            job.cancel()
            job.join()
            channel.close()
        }
    }
}
