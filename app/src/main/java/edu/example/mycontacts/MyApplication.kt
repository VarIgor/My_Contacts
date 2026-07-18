package edu.example.mycontacts

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

class MyApplication : Application() {
    companion object {
        var currentNightMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }
    override fun onCreate() {
        super.onCreate()
        val savedMode = getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getInt("night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        currentNightMode = savedMode

        AppCompatDelegate.setDefaultNightMode(savedMode)
    }
}