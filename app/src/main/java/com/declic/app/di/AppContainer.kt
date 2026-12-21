package com.declic.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.declic.app.data.backup.BackupManager
import com.declic.app.data.local.DeclicDatabase
import com.declic.app.data.local.templates.BreakdownTemplateRepository
import com.declic.app.data.local.templates.LocalBreakdownTemplateRepository
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.RoutineRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.domain.MorningResetUseCase
import com.declic.app.domain.TaskBreakdownUseCase
import com.declic.app.focus.AndroidFocusServiceController
import com.declic.app.focus.FocusServiceController
import com.declic.app.focus.FocusTimerEngine
import com.declic.app.focus.GuidedRoutineCoordinator
import com.declic.app.reminder.ReminderScheduler
import com.declic.app.widget.DeclicWidgetUpdater
import com.declic.app.widget.WidgetSyncCoordinator

private val Context.declicPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "declic_user_preferences"
)

interface AppContainer {
    val database: DeclicDatabase
    val taskRepository: TaskRepository
    val routineRepository: RoutineRepository
    val userPreferencesRepository: UserPreferencesRepository
    val breakdownTemplateRepository: BreakdownTemplateRepository
    val taskBreakdownUseCase: TaskBreakdownUseCase
    val morningResetUseCase: MorningResetUseCase
    val focusTimerEngine: FocusTimerEngine
    val focusServiceController: FocusServiceController
    val guidedRoutineCoordinator: GuidedRoutineCoordinator
    val reminderScheduler: ReminderScheduler
    val widgetSyncCoordinator: WidgetSyncCoordinator
    val backupManager: BackupManager
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext

    override val database: DeclicDatabase by lazy {
        DeclicDatabase.getInstance(appContext)
    }

    override val taskRepository: TaskRepository by lazy {
        TaskRepository(
            taskDao = database.taskDao(),
            microStepDao = database.microStepDao(),
        )
    }

    override val routineRepository: RoutineRepository by lazy {
        RoutineRepository(
            routineStepDao = database.routineStepDao(),
            medicationLogDao = database.medicationLogDao(),
        )
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(
            dataStore = appContext.declicPreferencesDataStore,
        )
    }

    override val breakdownTemplateRepository: BreakdownTemplateRepository by lazy {
        LocalBreakdownTemplateRepository.fromAssets(appContext)
    }

    override val taskBreakdownUseCase: TaskBreakdownUseCase by lazy {
        TaskBreakdownUseCase(
            templateRepository = breakdownTemplateRepository,
            taskRepository = taskRepository,
        )
    }

    override val morningResetUseCase: MorningResetUseCase by lazy {
        MorningResetUseCase(
            taskRepository = taskRepository,
            userPreferencesRepository = userPreferencesRepository,
        )
    }

    override val focusTimerEngine: FocusTimerEngine by lazy {
        FocusTimerEngine()
    }

    override val focusServiceController: FocusServiceController by lazy {
        AndroidFocusServiceController(appContext)
    }

    override val guidedRoutineCoordinator: GuidedRoutineCoordinator by lazy {
        GuidedRoutineCoordinator(
            serviceController = focusServiceController,
        )
    }

    override val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler.create(appContext)
    }

    override val widgetSyncCoordinator: WidgetSyncCoordinator by lazy {
        WidgetSyncCoordinator(
            taskRepository = taskRepository,
            routineRepository = routineRepository,
            focusTimerEngine = focusTimerEngine,
            onRefreshWidgets = { DeclicWidgetUpdater.updateAllWidgets(appContext) },
        )
    }

    override val backupManager: BackupManager by lazy {
        BackupManager.create(
            database = database,
            userPreferencesRepository = userPreferencesRepository,
        )
    }
}
