package com.declic.app.domain

import com.declic.app.data.preferences.UserPreferences
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

enum class DaySegment(val label: String) {
    MORNING("Matin"),
    AFTERNOON("Après-midi"),
    EVENING("Soir"),
}

data class DayTimelineState(
    val progress: Float,
    val progressPercent: Int,
    val formattedTime: String,
    val segment: DaySegment,
    val dayStartHour: Int,
    val dayEndHour: Int,
)

object DayTimelineCalculator {

    fun calculate(
        currentTime: LocalTime,
        dayStartHour: Int = UserPreferences.DEFAULT_DAY_START_HOUR,
        dayEndHour: Int = UserPreferences.DEFAULT_DAY_END_HOUR,
    ): DayTimelineState {
        val safeStartHour = dayStartHour.coerceIn(0, 22)
        val safeEndHour = if (dayEndHour > safeStartHour) {
            dayEndHour.coerceIn(1, 23)
        } else {
            UserPreferences.DEFAULT_DAY_END_HOUR.coerceAtLeast(safeStartHour + 1)
        }

        val startMinutes = safeStartHour * 60f
        val endMinutes = safeEndHour * 60f
        val currentMinutes = currentTime.hour * 60f + currentTime.minute + (currentTime.second / 60f)

        val rawProgress = (currentMinutes - startMinutes) / (endMinutes - startMinutes)
        val clampedProgress = rawProgress.coerceIn(0f, 1f)
        val progressPercent = (clampedProgress * 100f).roundToInt().coerceIn(0, 100)

        val segment = when {
            clampedProgress < 1f / 3f -> DaySegment.MORNING
            clampedProgress < 2f / 3f -> DaySegment.AFTERNOON
            else -> DaySegment.EVENING
        }

        val formattedTime = String.format(
            Locale.FRANCE,
            "%02dh%02d",
            currentTime.hour,
            currentTime.minute,
        )

        return DayTimelineState(
            progress = clampedProgress,
            progressPercent = progressPercent,
            formattedTime = formattedTime,
            segment = segment,
            dayStartHour = safeStartHour,
            dayEndHour = safeEndHour,
        )
    }
}
