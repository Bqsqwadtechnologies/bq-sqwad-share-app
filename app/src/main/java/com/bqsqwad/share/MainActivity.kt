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
            ShareAppRoot(activity = this, vm = vm, settings = settings, ads = ads)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleOpenRequest(intent)
    }

    private fun handleOpenRequest(intent: android.content.Intent?) {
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

private fun readCrashReport(dir: java.io.File): String? = runCatching {
    java.io.File(dir, "last_crash.txt")
        .takeIf { it.isFile && it.length() > 0L }
        ?.readText()
        ?.take(12_000)
}.getOrNull()
