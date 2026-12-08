package com.danieta.homewidgets

import android.app.Application
import com.danieta.homewidgets.sync.SyncWorker

class DanietaApplication : Application() {
    lateinit var services: Services
        private set
    override fun onCreate() {
        super.onCreate()
        services = Services(this)
        SyncWorker.schedule(this)
        services.webSocket.start()
    }
}

