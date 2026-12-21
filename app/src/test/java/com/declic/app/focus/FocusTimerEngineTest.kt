package com.declic.app.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class FocusTimerEngineTest {

    @Test
    fun countdownHasZeroDriftAcrossSimulatedCpuSleepAndScreenLock() {
        var fakeElapsedMs = 10_000L
        var fakeWallTime = LocalTime.of(14, 30, 0)

        val engine = FocusTimerEngine(
            elapsedRealtimeProvider = { fakeElapsedMs },
            wallClockProvider = { fakeWallTime },
        )

        engine.start(
            durationMs = 10 * 60 * 1000L,
            taskTitle = "Ranger la cuisine",
            microStepTitle = "Mettre les verres près de l'évier",
            isTwoMinuteMode = false,
        )

        assertTrue(engine.state.value.isRunning)
        assertEquals("10:00", engine.state.value.formattedRemaining)
        assertEquals("14h40", engine.state.value.endTimeFormatted)

        // Simulate 7m 13s passing in deep sleep / screen locked with ZERO intermediate ticks
        val sleepMs = (7 * 60 + 13) * 1000L
        fakeElapsedMs += sleepMs
        fakeWallTime = fakeWallTime.plusSeconds(7 * 60L + 13L)

        val completedMidway = engine.tick()
        assertFalse(completedMidway)
        assertEquals((2 * 60 + 47) * 1000L, engine.state.value.remainingMs)
        assertEquals("02:47", engine.state.value.formattedRemaining)
        assertEquals("14h40", engine.state.value.endTimeFormatted)

        // Advance past the end -> completes strictly once
        fakeElapsedMs += (2 * 60 + 47) * 1000L
        fakeWallTime = fakeWallTime.plusSeconds(2 * 60L + 47L)

        val completedNow = engine.tick()
        assertTrue(completedNow)
        assertFalse(engine.state.value.isRunning)
        assertTrue(engine.state.value.isCompleted)
        assertEquals(0L, engine.state.value.remainingMs)
        assertEquals("00:00", engine.state.value.formattedRemaining)

        // Subsequent ticks do not re-trigger completion
        assertFalse(engine.tick())
    }

    @Test
    fun pauseAndResumePreserveExactRemainingTimeWithoutDraining() {
        var fakeElapsedMs = 1_000L
        val engine = FocusTimerEngine(
            elapsedRealtimeProvider = { fakeElapsedMs },
            wallClockProvider = { LocalTime.of(10, 0, 0) },
        )

        engine.start(durationMs = 5 * 60 * 1000L, taskTitle = "Facture")

        // Run for 90 seconds
        fakeElapsedMs += 90_000L
        engine.pause()
        assertFalse(engine.state.value.isRunning)
        assertEquals(210_000L, engine.state.value.remainingMs)
        assertEquals("03:30", engine.state.value.formattedRemaining)

        // Stay paused for 15 minutes
        fakeElapsedMs += 15 * 60 * 1000L
        assertFalse(engine.tick())
        assertEquals(210_000L, engine.state.value.remainingMs)

        // Resume and run for 30 more seconds
        engine.resume()
        assertTrue(engine.state.value.isRunning)
        fakeElapsedMs += 30_000L
        engine.tick()
        assertEquals(180_000L, engine.state.value.remainingMs)
        assertEquals("03:00", engine.state.value.formattedRemaining)
    }

    @Test
    fun adjustTimeAndSetTwoMinutesAndStopBehaveCorrectly() {
        var fakeElapsedMs = 0L
        val engine = FocusTimerEngine(
            elapsedRealtimeProvider = { fakeElapsedMs },
            wallClockProvider = { LocalTime.of(9, 0, 0) },
        )

        engine.start(durationMs = 2 * 60 * 1000L, isTwoMinuteMode = true)
        assertTrue(engine.state.value.isTwoMinuteMode)
        assertEquals("02:00", engine.state.value.formattedRemaining)

        // +5 min -> 7 min
        engine.adjustTime(FocusTimerState.FIVE_MINUTES_MS)
        assertEquals(7 * 60 * 1000L, engine.state.value.remainingMs)
        assertEquals("07:00", engine.state.value.formattedRemaining)
        assertFalse(engine.state.value.isTwoMinuteMode)

        // -5 min -> 2 min, then -5 min again clamps cleanly to 1 min minimum
        engine.adjustTime(-FocusTimerState.FIVE_MINUTES_MS)
        assertEquals(2 * 60 * 1000L, engine.state.value.remainingMs)
        engine.adjustTime(-FocusTimerState.FIVE_MINUTES_MS)
        assertEquals(FocusTimerState.MIN_DURATION_MS, engine.state.value.remainingMs)
        assertEquals("01:00", engine.state.value.formattedRemaining)

        // Set 2 minutes mode
        engine.setTwoMinutes(autoStart = true)
        assertTrue(engine.state.value.isTwoMinuteMode)
        assertEquals(FocusTimerState.TWO_MINUTES_MS, engine.state.value.remainingMs)

        // Stop resets cleanly
        engine.stop()
        assertFalse(engine.state.value.isRunning)
        assertFalse(engine.state.value.hasStarted)
        assertFalse(engine.state.value.isCompleted)
    }

    @Test
    fun brownNoiseGeneratorProducesBoundedNonSilentPcmWithSoftFadeIn() {
        val generator = BrownNoiseGenerator(sampleRate = 22_050, seed = 7)
        val firstChunk = ShortArray(512)
        val steadyChunk = ShortArray(4096)

        generator.fillBuffer(firstChunk)
        // Advance past fade-in
        repeat(4) { generator.fillBuffer(steadyChunk) }

        val maxSteady = steadyChunk.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Expected audible brown noise samples", maxSteady > 200)
        assertTrue(
            "Expected gentle non-clipping amplitude (< 0.6 * Short.MAX_VALUE)",
            maxSteady <= (Short.MAX_VALUE * 0.6).toInt(),
        )
        // First sample should start very soft due to fade-in
        assertTrue(kotlin.math.abs(firstChunk[0].toInt()) < 500)
    }
}
