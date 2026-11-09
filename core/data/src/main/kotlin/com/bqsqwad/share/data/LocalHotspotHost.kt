package com.bqsqwad.share.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Starts an app-owned local-only hotspot; it does not enable internet tethering. */
@Singleton
class LocalHotspotHost @Inject constructor(@ApplicationContext context: Context) {
    private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    @Volatile private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    @Volatile private var activeCredentials: Credentials? = null
    data class Credentials(val ssid: String, val passphrase: String)

    @SuppressLint("MissingPermission")
    suspend fun start(): Credentials = suspendCancellableCoroutine { continuation ->
        stop()
        try {
            wifi.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(value: WifiManager.LocalOnlyHotspotReservation) {
                    val credentials = runCatching { read(value) }.getOrNull()
                    if (credentials == null || !continuation.isActive) {
                        runCatching { value.close() }
                        if (continuation.isActive) continuation.resumeWithException(IllegalStateException("Android did not provide the hotspot details."))
                        return
                    }
                    reservation = value
                    activeCredentials = credentials
                    runCatching { continuation.resume(credentials) }
                        .onFailure { stop() }
                }
                override fun onStopped() {
                    reservation = null
                    activeCredentials = null
                }
                override fun onFailed(reason: Int) {
                    if (continuation.isActive) runCatching {
                        continuation.resumeWithException(IllegalStateException(describe(reason)))
                    }
                }
            }, Handler(Looper.getMainLooper()))
        } catch (failure: Throwable) {
            if (continuation.isActive) runCatching { continuation.resumeWithException(failure) }
        }
        continuation.invokeOnCancellation { stop() }
    }

    fun currentCredentials(): Credentials? = activeCredentials

    fun stop() {
        runCatching { reservation?.close() }
        reservation = null
        activeCredentials = null
    }

    @Suppress("DEPRECATION")
    private fun read(value: WifiManager.LocalOnlyHotspotReservation): Credentials =
        if (Build.VERSION.SDK_INT >= 30) {
            val config = checkNotNull(value.softApConfiguration)
            Credentials(config.ssid.orEmpty().trim('"'), config.passphrase.orEmpty())
        } else {
            val config = checkNotNull(value.wifiConfiguration)
            Credentials(config.SSID.orEmpty().trim('"'), config.preSharedKey.orEmpty().trim('"'))
        }

    private fun describe(reason: Int): String = when (reason) {
        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE -> "A Wi-Fi hotspot is already active. Join it from the other phone and scan again."
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED -> "Hotspot use is blocked by this device's settings or policy."
        WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL -> "No Wi-Fi channel is available. Turn Wi-Fi off and on, then try again."
        else -> "Android could not start a local hotspot. Turn off any existing hotspot and try again."
    }
}