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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.declic.app.DeclicApplication
import com.declic.app.ui.quickcapture.QuickCaptureActivity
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
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class QuickDumpWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? DeclicApplication
        val today = LocalDate.now().toString()
        val medStep = app?.container?.routineRepository
            ?.observeMedicationReminderSteps()
            ?.first()
            ?.firstOrNull()

        val medLog = if (medStep != null) {
            app.container.routineRepository
                .observeMedicationLogForStepOnDate(medStep.id, today)
                .first()
        } else {
            null
        }

        val takenTime = medLog?.let { log ->
            val zoned = Instant.ofEpochMilli(log.takenAtTimestamp).atZone(ZoneId.systemDefault())
            DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRANCE).format(zoned)
        }

        provideContent {
            QuickDumpWidgetContent(
                context = context,
                medStepId = medStep?.id,
                medicationTakenFormatted = takenTime,
            )
        }
    }

    companion object {
        val KEY_MED_STEP_ID = ActionParameters.Key<Long>("med_step_id")
    }
}

@Composable
private fun QuickDumpWidgetContent(
    context: Context,
    medStepId: Long?,
    medicationTakenFormatted: String?,
) {
    val bgColor = ColorProvider(day = DeclicSurfaceLight, night = DeclicSurfaceDark)
    val sageColor = ColorProvider(day = DeclicSageLight, night = DeclicSageDark)
    val onSageColor = ColorProvider(day = DeclicOnSageLight, night = DeclicOnSageDark)
    val sageContainer = ColorProvider(day = DeclicSageContainerLight, night = DeclicSageContainerDark)
    val onSageContainer = ColorProvider(day = DeclicOnSageContainerLight, night = DeclicOnSageContainerDark)
    val terracottaContainer = ColorProvider(day = DeclicTerracottaContainerLight, night = DeclicTerracottaContainerDark)
    val onTerracottaContainer = ColorProvider(day = DeclicOnTerracottaContainerLight, night = DeclicOnTerracottaContainerDark)

    val quickCaptureIntent = Intent(context, QuickCaptureActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .cornerRadius(20.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Primary 1-tap "+ Vide-tête" button opening instant capture / voice dictation
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .background(sageColor)
                .cornerRadius(999.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(actionStartActivity(quickCaptureIntent)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+ Vide-tête",
                style = TextStyle(
                    color = onSageColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        if (medStepId != null) {
            Spacer(modifier = GlanceModifier.width(8.dp))

            if (medicationTakenFormatted != null) {
                // Clear reassurance badge: eliminates double-dosing doubt
                Box(
                    modifier = GlanceModifier
                        .background(sageContainer)
                        .cornerRadius(999.dp)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Traitement : Pris à $medicationTakenFormatted",
                        style = TextStyle(
                            color = onSageContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            } else {
                // 1-tap medication confirmation directly from the Home screen
                Box(
                    modifier = GlanceModifier
                        .background(terracottaContainer)
                        .cornerRadius(999.dp)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .clickable(
                            actionRunCallback<LogMedicationFromWidgetAction>(
                                actionParametersOf(QuickDumpWidget.KEY_MED_STEP_ID to medStepId)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "✓ Traitement",
                        style = TextStyle(
                            color = onTerracottaContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class LogMedicationFromWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext as? DeclicApplication ?: return
        val medStepId = parameters[QuickDumpWidget.KEY_MED_STEP_ID] ?: return
        app.container.routineRepository.logMedicationTaken(
            routineStepId = medStepId,
            dateString = LocalDate.now().toString(),
        )
        app.container.userPreferencesRepository.incrementVictories()
        DeclicWidgetUpdater.updateAllWidgets(context)
    }
}

class QuickDumpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickDumpWidget()
}
