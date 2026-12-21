package com.declic.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for Déclic.
 */
sealed interface DeclicRoute {
    @Serializable
    data object Today : DeclicRoute

    @Serializable
    data object BrainDump : DeclicRoute

    @Serializable
    data object Routines : DeclicRoute

    @Serializable
    data class Focus(
        val initialDurationMinutes: Int? = null,
        val microStepId: Long? = null,
    ) : DeclicRoute

    /** Secondary route: task_breakdown/{taskId} */
    @Serializable
    data class TaskBreakdown(val taskId: Long) : DeclicRoute

    /** Secondary route: morning_reset */
    @Serializable
    data object MorningReset : DeclicRoute

    /** Secondary route: settings */
    @Serializable
    data object Settings : DeclicRoute

    /** Secondary route: 3-card onboarding */
    @Serializable
    data object Onboarding : DeclicRoute
}

enum class TopLevelDestination(
    val route: DeclicRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY(
        route = DeclicRoute.Today,
        label = "Aujourd'hui",
        selectedIcon = Icons.Rounded.Today,
        unselectedIcon = Icons.Outlined.Today,
    ),
    BRAIN_DUMP(
        route = DeclicRoute.BrainDump,
        label = "Vide-tête",
        selectedIcon = Icons.Rounded.Psychology,
        unselectedIcon = Icons.Outlined.Psychology,
    ),
    ROUTINES(
        route = DeclicRoute.Routines,
        label = "Routines",
        selectedIcon = Icons.Rounded.Repeat,
        unselectedIcon = Icons.Outlined.Repeat,
    ),
    FOCUS(
        route = DeclicRoute.Focus(),
        label = "Focus",
        selectedIcon = Icons.Rounded.Timer,
        unselectedIcon = Icons.Outlined.Timer,
    ),
}
