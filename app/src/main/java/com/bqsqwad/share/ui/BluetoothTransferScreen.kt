package com.bqsqwad.share.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun BluetoothTransferScreen() {
    val context = LocalContext.current
    val sendPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) runCatching {
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = android.content.ClipData.newUri(context.contentResolver, "Bluetooth files", uris.first()).also { clip ->
                    uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
                }
            }
            context.startActivity(Intent.createChooser(intent, "Send with Bluetooth"))
        }.onFailure { Toast.makeText(context, "No compatible Bluetooth sharing target is available.", Toast.LENGTH_LONG).show() }
    }
    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(it, context.contentResolver.getType(it) ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Open Bluetooth-received file"))
            }.onFailure { Toast.makeText(context, "Could not open the selected file.", Toast.LENGTH_LONG).show() }
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Bluetooth", style = MaterialTheme.typography.headlineSmall)
        }
        Text("Use Android Bluetooth sharing separately from Wi-Fi Direct.")
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Send files", style = MaterialTheme.typography.titleMedium)
                    Text("Choose files, then select Bluetooth in Android's sharing panel.")
                }
                IconButton(onClick = { sendPicker.launch(arrayOf("*/*")) }) { Icon(Icons.Filled.Send, contentDescription = "Send using Bluetooth") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Open received file", style = MaterialTheme.typography.titleMedium)
                    Text("Android saves Bluetooth-received files, usually in Downloads. Choose one here to open it.")
                }
                IconButton(onClick = { openPicker.launch(arrayOf("*/*")) }) { Icon(Icons.Filled.FolderOpen, contentDescription = "Open Bluetooth-received file") }
            }
        }
    }
}
