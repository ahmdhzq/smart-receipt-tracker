package com.example.strukpintar

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

/** Aplikasi hanya memakai tema terang, apa pun pengaturan mode gelap di HP. */
class StrukPintarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }
}
