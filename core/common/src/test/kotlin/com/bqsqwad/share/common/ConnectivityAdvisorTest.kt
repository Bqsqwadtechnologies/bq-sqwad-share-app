package com.bqsqwad.share.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityAdvisorTest {
    @Test fun hostWithExistingHotspotCanProceedWithoutClientWifi() {
        val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(32, false, true, true, true), ConnectionRole.HOST)
        assertEquals("Hotspot is on - good. Ask the other phone to scan.", advice.single().message)
    }
    @Test fun joinerIsAskedToEnableWifi() {
        val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(34, false, false, true, true), ConnectionRole.JOINER)
        assertEquals(SettingsAction.WIFI, advice.single().action)
    }
    @Test fun oldAndroidUsesLocationPermissionMessage() {
        val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(32, true, false, true, false), ConnectionRole.HOST)
        assertTrue(advice.single().message.contains("Location permission"))
    }
    @Test fun oldAndroidNeedsLocationServices() {
        val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(32, true, false, false, true), ConnectionRole.HOST)
        assertTrue(advice.any { it.action == SettingsAction.LOCATION })
    }
    @Test fun android13AndAboveDoesNotRequireLocationServices() {
        listOf(33, 34, 35, 36).forEach { api ->
            val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(api, true, false, false, true), ConnectionRole.HOST)
            assertTrue(advice.none { it.action == SettingsAction.LOCATION })
        }
    }
    @Test fun missingNearbyPermissionIsActionable() {
        val advice = ConnectivityAdvisor.evaluate(ConnectivitySnapshot(34, true, false, true, false), ConnectionRole.HOST)
        assertTrue(advice.any { it.action == SettingsAction.APP_PERMISSIONS })
    }
}