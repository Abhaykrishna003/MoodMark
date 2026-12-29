package com.abhaykrishna.moodmark.data.repository

import com.abhaykrishna.moodmark.data.local.HistoryDao
import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import com.abhaykrishna.moodmark.playback.ListeningSession
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class HistoryRepository(
    private val historyDao: HistoryDao
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val sessionRowIds = ConcurrentHashMap<String, Long>()
    private val activeJobs = mutableSetOf<Job>()
    private val shutdownMutex = Mutex()
    private val jobExceptions = Collections.synchronizedList(mutableListOf<Throwable>())

    @Volatile
    private var isShuttingDown = false

    fun getAllHistory(): Flow<List<ListeningHistoryEntity>> {
        return historyDao.getAllHistory()
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    fun saveOrUpdateSession(session: ListeningSession) {
        if (!session.checkRecentlyPlayedEligibility()) return

        synchronized(this) {
            if (isShuttingDown) return
            val job = repositoryScope.launch {
                try {
                    saveOrUpdateInternal(session)
                } catch (e: Throwable) {
                    jobExceptions.add(e)
                    throw e
                }
            }
            activeJobs.add(job)
            job.invokeOnCompletion {
                synchronized(this) {
                    activeJobs.remove(job)
                }
            }
        }
    }

    suspend fun flushSessionSync(session: ListeningSession): Result<Unit> {
        if (!session.checkRecentlyPlayedEligibility()) return Result.failure(IllegalArgumentException("Session not qualified for Recently Played"))
        val pending = synchronized(this) {
            if (isShuttingDown) return Result.failure(IllegalStateException("Repository is shutting down"))
            activeJobs.toList()
        }
        return try {
            pending.joinAll()
            if (jobExceptions.isNotEmpty()) {
                return Result.failure(jobExceptions.first())
            }
            saveOrUpdateInternal(session)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shutdown(): Result<Unit> {
        return shutdownMutex.withLock {
            try {
                val pending = synchronized(this) {
                    isShuttingDown = true
                    activeJobs.toList()
                }
                pending.joinAll()
                if (jobExceptions.isNotEmpty()) {
                    return Result.failure(jobExceptions.first())
                }
                repositoryScope.cancel()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private suspend fun saveOrUpdateInternal(session: ListeningSession) {
        mutex.withLock {
            val entity = session.toEntity()
            val existingId = sessionRowIds[session.sessionId]
            if (existingId != null) {
                val updatedEntity = entity.copy(id = existingId)
                historyDao.updateHistory(updatedEntity)
            } else {
                val newId = historyDao.insertHistory(entity)
                sessionRowIds[session.sessionId] = newId
            }
        }
    }
}
