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
                val interesting = activityManager.getHistoricalProcessExitReasons(packageName, 0, 3).filter {
                    it.reason in setOf(
                        android.app.ApplicationExitInfo.REASON_CRASH_NATIVE,
                        android.app.ApplicationExitInfo.REASON_ANR,
                        android.app.ApplicationExitInfo.REASON_SIGNALED,
                        android.app.ApplicationExitInfo.REASON_LOW_MEMORY,
                        android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
                    )
                }
                interesting.forEach { reason ->
                    android.util.Log.w(
                        "ExitInfo",
                        "reason=${reason.reason} status=${reason.status} desc=${reason.description} t=${reason.timestamp}",
                    )
                }
                if (interesting.isNotEmpty()) {
                    val report = interesting.joinToString("\\n") {
                        "EXIT reason=${it.reason} status=${it.status} desc=${it.description} t=${it.timestamp}"
                    }
                    val file = java.io.File(filesDir, "last_crash.txt")
                    if (!file.exists()) file.writeText(report)
                }
            }.onFailure { android.util.Log.w("ExitInfo", "Could not read process exit history", it) }
        }
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
        }
    }
}
