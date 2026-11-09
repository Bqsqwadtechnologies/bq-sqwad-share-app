package com.bqsqwad.share

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ShareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            runCatching {
                java.io.File(filesDir, "last_crash.txt")
                    .writeText("${System.currentTimeMillis()} ${thread.name}\n${failure.stackTraceToString()}")
            }
            previous?.uncaughtException(thread, failure)
        }
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val activityManager = getSystemService(android.app.ActivityManager::class.java)
                activityManager.getHistoricalProcessExitReasons(packageName, 0, 5).forEach { reason ->
                    android.util.Log.w(
                        "ExitInfo",
                        "reason=${reason.reason} status=${reason.status} desc=${reason.description} t=${reason.timestamp}",
                    )
                }
            }.onFailure { android.util.Log.w("ExitInfo", "Could not read process exit history", it) }
        }
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
        }
    }
}
