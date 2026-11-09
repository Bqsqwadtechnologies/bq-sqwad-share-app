package com.bqsqwad.share.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Central runtime-permission inventory for the first-launch permission flow. */
object AppPermissions {
    /** Permissions needed to discover/connect to nearby phones. Camera and notifications are requested only by the features that use them. */
    fun connection(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun connectionGranted(context: Context): Boolean = connection().all { granted(context, it) }

    fun missingConnection(context: Context): Array<String> = connection().filterNot { granted(context, it) }.toTypedArray()

    fun core(): Array<String> = buildList {
        add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }.toTypedArray()

    fun media(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= 33) {
            add(Manifest.permission.READ_MEDIA_IMAGES)
            add(Manifest.permission.READ_MEDIA_VIDEO)
            add(Manifest.permission.READ_MEDIA_AUDIO)
            if (Build.VERSION.SDK_INT >= 34) add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }.toTypedArray()

    fun all(): Array<String> = (core() + media() + Manifest.permission.READ_CONTACTS).distinct().toTypedArray()

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun coreGranted(context: Context): Boolean =
        core().filterNot { it == Manifest.permission.POST_NOTIFICATIONS }.all { granted(context, it) }

    fun missingCore(context: Context): Array<String> = core().filterNot { granted(context, it) }.toTypedArray()
    fun missingAll(context: Context): Array<String> = all().filterNot { granted(context, it) }.toTypedArray()
}
