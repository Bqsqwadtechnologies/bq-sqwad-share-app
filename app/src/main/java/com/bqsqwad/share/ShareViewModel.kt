package com.bqsqwad.share

import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.content.pm.PackageManager
import android.os.StatFs
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bqsqwad.share.common.SessionCrypto
import com.bqsqwad.share.common.LinkMode
import com.bqsqwad.share.common.PairingPayload
import com.bqsqwad.share.common.SecureSessionCipher
import com.bqsqwad.share.common.TransferProtocol
import com.bqsqwad.share.common.ResumableFileReceiver
import com.bqsqwad.share.common.folderFor
import com.bqsqwad.share.common.kindForMime
import com.bqsqwad.share.data.WifiDirectTransport
import com.bqsqwad.share.data.LocalHotspotHost
import com.bqsqwad.share.data.SettingsStore
import com.bqsqwad.share.data.UserSettings
import com.bqsqwad.share.data.TransferDao
import com.bqsqwad.share.files.FileUtilities
import com.bqsqwad.share.files.AppArchives
import com.bqsqwad.share.files.PublicStorage
import com.bqsqwad.share.data.TransferEntity
import com.bqsqwad.share.data.WebShareServer
import com.bqsqwad.share.transfer.TransferService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

private data class HostPlan(val mode: LinkMode, val ssid: String, val passphrase: String, val mac: String)

private data class OutgoingShareFile(val file: File, val mime: String, val bytes: Long, val displayName: String)

private class TransferRejectedException(message: String) : Exception(message)
private class TransferPausedException : Exception("Transfer paused by the receiving device.")

data class ChatMessage(
    val id: Long,
    val peer: String,
    val text: String,
    val outgoing: Boolean,
    val createdAt: Long,
)

