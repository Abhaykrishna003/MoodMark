package com.abhaykrishna.moodmark.playback

import android.os.CountDownTimer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SleepTimerManager(
    private val onTimerExpired: () -> Unit
) {
    private var countDownTimer: CountDownTimer? = null

    private val _remainingTimeMillis = MutableStateFlow(0L)
    val remainingTimeMillis: StateFlow<Long> = _remainingTimeMillis

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning: StateFlow<Boolean> = _isTimerRunning

    fun startTimer(durationMillis: Long) {
        cancelTimer()
        _isTimerRunning.value = true
        _remainingTimeMillis.value = durationMillis

        countDownTimer = object : CountDownTimer(durationMillis, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                _remainingTimeMillis.value = millisUntilFinished
            }

            override fun onFinish() {
                _isTimerRunning.value = false
                _remainingTimeMillis.value = 0L
                onTimerExpired()
            }
        }.start()
    }

    fun cancelTimer() {
        countDownTimer?.cancel()
        countDownTimer = null
        _isTimerRunning.value = false
        _remainingTimeMillis.value = 0L
    }
}
