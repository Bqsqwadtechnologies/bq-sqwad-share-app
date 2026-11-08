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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel

@Composable
fun DeviceHubScreen(nav: NavHostController, vm: ShareViewModel) {
    val peers by vm.nearby.peers.collectAsState()
    val connected by vm.nearby.connected.collectAsState()
    val activePeers = peers.filter { it.endpointId in connected }
    val nearbyPeers = peers.filterNot { it.endpointId in connected }
    val savedDevices by vm.trustedDeviceHistory.collectAsState()
    val wifiPeers by vm.wifiDirect.peers.collectAsState()
    val wifiConnected by vm.wifiDirect.connected.collectAsState()
    val wifiLinkReady by vm.wifiDirect.linkReady.collectAsState()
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
                Text(when { wifiLinkReady -> "Wi-Fi Direct data channel ready"; wifiConnected -> "Wi-Fi Direct group connected · opening data channel…"; else -> "Not connected" })
                Text(
                    "Native peer discovery, group negotiation and TCP data-channel setup are now connected. The existing Nearby-based Send, Receive and chat flows have not yet been switched to this channel.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::discoverWifiDirect) { Text("Find devices") }
                    OutlinedButton(onClick = vm::createWifiDirectGroup, enabled = !wifiConnected) {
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
                            onClick = { vm.connectWifiDirect(peer.address) },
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