@HiltViewModel
class ShareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TransferDao,
    private val store: SettingsStore,
    val wifiDirect: WifiDirectTransport,
    private val localHotspot: LocalHotspotHost,
) : ViewModel() {
    val wifiDirectActionError = MutableStateFlow<String?>(null)

    fun discoverWifiDirect() {
        wifiDirectActionError.value = null
        runCatching { wifiDirect.discover() }.onFailure {
            wifiDirectActionError.value = it.message ?: "Wi-Fi Direct discovery could not start."
        }
    }

    fun connectWifiDirect(deviceAddress: String) {
        wifiDirectActionError.value = null
        runCatching { wifiDirect.connect(deviceAddress) }.onFailure {
            wifiDirectActionError.value = it.message ?: "Wi-Fi Direct connection could not start."
        }
    }

    fun createWifiDirectGroup() {
        wifiDirectActionError.value = null
        runCatching { wifiDirect.createGroup() }.onFailure {
            wifiDirectActionError.value = it.message ?: "Could not create a Wi-Fi Direct group."
        }
    }

    fun stopWifiDirectDiscovery() { wifiDirect.stopDiscovery() }
    fun disconnectWifiDirect() { stopReceiveSession() }

    val settings = store.settings
    private val settingsState = store.settings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserSettings(
            ageConfirmed = false,
            themeMode = "dark",
            accent = "royal",
            haptics = true,
            reduceMotion = false,
            notifications = true,
            reminderMinutes = 9 * 60,
            adFreeUntil = 0L,
            adFreeRewardCount = 0,
            premiumUntil = 0L,
            blocked = emptySet(),
            nicknames = emptyMap(),
            lastBackgroundAt = 0L,
            trustedDevices = emptyMap(),
            relayParticipationEnabled = false,
        ),
    )
    val history = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favorites = dao.observeFavorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val moved = dao.observeMovedBytes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val trustedDeviceHistory = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var sessionKey = SessionCrypto.newKey()
        private set
    var sessionCode: String = SessionCrypto.sixDigitCode()
        private set
    val receiveExpiresAt = MutableStateFlow(0L)
    val incomingTransferMessage = MutableStateFlow("")
    val incomingTransferCount = MutableStateFlow(0)
    val pendingUris = MutableStateFlow<List<Uri>>(emptyList())
    val pendingLocalFiles = MutableStateFlow<List<File>>(emptyList())
    val selectedTransferUris = MutableStateFlow<List<Uri>>(emptyList())
    val selectedTransferFiles = MutableStateFlow<List<File>>(emptyList())
    val selectedTransferBytes = MutableStateFlow(0L)
    val autoSendPending = MutableStateFlow(false)
    val scannedReceiveCode = MutableStateFlow("")
    /** Path of a received app that is not installed yet; the UI asks the user whether to install it. */
    val pendingInstall = MutableStateFlow<String?>(null)
    fun dismissPendingInstall() { pendingInstall.value = null }
    val scanCodeCheck = MutableStateFlow("")
    val verification: String get() = SessionCrypto.fingerprint(sessionKey)
    val keyText: String get() = SessionCrypto.keyToString(sessionKey)
    val chatSessionReady = MutableStateFlow(false)
    private val sessionWasAuthenticated = java.util.concurrent.atomic.AtomicBoolean(false)
    val chatReadyEndpoints = MutableStateFlow<Set<String>>(emptySet())
    val chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val pairingQr = MutableStateFlow("")
    val hostBusy = MutableStateFlow(false)
    val joinBusy = MutableStateFlow(false)
    val joinStatus = wifiDirect.joinStatus
    private var hostJob: Job? = null
    private var joinJob: Job? = null
    private val chatMagic = "BQCH".toByteArray(Charsets.US_ASCII)
    private val wifiPeerId = "wifi-direct-peer"
    private val secureWifiCipher = java.util.concurrent.atomic.AtomicReference<SecureSessionCipher?>(null)
    @Volatile private var pairingTimeoutJob: Job? = null
    private val wifiIncomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    private val wifiSendMutex = Mutex()
    val connectedPeerIds = MutableStateFlow<Set<String>>(emptySet())
    val wifiPeerList = wifiDirect.peers
    private val pendingOutgoingQueue = java.util.concurrent.ConcurrentLinkedQueue<TransferEntity>()
    private val pumpingQueue = java.util.concurrent.atomic.AtomicBoolean(false)
    private val sendingQueuedFiles = java.util.concurrent.atomic.AtomicBoolean(false)
    private val helloReplySent = java.util.concurrent.atomic.AtomicBoolean(false)
    private val maxConcurrentTransfers = 1
    private val activeResumableTransfers = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private val incomingTransferMimes = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val incomingTransferRows = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val transferServiceActive = java.util.concurrent.atomic.AtomicBoolean(false)
    private val transferHadSuccess = java.util.concurrent.atomic.AtomicBoolean(false)
    private val vmHandler = CoroutineExceptionHandler { _, failure ->
        Log.e("ShareViewModel", "Unhandled Wi-Fi pairing coroutine failure", failure)
        incomingTransferMessage.value = failure.message ?: "The connection encountered an unexpected error. Please try again."
        hostBusy.value = false
        joinBusy.value = false
    }
    private val resumableReceiver by lazy { ResumableFileReceiver(File(context.filesDir, "resumable-incoming")) }

    init {
        viewModelScope.launch(vmHandler) {
            wifiDirect.incomingMessages.collect { encrypted ->
                try {
                    val cipher = secureWifiCipher.get() ?: ensureWifiCipher() ?: return@collect
                    val plain = runCatching { cipher.decrypt(encrypted) }.getOrElse {
                        incomingTransferMessage.value = "Secure pairing failed. Scan the current QR code and reconnect."
                        rejectUnpairedPeer("Secure pairing failed. Scan the current QR code and reconnect.")
                        return@collect
                    }
                    wifiIncomingFrames.emit(plain)
                    if (handleWifiDirectControl(plain)) return@collect
                    if (handleChatPayload(wifiPeerId, plain)) return@collect
                    if (!chatSessionReady.value) return@collect
                    if (handleTransferQueueControl(plain)) return@collect
                    handleResumableFrame(wifiPeerId, plain)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    Log.w("ShareViewModel", "Incoming frame handling failed", failure)
                }
            }
        }
        viewModelScope.launch(vmHandler) {
            wifiDirect.linkReady.collect { ready ->
                try {
                    if (!ready) {
                        pairingTimeoutJob?.cancel()
                        pairingTimeoutJob = null
                        connectedPeerIds.value = emptySet()
                        chatReadyEndpoints.value = emptySet()
                        chatSessionReady.value = false
                        if (sessionWasAuthenticated.getAndSet(false)) {
                            markTransfersInterrupted("Connection lost. Incomplete transfers are saved; reconnect to resume.")
                        }
                        val group = wifiDirect.groupInfo.value?.takeIf { it.groupFormed }
                        secureWifiCipher.set(group?.let { SecureSessionCipher(sessionKey, it.isGroupOwner) })
                    } else if (receiveExpiresAt.value > System.currentTimeMillis()) {
                        ensureWifiCipher()
                        sendChatHello(wifiPeerId)
                        pairingTimeoutJob?.cancel()
                        pairingTimeoutJob = viewModelScope.launch(vmHandler) {
                            delay(15_000L)
                            if (!chatSessionReady.value && wifiDirect.linkReady.value) {
                                rejectUnpairedPeer("The other phone did not confirm the QR session. Scan again.")
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    Log.w("ShareViewModel", "Link state handling failed", failure)
                }
            }
        }
        viewModelScope.launch(vmHandler) {
            wifiDirect.groupInfo.collect { group ->
                try {
                    if (group == null && sessionWasAuthenticated.get() &&
                        receiveExpiresAt.value > System.currentTimeMillis()
                    ) {
                        invalidateWifiSession("The connection ended. Show or scan a new QR code to reconnect.")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    Log.w("ShareViewModel", "Group state handling failed", failure)
                }
            }
        }
        // Recover interrupted direct transfers after process death so the user can retry.
        viewModelScope.launch(vmHandler) {
            withContext(Dispatchers.IO) { resumableReceiver.cleanupExpired() }
            val transferRows = dao.observeAll().first()
            // A process restart means the local browser-share server is gone.
            // Remove its temporary staged copies so interrupted sessions cannot
            // accumulate large files in the app cache across launches.
            runCatching { File(context.cacheDir, "web-share").deleteRecursively() }
            FileUtilities.cleanupOrphanedOutgoingFiles(
                context.cacheDir,
                transferRows.mapNotNull { it.localPath }.toSet(),
            )
            transferRows
                .filter { it.direction.equals("SEND", true) && it.status in setOf("SENDING", "QUEUED") }
                .forEach { dao.update(it.copy(status = "WAITING_FOR_DEVICE")) }
        }

    }

    var web: WebShareServer? = null
        private set

    /** Creates a fresh receive code each time the Receive screen is opened or regenerated. */
    fun dismissIncomingTransferMessage() {
        incomingTransferMessage.value = ""
    }

    private fun resetPairingState(expiresAt: Long) {
        helloReplySent.set(false)
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        incomingTransferMessage.value = ""
        secureWifiCipher.set(null)
        chatSessionReady.value = false
        sessionWasAuthenticated.set(false)
        chatReadyEndpoints.value = emptySet()
        connectedPeerIds.value = emptySet()
        chatMessages.value = emptyList()
        receiveExpiresAt.value = expiresAt
    }

    /** HOST: use an existing hotspot, then Wi-Fi Direct, then an app-owned local hotspot. */
    fun startHostSession() {
        hostJob?.cancel()
        joinJob?.cancel()
        joinBusy.value = false
        var next = SessionCrypto.sixDigitCode()
        while (next == sessionCode) next = SessionCrypto.sixDigitCode()
        sessionCode = next
        sessionKey = SessionCrypto.newKey()
        scannedReceiveCode.value = ""
        scanCodeCheck.value = ""
        pairingQr.value = ""
        resetPairingState(System.currentTimeMillis() + 10 * 60 * 1000L)
        hostJob = viewModelScope.launch(vmHandler) {
            hostBusy.value = true
            try {
                val oldIps = wifiDirect.localIpv4Candidates()
                val ownedHotspot = localHotspot.currentCredentials()
                val plan = when {
                    ownedHotspot != null -> {
                        wifiDirect.startServerOnly()
                        HostPlan(LinkMode.AP, ownedHotspot.ssid, ownedHotspot.passphrase, "")
                    }
                    wifiDirect.isHotspotActive() && wifiDirect.localIpv4Candidates().isNotEmpty() -> {
                        wifiDirect.startServerOnly()
                        HostPlan(LinkMode.LAN, "", "", "")
                    }
                    else -> runCatching {
                        val credentials = wifiDirect.startHost()
                        HostPlan(LinkMode.P2P, credentials.ssid, credentials.passphrase, credentials.deviceAddress)
                    }.getOrElse { p2pFailure ->
                        if (p2pFailure is CancellationException) throw p2pFailure
                        wifiDirect.removeGroup()
                        try {
                            val credentials = localHotspot.start()
                            wifiDirect.startServerOnly()
                            HostPlan(LinkMode.AP, credentials.ssid, credentials.passphrase, "")
                        } catch (hotspotFailure: Throwable) {
                            if (hotspotFailure is CancellationException) throw hotspotFailure
                            throw IllegalStateException(
                                "Could not create a nearby connection. Turn off any existing hotspot, enable Wi-Fi and the required Nearby or Location permission, then try again.",
                                hotspotFailure,
                            )
                        }
                    }
                }
                // Android may publish the Wi-Fi Direct group interface shortly after group
                // negotiation. Include the p2p interface and allow it time to become visible
                // instead of failing immediately with an empty address list.
                var addresses = emptyList<String>()
                for (attempt in 0 until 10) {
                    addresses = wifiDirect.localIpv4Candidates().ifEmpty { oldIps }
                    if (addresses.isNotEmpty()) break
                    delay(250L)
                }
                check(addresses.isNotEmpty()) {
                    "The nearby Wi-Fi connection is still starting. Keep Wi-Fi enabled, wait a moment, then refresh the QR code."
                }
                pairingQr.value = PairingPayload(
                    code = sessionCode,
                    expiresAt = receiveExpiresAt.value,
                    key = keyText,
                    fingerprint = verification,
                    ssid = plan.ssid,
                    passphrase = plan.passphrase,
                    hostMac = plan.mac,
                    hostIps = addresses,
                    port = WifiDirectTransport.PORT,
                    mode = plan.mode,
                ).encode()

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                pairingQr.value = ""
                val message = failure.message?.takeIf { it.isNotBlank() }
                    ?: "Could not start the connection. Check Wi-Fi and permissions, then try again."
                wifiDirectActionError.value = message
                incomingTransferMessage.value = message
            } finally {
                hostBusy.value = false
            }
        }
    }
    fun startReceiveSession() = startHostSession()
    fun startSendSession() = startHostSession()

    /** JOINER: validate and start connecting from the complete QR payload. */
    fun joinFromQr(raw: String): String? {
        val payload = when (val parsed = PairingPayload.parse(raw)) {
            is PairingPayload.ParseResult.Ok -> parsed.payload
            PairingPayload.ParseResult.Expired -> return "This QR code has expired. Refresh it on the other phone."
            is PairingPayload.ParseResult.Invalid -> return parsed.reason
        }
        hostJob?.cancel()
        joinJob?.cancel()
        localHotspot.stop()
        wifiDirect.removeGroup()
        hostBusy.value = false
        pairingQr.value = ""
        sessionCode = ""
        sessionKey = SessionCrypto.keyFromString(payload.key)
        scannedReceiveCode.value = payload.code
        resetPairingState(payload.expiresAt)
        joinJob = viewModelScope.launch(vmHandler) {
            joinBusy.value = true
            try {
                val connected = wifiDirect.join(
                    WifiDirectTransport.JoinTarget(
                        payload.ssid, payload.passphrase, payload.hostMac, payload.hostIps, payload.port, payload.mode,
                    ),
                )
                if (!connected) {
                    incomingTransferMessage.value = wifiDirect.error.value ?: "Could not connect. Scan the current QR again."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                incomingTransferMessage.value = failure.message ?: "Could not connect. Scan again."
            } finally {
                joinBusy.value = false
            }
        }
        return null
    }

    fun expireReceiveSessionIfNeeded(now: Long = System.currentTimeMillis()) {
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        if (receiveExpiresAt.value > 0L && now >= receiveExpiresAt.value) {
            sessionCode = ""
            scannedReceiveCode.value = ""
            receiveExpiresAt.value = 0L
            pairingQr.value = ""
            hostJob?.cancel()
            chatSessionReady.value = false
        sessionWasAuthenticated.set(false)
            chatReadyEndpoints.value = emptySet()
            connectedPeerIds.value = emptySet()
            chatMessages.value = emptyList()
            secureWifiCipher.set(null)
            wifiDirect.removeGroup()
            localHotspot.stop()
            updateTransferServiceIfIdle()
        }
    }

    fun stopReceiveSession() {
        markTransfersInterrupted("Disconnected. Incomplete transfers are saved for retry.")
        hostJob?.cancel()
        joinJob?.cancel()
        hostBusy.value = false
        joinBusy.value = false
        pairingQr.value = ""
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        sessionCode = ""
        secureWifiCipher.set(null)
        scannedReceiveCode.value = ""
        wifiDirect.removeGroup()
        localHotspot.stop()
        receiveExpiresAt.value = 0L
        chatSessionReady.value = false
        sessionWasAuthenticated.set(false)
        chatReadyEndpoints.value = emptySet()
        connectedPeerIds.value = emptySet()
        chatMessages.value = emptyList()
        updateTransferServiceIfIdle()
    }

    fun confirmAge() = viewModelScope.launch { store.setAgeConfirmed() }
    fun theme(mode: String) = viewModelScope.launch { store.setTheme(mode) }
    fun accent(name: String) = viewModelScope.launch { store.setAccent(name) }
    fun haptics(on: Boolean) = viewModelScope.launch { store.setHaptics(on) }
    fun motion(on: Boolean) = viewModelScope.launch { store.setReduceMotion(on) }
    fun notif(on: Boolean) = viewModelScope.launch { store.setNotifications(on) }
    fun relayParticipation(on: Boolean) = viewModelScope.launch { store.setRelayParticipation(on) }
    /** A completed rewarded view grants one full day without ads. */
    fun rewardAdFreeProgress() = viewModelScope.launch {
        store.grantAdFree(System.currentTimeMillis() + 86_400_000L)
    }
    fun premiumDay() = viewModelScope.launch { store.grantPremium(System.currentTimeMillis() + 86_400_000L) }
    fun block(name: String) = viewModelScope.launch { store.block(name) }
    fun untrustDevice(identity: String) = viewModelScope.launch { store.untrustDevice(identity) }
    fun nickname(id: String, name: String) = viewModelScope.launch { store.setNickname(id, name) }
    fun clearHistory() = viewModelScope.launch { dao.clear() }
    fun moveToDeleted(item: TransferEntity) = viewModelScope.launch { dao.update(item.copy(status = "DELETED")) }
    fun restoreFromDeleted(item: TransferEntity) = viewModelScope.launch { dao.update(item.copy(status = "DONE")) }
    fun permanentlyDelete(item: TransferEntity) = viewModelScope.launch {
        if (item.direction.equals("RECEIVE", true) && !item.localPath.isNullOrBlank()) {
            val file = File(item.localPath)
            if (file.exists() && !isManagedReceivedFile(file)) {
                incomingTransferMessage.value = "This file is outside BQ Sqwad Share's received-file folders; its record was kept."
                return@launch
            }
            val deleted = withContext(Dispatchers.IO) { !file.exists() || file.delete() }
            if (!deleted) {
                incomingTransferMessage.value = "Could not delete ${item.displayName}. The transfer record was kept."
                return@launch
            }
        }
        dao.delete(item.id)
    }

    private fun isManagedReceivedFile(file: File): Boolean = runCatching {
        val allowedFolders = setOf("Photos", "Videos", "Music", "Documents", "Apps", "Clipboard", "Folders", "Files", "FromComputer")
        val roots = listOfNotNull(context.getExternalFilesDir(null), context.filesDir)
        val canonicalPath = file.canonicalPath
        roots.any { root ->
            val prefix = root.canonicalPath.trimEnd(File.separatorChar) + File.separator
            if (!canonicalPath.startsWith(prefix)) false
            else canonicalPath.removePrefix(prefix).substringBefore(File.separator) in allowedFolders
        } || PublicStorage.isPublicReceivedFile(file)
    }.getOrDefault(false)

    /**
     * Saves a verified received file where the user can find it on the phone
     * (Download, Pictures, Movies or Music › BQ Sqwad Share). Falls back to the
     * app's own folder only when Android does not allow shared storage.
     */
    private suspend fun saveReceivedFile(source: File, name: String, mime: String): File = withContext(Dispatchers.IO) {
        val kind = kindForMime(mime, name)
        val publicDir = PublicStorage.directoryFor(context, kind)
        if (publicDir != null) {
            val saved = runCatching { FileUtilities.copyToUniqueDestination(source, publicDir, name) }
                .onFailure { Log.w("ShareViewModel", "Shared-storage save failed; keeping the file in the app", it) }
                .getOrNull()
            if (saved != null) {
                PublicStorage.index(context, saved, mime)
                return@withContext saved
            }
        }
        val privateDir = File(context.getExternalFilesDir(null) ?: context.filesDir, folderFor(kind))
        val saved = FileUtilities.copyToUniqueDestination(source, privateDir, name)
        if (mime.startsWith("image/")) runCatching { publishReceivedPhotoToGallery(saved, mime) }
        saved
    }

    private fun savedMessage(file: File, mime: String): String {
        val where = if (PublicStorage.isPublicReceivedFile(file)) PublicStorage.displayLocation(kindForMime(mime, file.name))
            else "BQ Sqwad Share › Transfers"
        return "Received ${file.name} · saved to $where"
    }

    /** After an app arrives, ask the user whether to install it when it is not on this phone yet. */
    private suspend fun offerInstallIfNeeded(file: File) {
        val needs = withContext(Dispatchers.IO) { AppArchives.needsInstall(context, file) }
        if (needs) pendingInstall.value = file.absolutePath
    }

    fun storage(): Pair<Long, Long> = runCatching {
        val stat = StatFs(context.filesDir.absolutePath)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        free to total
    }.getOrDefault(0L to 0L)

    private suspend fun publishReceivedPhotoToGallery(file: File, mime: String) = withContext(Dispatchers.IO) {
        if (android.os.Build.VERSION.SDK_INT < 29 || !file.isFile || !mime.startsWith("image/")) return@withContext
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BQ Sqwad Share")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext
        try {
            val output = resolver.openOutputStream(uri) ?: error("Could not open gallery destination.")
            output.use { stream -> file.inputStream().use { input -> input.copyTo(stream) } }
            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
        } catch (failure: Exception) {
            resolver.delete(uri, null, null)
            throw failure
        }
    }

    suspend fun importBluetoothReceived(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "bluetooth-file"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) displayName = cursor.getString(index) ?: displayName
            }
        }
        val safeName = FileUtilities.safeFileName(displayName).take(120).ifBlank { "bluetooth-file" }
        val mime = resolver.getType(uri) ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(safeName.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        val staged = File(context.cacheDir, "bluetooth-import-${System.currentTimeMillis()}-${safeName}")
        try {
            resolver.openInputStream(uri)?.use { input -> staged.outputStream().use { output -> input.copyTo(output) } }
                ?: error("Android could not read the selected Bluetooth file.")
            val destination = saveReceivedFile(staged, safeName, mime)
            record(destination.name, mime, destination.length(), "RECEIVE", "Bluetooth", destination.absolutePath)
            incomingTransferMessage.value = savedMessage(destination, mime)
            offerInstallIfNeeded(destination)
            destination.name
        } finally {
            staged.delete()
        }
    }

    fun record(name: String, mime: String, bytes: Long, direction: String, peer: String, path: String?) {
        viewModelScope.launch {
            val kind = kindForMime(mime, name)
            val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, folderFor(kind))
            dir.mkdirs()
            dao.insert(
                TransferEntity(
                    direction = direction,
                    displayName = name,
                    mime = mime,
                    bytes = bytes,
                    bytesDone = bytes,
                    status = "DONE",
                    peerName = peer,
                    localPath = path ?: File(dir, name).absolutePath,
                    createdAt = System.currentTimeMillis(),
                    favorite = false,
                ),
            )
        }
    }

    fun toggleFavorite(item: TransferEntity) = viewModelScope.launch {
        dao.update(item.copy(favorite = !item.favorite))
    }

    fun installedApps(): List<Pair<String, String>> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.loadLabel(context.packageManager).toString() to it.activityInfo.packageName }
            .sortedBy { it.first.lowercase() }
    }

    private val webStagedFiles = mutableListOf<File>()
    private val webSessionGeneration = AtomicLong(0L)

    fun newComputerPin(): String = SessionCrypto.sixDigitCode()

    fun ownApkFiles(): List<File> = buildList {
        add(File(context.applicationInfo.sourceDir))
        context.applicationInfo.splitSourceDirs?.forEach { add(File(it)) }
    }.filter { it.isFile && it.canRead() }

    private fun createWebShareServer(files: List<File>, pin: String): WebShareServer {
        val inbox = File(context.getExternalFilesDir(null) ?: context.filesDir, "FromComputer")
        return WebShareServer(8787, pin, inbox, files) { uploaded ->
            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(uploaded.extension.lowercase())
                ?: "application/octet-stream"
            record(uploaded.name, mime, uploaded.length(), "RECEIVE", "Computer (local network)", uploaded.absolutePath)
        }
    }

    @Synchronized
    fun startWeb(files: List<File>, pin: String): String {
        stopWeb()
        require(files.any { it.isFile && it.canRead() }) { "Choose at least one readable file to share." }
        val server = createWebShareServer(files.filter { it.isFile && it.canRead() }, pin)
        server.start()
        web = server
        return server.lanAddress()
    }

    suspend fun startWebFromUris(
        uris: List<Uri>,
        pin: String,
        includeAppInstaller: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        stopWeb()
        val generation = webSessionGeneration.get()
        val staged = mutableListOf<File>()
        val shareDirectory = File(context.cacheDir, "web-share")
        try {
            check(shareDirectory.exists() || shareDirectory.mkdirs()) { "Could not prepare temporary sharing storage." }
            uris.distinct().forEach { uri ->
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "shared-file"
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    }
                }
                val safeName = FileUtilities.safeFileName(displayName).take(120).ifBlank { "shared-file" }
                val baseName = safeName.substringBeforeLast('.', safeName)
                val extension = if (safeName.contains('.')) ".${safeName.substringAfterLast('.')}" else ""
                var destination = File(shareDirectory, safeName)
                var duplicate = 1
                while (destination.exists()) {
                    destination = File(shareDirectory, "$baseName ($duplicate)$extension")
                    duplicate++
                }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to read selected file: $displayName")
                staged += destination
            }
            val shared = staged.toMutableList()
            if (includeAppInstaller) shared += ownApkFiles()
            val server = createWebShareServer(shared, pin)
            server.start()
            synchronized(this@ShareViewModel) {
                if (generation != webSessionGeneration.get()) {
                    server.stop()
                    throw CancellationException("Local sharing was stopped before it finished starting.")
                }
                webStagedFiles.addAll(staged)
                web = server
            }
            server.lanAddress()
        } catch (failure: Throwable) {
            staged.forEach { it.delete() }
            shareDirectory.delete()
            throw failure
        }
    }

    @Synchronized
    fun stopWeb() {
        webSessionGeneration.incrementAndGet()
        web?.stop()
        web = null
        webStagedFiles.forEach { it.delete() }
        webStagedFiles.clear()
        File(context.cacheDir, "web-share").deleteRecursively()
    }

    private suspend fun sendWifiDirectBytes(bytes: ByteArray) {
        val cipher = secureWifiCipher.get() ?: ensureWifiCipher() ?: throw IllegalStateException("Secure QR pairing is not ready.")
        try {
            wifiSendMutex.withLock { wifiDirect.sendMessage(cipher.encrypt(bytes)) }
        } catch (failure: Exception) {
            invalidateWifiSession("The Wi-Fi Direct connection was interrupted. Generate a new QR code and pair again.")
            throw failure
        }
    }

    private fun invalidateWifiSession(message: String) {
        if (sessionWasAuthenticated.getAndSet(false)) {
            markTransfersInterrupted(message)
        }
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        sessionCode = ""
        scannedReceiveCode.value = ""
        receiveExpiresAt.value = 0L
        pairingQr.value = ""
        sessionKey = SessionCrypto.newKey()
        helloReplySent.set(false)
        secureWifiCipher.set(null)
        chatSessionReady.value = false
        sessionWasAuthenticated.set(false)
        chatReadyEndpoints.value = emptySet()
        connectedPeerIds.value = emptySet()
        incomingTransferMessage.value = message
        wifiDirect.removeGroup()
        updateTransferServiceIfIdle()
    }

    private fun sendWifiDirectBytesAsync(bytes: ByteArray) {
        viewModelScope.launch { runCatching { sendWifiDirectBytes(bytes) } }
    }

    private fun ensureWifiCipher(): SecureSessionCipher? {
        val group = wifiDirect.groupInfo.value?.takeIf { it.groupFormed } ?: return null
        secureWifiCipher.get()?.let { return it }
        val created = SecureSessionCipher(sessionKey, group.isGroupOwner)
        if (secureWifiCipher.compareAndSet(null, created)) return created
        return secureWifiCipher.get()
    }

    private fun rejectUnpairedPeer(message: String) {
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        if (sessionWasAuthenticated.get()) {
            invalidateWifiSession("The authenticated peer changed. Generate a new QR code before connecting another device.")
            return
        }
        incomingTransferMessage.value = message
        chatSessionReady.value = false
        chatReadyEndpoints.value = emptySet()
        connectedPeerIds.value = emptySet()
        val group = wifiDirect.groupInfo.value?.takeIf { it.groupFormed }
        secureWifiCipher.set(group?.let { SecureSessionCipher(sessionKey, it.isGroupOwner) })
        wifiDirect.closeLink()
        if (group != null && !group.isGroupOwner) {
            viewModelScope.launch {
                wifiDirect.removeGroup()
                delay(500L)
                if (receiveExpiresAt.value > System.currentTimeMillis()) wifiDirect.discover()
            }
        }
    }

    private fun handleWifiDirectControl(bytes: ByteArray): Boolean {
        val text = bytes.toString(Charsets.UTF_8)
        val prefix = "BQWFD/HELLO:"
        if (!text.startsWith(prefix)) return false
        val parts = text.removePrefix(prefix).split(":")
        val expectedCode = if (scannedReceiveCode.value.isNotBlank()) scannedReceiveCode.value else sessionCode
        if (parts.size != 2 || parts[0] != expectedCode || parts[1] != verification) {
            incomingTransferMessage.value = "Secure pairing verification failed. Disconnect and scan the current QR code again."
            rejectUnpairedPeer("Secure pairing verification failed. Check that you selected the phone displaying this QR code.")
            return true
        }
        chatSessionReady.value = true
        sessionWasAuthenticated.set(true)
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        chatReadyEndpoints.value = setOf(wifiPeerId)
        connectedPeerIds.value = setOf(wifiPeerId)
        // The first HELLO may have crossed the socket before the peer was listening.
        // Reply once to make secure readiness converge on both devices without a ping-pong.
        if (helloReplySent.compareAndSet(false, true)) sendChatHello(wifiPeerId)
        return true
    }

    fun clearScannedChatSession() {
        pairingTimeoutJob?.cancel()
        pairingTimeoutJob = null
        sessionCode = ""
        secureWifiCipher.set(null)
        scannedReceiveCode.value = ""
        receiveExpiresAt.value = 0L
        pairingQr.value = ""
        sessionKey = SessionCrypto.newKey()
        chatSessionReady.value = false
        sessionWasAuthenticated.set(false)
        chatReadyEndpoints.value = emptySet()
        connectedPeerIds.value = emptySet()
        chatMessages.value = emptyList()
        wifiDirect.removeGroup()
    }

    fun queueFiles(uris: List<Uri>, autoSend: Boolean = false) {
        pendingUris.value = (pendingUris.value + uris).distinct()
        if (autoSend) autoSendPending.value = true
    }

    fun queueLocalFiles(files: List<File>, autoSend: Boolean = false) {
        pendingLocalFiles.value = (pendingLocalFiles.value + files.filter { it.isFile }).distinctBy { it.absolutePath }
        if (autoSend) autoSendPending.value = true
    }

    fun clearQueuedFiles() { pendingUris.value = emptyList(); pendingLocalFiles.value = emptyList(); autoSendPending.value = false }

    /** One selection shared by the media library, file browser and Home send dock. */
    fun replaceSelectedTransferItems(uris: List<Uri>, files: List<File>) {
        val uniqueUris = uris.distinct()
        val readableFiles = files.filter { it.isFile && it.canRead() }.distinctBy { it.absolutePath }
        selectedTransferUris.value = uniqueUris
        selectedTransferFiles.value = readableFiles
        selectedTransferBytes.value = readableFiles.sumOf { it.length().coerceAtLeast(0L) }
        viewModelScope.launch(Dispatchers.IO) {
            val uriBytes = uniqueUris.sumOf { uri ->
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index).coerceAtLeast(0L) else 0L
                        } else 0L
                    } ?: 0L
                }.getOrDefault(0L)
            }
            if (selectedTransferUris.value == uniqueUris && selectedTransferFiles.value == readableFiles) {
                selectedTransferBytes.value = uriBytes + readableFiles.sumOf { it.length().coerceAtLeast(0L) }
            }
        }
    }

    fun addSelectedTransferItems(uris: List<Uri>, files: List<File>) {
        val mergedUris = (selectedTransferUris.value + uris).distinct()
        val mergedFiles = (selectedTransferFiles.value + files.filter { it.isFile && it.canRead() })
            .distinctBy { it.absolutePath }
        replaceSelectedTransferItems(mergedUris, mergedFiles)
    }

    fun clearSelectedTransferItems() {
        selectedTransferUris.value = emptyList()
        selectedTransferFiles.value = emptyList()
        selectedTransferBytes.value = 0L
    }

    fun sendSelectedTransferItems(autoSend: Boolean = true) {
        val uris = selectedTransferUris.value
        val files = selectedTransferFiles.value
        if (uris.isEmpty() && files.isEmpty()) return
        queueFiles(uris, autoSend)
        queueLocalFiles(files, autoSend)
        clearSelectedTransferItems()
    }

    /** Stages picked content URIs in persistent app-private storage for resumable Wi-Fi Direct streaming. */
    fun sendQueuedFiles(endpointId: String): Job = viewModelScope.launch {
        if (!sendingQueuedFiles.compareAndSet(false, true)) return@launch
        try {
        if (endpointId !in connectedPeerIds.value || !chatSessionReady.value || !wifiDirect.linkReady.value) {
            autoSendPending.value = false
            incomingTransferMessage.value = "The secure connection is not ready. Reconnect before sending."
            return@launch
        }
        autoSendPending.value = false
        val queued = pendingUris.value.distinct()
        val localFiles = pendingLocalFiles.value.filter { it.isFile && it.canRead() }.distinctBy { it.absolutePath }
        if (queued.isEmpty() && localFiles.isEmpty()) return@launch
        val staging = withContext(Dispatchers.IO) {
            val prepared = mutableListOf<Pair<Uri, OutgoingShareFile>>()
            val failed = mutableListOf<Uri>()
            queued.forEach { uri ->
                val result = runCatching {
                    val resolver = context.contentResolver
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "shared-file"
                    var size = 0L
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                        }
                    }
                    val mime = resolver.getType(uri) ?: "application/octet-stream"
                    val outgoingDirectory = File(context.filesDir, "outgoing").apply { mkdirs() }
                    val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val uniqueName = "outgoing-${System.currentTimeMillis()}-${java.util.UUID.randomUUID()}-$safeName"
                    val target = File(outgoingDirectory, uniqueName)
                    val partial = File(outgoingDirectory, "$uniqueName.part")
                    try {
                        resolver.openInputStream(uri)?.buffered(256 * 1024)?.use { input ->
                            partial.outputStream().buffered(256 * 1024).use { output -> input.copyTo(output, 256 * 1024) }
                        } ?: error("Unable to read selected file")
                        if (!partial.renameTo(target)) error("Could not finalize the staged file.")
                    } catch (failure: Exception) {
                        partial.delete()
                        target.delete()
                        throw failure
                    }
                    OutgoingShareFile(target, mime, size.takeIf { it > 0L } ?: target.length(), name)
                }
                result.onSuccess { prepared += uri to it }.onFailure { failed += uri }
            }
            Triple(prepared, failed, localFiles.map { file ->
                val isAppBundle = file.extension.equals("apks", ignoreCase = true)
                val packageName = if (isAppBundle) file.name.removePrefix("outgoing-").removeSuffix(".apks") else ""
                val appLabel = if (isAppBundle) runCatching {
                    val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
                    context.packageManager.getApplicationLabel(appInfo).toString()
                }.getOrNull() else null
                val displayName = if (isAppBundle) "${appLabel ?: packageName}.apks" else file.name
                val mime = if (isAppBundle) "application/vnd.android.package-archive"
                    else MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
                OutgoingShareFile(file, mime, file.length(), displayName)
            })
        }
        val linkStillReady = endpointId in connectedPeerIds.value &&
            chatSessionReady.value && wifiDirect.linkReady.value
        if (!linkStillReady) {
            withContext(Dispatchers.IO) { staging.first.forEach { it.second.file.delete() } }
            pendingUris.value = (pendingUris.value + queued).distinct()
            pendingLocalFiles.value = (pendingLocalFiles.value + localFiles).distinctBy { it.absolutePath }
            autoSendPending.value = false
            incomingTransferMessage.value = "The connection ended before sending began. Your selected files are still queued; reconnect and send again."
            return@launch
        }
        val outgoing = staging.first.map { it.second } + staging.third
        // Remove only the snapshot we staged; items added while staging remain queued.
        pendingUris.value = (pendingUris.value - queued.toSet()) + staging.second
        val stagedLocalPaths = localFiles.map { it.absolutePath }.toSet()
        pendingLocalFiles.value = pendingLocalFiles.value.filterNot { it.absolutePath in stagedLocalPaths }
        if (staging.second.isNotEmpty()) {
            incomingTransferMessage.value = "${staging.second.size} selected file(s) could not be read. The remaining files will continue."
        }
        if (outgoing.isEmpty()) return@launch
        if (transferServiceActive.compareAndSet(false, true)) {
            transferHadSuccess.set(false)
        }
        runCatching {
            TransferService.update(context, "Transfer started — preparing files", 0L, outgoing.sumOf { it.bytes }, complete = false, keepAwake = true)
        }
        outgoing.forEach { (file, mime, bytes, displayName) ->
            val row = TransferEntity(
                direction = "SEND",
                displayName = displayName,
                mime = mime,
                bytes = bytes,
                bytesDone = 0L,
                status = "QUEUED",
                peerName = endpointId,
                localPath = file.absolutePath,
                createdAt = System.currentTimeMillis(),
                favorite = false,
            )
            val rowId = dao.insert(row)
            pendingOutgoingQueue.add(row.copy(id = rowId))
        }
        pumpOutgoingQueue()
        // Retry only items newly queued while this batch was staging. Failed source
        // URIs stay visible for a manual retry instead of creating an endless retry loop.
        val failedUris = staging.second.toSet()
        autoSendPending.value =
            pendingUris.value.any { it !in failedUris } ||
            pendingLocalFiles.value.any { it.isFile && it.canRead() }
        } finally {
            sendingQueuedFiles.set(false)
            val retryPeer: String? = if (autoSendPending.value) connectedPeerIds.value.firstOrNull() else null
            if (retryPeer != null) {
                sendQueuedFiles(retryPeer)
            }
        }
    }

    fun sendQueuedFilesToAll() = viewModelScope.launch {
        val endpoints = connectedPeerIds.value.toList()
        if (endpoints.isEmpty()) return@launch
        val uris = pendingUris.value
        val files = pendingLocalFiles.value
        if (uris.isEmpty() && files.isEmpty()) return@launch
        autoSendPending.value = false
        endpoints.forEach { endpointId ->
            pendingUris.value = uris
            pendingLocalFiles.value = files
            sendQueuedFiles(endpointId).join()
        }
        pendingUris.value = emptyList()
        pendingLocalFiles.value = emptyList()
        autoSendPending.value = false
    }

    /** Sends the same selected files only to the explicitly chosen live recipients. */
    fun sendQueuedFilesToRecipients(endpointIds: List<String>) = viewModelScope.launch {
        val endpoints = endpointIds.distinct().filter { it in connectedPeerIds.value }
        if (endpoints.isEmpty()) return@launch
        val uris = pendingUris.value
        val files = pendingLocalFiles.value
        if (uris.isEmpty() && files.isEmpty()) return@launch
        autoSendPending.value = false
        endpoints.forEach { endpointId ->
            pendingUris.value = uris
            pendingLocalFiles.value = files
            sendQueuedFiles(endpointId).join()
        }
        pendingUris.value = emptyList()
        pendingLocalFiles.value = emptyList()
        autoSendPending.value = false
    }

    /**
     * Keeps a small number of Nearby file payloads active at once. This allows
     * multi-select batches to progress concurrently without flooding the
     * connection with hundreds of simultaneous payloads.
     */
    private fun pumpOutgoingQueue() {
        if (!pumpingQueue.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                while (activeResumableTransfers.size < maxConcurrentTransfers) {
                    val connectedNow = if (chatSessionReady.value && wifiDirect.linkReady.value) {
                        connectedPeerIds.value
                    } else emptySet()
                    val next = pendingOutgoingQueue.firstOrNull { it.peerName in connectedNow } ?: break
                    if (!pendingOutgoingQueue.remove(next)) continue
                    val source = next.localPath?.let(::File)
                    if (source == null || !source.isFile || !source.canRead()) {
                        dao.update(next.copy(status = "FAILED_SOURCE_MISSING"))
                        continue
                    }
                    val job = viewModelScope.launch(start = CoroutineStart.LAZY) { sendResumableFile(next, source) }
                    activeResumableTransfers[next.id] = job
                    job.invokeOnCompletion {
                        activeResumableTransfers.remove(next.id, job)
                        pumpOutgoingQueue()
                        updateTransferServiceIfIdle()
                    }
                    job.start()
                }
            } finally {
                pumpingQueue.set(false)
                if (activeResumableTransfers.size < maxConcurrentTransfers &&
                    pendingOutgoingQueue.any { it.peerName in connectedPeerIds.value }
                ) pumpOutgoingQueue()
            }
        }
    }

    /**
     * Stop reporting work as active when the peer link disappears. Preserve resumable
     * partial files and transfer rows so the user can reconnect and retry safely.
     */
    private fun markTransfersInterrupted(message: String) {
        incomingTransferMessage.value = message
        val jobs = activeResumableTransfers.entries.toList()
        activeResumableTransfers.clear()
        pendingOutgoingQueue.clear()
        incomingTransferMimes.clear()
        incomingTransferCount.value = 0
        transferHadSuccess.set(false)
        viewModelScope.launch {
            jobs.forEach { (_, job) -> job.cancel() }
            jobs.forEach { (_, job) -> job.join() }
            val rows = dao.observeAll().first()
            rows.forEach { item ->
                when {
                    item.direction.equals("SEND", true) && item.status in setOf("SENDING", "QUEUED") ->
                        dao.update(item.copy(status = "WAITING_FOR_DEVICE"))
                    item.direction.equals("RECEIVE", true) && item.status == "RECEIVING" ->
                        dao.update(item.copy(status = "PAUSED"))
                }
            }
            updateTransferServiceIfIdle()
        }
    }

    private fun updateTransferServiceIfIdle() {
        val noTransferWork = activeResumableTransfers.isEmpty() &&
            pendingOutgoingQueue.isEmpty() &&
            incomingTransferMimes.isEmpty()
        if (noTransferWork && transferServiceActive.compareAndSet(true, false)) {
            val succeeded = transferHadSuccess.getAndSet(false)
            runCatching {
                TransferService.update(
                    context,
                    if (succeeded) "Your files are ready. Tap to open Transfers."
                    else "A transfer didn't finish. Open Transfers to resume or retry it.",
                    0L,
                    0L,
                    complete = true,
                    showCompletionNotification = settingsState.value.notifications,
                    success = succeeded,
                )
            }
        }
    }

    private suspend fun sendResumableFile(row: TransferEntity, source: File) {
        val endpointId = row.peerName
        var acknowledgedBytes = row.bytesDone
        try {
            val digest = withContext(Dispatchers.IO) {
                FileUtilities.sha256(source).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            }
            val senderId = store.stableDeviceId().replace("-", "").take(32)
            val transferId = "bq" + senderId + "_" + row.id
            val offer = TransferProtocol.ResumableOffer(transferId, row.displayName, row.mime, source.length(), digest)
            dao.update(row.copy(status = "SENDING", bytesDone = row.bytesDone.coerceAtMost(source.length())))
            runCatching {
                TransferService.update(
                    context,
                    "Sending ${row.displayName}",
                    acknowledgedBytes,
                    source.length(),
                    complete = false,
                    keepAwake = true,
                )
            }
            val accepted = sendAndAwait(
                endpointId,
                TransferProtocol.frame(TransferProtocol.TYPE_OFFER, TransferProtocol.resumableOfferBody(offer)),
                TransferProtocol.TYPE_ACCEPT,
                transferId,
            )
            var offset = TransferProtocol.parseTransferOffset(accepted.body).nextOffset
            require(offset in 0..source.length()) { "Receiver returned an invalid resume offset." }
            acknowledgedBytes = offset
            dao.update(row.copy(status = "SENDING", bytesDone = offset))
            var lastPersistedOffset = offset
            RandomAccessFile(source, "r").use { input ->
                while (offset < source.length()) {
                    if (endpointId !in connectedPeerIds.value || !chatSessionReady.value || !wifiDirect.linkReady.value) {
                        throw IllegalStateException("Device disconnected.")
                    }
                    // Keep several chunks in flight over the ordered TCP socket. The receiver
                    // still ACKs every chunk, so this remains wire-compatible with older builds;
                    // we wait only for the final offset in each 2 MiB window.
                    val frames = ArrayList<ByteArray>()
                    var windowEnd = offset
                    var windowBytes = 0L
                    while (windowEnd < source.length() && windowBytes < TRANSFER_ACK_WINDOW_BYTES) {
                        val count = minOf(WIFI_DIRECT_CHUNK_SIZE.toLong(), source.length() - windowEnd).toInt()
                        val chunk = ByteArray(count)
                        input.seek(windowEnd)
                        input.readFully(chunk)
                        frames += TransferProtocol.frame(
                            TransferProtocol.TYPE_CHUNK,
                            TransferProtocol.resumableChunkBody(transferId, windowEnd, chunk),
                        )
                        windowEnd += count
                        windowBytes += count
                    }
                    val ack = sendBatchAndAwait(endpointId, frames, transferId, windowEnd)
                    val nextOffset = TransferProtocol.parseTransferOffset(ack.body).nextOffset
                    require(nextOffset == windowEnd) { "Receiver acknowledged an unexpected byte offset." }
                    offset = nextOffset
                    acknowledgedBytes = offset
                    if (offset - lastPersistedOffset >= PROGRESS_PERSIST_INTERVAL_BYTES || offset == source.length()) {
                        dao.update(row.copy(status = "SENDING", bytesDone = offset))
                        runCatching {
                            TransferService.update(
                                context,
                                "Sending " + row.displayName,
                                offset,
                                source.length(),
                                complete = false,
                                keepAwake = true,
                            )
                        }
                        lastPersistedOffset = offset
                    }
                }
            }
            val finalAck = sendAndAwait(
                endpointId,
                TransferProtocol.frame(TransferProtocol.TYPE_COMPLETE, TransferProtocol.transferIdBody(transferId)),
                TransferProtocol.TYPE_ACK,
                transferId,
                source.length(),
            )
            require(TransferProtocol.parseTransferOffset(finalAck.body).nextOffset == source.length()) {
                "Receiver did not confirm the complete file."
            }
            dao.update(row.copy(status = "DONE", bytesDone = source.length()))
            transferHadSuccess.set(true)
            if (source.name.startsWith("outgoing-")) withContext(Dispatchers.IO) { source.delete() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: TransferPausedException) {
            dao.update(row.copy(status = "PAUSED", bytesDone = acknowledgedBytes))
        } catch (rejected: TransferRejectedException) {
            dao.update(row.copy(status = "FAILED", bytesDone = acknowledgedBytes))
            incomingTransferMessage.value = rejected.message ?: "The receiving device could not accept this file."
        } catch (_: Exception) {
            dao.update(row.copy(status = "WAITING_FOR_DEVICE", bytesDone = acknowledgedBytes))
            incomingTransferMessage.value = "Transfer paused. Reconnect to resume from the last verified checkpoint."
        }
    }

    private suspend fun sendAndAwait(
        endpointId: String,
        bytes: ByteArray,
        expectedType: Byte,
        transferId: String,
        expectedOffset: Long? = null,
    ): TransferProtocol.ParsedFrame = sendBatchAndAwait(
        endpointId, listOf(bytes), transferId, expectedOffset, expectedType,
    )

    /** Sends an ordered window before waiting for its final acknowledgement. */
    private suspend fun sendBatchAndAwait(
        endpointId: String,
        frames: List<ByteArray>,
        transferId: String,
        expectedOffset: Long?,
        expectedType: Byte = TransferProtocol.TYPE_ACK,
    ): TransferProtocol.ParsedFrame = coroutineScope {
        require(frames.isNotEmpty()) { "A transfer window must contain at least one frame." }
        val waiter = async(start = CoroutineStart.UNDISPATCHED) {
            awaitTransferControl(endpointId, expectedType, transferId, expectedOffset)
        }
        frames.forEach { frame -> sendWifiDirectBytes(frame) }
        waiter.await()
    }

    private suspend fun awaitTransferControl(
        endpointId: String,
        expectedType: Byte,
        transferId: String,
        expectedOffset: Long? = null,
    ): TransferProtocol.ParsedFrame = withTimeout(45_000L) {
        val bytes = wifiIncomingFrames.first { incoming ->
            val parsed = runCatching { TransferProtocol.parse(incoming) }.getOrNull() ?: return@first false
            if (parsed.type == TransferProtocol.TYPE_CANCEL) {
                val cancelledId = runCatching { TransferProtocol.parseTransferId(parsed.body) }.getOrNull()
                if (cancelledId == transferId) {
                    throw TransferRejectedException("The receiving device rejected this file or does not have enough free storage.")
                }
                return@first false
            }
            if (parsed.type == TransferProtocol.TYPE_PAUSE) {
                val pausedId = runCatching { TransferProtocol.parseTransferId(parsed.body) }.getOrNull()
                if (pausedId == transferId) throw TransferPausedException()
                return@first false
            }
            if (parsed.type != expectedType) return@first false
            val receivedId = runCatching {
                if (expectedType == TransferProtocol.TYPE_ACCEPT || expectedType == TransferProtocol.TYPE_ACK) {
                    TransferProtocol.parseTransferOffset(parsed.body).transferId
                } else {
                    TransferProtocol.parseTransferId(parsed.body)
                }
            }.getOrNull()
            val receivedOffset = if (expectedType == TransferProtocol.TYPE_ACCEPT || expectedType == TransferProtocol.TYPE_ACK) {
                runCatching { TransferProtocol.parseTransferOffset(parsed.body).nextOffset }.getOrNull()
            } else null
            receivedId == transferId && (expectedOffset == null || receivedOffset == expectedOffset)
        }
        TransferProtocol.parse(bytes)
    }

    private suspend fun handleResumableFrame(endpointId: String, bytes: ByteArray): Boolean {
        val frame = runCatching { TransferProtocol.parse(bytes) }.getOrNull() ?: return false
        return try {
            when (frame.type) {
                TransferProtocol.TYPE_OFFER -> {
                    val offer = TransferProtocol.parseResumableOffer(frame.body)
                    val destinationRoot = context.getExternalFilesDir(null) ?: context.filesDir
                    val internalAvailable = StatFs(context.filesDir.absolutePath).availableBytes
                    val destinationAvailable = StatFs(destinationRoot.absolutePath).availableBytes
                    if (offer.totalBytes > internalAvailable - MIN_RECEIVE_FREE_BYTES ||
                        offer.totalBytes > destinationAvailable - MIN_RECEIVE_FREE_BYTES
                    ) {
                        incomingTransferMessage.value = "Not enough free storage to receive ${offer.displayName}. Free space and try again."
                        sendWifiDirectBytesAsync(TransferProtocol.frame(
                            TransferProtocol.TYPE_CANCEL,
                            TransferProtocol.transferIdBody(offer.transferId),
                        ))
                        return true
                    }
                    incomingTransferMimes[offer.transferId] = offer.mime
                    incomingTransferCount.value = incomingTransferMimes.size
                    if (transferServiceActive.compareAndSet(false, true)) {
                        transferHadSuccess.set(false)
                    }
                    runCatching {
                        TransferService.update(context, "Receiving ${offer.displayName}", 0L, offer.totalBytes, complete = false, keepAwake = true)
                    }
                    val offset = try {
                        withContext(Dispatchers.IO) {
                            resumableReceiver.begin(ResumableFileReceiver.Offer(
                                transferId = offer.transferId,
                                displayName = offer.displayName,
                                totalBytes = offer.totalBytes,
                                sha256 = offer.sha256,
                            ))
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        incomingTransferMimes.remove(offer.transferId)
                        incomingTransferCount.value = incomingTransferMimes.size
                        incomingTransferMessage.value = failure.message?.take(120) ?: "Could not prepare the receive file."
                        sendWifiDirectBytesAsync(TransferProtocol.frame(
                            TransferProtocol.TYPE_CANCEL,
                            TransferProtocol.transferIdBody(offer.transferId),
                        ))
                        return true
                    }
                    val incomingRowId = incomingTransferRows[offer.transferId] ?: dao.insert(
                        TransferEntity(
                            direction = "RECEIVE",
                            displayName = offer.displayName,
                            mime = offer.mime,
                            bytes = offer.totalBytes,
                            bytesDone = offset,
                            status = "RECEIVING",
                            peerName = endpointId,
                            localPath = null,
                            createdAt = System.currentTimeMillis(),
                            favorite = false,
                        ),
                    ).also { incomingTransferRows[offer.transferId] = it }
                    dao.findById(incomingRowId)?.let { dao.update(it.copy(bytesDone = offset, status = "RECEIVING")) }
                    sendWifiDirectBytesAsync(TransferProtocol.frame(
                        TransferProtocol.TYPE_ACCEPT,
                        TransferProtocol.transferOffsetBody(offer.transferId, offset),
                    ))
                    true
                }
                TransferProtocol.TYPE_CHUNK -> {
                    val chunk = TransferProtocol.parseResumableChunk(frame.body)
                    val nextOffset = withContext(Dispatchers.IO) {
                        resumableReceiver.appendChunk(chunk.transferId, chunk.offset, chunk.data, chunk.sha256)
                    }
                    incomingTransferRows[chunk.transferId]?.let { rowId ->
                        dao.findById(rowId)?.let { row ->
                            dao.update(row.copy(bytesDone = nextOffset, status = "RECEIVING"))
                            runCatching {
                                TransferService.update(
                                    context,
                                    "Receiving ${row.displayName}",
                                    nextOffset,
                                    row.bytes,
                                    complete = false,
                                    keepAwake = true,
                                )
                            }
                        }
                    }
                    sendWifiDirectBytesAsync(TransferProtocol.frame(
                        TransferProtocol.TYPE_ACK,
                        TransferProtocol.transferOffsetBody(chunk.transferId, nextOffset),
                    ))
                    true
                }
                TransferProtocol.TYPE_COMPLETE -> {
                    val transferId = TransferProtocol.parseTransferId(frame.body)
                    val completed = withContext(Dispatchers.IO) { resumableReceiver.complete(transferId) }
                    try {
                        val name = FileUtilities.safeFileName(completed.name)
                        val mime = incomingTransferMimes[transferId]
                            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(completed.extension.lowercase())
                            ?: "application/octet-stream"
                        val destination = saveReceivedFile(completed, name, mime)
                        val incomingRowId = incomingTransferRows.remove(transferId)
                        if (incomingRowId != null) {
                            dao.findById(incomingRowId)?.let {
                                dao.update(it.copy(
                                    displayName = destination.name,
                                    mime = mime,
                                    bytes = destination.length(),
                                    bytesDone = destination.length(),
                                    status = "DONE",
                                    localPath = destination.absolutePath,
                                ))
                            } ?: record(destination.name, mime, destination.length(), "RECEIVE", endpointId, destination.absolutePath)
                        } else {
                            record(destination.name, mime, destination.length(), "RECEIVE", endpointId, destination.absolutePath)
                        }
                        transferHadSuccess.set(true)
                        incomingTransferMessage.value = savedMessage(destination, mime)
                        offerInstallIfNeeded(destination)
                        sendWifiDirectBytesAsync(TransferProtocol.frame(
                            TransferProtocol.TYPE_ACK,
                            TransferProtocol.transferOffsetBody(transferId, completed.length()),
                        ))
                        incomingTransferMimes.remove(transferId)
                        incomingTransferCount.value = incomingTransferMimes.size
                        updateTransferServiceIfIdle()
                    } finally {
                        withContext(Dispatchers.IO) { completed.delete() }
                    }
                    true
                }
                TransferProtocol.TYPE_CANCEL -> {
                    val transferId = TransferProtocol.parseTransferId(frame.body)
                    withContext(Dispatchers.IO) { resumableReceiver.discard(transferId) }
                    incomingTransferMimes.remove(transferId)
                    incomingTransferRows.remove(transferId)?.let { rowId ->
                        dao.findById(rowId)?.let { dao.update(it.copy(status = "REJECTED")) }
                    }
                    incomingTransferCount.value = incomingTransferMimes.size
                    updateTransferServiceIfIdle()
                    true
                }
                else -> false
            }
        } catch (failure: Exception) {
            if (frame.type == TransferProtocol.TYPE_COMPLETE) {
                val failedId = runCatching { TransferProtocol.parseTransferId(frame.body) }.getOrNull()
                if (failedId != null) {
                    incomingTransferMimes.remove(failedId)
                    incomingTransferRows.remove(failedId)?.let { rowId ->
                        dao.findById(rowId)?.let { dao.update(it.copy(status = "FAILED")) }
                    }
                    incomingTransferCount.value = incomingTransferMimes.size
                }
                updateTransferServiceIfIdle()
            }
            incomingTransferMessage.value = failure.message?.take(120) ?: "Could not process resumable transfer."
            true
        }
    }

    fun pauseTransfer(item: TransferEntity) = viewModelScope.launch {
        if (!item.direction.equals("SEND", true)) return@launch
        val transferId = "bq" + store.stableDeviceId().replace("-", "").take(32) + "_" + item.id
        sendWifiDirectBytesAsync(TransferProtocol.frame(
            TransferProtocol.TYPE_PAUSE,
            TransferProtocol.transferIdBody(transferId),
        ))
        activeResumableTransfers.remove(item.id)?.cancel()
        pendingOutgoingQueue.removeIf { it.id == item.id }
        dao.update(item.copy(status = "PAUSED"))
        pumpOutgoingQueue()
        updateTransferServiceIfIdle()
    }

    fun pauseIncomingTransfer(item: TransferEntity) = viewModelScope.launch {
        if (!item.direction.equals("RECEIVE", true) || item.status != "RECEIVING") return@launch
        val transferId = incomingTransferRows.entries.firstOrNull { it.value == item.id }?.key ?: return@launch
        sendWifiDirectBytesAsync(TransferProtocol.frame(
            TransferProtocol.TYPE_PAUSE,
            TransferProtocol.transferIdBody(transferId),
        ))
        incomingTransferMimes.remove(transferId)
        incomingTransferCount.value = incomingTransferMimes.size
        dao.update(item.copy(status = "PAUSED"))
        updateTransferServiceIfIdle()
    }

    fun resumeIncomingTransfer(item: TransferEntity) = viewModelScope.launch {
        if (!item.direction.equals("RECEIVE", true) || item.status != "PAUSED") return@launch
        val transferId = incomingTransferRows.entries.firstOrNull { it.value == item.id }?.key ?: return@launch
        sendWifiDirectBytesAsync(TransferProtocol.frame(
            TransferProtocol.TYPE_RESUME_REQUEST,
            TransferProtocol.transferIdBody(transferId),
        ))
        dao.update(item.copy(status = "RECEIVING"))
    }

    private fun handleTransferQueueControl(bytes: ByteArray): Boolean {
        val frame = runCatching { TransferProtocol.parse(bytes) }.getOrNull() ?: return false
        return when (frame.type) {
            TransferProtocol.TYPE_PAUSE -> {
                val transferId = runCatching { TransferProtocol.parseTransferId(frame.body) }.getOrNull()
                    ?: return false
                val rowId = incomingTransferRows[transferId] ?: return false
                viewModelScope.launch {
                    dao.findById(rowId)?.let { dao.update(it.copy(status = "PAUSED")) }
                }
                true
            }
            TransferProtocol.TYPE_RESUME_REQUEST -> {
                val transferId = runCatching { TransferProtocol.parseTransferId(frame.body) }.getOrNull()
                    ?: return false
                val rowId = transferId.substringAfterLast('_').toLongOrNull() ?: return false
                viewModelScope.launch {
                    val row = dao.findById(rowId)
                    if (row != null && row.direction.equals("SEND", true) && row.status == "PAUSED") {
                        retryTransfer(row)
                    }
                }
                true
            }
            else -> false
        }
    }

    fun rejectIncomingTransfer(item: TransferEntity) = viewModelScope.launch {
        if (!item.direction.equals("RECEIVE", true) || item.status != "RECEIVING") return@launch
        val transferId = incomingTransferRows.entries.firstOrNull { it.value == item.id }?.key
        if (transferId != null) {
            sendWifiDirectBytesAsync(TransferProtocol.frame(
                TransferProtocol.TYPE_CANCEL,
                TransferProtocol.transferIdBody(transferId),
            ))
            withContext(Dispatchers.IO) { resumableReceiver.discard(transferId) }
            incomingTransferRows.remove(transferId)
            incomingTransferMimes.remove(transferId)
            dao.update(item.copy(status = "REJECTED"))
            incomingTransferCount.value = incomingTransferMimes.size
            updateTransferServiceIfIdle()
        }
    }

    fun cancelTransfer(item: TransferEntity) = viewModelScope.launch {
        val active = activeResumableTransfers.remove(item.id)
        val wasQueued = pendingOutgoingQueue.removeIf { it.id == item.id }
        if (active != null || wasQueued || item.status in setOf("SENDING", "QUEUED", "WAITING_FOR_DEVICE", "PAUSED")) {
            if (item.peerName in connectedPeerIds.value) {
                val senderId = store.stableDeviceId().replace("-", "").take(32)
                val transferId = "bq" + senderId + "_" + item.id
                sendWifiDirectBytesAsync(TransferProtocol.frame(
                    TransferProtocol.TYPE_CANCEL,
                    TransferProtocol.transferIdBody(transferId),
                ))
            }
            active?.cancel()
            active?.join()
            transferHadSuccess.set(false)
            dao.update(item.copy(status = "CANCELLED"))
            item.localPath?.let { path ->
                val file = File(path)
                if (file.name.startsWith("outgoing-")) withContext(Dispatchers.IO) { file.delete() }
            }
        }
        pumpOutgoingQueue()
        updateTransferServiceIfIdle()
    }

    fun retryTransfer(item: TransferEntity) = retryTransfer(item, item.peerName)

    fun retryTransfer(item: TransferEntity, endpointId: String) = viewModelScope.launch {
        if (!item.direction.equals("SEND", ignoreCase = true)) return@launch
        if (endpointId !in connectedPeerIds.value || !chatSessionReady.value || !wifiDirect.linkReady.value) {
            dao.update(item.copy(status = "WAITING_FOR_DEVICE"))
            return@launch
        }
        val source = item.localPath?.let(::File)
        if (source == null || !source.isFile || !source.canRead()) {
            dao.update(item.copy(status = "FAILED_SOURCE_MISSING", bytesDone = 0L))
            return@launch
        }
        val alreadyQueued = pendingOutgoingQueue.any { it.id == item.id }
        val alreadyActive = activeResumableTransfers.containsKey(item.id)
        if (alreadyQueued || alreadyActive) return@launch
        val retryRow = item.copy(
            peerName = endpointId,
            status = "QUEUED",
            createdAt = System.currentTimeMillis(),
        )
        dao.update(retryRow)
        pendingOutgoingQueue.add(retryRow)
        pumpOutgoingQueue()
    }

    private fun sendChatHello(endpointId: String) {
        if (endpointId != wifiPeerId || !wifiDirect.linkReady.value || ensureWifiCipher() == null) return
        val code = if (scannedReceiveCode.value.isNotBlank()) scannedReceiveCode.value else sessionCode
        sendWifiDirectBytesAsync(("BQWFD/HELLO:" + code + ":" + verification).toByteArray(Charsets.UTF_8))
    }

    private fun handleChatPayload(endpointId: String, bytes: ByteArray): Boolean {
        if (bytes.size <= chatMagic.size ||
            !bytes.copyOfRange(0, chatMagic.size).contentEquals(chatMagic)
        ) return false
        val plaintext = bytes.copyOfRange(chatMagic.size, bytes.size)
        val message = plaintext.toString(Charsets.UTF_8)
        when {
            message.startsWith(CHAT_MESSAGE_PREFIX) && endpointId in chatReadyEndpoints.value -> {
                val text = message.removePrefix(CHAT_MESSAGE_PREFIX)
                if (text.isNotBlank() && text.toByteArray(Charsets.UTF_8).size <= MAX_CHAT_MESSAGE_BYTES) {
                    appendChatMessage(endpointId, text, outgoing = false)
                }
            }
        }
        return true
    }

    private fun appendChatMessage(peer: String, text: String, outgoing: Boolean) {
        val item = ChatMessage(
            id = System.nanoTime(),
            peer = peer,
            text = text,
            outgoing = outgoing,
            createdAt = System.currentTimeMillis(),
        )
        chatMessages.value = (chatMessages.value + item).takeLast(MAX_CHAT_HISTORY)
    }

    fun sendTextToConnected(text: String): Boolean {
        val safeText = text.trim()
        val encoded = safeText.toByteArray(Charsets.UTF_8)
        if (safeText.isBlank() || encoded.size > MAX_CHAT_MESSAGE_BYTES || !chatSessionReady.value || !wifiDirect.linkReady.value) return false
        val recipients = connectedPeerIds.value.intersect(chatReadyEndpoints.value)
        if (recipients.isEmpty()) return false
        val envelope = chatMagic + (CHAT_MESSAGE_PREFIX + safeText).toByteArray(Charsets.UTF_8)
        recipients.forEach { sendWifiDirectBytesAsync(envelope) }
        appendChatMessage("You", safeText, outgoing = true)
        return true
    }

    companion object {
        private const val CHAT_MESSAGE_PREFIX = "BQCHAT/MSG:"
        private const val MAX_CHAT_MESSAGE_BYTES = 4096
        private const val MAX_CHAT_HISTORY = 100
        private const val MIN_RECEIVE_FREE_BYTES = 128L * 1024L * 1024L
        private const val PROGRESS_PERSIST_INTERVAL_BYTES = 1024L * 1024L
        private const val TRANSFER_ACK_WINDOW_BYTES = 2L * 1024L * 1024L
        private const val WIFI_DIRECT_CHUNK_SIZE = 900 * 1024
    }


    override fun onCleared() {
        stopWeb()
        super.onCleared()
    }
}
