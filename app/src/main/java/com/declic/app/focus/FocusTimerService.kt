package com.declic.app.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.declic.app.DeclicApplication
import com.declic.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var isForegroundStarted = false
    private var brownNoiseEnabled = false

    private lateinit var brownNoisePlayer: BrownNoisePlayer
    private lateinit var notificationManager: NotificationManager

    private val appContainer
        get() = (application as DeclicApplication).container

    private val timerEngine: FocusTimerEngine
        get() = appContainer.focusTimerEngine

    override fun onCreate() {
        super.onCreate()
        brownNoisePlayer = BrownNoisePlayer(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()

        serviceScope.launch {
            brownNoiseEnabled = appContainer.userPreferencesRepository
                .userPreferences
                .first()
                .brownNoiseEnabled
            syncBrownNoiseWithTimer()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val durationMs = intent.getLongExtra(EXTRA_DURATION_MS, -1L)
                    .takeIf { it > 0L }
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                val microStepTitle = intent.getStringExtra(EXTRA_MICRO_STEP_TITLE)
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L).takeIf { it > 0L }
                val microStepId = intent.getLongExtra(EXTRA_MICRO_STEP_ID, -1L).takeIf { it > 0L }
                val isTwoMinute = if (intent.hasExtra(EXTRA_IS_TWO_MINUTE)) {
                    intent.getBooleanExtra(EXTRA_IS_TWO_MINUTE, false)
                } else {
                    null
                }
                timerEngine.start(
                    durationMs = durationMs,
                    taskTitle = taskTitle,
                    microStepTitle = microStepTitle,
                    taskId = taskId,
                    microStepId = microStepId,
                    isTwoMinuteMode = isTwoMinute,
                )
                ensureForeground()
                startTicker()
                syncBrownNoiseWithTimer()
            }

            ACTION_PAUSE -> {
                timerEngine.pause()
                stopTicker()
                brownNoisePlayer.pause()
                updateNotification()
            }

            ACTION_RESUME -> {
                timerEngine.resume()
                ensureForeground()
                startTicker()
                syncBrownNoiseWithTimer()
            }

            ACTION_TOGGLE_PAUSE -> {
                if (timerEngine.state.value.isRunning) {
                    timerEngine.pause()
                    stopTicker()
                    brownNoisePlayer.pause()
                    updateNotification()
                } else {
                    timerEngine.resume()
                    ensureForeground()
                    startTicker()
                    syncBrownNoiseWithTimer()
                }
            }

            ACTION_ADJUST_TIME -> {
                val deltaMs = intent.getLongExtra(EXTRA_DELTA_MS, 0L)
                timerEngine.adjustTime(deltaMs)
                if (isForegroundStarted) {
                    updateNotification()
                }
            }

            ACTION_SET_TWO_MINUTES -> {
                val autoStart = intent.getBooleanExtra(
                    EXTRA_AUTO_START,
                    timerEngine.state.value.isRunning,
                )
                timerEngine.setTwoMinutes(autoStart = autoStart)
                if (timerEngine.state.value.isRunning) {
                    ensureForeground()
                    startTicker()
                    syncBrownNoiseWithTimer()
                } else if (isForegroundStarted) {
                    updateNotification()
                }
            }

            ACTION_COMPLETE_STEP -> {
                val currentState = timerEngine.state.value
                val guidedStep = appContainer.guidedRoutineCoordinator.state.value.currentStep
                persistStepCompletion(currentState, guidedStep)
                val nextGuidedStep = appContainer.guidedRoutineCoordinator.advanceToNextStep()
                if (nextGuidedStep == null) {
                    timerEngine.completeStep()
                    stopTicker()
                    brownNoisePlayer.pause()
                    stopForegroundAndSelf()
                }
            }

            ACTION_STOP -> {
                appContainer.guidedRoutineCoordinator.clear()
                timerEngine.stop()
                stopTicker()
                brownNoisePlayer.pause()
                stopForegroundAndSelf()
            }

            ACTION_SET_BROWN_NOISE -> {
                brownNoiseEnabled = intent.getBooleanExtra(EXTRA_BROWN_NOISE_ENABLED, false)
                syncBrownNoiseWithTimer()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopTicker()
        brownNoisePlayer.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (timerEngine.state.value.isRunning) {
                val completedNow = timerEngine.tick()
                if (completedNow) {
                    onTimerNaturallyCompleted()
                    break
                }
                updateNotification()
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun syncBrownNoiseWithTimer() {
        if (brownNoiseEnabled && timerEngine.state.value.isRunning) {
            brownNoisePlayer.start()
        } else {
            brownNoisePlayer.pause()
        }
    }

    private fun onTimerNaturallyCompleted() {
        brownNoisePlayer.pause()
        triggerGentleCompletionVibration()

        val guidedState = appContainer.guidedRoutineCoordinator.state.value
        if (guidedState.isActive) {
            persistStepCompletion(timerEngine.state.value, guidedState.currentStep)
            if (guidedState.hasNextStep) {
                // Smooth gentle transition into the next routine step
                serviceScope.launch {
                    delay(GUIDED_STEP_TRANSITION_MS)
                    appContainer.guidedRoutineCoordinator.advanceToNextStep()
                }
                return
            } else {
                appContainer.guidedRoutineCoordinator.clear()
            }
        }

        val state = timerEngine.state.value
        val completionText = if (state.isTwoMinuteMode) {
            "2 minutes faites ! On continue ou on s'arrête là ?"
        } else {
            "Session Focus terminée en douceur."
        }
        val completionNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(state.displayHeadline)
            .setContentText(completionText)
            .setContentIntent(createOpenAppPendingIntent())
            .setAutoCancel(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .build()

        stopForegroundOnly()
        runCatching {
            notificationManager.notify(COMPLETION_NOTIFICATION_ID, completionNotification)
        }
        stopSelf()
    }

    private fun persistStepCompletion(
        state: FocusTimerState,
        guidedRoutineStep: com.declic.app.data.local.entity.RoutineStepEntity? = null,
    ) {
        serviceScope.launch(Dispatchers.IO) {
            state.microStepId?.let { stepId ->
                val repo = appContainer.taskRepository
                repo.setMicroStepDone(stepId = stepId, isDone = true)
                // Si toutes les micro-étapes sont faites, la tâche est terminée :
                // sinon elle reste "héros" du jour et la session reboucle dessus.
                val parentId = state.taskId ?: repo.getMicroStepById(stepId)?.taskId
                if (parentId != null) {
                    val steps = repo.getStepsForTask(parentId)
                    if (steps.isNotEmpty() && steps.all { it.isDone }) {
                        repo.completeTask(parentId)
                    }
                }
            }
            if (guidedRoutineStep != null && guidedRoutineStep.isMedicationReminder) {
                appContainer.routineRepository.logMedicationTaken(
                    routineStepId = guidedRoutineStep.id,
                    dateString = java.time.LocalDate.now().toString(),
                )
            }
            appContainer.userPreferencesRepository.incrementVictories()
        }
    }

    private fun ensureForeground() {
        val notification = buildOngoingNotification(timerEngine.state.value)
        if (!isForegroundStarted) {
            val fgsType = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                else -> 0
            }
            ServiceCompat.startForeground(this, ONGOING_NOTIFICATION_ID, notification, fgsType)
            isForegroundStarted = true
        } else {
            notificationManager.notify(ONGOING_NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        if (isForegroundStarted) {
            notificationManager.notify(
                ONGOING_NOTIFICATION_ID,
                buildOngoingNotification(timerEngine.state.value),
            )
        }
    }

    private fun stopForegroundOnly() {
        if (isForegroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
    }

    private fun stopForegroundAndSelf() {
        stopForegroundOnly()
        stopSelf()
    }

    private fun buildOngoingNotification(state: FocusTimerState): Notification {
        val maxProgress = 1000
        val elapsedFraction = (1f - state.progressRatio).coerceIn(0f, 1f)
        val currentProgress = (elapsedFraction * maxProgress).toInt()

        val statusLine = if (state.isRunning) {
            "${state.formattedRemaining} • Fin prévue à ${state.endTimeFormatted}"
        } else {
            "En pause • ${state.formattedRemaining}"
        }

        val toggleLabel = if (state.isRunning) "Pause" else "Reprendre"
        val toggleIcon = if (state.isRunning) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(state.displayHeadline)
            .setContentText(statusLine)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(maxProgress, currentProgress, false)
            .setContentIntent(createOpenAppPendingIntent())
            .addAction(
                toggleIcon,
                toggleLabel,
                createServiceActionPendingIntent(ACTION_TOGGLE_PAUSE, REQUEST_CODE_TOGGLE),
            )
            .addAction(
                android.R.drawable.checkbox_on_background,
                "✓ C'est fait",
                createServiceActionPendingIntent(ACTION_COMPLETE_STEP, REQUEST_CODE_COMPLETE),
            )
            .build()
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createServiceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, FocusTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createNotificationChannels() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Temps Visible (Focus)",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Chrono Focus silencieux en cours avec barre de progression"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun triggerGentleCompletionVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (vibrator.hasVibrator()) {
                val effect = VibrationEffect.createWaveform(
                    longArrayOf(0L, 120L, 140L, 120L),
                    intArrayOf(0, 75, 0, 55),
                    -1,
                )
                vibrator.vibrate(effect)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "declic_focus_timer_channel"
        const val ONGOING_NOTIFICATION_ID = 4001
        const val COMPLETION_NOTIFICATION_ID = 4002

        const val ACTION_START = "com.declic.app.focus.ACTION_START"
        const val ACTION_PAUSE = "com.declic.app.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.declic.app.focus.ACTION_RESUME"
        const val ACTION_TOGGLE_PAUSE = "com.declic.app.focus.ACTION_TOGGLE_PAUSE"
        const val ACTION_ADJUST_TIME = "com.declic.app.focus.ACTION_ADJUST_TIME"
        const val ACTION_SET_TWO_MINUTES = "com.declic.app.focus.ACTION_SET_TWO_MINUTES"
        const val ACTION_COMPLETE_STEP = "com.declic.app.focus.ACTION_COMPLETE_STEP"
        const val ACTION_STOP = "com.declic.app.focus.ACTION_STOP"
        const val ACTION_SET_BROWN_NOISE = "com.declic.app.focus.ACTION_SET_BROWN_NOISE"

        const val EXTRA_DURATION_MS = "extra_duration_ms"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_MICRO_STEP_TITLE = "extra_micro_step_title"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_MICRO_STEP_ID = "extra_micro_step_id"
        const val EXTRA_IS_TWO_MINUTE = "extra_is_two_minute"
        const val EXTRA_DELTA_MS = "extra_delta_ms"
        const val EXTRA_AUTO_START = "extra_auto_start"
        const val EXTRA_BROWN_NOISE_ENABLED = "extra_brown_noise_enabled"

        private const val TICK_INTERVAL_MS = 500L
        private const val GUIDED_STEP_TRANSITION_MS = 1_500L
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_TOGGLE = 101
        private const val REQUEST_CODE_COMPLETE = 102
    }
}
