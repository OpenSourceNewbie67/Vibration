package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.HapticDatabase
import com.example.data.HapticRepository
import com.example.haptic.HapticEngine

class AppContainer(application: Application) {
    val hapticEngine: HapticEngine by lazy {
        HapticEngine(application)
    }

    val database: HapticDatabase by lazy {
        Room.databaseBuilder(
            application,
            HapticDatabase::class.java,
            "haptic_lab.db",
        ).build()
    }

    val repository: HapticRepository by lazy {
        HapticRepository(
            loopDao = database.loopPresetDao(),
            functionDao = database.functionPresetDao(),
            libraryDao = database.libraryPresetDao(),
        )
    }
}

class HapticLabApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
