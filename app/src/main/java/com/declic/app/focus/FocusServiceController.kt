package com.declic.app.focus

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

interface FocusServiceController {
    fun start(
        durationMs: Long? = null,
        taskTitle: String? = null,
        microStepTitle: String? = null,
        taskId: Long? = null,
        microStepId: Long? = null,
        isTwoMinuteMode: Boolean? = null,
    )

    fun pause()
    fun resume()
    fun adjustTime(deltaMs: Long)
    fun setTwoMinutes(autoStart: Boolean)
    fun completeStep()
    fun stop()
    fun setBrownNoiseEnabled(enabled: Boolean)
}

class AndroidFocusServiceController(
    context: Context,
) : FocusServiceController {

    private val appContext = context.applicationContext

    override fun start(
        durationMs: Long?,
        taskTitle: String?,
        microStepTitle: String?,
        taskId: Long?,
        microStepId: Long?,
        isTwoMinuteMode: Boolean?,
    ) {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            durationMs?.let { putExtra(FocusTimerService.EXTRA_DURATION_MS, it) }
            taskTitle?.let { putExtra(FocusTimerService.EXTRA_TASK_TITLE, it) }
            microStepTitle?.let { putExtra(FocusTimerService.EXTRA_MICRO_STEP_TITLE, it) }
            taskId?.let { putExtra(FocusTimerService.EXTRA_TASK_ID, it) }
            microStepId?.let { putExtra(FocusTimerService.EXTRA_MICRO_STEP_ID, it) }
            isTwoMinuteMode?.let { putExtra(FocusTimerService.EXTRA_IS_TWO_MINUTE, it) }
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    override fun pause() {
        dispatchServiceAction(FocusTimerService.ACTION_PAUSE)
    }

    override fun resume() {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_RESUME
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    override fun adjustTime(deltaMs: Long) {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_ADJUST_TIME
            putExtra(FocusTimerService.EXTRA_DELTA_MS, deltaMs)
        }
        appContext.startService(intent)
    }

    override fun setTwoMinutes(autoStart: Boolean) {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_SET_TWO_MINUTES
            putExtra(FocusTimerService.EXTRA_AUTO_START, autoStart)
        }
        if (autoStart) {
            ContextCompat.startForegroundService(appContext, intent)
        } else {
            appContext.startService(intent)
        }
    }

    override fun completeStep() {
        dispatchServiceAction(FocusTimerService.ACTION_COMPLETE_STEP)
    }

    override fun stop() {
        dispatchServiceAction(FocusTimerService.ACTION_STOP)
    }

    override fun setBrownNoiseEnabled(enabled: Boolean) {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_SET_BROWN_NOISE
            putExtra(FocusTimerService.EXTRA_BROWN_NOISE_ENABLED, enabled)
        }
        runCatching { appContext.startService(intent) }
    }

    private fun dispatchServiceAction(action: String) {
        val intent = Intent(appContext, FocusTimerService::class.java).apply {
            this.action = action
        }
        runCatching { appContext.startService(intent) }
    }
}
