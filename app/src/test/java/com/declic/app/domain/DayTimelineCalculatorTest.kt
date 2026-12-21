package com.declic.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class DayTimelineCalculatorTest {

    @Test
    fun beforeDayStartClampsToZeroAndMorning() {
        val state = DayTimelineCalculator.calculate(
            currentTime = LocalTime.of(5, 30),
            dayStartHour = 7,
            dayEndHour = 23,
        )
        assertEquals(0f, state.progress, 0.0001f)
        assertEquals(0, state.progressPercent)
        assertEquals("05h30", state.formattedTime)
        assertEquals(DaySegment.MORNING, state.segment)
    }

    @Test
    fun atExactDayStartIsZeroPercentMorning() {
        val state = DayTimelineCalculator.calculate(
            currentTime = LocalTime.of(7, 0),
            dayStartHour = 7,
            dayEndHour = 23,
        )
        assertEquals(0f, state.progress, 0.0001f)
        assertEquals(0, state.progressPercent)
        assertEquals("07h00", state.formattedTime)
        assertEquals(DaySegment.MORNING, state.segment)
    }

    @Test
    fun atMidpointOfDefaultWindowIsFiftyPercentAfternoon() {
        val state = DayTimelineCalculator.calculate(
            currentTime = LocalTime.of(15, 0),
            dayStartHour = 7,
            dayEndHour = 23,
        )
        assertEquals(0.5f, state.progress, 0.0001f)
        assertEquals(50, state.progressPercent)
        assertEquals("15h00", state.formattedTime)
        assertEquals(DaySegment.AFTERNOON, state.segment)
    }

    @Test
    fun segmentTransitionsCoverMorningAfternoonAndEvening() {
        val morning = DayTimelineCalculator.calculate(LocalTime.of(10, 0), 7, 23)
        val afternoon = DayTimelineCalculator.calculate(LocalTime.of(14, 30), 7, 23)
        val evening = DayTimelineCalculator.calculate(LocalTime.of(20, 15), 7, 23)

        assertEquals(DaySegment.MORNING, morning.segment)
        assertEquals(DaySegment.AFTERNOON, afternoon.segment)
        assertEquals("14h30", afternoon.formattedTime)
        assertEquals(DaySegment.EVENING, evening.segment)
    }

    @Test
    fun atAndAfterDayEndClampsToHundredPercentEvening() {
        val exactEnd = DayTimelineCalculator.calculate(LocalTime.of(23, 0), 7, 23)
        val afterEnd = DayTimelineCalculator.calculate(LocalTime.of(23, 45), 7, 23)

        assertEquals(1f, exactEnd.progress, 0.0001f)
        assertEquals(100, exactEnd.progressPercent)
        assertEquals(DaySegment.EVENING, exactEnd.segment)

        assertEquals(1f, afterEnd.progress, 0.0001f)
        assertEquals(100, afterEnd.progressPercent)
        assertEquals("23h45", afterEnd.formattedTime)
        assertEquals(DaySegment.EVENING, afterEnd.segment)
    }

    @Test
    fun supportsCustomDayBounds() {
        val state = DayTimelineCalculator.calculate(
            currentTime = LocalTime.of(13, 0),
            dayStartHour = 9,
            dayEndHour = 17,
        )
        assertEquals(0.5f, state.progress, 0.0001f)
        assertEquals(50, state.progressPercent)
        assertEquals(DaySegment.AFTERNOON, state.segment)
    }
}
