package com.example.service

import com.example.data.IslandEventType
import com.example.data.IslandStateHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Drives real in-island countdown timer and stopwatch tickers.
 */
object TimerStopwatchController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var stopwatchJob: Job? = null

    fun startTimer(seconds: Int) {
        timerJob?.cancel()
        val safeSeconds = seconds.coerceIn(5, 36000)
        IslandStateHub.updateRuntime {
            it.copy(
                timer = it.timer.copy(
                    isRunning = true,
                    totalSeconds = safeSeconds,
                    remainingSeconds = safeSeconds,
                    isFinished = false
                ),
                activeEvent = IslandEventType.TIMER
            )
        }
        timerJob = scope.launch {
            var remaining = safeSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                IslandStateHub.updateRuntime {
                    it.copy(
                        timer = it.timer.copy(
                            remainingSeconds = remaining,
                            isRunning = remaining > 0,
                            isFinished = remaining == 0
                        )
                    )
                }
            }
            if (remaining == 0) {
                IslandStateHub.triggerEdgeLight(appColorArgb = 0xFFFFB300L)
                IslandStateHub.expandOrCollapse(true)
            }
        }
    }

    fun pauseTimer() {
        timerJob?.cancel()
        IslandStateHub.updateRuntime {
            it.copy(timer = it.timer.copy(isRunning = false))
        }
    }

    fun resumeTimer() {
        val current = IslandStateHub.runtime.value.timer
        if (current.isRunning || current.remainingSeconds <= 0) return
        timerJob?.cancel()
        IslandStateHub.updateRuntime {
            it.copy(
                timer = it.timer.copy(isRunning = true, isFinished = false),
                activeEvent = IslandEventType.TIMER
            )
        }
        timerJob = scope.launch {
            var remaining = current.remainingSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                IslandStateHub.updateRuntime {
                    it.copy(
                        timer = it.timer.copy(
                            remainingSeconds = remaining,
                            isRunning = remaining > 0,
                            isFinished = remaining == 0
                        )
                    )
                }
            }
            if (remaining == 0) {
                IslandStateHub.triggerEdgeLight(appColorArgb = 0xFFFFB300L)
                IslandStateHub.expandOrCollapse(true)
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        IslandStateHub.updateRuntime { state ->
            val nextEvent = if (state.activeEvent == IslandEventType.TIMER) IslandEventType.IDLE else state.activeEvent
            state.copy(
                timer = state.timer.copy(
                    isRunning = false,
                    remainingSeconds = state.timer.totalSeconds,
                    isFinished = false
                ),
                activeEvent = nextEvent
            )
        }
    }

    fun toggleStopwatch() {
        val current = IslandStateHub.runtime.value.stopwatch
        if (current.isRunning) {
            pauseStopwatch()
        } else {
            startStopwatch()
        }
    }

    fun startStopwatch() {
        stopwatchJob?.cancel()
        val startElapsed = IslandStateHub.runtime.value.stopwatch.elapsedMs
        val startWall = System.currentTimeMillis() - startElapsed
        IslandStateHub.updateRuntime {
            it.copy(
                stopwatch = it.stopwatch.copy(isRunning = true),
                activeEvent = if (it.activeCall == null) IslandEventType.STOPWATCH else it.activeEvent
            )
        }
        stopwatchJob = scope.launch {
            while (isActive) {
                delay(100L)
                val elapsed = System.currentTimeMillis() - startWall
                IslandStateHub.updateRuntime {
                    it.copy(stopwatch = it.stopwatch.copy(elapsedMs = elapsed, isRunning = true))
                }
            }
        }
    }

    fun pauseStopwatch() {
        stopwatchJob?.cancel()
        IslandStateHub.updateRuntime {
            it.copy(stopwatch = it.stopwatch.copy(isRunning = false))
        }
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        IslandStateHub.updateRuntime { state ->
            val nextEvent = if (state.activeEvent == IslandEventType.STOPWATCH) IslandEventType.IDLE else state.activeEvent
            state.copy(
                stopwatch = state.stopwatch.copy(isRunning = false, elapsedMs = 0L),
                activeEvent = nextEvent
            )
        }
    }

    fun formatTimer(totalSeconds: Int): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return String.format("%02d:%02d", m, s)
    }

    fun formatStopwatch(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        val tenths = ((elapsedMs % 1000L) / 100L).toInt()
        return String.format("%02d:%02d.%d", m, s, tenths)
    }
}
