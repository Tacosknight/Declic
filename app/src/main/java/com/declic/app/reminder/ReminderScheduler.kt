package com.declic.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.Clock

interface AlarmPlatformAdapter {
    fun canScheduleExactAlarms(): Boolean
    fun setExactAndAllowWhileIdle(
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
        triggerAtMillis: Long,
    )

    fun setInexactAndAllowWhileIdle(
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
        triggerAtMillis: Long,
    )

    fun cancel(taskId: Long, taskTitle: String)
}

class AndroidAlarmPlatformAdapter(
    context: Context,
) : AlarmPlatformAdapter {

    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override fun setExactAndAllowWhileIdle(
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
        triggerAtMillis: Long,
    ) {
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            buildPendingIntent(taskId, taskTitle, variationIndex),
        )
    }

    override fun setInexactAndAllowWhileIdle(
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
        triggerAtMillis: Long,
    ) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            buildPendingIntent(taskId, taskTitle, variationIndex),
        )
    }

    override fun cancel(taskId: Long, taskTitle: String) {
        alarmManager.cancel(buildPendingIntent(taskId, taskTitle, 0))
    }

    private fun buildPendingIntent(
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
    ): PendingIntent {
        val intent = Intent(appContext, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(ReminderActionReceiver.EXTRA_TASK_TITLE, taskTitle)
            putExtra(ReminderActionReceiver.EXTRA_VARIATION_INDEX, variationIndex)
        }
        return PendingIntent.getBroadcast(
            appContext,
            ReminderScheduler.requestCodeForTask(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

enum class AlarmScheduleMode {
    EXACT,
    INEXACT_FALLBACK,
}

/**
 * Anti-habituation reminder scheduler using [AlarmManager.setExactAndAllowWhileIdle]
 * with safe Android 12+ (`canScheduleExactAlarms()`) verification and fallback.
 */
class ReminderScheduler(
    private val alarmAdapter: AlarmPlatformAdapter,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    fun canScheduleExactAlarms(): Boolean = alarmAdapter.canScheduleExactAlarms()

    fun scheduleTaskReminder(
        taskId: Long,
        taskTitle: String,
        triggerAtMillis: Long,
        variationIndex: Int = 0,
    ): AlarmScheduleMode {
        return if (alarmAdapter.canScheduleExactAlarms()) {
            runCatching {
                alarmAdapter.setExactAndAllowWhileIdle(
                    taskId = taskId,
                    taskTitle = taskTitle,
                    variationIndex = variationIndex,
                    triggerAtMillis = triggerAtMillis,
                )
                AlarmScheduleMode.EXACT
            }.getOrElse {
                alarmAdapter.setInexactAndAllowWhileIdle(
                    taskId = taskId,
                    taskTitle = taskTitle,
                    variationIndex = variationIndex,
                    triggerAtMillis = triggerAtMillis,
                )
                AlarmScheduleMode.INEXACT_FALLBACK
            }
        } else {
            alarmAdapter.setInexactAndAllowWhileIdle(
                taskId = taskId,
                taskTitle = taskTitle,
                variationIndex = variationIndex,
                triggerAtMillis = triggerAtMillis,
            )
            AlarmScheduleMode.INEXACT_FALLBACK
        }
    }

    fun scheduleSnoozeTenMinutes(
        taskId: Long,
        taskTitle: String,
        nextVariationIndex: Int = 1,
    ): Pair<Long, AlarmScheduleMode> {
        val triggerAt = clock.millis() + SNOOZE_TEN_MINUTES_MS
        val mode = scheduleTaskReminder(
            taskId = taskId,
            taskTitle = taskTitle,
            triggerAtMillis = triggerAt,
            variationIndex = nextVariationIndex,
        )
        return triggerAt to mode
    }

    fun cancelReminder(taskId: Long, taskTitle: String = "") {
        alarmAdapter.cancel(taskId, taskTitle)
    }

    companion object {
        const val SNOOZE_TEN_MINUTES_MS = 10 * 60 * 1000L

        private val GENTLE_PROMPTS = listOf(
            "Petit rappel doux quand tu es prêt :",
            "Une toute petite étape à la fois :",
            "Pas de pression, juste un coup de pouce :",
            "Et si on tentait juste 2 minutes ?",
        )

        fun antiHabituationSubtitle(variationIndex: Int): String {
            val safeIndex = ((variationIndex % GENTLE_PROMPTS.size) + GENTLE_PROMPTS.size) %
                GENTLE_PROMPTS.size
            return GENTLE_PROMPTS[safeIndex]
        }

        fun create(context: Context): ReminderScheduler =
            ReminderScheduler(alarmAdapter = AndroidAlarmPlatformAdapter(context.applicationContext))

        fun requestCodeForTask(taskId: Long): Int =
            (50_000 + (taskId.toInt() and 0x7FFF))
    }
}
