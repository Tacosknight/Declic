package com.declic.app.ui.focus

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.declic.app.ui.theme.DeclicTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Time Timer style circular countdown disk drawn with Compose [Canvas].
 * Renders a warm Terracotta (#D97757) sector shrinking smoothly in proportion to
 * `remainingMs / totalDurationMs`, framed by 12 five-minute tick marks.
 */
@Composable
fun VisualDiskTimer(
    progressRatio: Float,
    formattedRemaining: String,
    endTimeFormatted: String,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 280.dp,
) {
    val clampedTarget = progressRatio.coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = tween(durationMillis = 350, easing = LinearEasing),
        label = "visual_disk_ratio",
    )

    val terracottaColor = DeclicTheme.extendedColors.terracotta
    val elapsedTrackColor = MaterialTheme.colorScheme.surfaceContainerLow
    val tickColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "Temps restant $formattedRemaining, fin prévue à $endTimeFormatted"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            val outerTickRadius = diameter * 0.485f
            val majorTickLength = diameter * 0.042f
            val minorTickLength = diameter * 0.028f

            // 12 visual tick marks representing 5-minute intervals around the 60-minute face
            for (index in 0 until 12) {
                val angleDeg = (index * 30f) - 90f
                val angleRad = angleDeg * (PI / 180.0)
                val isQuarter = index % 3 == 0
                val innerRadius = outerTickRadius - if (isQuarter) majorTickLength else minorTickLength

                val start = Offset(
                    x = center.x + (outerTickRadius * cos(angleRad)).toFloat(),
                    y = center.y + (outerTickRadius * sin(angleRad)).toFloat(),
                )
                val end = Offset(
                    x = center.x + (innerRadius * cos(angleRad)).toFloat(),
                    y = center.y + (innerRadius * sin(angleRad)).toFloat(),
                )
                drawLine(
                    color = if (isQuarter) tickColor else tickColor.copy(alpha = 0.65f),
                    start = start,
                    end = end,
                    strokeWidth = if (isQuarter) 3.dp.toPx() else 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Elapsed neutral sand disk
            val diskRadius = diameter * 0.40f
            drawCircle(
                color = elapsedTrackColor,
                radius = diskRadius,
                center = center,
            )

            // Remaining warm terracotta circular sector (sweeps clockwise from 12 o'clock)
            val sweepAngle = 360f * animatedRatio
            if (sweepAngle > 0.2f) {
                val arcSize = Size(diskRadius * 2f, diskRadius * 2f)
                val arcTopLeft = Offset(center.x - diskRadius, center.y - diskRadius)
                drawArc(
                    color = terracottaColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = true,
                    topLeft = arcTopLeft,
                    size = arcSize,
                )
            }
        }

        // Clean inner circle showing digital countdown and expected finish time
        Surface(
            modifier = Modifier.size(size * 0.52f),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formattedRemaining,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                val subtitle = when {
                    endTimeFormatted.isBlank() -> ""
                    isRunning -> "Fin prévue à $endTimeFormatted"
                    else -> "Fin vers $endTimeFormatted"
                }
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
