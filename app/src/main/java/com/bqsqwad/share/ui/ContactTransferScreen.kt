package com.bqsqwad.share.ui

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.PersonAdd
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.bqsqwad.share.ShareViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DeviceContact(val id: String, val name: String, val phones: List<String>, val emails: List<String>)

@Composable
fun ContactTransferScreen(nav: NavHostController, vm: ShareViewModel) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) }
    var contacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val importContact = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(it, "text/x-vcard")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Import contact"))
            }.onFailure { Toast.makeText(context, "No contact importer is available for this vCard.", Toast.LENGTH_LONG).show() }
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted) {
        if (granted) {
            loading = true
            loadError = null
            try {
                contacts = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val rows = mutableListOf<DeviceContact>()
                    resolver.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, ContactsContract.Contacts.DISPLAY_NAME + " COLLATE NOCASE ASC")?.use { cursor ->
                        while (cursor.moveToNext()) {
                            val id = cursor.getString(0)
                            val name = cursor.getString(1).orEmpty().ifBlank { "Unnamed contact" }
                            val phones = mutableListOf<String>()
                            val emails = mutableListOf<String>()
                            resolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?", arrayOf(id), null)?.use { c -> while (c.moveToNext()) phones += c.getString(0).orEmpty() }
                            resolver.query(ContactsContract.CommonDataKinds.Email.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS), ContactsContract.CommonDataKinds.Email.CONTACT_ID + "=?", arrayOf(id), null)?.use { c -> while (c.moveToNext()) emails += c.getString(0).orEmpty() }
                            rows += DeviceContact(id, name, phones.distinct(), emails.distinct())
                        }
                    }
                    rows
                }
            } catch (failure: kotlinx.coroutines.CancellationException) {
                throw failure
            } catch (failure: Exception) {
                contacts = emptyList()
                loadError = "Contacts could not be loaded. Check contact permission and try again."
            } finally {
                loading = false
            }
        } else {
            contacts = emptyList()
            loading = false
        }
    }
    val visible = contacts.filter { it.name.contains(query, true) || it.phones.any { p -> p.contains(query, true) } }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Contacts", style = MaterialTheme.typography.headlineSmall)
        Text("Select contacts to send as a contact card over your secure BQ Sqwad Share connection.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { importContact.launch(arrayOf("text/x-vcard", "text/vcard", "text/*")) }) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Import received contact")
            }
        }
        if (!granted) {
            Text("Allow contact access to choose contacts.")
            Button(onClick = { permission.launch(Manifest.permission.READ_CONTACTS) }) { Text("Allow contacts") }
            TextButton(onClick = { MediaPermissions.openAppSettings(context) }) { Text("Open Settings") }
        } else {
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search contacts") })
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            loadError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (selected.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.size} selected", Modifier.weight(1f))
                IconButton(onClick = {
                    val chosen = contacts.filter { it.id in selected }
                    if (chosen.isEmpty()) return@IconButton
                    val file = File(context.cacheDir, "contacts-${System.currentTimeMillis()}.vcf")
                    runCatching {
                        file.writeText(chosen.joinToString("\r\n") { c ->
                            buildString {
                                append("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:").append(vcardEscape(c.name)).append("\r\n")
                                c.phones.forEach { append("TEL;TYPE=CELL:").append(vcardEscape(it)).append("\r\n") }
                                c.emails.forEach { append("EMAIL:").append(vcardEscape(it)).append("\r\n") }
                                append("END:VCARD")
                            }
                        })
                        vm.queueLocalFiles(listOf(file), autoSend = true)
                        nav.navigate("send")
                    }.onFailure { Toast.makeText(context, "Could not prepare selected contacts.", Toast.LENGTH_LONG).show() }
                }) { Icon(Icons.Filled.Send, contentDescription = "Send selected contacts") }
                IconButton(onClick = { selected.clear() }) { Icon(Icons.Filled.Close, contentDescription = "Cancel selection") }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(visible, key = { it.id }) { c ->
                    val checked = c.id in selected
                    Card(Modifier.fillMaxWidth().clickable { if (checked) selected.remove(c.id) else selected.add(c.id) }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall)
                                Text(c.phones.firstOrNull() ?: c.emails.firstOrNull() ?: "No phone or email", style = MaterialTheme.typography.bodySmall)
                            }
                            if (checked) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
private fun vcardEscape(value: String) = value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n").replace("\r", "")
