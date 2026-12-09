package com.example

import android.app.Application
import com.example.crash.CrashReporter

class RhythmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
