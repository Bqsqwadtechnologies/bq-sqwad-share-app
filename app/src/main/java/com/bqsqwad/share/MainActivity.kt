package com.bqsqwad.share

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.bqsqwad.share.ads.AdManager
import com.bqsqwad.share.ui.ShareAppRoot
import javax.inject.Inject
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var ads: AdManager
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleOpenRequest(intent)
        requestLegacyStorageIfNeeded()
        enableEdgeToEdge()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        setContent {
            val vm: ShareViewModel = hiltViewModel()
            val settings by vm.settings.collectAsState(initial = null)
            var crashReport by remember { mutableStateOf(readCrashReport(filesDir)) }
            if (crashReport != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { },
                    title = { androidx.compose.material3.Text("The app closed unexpectedly last time") },
                    text = {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        ) {
                            androidx.compose.material3.Text(
                                crashReport.orEmpty(),
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, crashReport)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "BQ Sqwad Share crash report")
                            }
                            runCatching { startActivity(android.content.Intent.createChooser(send, "Share crash report")) }
                        }) { androidx.compose.material3.Text("Share report") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            runCatching { java.io.File(filesDir, "last_crash.txt").delete() }
                            crashReport = null
                        }) { androidx.compose.material3.Text("Dismiss") }
                    },
                )
            }
            val pendingInstall by vm.pendingInstall.collectAsState()
            pendingInstall?.let { path ->
                val app = java.io.File(path)
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { vm.dismissPendingInstall() },
                    title = { androidx.compose.material3.Text("Install ${app.nameWithoutExtension}?") },
                    text = {
                        androidx.compose.material3.Text(
                            "You received an app that isn't installed on this phone yet. It's saved in " +
                                com.bqsqwad.share.files.PublicStorage.describeLocation(path) +
                                ". Install it now?",
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            vm.dismissPendingInstall()
                            com.bqsqwad.share.ui.installReceivedAppBundle(this, app)
                        }) { androidx.compose.material3.Text("Install") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { vm.dismissPendingInstall() }) {
                            androidx.compose.material3.Text("Not now")
                        }
                    },
                )
            }
            ShareAppRoot(activity = this, vm = vm, settings = settings, ads = ads)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleOpenRequest(intent)
    }

    /** Android 9 and 10 need storage permission to save received files in Download, Pictures, Movies and Music. */
    private fun requestLegacyStorageIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT > 29) return
        val permission = android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(permission), 4101)
        }
    }

    /** Result of installing a received app through Android's PackageInstaller. */
    private fun handleInstallStatus(intent: android.content.Intent): Boolean {
        if (intent.action != ACTION_INSTALL_STATUS) return false
        val status = intent.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)
        when (status) {
            android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = androidx.core.content.IntentCompat.getParcelableExtra(
                    intent, android.content.Intent.EXTRA_INTENT, android.content.Intent::class.java,
                )
                if (confirm != null) runCatching { startActivity(confirm) }.onFailure {
                    android.widget.Toast.makeText(this, "Android could not open the installer.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            android.content.pm.PackageInstaller.STATUS_SUCCESS ->
                android.widget.Toast.makeText(this, "App installed.", android.widget.Toast.LENGTH_SHORT).show()
            android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            Int.MIN_VALUE -> Unit
            else -> {
                val message = intent.getStringExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE)
                android.widget.Toast.makeText(
                    this,
                    "Could not install this app" + (message?.let { ": $it" } ?: "."),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
        return true
    }

    private fun handleOpenRequest(intent: android.content.Intent?) {
        if (intent != null && handleInstallStatus(intent)) return
        intent?.getStringExtra(com.bqsqwad.share.transfer.TransferService.EXTRA_OPEN)?.let {
            com.bqsqwad.share.transfer.TransferService.openRequests.value = it
        }
        val packUri = when (intent?.action) {
            android.content.Intent.ACTION_VIEW -> intent.data
            android.content.Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(intent, android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
            else -> null
        }
        if (packUri != null) {
            com.bqsqwad.share.courier.CourierPack.incoming.value = packUri
            com.bqsqwad.share.transfer.TransferService.openRequests.value = OPEN_COURIER
        }
    }

}

const val OPEN_COURIER = "open_courier"
const val ACTION_INSTALL_STATUS = "com.bqsqwad.share.action.INSTALL_STATUS"

private fun readCrashReport(dir: java.io.File): String? = runCatching {
    java.io.File(dir, "last_crash.txt")
        .takeIf { it.isFile && it.length() > 0L }
        ?.readText()
        ?.take(12_000)
}.getOrNull()
