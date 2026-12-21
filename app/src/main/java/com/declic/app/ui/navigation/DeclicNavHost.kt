package com.declic.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.declic.app.di.AppContainer
import com.declic.app.domain.MorningResetCheckResult
import com.declic.app.ui.braindump.BrainDumpScreen
import com.declic.app.ui.braindump.BrainDumpViewModel
import com.declic.app.ui.breakdown.BreakdownScreen
import com.declic.app.ui.breakdown.BreakdownViewModel
import com.declic.app.ui.focus.FocusScreen
import com.declic.app.ui.focus.FocusViewModel
import com.declic.app.ui.morningreset.MorningResetScreen
import com.declic.app.ui.morningreset.MorningResetViewModel
import com.declic.app.ui.onboarding.OnboardingScreen
import com.declic.app.ui.routines.RoutinesScreen
import com.declic.app.ui.routines.RoutinesViewModel
import com.declic.app.ui.settings.SettingsScreen
import com.declic.app.ui.today.TodayScreen
import com.declic.app.ui.today.TodayViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun DeclicApp(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val scope = rememberCoroutineScope()

    val triggerMorningResetIfNeeded: () -> Unit = {
        scope.launch {
            val result = appContainer.morningResetUseCase.checkDayTransition()
            if (result is MorningResetCheckResult.NeedsReset) {
                val alreadyOnReset = navController.currentDestination?.hasRoute(
                    DeclicRoute.MorningReset::class
                ) == true
                if (!alreadyOnReset) {
                    navController.navigate(DeclicRoute.MorningReset) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    // Check onboarding first, then day transition on initial launch
    LaunchedEffect(Unit) {
        val prefs = appContainer.userPreferencesRepository.userPreferences.first()
        if (!prefs.onboardingCompleted) {
            navController.navigate(DeclicRoute.Onboarding) {
                launchSingleTop = true
            }
        } else {
            triggerMorningResetIfNeeded()
        }
    }

    // Re-check whenever the application returns to the foreground (ProcessLifecycleOwner)
    DisposableEffect(Unit) {
        val processLifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                triggerMorningResetIfNeeded()
            }
        }
        processLifecycle.addObserver(observer)
        onDispose {
            processLifecycle.removeObserver(observer)
        }
    }

    val showBottomBar = TopLevelDestination.entries.any { destination ->
        currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
    }

    val navigateToTopLevel: (DeclicRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(destination.route::class)
                            } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = destination.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = DeclicRoute.Today,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable<DeclicRoute.Today> {
                val todayViewModel: TodayViewModel = viewModel(
                    factory = TodayViewModel.factory(appContainer),
                )
                TodayScreen(
                    viewModel = todayViewModel,
                    onOpenTaskBreakdown = { taskId ->
                        navController.navigate(DeclicRoute.TaskBreakdown(taskId))
                    },
                    onStartFocus = { navigateToTopLevel(DeclicRoute.Focus()) },
                    onOpenBrainDump = { navigateToTopLevel(DeclicRoute.BrainDump) },
                    onOpenSettings = { navController.navigate(DeclicRoute.Settings) },
                )
            }

            composable<DeclicRoute.BrainDump> {
                val brainDumpViewModel: BrainDumpViewModel = viewModel(
                    factory = BrainDumpViewModel.factory(appContainer),
                )
                BrainDumpScreen(
                    viewModel = brainDumpViewModel,
                    onNavigateToBreakdown = { taskId ->
                        navController.navigate(DeclicRoute.TaskBreakdown(taskId))
                    },
                )
            }

            composable<DeclicRoute.Routines> {
                val routinesViewModel: RoutinesViewModel = viewModel(
                    factory = RoutinesViewModel.factory(appContainer),
                )
                RoutinesScreen(
                    viewModel = routinesViewModel,
                    onGuidedRoutineLaunched = {
                        navigateToTopLevel(DeclicRoute.Focus())
                    },
                )
            }

            composable<DeclicRoute.Focus> { entry ->
                val route = entry.toRoute<DeclicRoute.Focus>()
                val focusViewModel: FocusViewModel = viewModel(
                    factory = FocusViewModel.factory(appContainer),
                )
                FocusScreen(
                    viewModel = focusViewModel,
                    initialDurationMinutes = route.initialDurationMinutes,
                    microStepId = route.microStepId,
                    onMinimize = {
                        if (!navController.popBackStack()) {
                            navigateToTopLevel(DeclicRoute.Today)
                        }
                    },
                )
            }

            composable<DeclicRoute.TaskBreakdown> { entry ->
                val route = entry.toRoute<DeclicRoute.TaskBreakdown>()
                val breakdownViewModel: BreakdownViewModel = viewModel(
                    factory = BreakdownViewModel.factory(
                        taskId = route.taskId,
                        container = appContainer,
                    ),
                )
                BreakdownScreen(
                    viewModel = breakdownViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onStartTwoMinuteFocus = { durationMinutes, microStepId ->
                        navController.navigate(
                            DeclicRoute.Focus(
                                initialDurationMinutes = durationMinutes,
                                microStepId = microStepId,
                            )
                        ) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable<DeclicRoute.MorningReset> {
                val morningResetViewModel: MorningResetViewModel = viewModel(
                    factory = MorningResetViewModel.factory(appContainer),
                )
                MorningResetScreen(
                    viewModel = morningResetViewModel,
                    onResetFinished = {
                        navController.popBackStack(
                            route = DeclicRoute.Today,
                            inclusive = false,
                        )
                    },
                )
            }

            composable<DeclicRoute.Settings> {
                SettingsScreen(
                    appContainer = appContainer,
                    onNavigateBack = { navController.popBackStack() },
                    onReplayOnboarding = {
                        navController.navigate(DeclicRoute.Onboarding) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable<DeclicRoute.Onboarding> {
                OnboardingScreen(
                    onFinish = {
                        scope.launch {
                            appContainer.userPreferencesRepository.setOnboardingCompleted(true)
                        }
                        navController.popBackStack(
                            route = DeclicRoute.Today,
                            inclusive = false,
                        )
                        triggerMorningResetIfNeeded()
                    },
                )
            }
        }
    }
}
