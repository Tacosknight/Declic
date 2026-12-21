package com.declic.app

import android.app.Application
import com.declic.app.di.AppContainer
import com.declic.app.di.DefaultAppContainer

class DeclicApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        container.widgetSyncCoordinator.start()
    }
}
