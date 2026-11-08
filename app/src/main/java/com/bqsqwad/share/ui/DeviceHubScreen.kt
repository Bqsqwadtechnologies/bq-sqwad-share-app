package com.bqsqwad.share.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import com.bqsqwad.share.data.WifiDirectTransport

@Composable
fun DeviceHubScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    val permissions = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val granted = permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        val action = pendingAction
        pendingAction = null
        if (granted) action?.invoke()
        else vm.wifiDirectActionError.value = "Allow Nearby devices permission to use Wi-Fi Direct."
    }
    fun withPermission(action: () -> Unit) {
        val missing = permissions.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) action() else {
            pendingAction = action
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    val peers by vm.wifiPeerList.collectAsState()
    val connected by vm.wifiDirect.connected.collectAsState()
    val linkReady by vm.wifiDirect.linkReady.collectAsState()
    val stage by vm.wifiDirect.connectionStage.collectAsState()
    val group by vm.wifiDirect.groupInfo.collectAsState()
    val error by vm.wifiDirect.error.collectAsState()
    val actionError by vm.wifiDirectActionError.collectAsState()
    val secureReady by vm.chatSessionReady.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Device Hub", style = MaterialTheme.typography.headlineSmall)
        Text("Native Android Wi-Fi Direct connection and pairing.")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Connection status", style = MaterialTheme.typography.titleMedium)
                Text(when (stage) {
                    WifiDirectTransport.ConnectionStage.DISCOVERING -> "Searching for Wi-Fi Direct devices…"
                    WifiDirectTransport.ConnectionStage.CONNECTING -> "Negotiating Wi-Fi Direct connection…"
                    WifiDirectTransport.ConnectionStage.GROUP_CONNECTED -> "Wi-Fi Direct group formed · opening data channel…"
                    WifiDirectTransport.ConnectionStage.DATA_CHANNEL_READY -> "Encrypted transport available · pairing verification pending"
                    else -> "Not connected"
                })
                Text(
                    when {
                        !connected -> "No Wi-Fi Direct group is connected."
                        !linkReady -> "The group is connected, but its TCP data channel is not ready."
                        secureReady -> "QR key verified. Encrypted file and chat session is ready."
                        else -> "TCP is ready. Scan the active session QR code on the other phone to authenticate this connection."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                group?.let { info ->
                    Text(if (info.isGroupOwner) "This device is the group owner." else "This device is the group client.", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { withPermission(vm::discoverWifiDirect) }) { Text("Find devices") }
                    OutlinedButton(onClick = { withPermission(vm::createWifiDirectGroup) }, enabled = !connected) { Text("Create group") }
                }
                if (connected) {
                    OutlinedButton(onClick = vm::disconnectWifiDirect) { Text("Disconnect") }
                } else {
                    OutlinedButton(onClick = vm::stopWifiDirectDiscovery) { Text("Stop discovery") }
                }
                (actionError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        Text("Available Wi-Fi Direct devices · ${peers.size}", style = MaterialTheme.typography.titleMedium)
        if (peers.isEmpty()) {
            Text("No devices found yet. Enable Wi-Fi on both phones and tap Find devices.")
        } else {
            peers.forEach { peer ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleSmall)
                            Text(peer.address, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { withPermission { vm.connectWifiDirect(peer.address) } }, enabled = !connected) {
                            Icon(Icons.Filled.Link, contentDescription = "Connect to device")
                        }
                    }
                }
            }
        }
        IconButton(onClick = { nav.navigate("scan") }) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan pairing QR code")
        }
        Text("A Wi-Fi Direct socket alone is not trusted. File transfer and chat require the shared QR session key to authenticate first.", style = MaterialTheme.typography.bodySmall)
    }
}
