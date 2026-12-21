package com.declic.app.focus

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

data class FocusTimerState(
    val taskId: Long? = null,
    val microStepId: Long? = null,
    val taskTitle: String = "",
    val microStepTitle: String? = null,
    val totalDurationMs: Long = DEFAULT_DURATION_MS,
    val remainingMs: Long = DEFAULT_DURATION_MS,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val isCompleted: Boolean = false,
    val endTimeFormatted: String = "",
    val isTwoMinuteMode: Boolean = false,
) {
    val progressRatio: Float
        get() = if (totalDurationMs <= 0L) {
            0f
        } else {
            (remainingMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        }

    val formattedRemaining: String
        get() {
            val totalSeconds = ceil(remainingMs.coerceAtLeast(0L) / 1000.0).toLong()
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.FRANCE, "%02d:%02d", minutes, seconds)
        }

    val displayHeadline: String
        get() = microStepTitle?.takeIf { it.isNotBlank() }
            ?: taskTitle.takeIf { it.isNotBlank() }
            ?: "Session Focus"

    companion object {
        const val DEFAULT_DURATION_MS = 10 * 60 * 1000L
        const val TWO_MINUTES_MS = 2 * 60 * 1000L
        const val MIN_DURATION_MS = 60 * 1000L
        const val MAX_DURATION_MS = 120 * 60 * 1000L
        const val FIVE_MINUTES_MS = 5 * 60 * 1000L
    }
}

/**
 * Drift-free countdown engine anchored on a monotonic elapsed-realtime clock
 * ([SystemClock.elapsedRealtime] on Android) so CPU sleep or screen lock never causes drift.
 */
