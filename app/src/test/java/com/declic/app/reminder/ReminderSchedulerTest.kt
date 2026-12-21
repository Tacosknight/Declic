package com.declic.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ReminderSchedulerTest {

    private class FakeAlarmAdapter(
        var exactAllowed: Boolean = true,
    ) : AlarmPlatformAdapter {
        val exactScheduledTimes = mutableListOf<Long>()
        val inexactScheduledTimes = mutableListOf<Long>()
        val recordedVariations = mutableListOf<Int>()
        var cancelCount = 0

        override fun canScheduleExactAlarms(): Boolean = exactAllowed

        override fun setExactAndAllowWhileIdle(
            taskId: Long,
            taskTitle: String,
            variationIndex: Int,
            triggerAtMillis: Long,
        ) {
            recordedVariations += variationIndex
            exactScheduledTimes += triggerAtMillis
        }

        override fun setInexactAndAllowWhileIdle(
            taskId: Long,
            taskTitle: String,
            variationIndex: Int,
            triggerAtMillis: Long,
        ) {
            recordedVariations += variationIndex
            inexactScheduledTimes += triggerAtMillis
        }

        override fun cancel(taskId: Long, taskTitle: String) {
            cancelCount++
        }
    }

    @Test
    fun usesExactAlarmWhenPermittedAndFallsBackSafelyWhenDenied() {
        val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000L), ZoneOffset.UTC)
        val adapter = FakeAlarmAdapter(exactAllowed = true)
        val scheduler = ReminderScheduler(
            alarmAdapter = adapter,
            clock = fixedClock,
        )

        val (snoozeAt, exactMode) = scheduler.scheduleSnoozeTenMinutes(
            taskId = 42L,
            taskTitle = "Prendre mon traitement",
            nextVariationIndex = 1,
        )
        assertEquals(AlarmScheduleMode.EXACT, exactMode)
        assertEquals(1_700_000_000_000L + 10 * 60 * 1000L, snoozeAt)
        assertEquals(listOf(snoozeAt), adapter.exactScheduledTimes)
        assertTrue(adapter.inexactScheduledTimes.isEmpty())

        // Revoke exact alarm permission (Android 12+ scenario) -> clean fallback
        adapter.exactAllowed = false
        val fallbackMode = scheduler.scheduleTaskReminder(
            taskId = 42L,
            taskTitle = "Prendre mon traitement",
            triggerAtMillis = 1_700_000_900_000L,
            variationIndex = 2,
        )
        assertEquals(AlarmScheduleMode.INEXACT_FALLBACK, fallbackMode)
        assertEquals(listOf(1_700_000_900_000L), adapter.inexactScheduledTimes)
        assertEquals(listOf(1, 2), adapter.recordedVariations)

        // Cancel delegates cleanly
        scheduler.cancelReminder(42L)
        assertEquals(1, adapter.cancelCount)

        // Anti-habituation prompts rotate cleanly
        assertNotEquals(
            ReminderScheduler.antiHabituationSubtitle(0),
            ReminderScheduler.antiHabituationSubtitle(1),
        )
        assertEquals(
            ReminderScheduler.antiHabituationSubtitle(0),
            ReminderScheduler.antiHabituationSubtitle(4),
        )
    }

    @Test
    fun manifestDeclaresWidgetsTileQuickCaptureAndReminderReceiver() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).first { it.exists() }
        val xml = manifestFile.readText()

        assertTrue(xml.contains("android.permission.SCHEDULE_EXACT_ALARM"))
        assertTrue(xml.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(xml.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertTrue(xml.contains(".widget.CurrentFocusWidgetReceiver"))
        assertTrue(xml.contains(".widget.QuickDumpWidgetReceiver"))
        assertTrue(xml.contains(".tile.QuickCaptureTileService"))
        assertTrue(xml.contains("android.permission.BIND_QUICK_SETTINGS_TILE"))
        assertTrue(xml.contains(".ui.quickcapture.QuickCaptureActivity"))
        assertTrue(xml.contains(".reminder.ReminderActionReceiver"))
        assertTrue(xml.contains("ACTION_MARK_DONE"))
        assertTrue(xml.contains("ACTION_SNOOZE_10_MIN"))
        assertTrue(xml.contains("ACTION_DEFER_TO_INBOX"))
    }
}
