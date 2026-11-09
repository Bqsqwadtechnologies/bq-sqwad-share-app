package com.bqsqwad.share.common

enum class ConnectionRole { HOST, JOINER }
enum class SettingsAction { NONE, WIFI, LOCATION, APP_PERMISSIONS }
data class ConnectivitySnapshot(
    val apiLevel: Int,
    val wifiEnabled: Boolean,
    val hotspotActive: Boolean,
    val locationEnabled: Boolean,
    val nearbyPermissionGranted: Boolean,
)
data class ConnectivityAdvice(val message: String, val action: SettingsAction = SettingsAction.NONE)

/** Pure pre-flight guidance; platform state is supplied by the Android UI. */
object ConnectivityAdvisor {
    fun evaluate(state: ConnectivitySnapshot, role: ConnectionRole): List<ConnectivityAdvice> = buildList {
        if (!state.nearbyPermissionGranted) {
            add(ConnectivityAdvice("Allow Nearby devices permission to connect phones locally.", SettingsAction.APP_PERMISSIONS))
        }
        if (state.apiLevel < 33 && !state.locationEnabled) {
            add(ConnectivityAdvice("Turn Location ON (Android needs it for nearby Wi-Fi).", SettingsAction.LOCATION))
        }
        if (role == ConnectionRole.JOINER && !state.wifiEnabled) {
            add(ConnectivityAdvice("Turn Wi-Fi ON on this phone to join.", SettingsAction.WIFI))
        } else if (role == ConnectionRole.HOST && state.hotspotActive) {
            add(ConnectivityAdvice("Hotspot is on - good. Ask the other phone to scan."))
        } else if (role == ConnectionRole.HOST && !state.wifiEnabled) {
            add(ConnectivityAdvice("Turn Wi-Fi ON on this phone to create a nearby connection.", SettingsAction.WIFI))
        }
    }
}