class FocusTimerEngine(
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClockProvider: () -> LocalTime = { LocalTime.now() },
) {
    private val lock = Any()
    private var targetEndElapsedMs: Long? = null

    private val _state = MutableStateFlow(
        FocusTimerState(
            endTimeFormatted = formatEndTime(FocusTimerState.DEFAULT_DURATION_MS),
        )
    )
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    fun configureSession(
        durationMs: Long,
        taskTitle: String = "",
        microStepTitle: String? = null,
        taskId: Long? = null,
        microStepId: Long? = null,
        isTwoMinuteMode: Boolean = durationMs == FocusTimerState.TWO_MINUTES_MS,
    ) = synchronized(lock) {
        val safeDuration = durationMs.coerceIn(
            FocusTimerState.MIN_DURATION_MS,
            FocusTimerState.MAX_DURATION_MS,
        )
        targetEndElapsedMs = null
        _state.value = FocusTimerState(
            taskId = taskId,
            microStepId = microStepId,
            taskTitle = taskTitle,
            microStepTitle = microStepTitle,
            totalDurationMs = safeDuration,
            remainingMs = safeDuration,
            isRunning = false,
            hasStarted = false,
            isCompleted = false,
            endTimeFormatted = formatEndTime(safeDuration),
            isTwoMinuteMode = isTwoMinuteMode,
        )
    }

    fun start(
        durationMs: Long? = null,
        taskTitle: String? = null,
        microStepTitle: String? = null,
        taskId: Long? = null,
        microStepId: Long? = null,
        isTwoMinuteMode: Boolean? = null,
    ) = synchronized(lock) {
        val current = _state.value
        val effectiveDuration = (durationMs ?: current.remainingMs.takeIf { it > 0L } ?: current.totalDurationMs)
            .coerceIn(FocusTimerState.MIN_DURATION_MS, FocusTimerState.MAX_DURATION_MS)
        val effectiveTotal = if (durationMs != null) {
            effectiveDuration
        } else {
            max(current.totalDurationMs, effectiveDuration)
        }
        val twoMin = isTwoMinuteMode
            ?: if (durationMs != null) durationMs == FocusTimerState.TWO_MINUTES_MS else current.isTwoMinuteMode

        val nowElapsed = elapsedRealtimeProvider()
        targetEndElapsedMs = nowElapsed + effectiveDuration

        _state.value = current.copy(
            taskId = taskId ?: current.taskId,
            microStepId = microStepId ?: current.microStepId,
            taskTitle = taskTitle ?: current.taskTitle,
            microStepTitle = microStepTitle ?: current.microStepTitle,
            totalDurationMs = effectiveTotal,
            remainingMs = effectiveDuration,
            isRunning = true,
            hasStarted = true,
            isCompleted = false,
            endTimeFormatted = formatEndTime(effectiveDuration),
            isTwoMinuteMode = twoMin,
        )
    }

    fun pause() {
        synchronized(lock) {
            val current = _state.value
            if (!current.isRunning) return

            val remaining = computeRemainingMsLocked(current.remainingMs)
            targetEndElapsedMs = null
            _state.value = current.copy(
                remainingMs = remaining,
                isRunning = false,
                endTimeFormatted = formatEndTime(remaining),
            )
        }
    }

    fun resume() {
        synchronized(lock) {
            val current = _state.value
            if (current.isRunning) return

            val remaining = if (current.remainingMs > 0L) current.remainingMs else current.totalDurationMs
            targetEndElapsedMs = elapsedRealtimeProvider() + remaining
            _state.value = current.copy(
                remainingMs = remaining,
                isRunning = true,
                hasStarted = true,
                isCompleted = false,
                endTimeFormatted = formatEndTime(remaining),
            )
        }
    }

    fun adjustTime(deltaMs: Long) = synchronized(lock) {
        val current = _state.value
        val baseRemaining = if (current.isRunning) {
            computeRemainingMsLocked(current.remainingMs)
        } else {
            current.remainingMs
        }
        val newRemaining = (baseRemaining + deltaMs).coerceIn(
            FocusTimerState.MIN_DURATION_MS,
            FocusTimerState.MAX_DURATION_MS,
        )
        val newTotal = if (deltaMs > 0L) {
            max(current.totalDurationMs, newRemaining)
        } else {
            max(current.totalDurationMs, newRemaining)
        }
        val nowElapsed = elapsedRealtimeProvider()
        if (current.isRunning) {
            targetEndElapsedMs = nowElapsed + newRemaining
        }
        _state.value = current.copy(
            totalDurationMs = newTotal,
            remainingMs = newRemaining,
            isCompleted = false,
            isTwoMinuteMode = false,
            endTimeFormatted = formatEndTime(newRemaining),
        )
    }

    fun setTwoMinutes(autoStart: Boolean = _state.value.isRunning) = synchronized(lock) {
        val current = _state.value
        val duration = FocusTimerState.TWO_MINUTES_MS
        targetEndElapsedMs = if (autoStart) elapsedRealtimeProvider() + duration else null
        _state.value = current.copy(
            totalDurationMs = duration,
            remainingMs = duration,
            isRunning = autoStart,
            hasStarted = autoStart || current.hasStarted,
            isCompleted = false,
            isTwoMinuteMode = true,
            endTimeFormatted = formatEndTime(duration),
        )
    }

    fun completeStep() = synchronized(lock) {
        targetEndElapsedMs = null
        val current = _state.value
        _state.value = current.copy(
            remainingMs = 0L,
            isRunning = false,
            isCompleted = true,
            endTimeFormatted = formatEndTime(0L),
        )
    }

    fun stop() = synchronized(lock) {
        targetEndElapsedMs = null
        val current = _state.value
        val resetDuration = current.totalDurationMs.coerceIn(
            FocusTimerState.MIN_DURATION_MS,
            FocusTimerState.MAX_DURATION_MS,
        )
        _state.value = current.copy(
            remainingMs = resetDuration,
            isRunning = false,
            hasStarted = false,
            isCompleted = false,
            endTimeFormatted = formatEndTime(resetDuration),
        )
    }

    /**
     * Recomputes remaining time directly from [elapsedRealtimeProvider].
     * Returns `true` strictly on the transition that completes the countdown.
     */
    fun tick(): Boolean = synchronized(lock) {
        val current = _state.value
        if (!current.isRunning) return false

        val remaining = computeRemainingMsLocked(current.remainingMs)
        if (remaining <= 0L) {
            targetEndElapsedMs = null
            _state.value = current.copy(
                remainingMs = 0L,
                isRunning = false,
                isCompleted = true,
                endTimeFormatted = formatEndTime(0L),
            )
            return true
        }

        _state.value = current.copy(
            remainingMs = remaining,
            endTimeFormatted = formatEndTime(remaining),
        )
        return false
    }

    private fun computeRemainingMsLocked(fallback: Long): Long {
        val end = targetEndElapsedMs ?: return fallback
        return (end - elapsedRealtimeProvider()).coerceAtLeast(0L)
    }

    private fun formatEndTime(remainingMs: Long): String {
        val secondsToAdd = ceil(remainingMs.coerceAtLeast(0L) / 1000.0).toLong()
        val endTime = wallClockProvider().plusSeconds(secondsToAdd)
        return String.format(Locale.FRANCE, "%02dh%02d", endTime.hour, endTime.minute)
    }
}
