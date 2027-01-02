package com.abhaykrishna.moodmark.data.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.abhaykrishna.moodmark.data.local.HistoryDao
import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.data.local.MomentDao
import com.abhaykrishna.moodmark.data.local.MomentEntity
import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import com.abhaykrishna.moodmark.data.repository.MomentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.*

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningInsightsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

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

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val referenceNowMs = 1781524800000L // 2026-06-15 12:00:00 UTC
    private val calculator = ListeningInsightsCalculator(
        timeProvider = { referenceNowMs },
        timeZone = TimeZone.getTimeZone("UTC")
    )

    @Test
    fun testDefaultPeriodAndLoadingState(): Unit {
        runTest {
            val historyDao = FakeHistoryDao(
                listOf(
                    ListeningHistoryEntity(id = 1, songId = 1, songTitle = "S", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 10000L, completedPlay = true)
                )
            )
            val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)
            val viewModelStore = ViewModelStore()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListeningInsightsViewModel(repo) as T
                }
            }
            val viewModel = ViewModelProvider(viewModelStore, factory)[ListeningInsightsViewModel::class.java]

            assertEquals(ListeningPeriod.LAST_7_DAYS, viewModel.selectedPeriod.value)

            val job = backgroundScope.launch(testDispatcher) {
                viewModel.insights.collect {}
            }

            try {
                val insights = viewModel.insights.filterNotNull().first()
                assertNotNull(insights)
                assertEquals(10000L, insights.totalListeningTimeMs)
                assertFalse(viewModel.isLoading.value)
                assertNull(viewModel.errorMessage.value)
            } finally {
                job.cancel()
                job.join()
                viewModelStore.clear()
            }
        }
    }

    @Test
    fun testPeriodSwitching(): Unit {
        runTest {
            val repo = ListeningInsightsRepository(HistoryRepository(FakeHistoryDao()), MomentsRepository(FakeMomentDao()), calculator)
            val viewModelStore = ViewModelStore()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListeningInsightsViewModel(repo) as T
                }
            }
            val viewModel = ViewModelProvider(viewModelStore, factory)[ListeningInsightsViewModel::class.java]

            val job = backgroundScope.launch(testDispatcher) {
                viewModel.insights.collect {}
            }

            try {
                assertEquals(ListeningPeriod.LAST_7_DAYS, viewModel.selectedPeriod.value)

                viewModel.setPeriod(ListeningPeriod.ALL_TIME)
                assertEquals(ListeningPeriod.ALL_TIME, viewModel.selectedPeriod.value)

                val insights = viewModel.insights.filterNotNull().first()
                assertNotNull(insights)
            } finally {
                job.cancel()
                job.join()
                viewModelStore.clear()
            }
        }
    }

    @Test
    fun testHistorySourceUpdates(): Unit {
        runTest {
            val historyDao = FakeHistoryDao()
            val repo = ListeningInsightsRepository(HistoryRepository(historyDao), MomentsRepository(FakeMomentDao()), calculator)
            val viewModelStore = ViewModelStore()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListeningInsightsViewModel(repo) as T
                }
            }
            val viewModel = ViewModelProvider(viewModelStore, factory)[ListeningInsightsViewModel::class.java]

            val job = backgroundScope.launch(testDispatcher) {
                viewModel.insights.collect {}
            }

            try {
                val initial = viewModel.insights.filterNotNull().first()
                assertEquals(0, initial.recordedSessions)

                historyDao.flow.value = listOf(
                    ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Updated", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs, actualPlayTimeMs = 5000L, completedPlay = true)
                )

                val updated = viewModel.insights.filter { it?.recordedSessions == 1 }.first()
                assertNotNull(updated)
                assertEquals(1, updated?.recordedSessions)
                assertEquals(5000L, updated?.totalListeningTimeMs)
            } finally {
                job.cancel()
                job.join()
                viewModelStore.clear()
            }
        }
    }

    @Test
    fun testMomentsSourceUpdates(): Unit {
        runTest {
            val momentDao = FakeMomentDao()
            val repo = ListeningInsightsRepository(HistoryRepository(FakeHistoryDao()), MomentsRepository(momentDao), calculator)
            val viewModelStore = ViewModelStore()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListeningInsightsViewModel(repo) as T
                }
            }
            val viewModel = ViewModelProvider(viewModelStore, factory)[ListeningInsightsViewModel::class.java]

            val job = backgroundScope.launch(testDispatcher) {
                viewModel.insights.collect {}
            }

            try {
                val initial = viewModel.insights.filterNotNull().first()
                assertEquals(0, initial.moodInsights.find { it.moodTag == "Lifts Me" }?.momentCount)

                momentDao.flow.value = listOf(
                    MomentEntity(id = 1, songId = 1, songTitle = "S", artist = "A", albumId = 1, songUri = "u", position = 100, createdAt = referenceNowMs, moodTag = "Lifts Me")
                )

                val updated = viewModel.insights.filter { insights ->
                    insights?.moodInsights?.find { it.moodTag == "Lifts Me" }?.momentCount == 1
                }.first()

                assertNotNull(updated)
                assertEquals(1, updated?.moodInsights?.find { it.moodTag == "Lifts Me" }?.momentCount)
            } finally {
                job.cancel()
                job.join()
                viewModelStore.clear()
            }
        }
    }

    @Test
    fun testRuntimeExceptionHandling(): Unit {
        runTest {
            val errorFlow = flow {
                emit(emptyList<ListeningHistoryEntity>())
                throw RuntimeException("ViewModel Error")
            }
            val fakeDao = object : HistoryDao by FakeHistoryDao() {
                override fun getAllHistory(): Flow<List<ListeningHistoryEntity>> = errorFlow
            }
            val repo = ListeningInsightsRepository(HistoryRepository(fakeDao), MomentsRepository(FakeMomentDao()), calculator)
            val viewModelStore = ViewModelStore()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ListeningInsightsViewModel(repo) as T
                }
            }
            val viewModel = ViewModelProvider(viewModelStore, factory)[ListeningInsightsViewModel::class.java]

            val job = backgroundScope.launch(testDispatcher) {
                viewModel.insights.collect {}
            }

            try {
                val errorMessage = viewModel.errorMessage.filterNotNull().first()
                assertNotNull(errorMessage)
                assertTrue(errorMessage.contains("ViewModel Error"))
                assertFalse(viewModel.isLoading.value)
            } finally {
                job.cancel()
                job.join()
                viewModelStore.clear()
            }
        }
    }
}
