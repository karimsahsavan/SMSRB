package com.heimdall.sms

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

/** Applies the saved dark / light choice before any screen opens (dialogs, menus and system widgets follow it too). */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(
            if (Prefs(this).dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
    }
}
