package com.abhaykrishna.moodmark.data.analytics

import com.abhaykrishna.moodmark.data.repository.HistoryRepository
import com.abhaykrishna.moodmark.data.repository.MomentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*

class ListeningInsightsRepository(
    historyRepository: HistoryRepository,
    momentsRepository: MomentsRepository,
    private val calculator: ListeningInsightsCalculator = ListeningInsightsCalculator()
) {

    // Combine history and Moments streams ONCE to avoid redundant database subscriptions
    private val sourceFlow = combine(
        historyRepository.getAllHistory(),
        momentsRepository.getAllMoments()
    ) { history, moments ->
        history to moments
    }

    fun getInsights(period: ListeningPeriod): Flow<ListeningInsights> {
        return getInsights(flowOf(period))
    }

    fun getInsights(periodFlow: Flow<ListeningPeriod>): Flow<ListeningInsights> {
        return combine(sourceFlow, periodFlow) { (history, moments), period ->
            calculator.calculateInsights(history, moments, period)
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }
}
