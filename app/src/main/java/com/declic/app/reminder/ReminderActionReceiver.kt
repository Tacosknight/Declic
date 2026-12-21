package com.declic.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.declic.app.DeclicApplication
import com.declic.app.MainActivity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.widget.DeclicWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Handles anti-habituation reminder triggers and 3 zero-friction notification actions
 * directly in the background without opening the app:
 * - [ACTION_MARK_DONE] ("[✓ Fait]")
 * - [ACTION_SNOOZE_10_MIN] ("[+10 min]")
 * - [ACTION_DEFER_TO_INBOX] ("[Pas aujourd'hui]")
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE).orEmpty()
        val variationIndex = intent.getIntExtra(EXTRA_VARIATION_INDEX, 0)
        val notificationId = notificationIdFor(taskId)

        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (action) {
            ACTION_TRIGGER_REMINDER -> {
                showReminderNotification(
                    context = appContext,
                    notificationManager = notificationManager,
                    taskId = taskId,
                    taskTitle = taskTitle.ifBlank { "Une priorité t'attend en douceur" },
                    variationIndex = variationIndex,
                )
            }

            ACTION_MARK_DONE -> {
                notificationManager.cancel(notificationId)
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val container = (appContext as? DeclicApplication)?.container ?: return@launch
                        if (taskId > 0L) {
                            container.taskRepository.completeTask(
                                taskId = taskId,
                                today = LocalDate.now(),
                            )
                        }
                        container.userPreferencesRepository.incrementVictories()
                        DeclicWidgetUpdater.updateAllWidgets(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SNOOZE_10_MIN -> {
                notificationManager.cancel(notificationId)
                val container = (appContext as? DeclicApplication)?.container
                val scheduler = container?.reminderScheduler ?: ReminderScheduler.create(appContext)
                scheduler.scheduleSnoozeTenMinutes(
                    taskId = taskId,
                    taskTitle = taskTitle,
                    nextVariationIndex = variationIndex + 1,
                )
            }

            ACTION_DEFER_TO_INBOX -> {
                notificationManager.cancel(notificationId)
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val container = (appContext as? DeclicApplication)?.container ?: return@launch
                        if (taskId > 0L) {
                            container.taskRepository.updateTaskStatus(
                                taskId = taskId,
                                status = TaskStatus.INBOX,
                                scheduledDate = null,
                            )
                        }
                        DeclicWidgetUpdater.updateAllWidgets(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        notificationManager: NotificationManager,
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
    ) {
        ensureReminderChannel(notificationManager)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            notificationIdFor(taskId),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val subtitle = ReminderScheduler.antiHabituationSubtitle(variationIndex)

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(taskTitle)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$subtitle\n$taskTitle"))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.checkbox_on_background,
                "✓ Fait",
                actionPendingIntent(context, ACTION_MARK_DONE, taskId, taskTitle, variationIndex, 1),
            )
            .addAction(
                android.R.drawable.ic_lock_idle_alarm,
                "+10 min",
                actionPendingIntent(context, ACTION_SNOOZE_10_MIN, taskId, taskTitle, variationIndex, 2),
            )
            .addAction(
                android.R.drawable.ic_menu_revert,
                "Pas aujourd'hui",
                actionPendingIntent(context, ACTION_DEFER_TO_INBOX, taskId, taskTitle, variationIndex, 3),
            )
            .build()

        runCatching {
            notificationManager.notify(notificationIdFor(taskId), notification)
        }
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        taskId: Long,
        taskTitle: String,
        variationIndex: Int,
        salt: Int,
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, taskTitle)
            putExtra(EXTRA_VARIATION_INDEX, variationIndex)
        }
        val requestCode = (notificationIdFor(taskId) * 10) + salt
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureReminderChannel(notificationManager: NotificationManager) {
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            "Rappels bienveillants",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Rappels doux et actions directes sans ouvrir Déclic"
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val REMINDER_CHANNEL_ID = "declic_gentle_reminders_channel"

        const val ACTION_TRIGGER_REMINDER = "com.declic.app.reminder.ACTION_TRIGGER_REMINDER"
        const val ACTION_MARK_DONE = "com.declic.app.reminder.ACTION_MARK_DONE"
        const val ACTION_SNOOZE_10_MIN = "com.declic.app.reminder.ACTION_SNOOZE_10_MIN"
        const val ACTION_DEFER_TO_INBOX = "com.declic.app.reminder.ACTION_DEFER_TO_INBOX"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_VARIATION_INDEX = "extra_variation_index"

        fun notificationIdFor(taskId: Long): Int =
            60_000 + (taskId.toInt() and 0x3FFF)
    }
}
