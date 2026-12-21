package com.declic.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.declic.app.DeclicApplication
import com.declic.app.MainActivity
import com.declic.app.focus.FocusTimerState
import com.declic.app.ui.theme.DeclicBackgroundDark
import com.declic.app.ui.theme.DeclicBackgroundLight
import com.declic.app.ui.theme.DeclicOnSageContainerDark
import com.declic.app.ui.theme.DeclicOnSageContainerLight
import com.declic.app.ui.theme.DeclicOnSageDark
import com.declic.app.ui.theme.DeclicOnSageLight
import com.declic.app.ui.theme.DeclicOnTerracottaContainerDark
import com.declic.app.ui.theme.DeclicOnTerracottaContainerLight
import com.declic.app.ui.theme.DeclicSageContainerDark
import com.declic.app.ui.theme.DeclicSageContainerLight
import com.declic.app.ui.theme.DeclicSageDark
import com.declic.app.ui.theme.DeclicSageLight
import com.declic.app.ui.theme.DeclicSurfaceDark
import com.declic.app.ui.theme.DeclicSurfaceLight
import com.declic.app.ui.theme.DeclicTerracottaContainerDark
import com.declic.app.ui.theme.DeclicTerracottaContainerLight
import com.declic.app.ui.theme.DeclicTextDark
import com.declic.app.ui.theme.DeclicTextLight
import com.declic.app.ui.theme.DeclicTextVariantDark
import com.declic.app.ui.theme.DeclicTextVariantLight
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class CurrentFocusWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? DeclicApplication
        val heroTask = app?.container?.taskRepository?.observeTodayTasks()?.first()?.firstOrNull()
        val timerState = app?.container?.focusTimerEngine?.state?.value ?: FocusTimerState()

        provideContent {
            CurrentFocusWidgetContent(
                context = context,
                heroTaskId = heroTask?.id ?: -1L,
                heroTaskTitle = heroTask?.title,
                heroTaskMinutes = heroTask?.estimatedMinutes ?: 10,
                timerState = timerState,
            )
        }
    }

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<Long>("hero_task_id")
        val KEY_TASK_TITLE = ActionParameters.Key<String>("hero_task_title")
    }
}

@Composable
private fun CurrentFocusWidgetContent(
    context: Context,
    heroTaskId: Long,
    heroTaskTitle: String?,
    heroTaskMinutes: Int,
    timerState: FocusTimerState,
) {
    val bgColor = ColorProvider(day = DeclicSurfaceLight, night = DeclicSurfaceDark)
    val textColor = ColorProvider(day = DeclicTextLight, night = DeclicTextDark)
    val mutedColor = ColorProvider(day = DeclicTextVariantLight, night = DeclicTextVariantDark)
    val sageColor = ColorProvider(day = DeclicSageLight, night = DeclicSageDark)
    val onSageColor = ColorProvider(day = DeclicOnSageLight, night = DeclicOnSageDark)
    val sageContainer = ColorProvider(day = DeclicSageContainerLight, night = DeclicSageContainerDark)
    val onSageContainer = ColorProvider(day = DeclicOnSageContainerLight, night = DeclicOnSageContainerDark)
    val terracottaContainer = ColorProvider(day = DeclicTerracottaContainerLight, night = DeclicTerracottaContainerDark)
    val onTerracottaContainer = ColorProvider(day = DeclicOnTerracottaContainerLight, night = DeclicOnTerracottaContainerDark)
    val chipBg = ColorProvider(day = DeclicBackgroundLight, night = DeclicBackgroundDark)

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    val titleToShow = when {
        timerState.isRunning -> timerState.displayHeadline
        !heroTaskTitle.isNullOrBlank() -> heroTaskTitle
        else -> "Ton espace est calme"
    }

    val subtitleToShow = when {
        timerState.isRunning -> "⏱ ${timerState.formattedRemaining} • Fin ${timerState.endTimeFormatted}"
        !heroTaskTitle.isNullOrBlank() -> "Priorité #1 • $heroTaskMinutes min"
        else -> "Ajoute une priorité dans Déclic"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "DÉCLIC • FOCUS",
                style = TextStyle(
                    color = mutedColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .background(if (timerState.isRunning) terracottaContainer else chipBg)
                    .cornerRadius(999.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = subtitleToShow,
                    style = TextStyle(
                        color = if (timerState.isRunning) onTerracottaContainer else mutedColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Text(
            text = titleToShow,
            style = TextStyle(
                color = textColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
        )

        Spacer(modifier = GlanceModifier.height(10.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Action 1: [✓ Fait]
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(sageContainer)
                    .cornerRadius(999.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clickable(
                        actionRunCallback<CompleteHeroTaskAction>(
                            actionParametersOf(
                                CurrentFocusWidget.KEY_TASK_ID to heroTaskId,
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "✓ Fait",
                    style = TextStyle(
                        color = onSageContainer,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            // Action 2: [▶ 2 min]
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(sageColor)
                    .cornerRadius(999.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clickable(
                        actionRunCallback<StartTwoMinuteFocusAction>(
                            actionParametersOf(
                                CurrentFocusWidget.KEY_TASK_ID to heroTaskId,
                                CurrentFocusWidget.KEY_TASK_TITLE to (heroTaskTitle ?: "Session Focus"),
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "▶ 2 min",
                    style = TextStyle(
                        color = onSageColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

class CompleteHeroTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext as? DeclicApplication ?: return
        val container = app.container
        val taskId = parameters[CurrentFocusWidget.KEY_TASK_ID] ?: -1L

        if (container.focusTimerEngine.state.value.isRunning) {
            container.focusServiceController.completeStep()
        }
        if (taskId > 0L) {
            container.taskRepository.completeTask(taskId = taskId, today = LocalDate.now())
            container.userPreferencesRepository.incrementVictories()
        }
        DeclicWidgetUpdater.updateAllWidgets(context)
    }
}

class StartTwoMinuteFocusAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext as? DeclicApplication ?: return
        val container = app.container
        val taskId = parameters[CurrentFocusWidget.KEY_TASK_ID]?.takeIf { it > 0L }
        val taskTitle = parameters[CurrentFocusWidget.KEY_TASK_TITLE] ?: "Session Focus"

        container.focusServiceController.start(
            durationMs = FocusTimerState.TWO_MINUTES_MS,
            taskTitle = taskTitle,
            microStepTitle = null,
            taskId = taskId,
            microStepId = null,
            isTwoMinuteMode = true,
        )
        DeclicWidgetUpdater.updateAllWidgets(context)
    }
}

class CurrentFocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrentFocusWidget()
}
