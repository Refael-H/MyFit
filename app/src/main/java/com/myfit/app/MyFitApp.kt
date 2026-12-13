package com.myfit.app

import android.app.Application
import com.myfit.app.data.AppDatabase
import com.myfit.app.data.FitRepository
import com.myfit.app.data.SettingsStore
import com.myfit.app.health.HealthConnectManager

class MyFitApp : Application() {
    lateinit var repo: FitRepository
        private set
    lateinit var health: HealthConnectManager
        private set
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        repo = FitRepository(AppDatabase.build(this).dao())
        health = HealthConnectManager(this)
        settings = SettingsStore(this)
    }
}
