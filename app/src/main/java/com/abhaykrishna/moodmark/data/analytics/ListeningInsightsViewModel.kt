package com.abhaykrishna.moodmark.data.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*

class ListeningInsightsViewModel(
    insightsRepository: ListeningInsightsRepository
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(ListeningPeriod.LAST_7_DAYS)
    val selectedPeriod: StateFlow<ListeningPeriod> = _selectedPeriod.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val insights: StateFlow<ListeningInsights?> = insightsRepository.getInsights(_selectedPeriod)
        .onStart {
            _isLoading.value = true
            _errorMessage.value = null
        }
        .map<ListeningInsights, ListeningInsights?> { insights ->
            _isLoading.value = false
            _errorMessage.value = null
            insights
        }
        .catch { e ->
            if (e !is CancellationException) {
                _errorMessage.value = e.localizedMessage ?: "Unknown error occurred"
            }
            _isLoading.value = false
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    fun setPeriod(period: ListeningPeriod) {
        _selectedPeriod.value = period
    }
}
