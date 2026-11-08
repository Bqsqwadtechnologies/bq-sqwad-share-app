package com.bqsqwad.share.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel

@Composable
fun DeviceHubScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val wifiPermissions = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    var pendingWifiAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val granted = wifiPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        val action = pendingWifiAction
        pendingWifiAction = null
        if (granted) action?.invoke()
        else vm.wifiDirectActionError.value = "Allow Nearby devices permission to use native Wi-Fi Direct."
    }
    fun runWithWifiPermission(action: () -> Unit) {
        val missing = wifiPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) action()
        else {
            pendingWifiAction = action
            wifiPermissionLauncher.launch(missing.toTypedArray())
        }
    }
    val peers by vm.nearby.peers.collectAsState()
    val connected by vm.nearby.connected.collectAsState()
    val activePeers = peers.filter { it.endpointId in connected }
    val nearbyPeers = peers.filterNot { it.endpointId in connected }
    val savedDevices by vm.trustedDeviceHistory.collectAsState()
    val wifiPeers by vm.wifiDirect.peers.collectAsState()
    val wifiConnected by vm.wifiDirect.connected.collectAsState()
    val wifiLinkReady by vm.wifiDirect.linkReady.collectAsState()
    val wifiStage by vm.wifiDirect.connectionStage.collectAsState()
    val wifiGroupInfo by vm.wifiDirect.groupInfo.collectAsState()
    val wifiError by vm.wifiDirect.error.collectAsState()
    val wifiActionError by vm.wifiDirectActionError.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Device Hub", style = MaterialTheme.typography.headlineSmall)
        Text("Manage devices and test native Android Wi-Fi Direct connections.")

        Text("Wi-Fi Direct · native Android", style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when (wifiStage) {
                    com.bqsqwad.share.data.WifiDirectTransport.ConnectionStage.DISCOVERING -> "Searching for Wi-Fi Direct devices…"
                    com.bqsqwad.share.data.WifiDirectTransport.ConnectionStage.CONNECTING -> "Negotiating Wi-Fi Direct connection…"
                    com.bqsqwad.share.data.WifiDirectTransport.ConnectionStage.GROUP_CONNECTED -> "Wi-Fi Direct group connected · opening data channel…"
                    com.bqsqwad.share.data.WifiDirectTransport.ConnectionStage.DATA_CHANNEL_READY -> "TCP channel connected · secure pairing required"
                    else -> "Not connected"
                })
                Text(
                    when {
                        !wifiConnected -> "No Wi-Fi Direct group is connected."
                        wifiLinkReady -> "Transport connected. Device authentication and encrypted application-session readiness are not yet established, so file and chat workflows must not use this channel yet."
                        else -> "Wi-Fi Direct group is connected, but the TCP data channel is not ready."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                wifiGroupInfo?.let { info ->
                    Text(if (info.isGroupOwner) "This device is the group owner." else "This device is the group client.", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { runWithWifiPermission(vm::discoverWifiDirect) }) { Text("Find devices") }
                    OutlinedButton(onClick = { runWithWifiPermission(vm::createWifiDirectGroup) }, enabled = !wifiConnected) {
                        Text("Create group")
                    }
                }
                if (wifiConnected) {
                    OutlinedButton(onClick = vm::disconnectWifiDirect) { Text("Disconnect Wi-Fi Direct") }
                } else {
                    OutlinedButton(onClick = vm::stopWifiDirectDiscovery) { Text("Stop discovery") }
                }
                (wifiActionError ?: wifiError)?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                wifiPeers.forEach { peer ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleSmall)
                            Text(peer.address, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { runWithWifiPermission { vm.connectWifiDirect(peer.address) } },
                            enabled = !wifiConnected,
                        ) { Text("Connect") }
                    }
                }
                if (wifiPeers.isEmpty()) {
                    Text("No Wi-Fi Direct peers yet. Keep Wi-Fi enabled on both phones and tap Find devices.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text("Nearby Connections · current transfer session", style = MaterialTheme.typography.titleMedium)
        Text("Connected devices · ${connected.size}", style = MaterialTheme.typography.titleMedium)
        if (activePeers.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("No active connections")
                    Text("Connect from Send after the receiving device opens Receive and shares its code.")
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                activePeers.forEach { peer ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(peer.name, style = MaterialTheme.typography.titleSmall)
                                Text("Connected · current Nearby session", style = MaterialTheme.typography.bodySmall)
                                if (peer.trusted) {
                                    Text("Trusted device · saved", style = MaterialTheme.typography.labelSmall)
                                    OutlinedButton(onClick = { peer.stableIdentity?.let(vm::untrustDevice) }) { Text("Remove trust") }
                                } else if (peer.stableIdentity != null) {
                                    OutlinedButton(onClick = { vm.trustDevice(peer.endpointId) }) { Text("Trust this device") }
                                } else {
                                    Text("Verifying device identity…", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            OutlinedButton(onClick = { vm.nearby.disconnect(peer.endpointId) }) {
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }
        }
        if (nearbyPeers.isNotEmpty()) {
            Text("Discovered nearby · ${nearbyPeers.size}", style = MaterialTheme.typography.titleMedium)
            nearbyPeers.forEach { peer ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleSmall)
                            Text("Not connected", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { nav.navigate("send") }) { Text("Pair in Send") }
                    }
                }
            }
        }
        if (!savedDevices?.trustedDevices.isNullOrEmpty()) {
            Text("Saved trusted devices", style = MaterialTheme.typography.titleMedium)
            savedDevices?.trustedDevices?.forEach { (identity, name) ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            Text("Saved identity · " + identity.take(8) + "…", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { vm.untrustDevice(identity) }) { Text("Remove") }
                    }
                }
            }
        }
        Text("Trusted identities are currently exchanged over the existing Nearby session. Wi-Fi Direct connections are not yet used for sensitive transfers.", style = MaterialTheme.typography.bodySmall)
    }
}
