package com.bqsqwad.share.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import com.bqsqwad.share.common.LinkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.SecureRandom
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Native Android Wi-Fi Direct discovery, group negotiation and TCP data channel.
 *
 * The data channel is deliberately transport-only: callers must authenticate
 * the peer and encrypt application frames before sending sensitive content.
 */
@Singleton
class WifiDirectTransport @Inject constructor(
    @ApplicationContext private val context: Context,
) : Closeable {
    data class Peer(val address: String, val name: String, val status: Int)

    enum class ConnectionStage { IDLE, DISCOVERING, CONNECTING, GROUP_CONNECTED, DATA_CHANNEL_READY }

    data class Link(
        val socket: Socket,
        val input: DataInputStream,
        val output: DataOutputStream,
    ) : Closeable {
        override fun close() { runCatching { socket.close() } }
    }

    private val manager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val channel = manager?.initialize(context, Looper.getMainLooper(), null)
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val closed = AtomicBoolean(false)
    private val receiverRegistered = AtomicBoolean(false)
    private val lock = Any()
    private val readMutex = Mutex()
    private val channelScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val readerRunning = AtomicBoolean(false)
    private val _incomingMessages = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<ByteArray> = _incomingMessages

    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers.asStateFlow()
    private val _groupInfo = MutableStateFlow<WifiP2pInfo?>(null)
    val groupInfo: StateFlow<WifiP2pInfo?> = _groupInfo.asStateFlow()
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()
    private val _connectionStage = MutableStateFlow(ConnectionStage.IDLE)
    val connectionStage: StateFlow<ConnectionStage> = _connectionStage.asStateFlow()
    private val _linkReady = MutableStateFlow(false)
    val linkReady: StateFlow<Boolean> = _linkReady.asStateFlow()
    private val clientConnectPending = AtomicBoolean(false)
    private val serverStarting = AtomicBoolean(false)
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _joinStatus = MutableStateFlow("")
    val joinStatus: StateFlow<String> = _joinStatus.asStateFlow()
    private val externalLink = AtomicBoolean(false)
    private val serverOnlyMode = AtomicBoolean(false)
    @Volatile private var externalNetworkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var wifiLock: WifiManager.WifiLock? = null
    @Volatile private var thisDeviceAddress: String = ""

    @Volatile private var server: ServerSocket? = null
    @Volatile private var activeLink: Link? = null
    @Volatile private var receiver: BroadcastReceiver? = null

    private fun p2pManager(): WifiP2pManager =
        manager ?: throw IllegalStateException("This Android device does not provide Wi-Fi Direct.")

    private fun p2pChannel(): WifiP2pManager.Channel =
        channel ?: throw IllegalStateException("Wi-Fi Direct could not initialize on this device.")

    private fun hasWifiPermission(): Boolean {
        val nearby = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        val location = Build.VERSION.SDK_INT >= 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return nearby && location
    }

    private fun checkAvailable() {
        check(!closed.get()) { "Wi-Fi Direct transport is closed." }
        check(manager != null && channel != null) { "This device does not support Wi-Fi Direct." }
        check(hasWifiPermission()) { "Grant Nearby devices permission to use Wi-Fi Direct." }
    }

    fun register() {
        if (closed.get() || !receiverRegistered.compareAndSet(false, true)) return
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        val broadcast = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                try {
                    if (serverOnlyMode.get() && intent?.action in setOf(
                            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION,
                            WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION,
                        )
                    ) return
                    when (intent?.action) {
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                    WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                        val device = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE, WifiP2pDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra<WifiP2pDevice>(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE)
                        }
                        device?.deviceAddress?.takeIf { it.isNotBlank() }?.let { thisDeviceAddress = it }
                    }
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        val network = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO, NetworkInfo::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO)
                        }
                        if (network?.isConnected == true) requestConnectionInfo() else {
                            _connectionStage.value = ConnectionStage.IDLE
                            _connected.value = false
                            _groupInfo.value = null
                            _linkReady.value = false
                            clientConnectPending.set(false)
                            closeLink()
                            closeServer()
                        }
                    }
                    WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                        val enabled = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1) ==
                            WifiP2pManager.WIFI_P2P_STATE_ENABLED
                        _error.value = if (enabled) null else "Enable Wi-Fi to use nearby device transfer."
                    }
                    }
                } catch (failure: Throwable) {
                    _error.value = failure.message ?: "A Wi-Fi Direct system event could not be processed."
                }
            }
        }
        receiver = broadcast
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(broadcast, filter, Context.RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            context.registerReceiver(broadcast, filter)
        }
    }

    fun discover() {
        checkAvailable()
        register()
        _error.value = null
        _connectionStage.value = ConnectionStage.DISCOVERING
        p2pManager().discoverPeers(p2pChannel(), listener("Wi-Fi Direct discovery could not start."))
    }

    fun stopDiscovery() {
        if (!closed.get()) runCatching {
            p2pManager().stopPeerDiscovery(p2pChannel(), quietListener())
        }
    }

    fun connect(deviceAddress: String) {
        checkAvailable()
        require(deviceAddress.matches(Regex("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}"))) {
            "The selected device address is invalid."
        }
        register()
        stopDiscovery()
        _connectionStage.value = ConnectionStage.CONNECTING
        p2pManager().connect(p2pChannel(), WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            groupOwnerIntent = 0
        }, listener("Could not request the Wi-Fi Direct connection."))
    }

    fun createGroup() {
        checkAvailable()
        register()
        stopDiscovery()
        _connectionStage.value = ConnectionStage.CONNECTING
        p2pManager().createGroup(p2pChannel(), listener("Could not create a Wi-Fi Direct group."))
    }

    data class HostCredentials(val ssid: String, val passphrase: String, val deviceAddress: String)
    data class JoinTarget(val ssid: String, val passphrase: String, val hostMac: String, val hostIps: List<String>, val port: Int, val mode: LinkMode = LinkMode.P2P)

    private fun randomToken(length: Int): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
        val random = SecureRandom()
        return buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }

    private suspend fun awaitAction(block: (WifiP2pManager.ActionListener) -> Unit): Int? =
        suspendCancellableCoroutine { continuation ->
            try {
                block(object : WifiP2pManager.ActionListener {
                    override fun onSuccess() { if (continuation.isActive) continuation.resume(null) }
                    override fun onFailure(reason: Int) { if (continuation.isActive) continuation.resume(reason) }
                })
            } catch (_: Throwable) {
                if (continuation.isActive) continuation.resume(-1)
            }
        }

    private suspend fun awaitGroupInfo(): WifiP2pGroup? = suspendCancellableCoroutine { continuation ->
        try {
            p2pManager().requestGroupInfo(p2pChannel()) { group ->
                if (continuation.isActive) continuation.resume(group)
            }
        } catch (_: Throwable) {
            if (continuation.isActive) continuation.resume(null)
        }
    }

    @androidx.annotation.RequiresApi(29)
    private fun hostConfig(ssid: String, passphrase: String, band: Int): WifiP2pConfig =
        WifiP2pConfig.Builder().setNetworkName(ssid).setPassphrase(passphrase)
            .enablePersistentMode(false).setGroupOperatingBand(band).build()

    @androidx.annotation.RequiresApi(29)
    private fun joinConfig(target: JoinTarget): WifiP2pConfig =
        WifiP2pConfig.Builder().setNetworkName(target.ssid).setPassphrase(target.passphrase)
            .enablePersistentMode(false).setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_AUTO).build()

    private fun acquireWifiLock() {
        runCatching {
            if (wifiLock?.isHeld != true) {
                val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF
                wifiLock = wifi.createWifiLock(mode, "bqsqwad:transfer").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        }
    }

    private fun releaseWifiLock() {
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        wifiLock = null
    }

    fun localIpv4Candidates(): List<String> = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
        java.util.Collections.list(interfaces)
            .filter { nic -> nic.isUp && !nic.isLoopback && !nic.isVirtual &&
                listOf("p2p", "rmnet", "ccmni", "dummy", "tun", "lo").none { nic.name.startsWith(it, true) } }
            .also { selected -> android.util.Log.d("WifiDirectTransport", "Local interfaces: " + selected.joinToString { it.name }) }
            .flatMap { java.util.Collections.list(it.inetAddresses) }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .distinct().take(3)
    }.getOrDefault(emptyList())

    private fun isWifiEnabled(): Boolean = runCatching {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifi.isWifiEnabled
    }.getOrDefault(false)

    private fun isOnWifiLan(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }.getOrDefault(false)
    fun isHotspotActive(): Boolean {
        val hotspotPrefixes = listOf("ap", "swlan", "softap")
        val viaInterface = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching false
            java.util.Collections.list(interfaces).any { nic ->
                nic.isUp && !nic.isLoopback &&
                    hotspotPrefixes.any { nic.name.startsWith(it, ignoreCase = true) } &&
                    java.util.Collections.list(nic.inetAddresses).any { it is Inet4Address && it.isSiteLocalAddress }
            }
        }.getOrDefault(false)
        if (viaInterface && localIpv4Candidates().isNotEmpty()) return true
        // OEM hotspot interface names vary; use the legacy framework signal only as a guarded fallback.
        return runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            WifiManager::class.java.getMethod("isWifiApEnabled").invoke(wifi) as Boolean
        }.getOrDefault(false)
    }

    fun startServerOnly() {
        check(!closed.get()) { "The local transfer service is closed." }
        register()
        closeServer()
        closeLink()
        serverOnlyMode.set(true)
        externalLink.set(true)
        _groupInfo.value = WifiP2pInfo().apply { groupFormed = true; isGroupOwner = true }
        _connected.value = true
        _connectionStage.value = ConnectionStage.GROUP_CONNECTED
        acquireWifiLock()
        startAccepting()
    }

    private fun gatewayOf(network: Network): String? = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getLinkProperties(network)?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
    }.getOrNull()

    suspend fun startHost(): HostCredentials = withContext(Dispatchers.IO) {
        checkAvailable()
        register()
        _error.value = null
        _joinStatus.value = ""
        removeGroup()
        delay(300L)
        stopDiscovery()
        _connectionStage.value = ConnectionStage.CONNECTING
        val ssid = "DIRECT-BQ-" + randomToken(4)
        val passphrase = randomToken(12)
        val manager = p2pManager()
        val channel = p2pChannel()
        val attempts = mutableListOf<WifiP2pConfig?>()
        if (Build.VERSION.SDK_INT >= 29) {
            attempts += hostConfig(ssid, passphrase, WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
            attempts += hostConfig(ssid, passphrase, WifiP2pConfig.GROUP_OWNER_BAND_AUTO)
        }
        attempts += null
        var failureCode = -1
        var created = false
        for (config in attempts) {
            val failure = awaitAction { action ->
                if (config == null) manager.createGroup(channel, action) else manager.createGroup(channel, config, action)
            }
            if (failure == null) { created = true; break }
            failureCode = failure
            if (failure == WifiP2pManager.BUSY) {
                awaitAction { manager.removeGroup(channel, it) }
                delay(350L)
            }
        }
        check(created) { "Could not create a Wi-Fi Direct group (code $failureCode). Turn Wi-Fi on and try again." }
        var group: WifiP2pGroup? = null
        repeat(30) {
            if (group == null) {
                group = awaitGroupInfo()
                val detailsReady = group?.isGroupOwner == true &&
                    !group?.networkName.isNullOrBlank() && !group?.passphrase.isNullOrBlank()
                if (!detailsReady) {
                    group = null
                    delay(150L)
                }
            }
        }
        val ready = group ?: throw IllegalStateException("Wi-Fi Direct started, but its group information is unavailable.")
        requestConnectionInfo()
        acquireWifiLock()
        val ownerAddress = runCatching { ready.owner?.deviceAddress.orEmpty() }.getOrDefault("")
            .takeIf { it.isNotBlank() } ?: thisDeviceAddress
        HostCredentials(ready.networkName, ready.passphrase, ownerAddress)
    }

    suspend fun join(target: JoinTarget): Boolean = withContext(Dispatchers.IO) {
        _error.value = null
        _joinStatus.value = ""
        if (!isWifiEnabled()) {
            _error.value = "Turn Wi-Fi ON on this phone to join."
            return@withContext false
        }
        if (target.hostIps.isNotEmpty() && isOnWifiLan()) {
            _joinStatus.value = "Connecting over the shared Wi-Fi..."
            if (target.hostIps.any { connectClientSocket(it, target.port, null, 1_500) }) {
                _joinStatus.value = ""
                return@withContext true
            }
        }
        when (target.mode) {
            LinkMode.LAN -> {
                _joinStatus.value = ""
                _error.value = "Join the other phone hotspot in Wi-Fi settings, then scan again."
                false
            }
            LinkMode.AP -> {
                if (Build.VERSION.SDK_INT < 29) {
                    _joinStatus.value = ""
                    _error.value = "Open Wi-Fi settings, join " + target.ssid + " with the password shown on the other phone, then scan again."
                    false
                } else {
                    _joinStatus.value = "Approve the Android Wi-Fi prompt to finish connecting..."
                    val connected = joinViaSpecifier(target)
                    _joinStatus.value = ""
                    if (!connected) _error.value = "Could not join the hotspot. Keep phones close and try again."
                    connected
                }
            }
            LinkMode.P2P -> joinP2p(target)
        }
    }

    private suspend fun joinP2p(target: JoinTarget): Boolean {
        checkAvailable()
        register()
        removeGroup()
        delay(250L)
        stopDiscovery()
        _joinStatus.value = "Joining the other phone directly..."
        var p2pConnected = false
        if (Build.VERSION.SDK_INT >= 29) {
            val config = joinConfig(target)
            p2pConnected = awaitAction { p2pManager().connect(p2pChannel(), config, it) } == null
        }
        if (!p2pConnected && target.hostMac.isNotBlank()) {
            val config = WifiP2pConfig().apply { deviceAddress = target.hostMac; groupOwnerIntent = 0 }
            p2pConnected = awaitAction { p2pManager().connect(p2pChannel(), config, it) } == null
        }
        if (p2pConnected && withTimeoutOrNull(12_000L) { linkReady.first { it } } != null) {
            _joinStatus.value = ""
            return true
        }
        if (Build.VERSION.SDK_INT >= 29) {
            removeGroup()
            delay(300L)
            _joinStatus.value = "Approve the Android Wi-Fi prompt to finish connecting..."
            if (joinViaSpecifier(target)) {
                _joinStatus.value = ""
                return true
            }
        }
        _joinStatus.value = ""
        _error.value = "Could not connect. Keep both phones close, turn Wi-Fi on, and scan again."
        return false
    }
    @androidx.annotation.RequiresApi(29)
    private suspend fun joinViaSpecifier(target: JoinTarget): Boolean = suspendCancellableCoroutine { continuation ->
        val once = AtomicBoolean(false)
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val specifier = WifiNetworkSpecifier.Builder().setSsid(target.ssid).setWpa2Passphrase(target.passphrase).build()
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(specifier).build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                executor.execute {
                    val candidates = (listOfNotNull(gatewayOf(network)) + target.hostIps + "192.168.49.1").distinct()
                    val success = runCatching {
                        candidates.any { connectClientSocket(it, target.port, network, 4_000) }
                    }.getOrDefault(false)
                    if (once.compareAndSet(false, true) && continuation.isActive) {
                        runCatching { continuation.resume(success) }
                    }
                    runCatching { cm.unregisterNetworkCallback(this) }
                    if (externalNetworkCallback === this) externalNetworkCallback = null
                }
            }
            override fun onUnavailable() {
                if (once.compareAndSet(false, true) && continuation.isActive) {
                    runCatching { continuation.resume(false) }
                }
                runCatching { cm.unregisterNetworkCallback(this) }
                if (externalNetworkCallback === this) externalNetworkCallback = null
            }
            override fun onLost(network: Network) {
                if (externalLink.get()) {
                    _connected.value = false
                    _groupInfo.value = null
                    closeLink()
                }
            }
        }
        externalNetworkCallback = callback
        try { cm.requestNetwork(request, callback, 25_000) }
        catch (_: Throwable) {
            if (once.compareAndSet(false, true) && continuation.isActive) runCatching { continuation.resume(false) }
        }
        continuation.invokeOnCancellation {
            runCatching { cm.unregisterNetworkCallback(callback) }
            if (externalNetworkCallback === callback) externalNetworkCallback = null
        }
    }

    private fun connectClientSocket(host: String, port: Int, network: Network?, timeoutMs: Int): Boolean {
        var socket: Socket? = null
        return try {
            socket = if (network == null) Socket() else network.socketFactory.createSocket()
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
            socket.sendBufferSize = 512 * 1024
            socket.receiveBufferSize = 512 * 1024
            val link = Link(socket, DataInputStream(BufferedInputStream(socket.getInputStream(), 256 * 1024)),
                DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024)))
            externalLink.set(true)
            _groupInfo.value = WifiP2pInfo().apply {
                groupFormed = true
                isGroupOwner = false
                groupOwnerAddress = InetAddress.getByName(host)
            }
            _connected.value = true
            synchronized(lock) { activeLink?.close(); activeLink = link }
            acquireWifiLock()
            _linkReady.value = true
            _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
            _error.value = null
            startMessageReader()
            true
        } catch (_: Exception) {
            runCatching { socket?.close() }
            false
        }
    }

    fun removeGroup() {
        if (closed.get()) return
        runCatching { externalNetworkCallback?.let { (context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it) } }
        externalNetworkCallback = null
        externalLink.set(false)
        serverOnlyMode.set(false)
        runCatching { p2pManager().removeGroup(p2pChannel(), quietListener()) }
        _connected.value = false
        _groupInfo.value = null
        _connectionStage.value = ConnectionStage.IDLE
        closeLink()
        closeServer()
        _linkReady.value = false
        clientConnectPending.set(false)
    }

    private fun listener(message: String) = object : WifiP2pManager.ActionListener {
        override fun onSuccess() { _error.value = null }
        override fun onFailure(reason: Int) { _error.value = "$message (code $reason)" }
    }

    private fun quietListener() = object : WifiP2pManager.ActionListener {
        override fun onSuccess() = Unit
        override fun onFailure(reason: Int) = Unit
    }

    private fun requestPeers() {
        if (!hasWifiPermission() || closed.get()) return
        runCatching {
            p2pManager().requestPeers(p2pChannel()) { list: WifiP2pDeviceList? ->
                val devices = list?.deviceList ?: return@requestPeers
                _peers.value = devices.map { device: WifiP2pDevice ->
                    Peer(device.deviceAddress.orEmpty(), device.deviceName.orEmpty().ifBlank { "Nearby device" }, device.status)
                }.sortedBy { it.name.lowercase() }
            }
        }.onFailure { _error.value = it.message ?: "Nearby devices could not be loaded." }
    }

    private fun requestConnectionInfo() {
        if (!hasWifiPermission() || closed.get() || serverOnlyMode.get()) return
        runCatching {
            p2pManager().requestConnectionInfo(p2pChannel()) { info ->
            if (info == null || closed.get() || externalLink.get()) return@requestConnectionInfo
            _groupInfo.value = info
            _connected.value = info.groupFormed
            _connectionStage.value = if (info.groupFormed) ConnectionStage.GROUP_CONNECTED else ConnectionStage.CONNECTING
            if (info.groupFormed && info.isGroupOwner) {
                startAccepting()
            } else if (info.groupFormed && clientConnectPending.compareAndSet(false, true)) {
                executor.execute {
                    try {
                        var failure: Exception? = null
                        repeat(30) {
                            if (_linkReady.value || closed.get() || _groupInfo.value?.groupFormed != true) return@execute
                            try {
                                val link = Socket()
                                val owner = info.groupOwnerAddress ?: throw IOException("Group owner address is unavailable.")
                                link.connect(InetSocketAddress(owner, PORT), 2_000)
                                link.tcpNoDelay = true
                                link.keepAlive = true
                                link.soTimeout = SOCKET_TIMEOUT_MS
                                link.sendBufferSize = 512 * 1024
                                link.receiveBufferSize = 512 * 1024
                                val dataLink = Link(link, DataInputStream(BufferedInputStream(link.getInputStream(), 256 * 1024)), DataOutputStream(BufferedOutputStream(link.getOutputStream(), 256 * 1024)))
                                synchronized(lock) {
                                    if (closed.get() || _groupInfo.value?.groupFormed != true) {
                                        dataLink.close()
                                        return@execute
                                    }
                                    activeLink?.close()
                                    activeLink = dataLink
                                }
                                acquireWifiLock()
                                _linkReady.value = true
                                _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
                                _error.value = null
                                startMessageReader()
                                return@execute
                            } catch (e: Exception) {
                                failure = e
                                Thread.sleep(200L)
                            }
                        }
                        _error.value = failure?.message ?: "Could not establish the Wi-Fi Direct data channel."
                    } finally {
                        clientConnectPending.set(false)
                    }
                }
            }
            }
        }.onFailure { _error.value = it.message ?: "Wi-Fi Direct connection details are unavailable." }
    }

    private fun startAccepting() {
        synchronized(lock) {
            if (server?.isClosed == false || !serverStarting.compareAndSet(false, true)) return
            executor.execute {
                try {
                    if (closed.get()) return@execute
                    val listener = ServerSocket().apply {
                        reuseAddress = true
                        receiveBufferSize = 512 * 1024
                        bind(InetSocketAddress(PORT))
                    }
                    synchronized(lock) {
                        if (closed.get()) {
                            runCatching { listener.close() }
                            return@execute
                        }
                        server = listener
                    }
                    while (!closed.get() && !listener.isClosed) {
                        val socket = listener.accept().apply {
                            tcpNoDelay = true
                            keepAlive = true
                            soTimeout = SOCKET_TIMEOUT_MS
                            sendBufferSize = 512 * 1024
                            receiveBufferSize = 512 * 1024
                        }
                        // Wi-Fi Direct currently exposes one active peer link. Do not let
                        // a second socket silently replace an in-use transfer connection.
                        val alreadyConnected = synchronized(lock) {
                            activeLink?.socket?.let { it.isConnected && !it.isClosed } == true
                        }
                        if (alreadyConnected) {
                            runCatching { socket.close() }
                        } else {
                            adopt(socket)
                        }
                    }
                } catch (failure: Exception) {
                    if (!closed.get()) _error.value = failure.message ?: "Wi-Fi Direct listener stopped."
                } finally {
                    serverStarting.set(false)
                }
            }
        }
    }

    private fun adopt(socket: Socket) {
        try {
            val link = Link(socket, DataInputStream(BufferedInputStream(socket.getInputStream(), 256 * 1024)),
                DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024)))
            synchronized(lock) {
                if (closed.get() || _groupInfo.value?.groupFormed != true ||
                    activeLink?.socket?.let { it.isConnected && !it.isClosed } == true
                ) {
                    link.close()
                    return
                }
                activeLink = link
            }
            acquireWifiLock()
            _linkReady.value = true
            _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
            _error.value = null
            startMessageReader()
        } catch (failure: Exception) {
            runCatching { socket.close() }
            _error.value = failure.message ?: "Could not open the peer connection."
        }
    }

    suspend fun openClientLink(): Link = withContext(Dispatchers.IO) {
        checkAvailable()
        val info = _groupInfo.value ?: throw IOException("Wi-Fi Direct group is not connected.")
        check(info.groupFormed && !info.isGroupOwner) { "This device is not the Wi-Fi Direct group client." }
        val owner = info.groupOwnerAddress ?: throw IOException("The group owner address is unavailable.")
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(owner, PORT), CONNECT_TIMEOUT_MS)
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = SOCKET_TIMEOUT_MS
            socket.sendBufferSize = 512 * 1024
            socket.receiveBufferSize = 512 * 1024
            Link(socket, DataInputStream(BufferedInputStream(socket.getInputStream(), 256 * 1024)),
                DataOutputStream(BufferedOutputStream(socket.getOutputStream(), 256 * 1024))).also {
                synchronized(lock) {
                    if (closed.get() || _groupInfo.value?.groupFormed != true) {
                        it.close()
                        throw IOException("Wi-Fi Direct group disconnected while opening the data channel.")
                    }
                    activeLink?.close()
                    activeLink = it
                }
                acquireWifiLock()
                _linkReady.value = true
                _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
                startMessageReader()
            }
        } catch (failure: Exception) {
            runCatching { socket.close() }
            throw failure
        }
    }

    /** Sends one bounded frame. Encrypt and authenticate payloads before calling. */
    suspend fun sendFrame(type: Int, payload: ByteArray) = withContext(Dispatchers.IO) {
        require(type in 0..255) { "Invalid frame type." }
        require(payload.size <= MAX_FRAME_BYTES) { "Frame exceeds the transport limit." }
        val link = currentLink() ?: throw IOException("No Wi-Fi Direct data channel is connected.")
        synchronized(link.output) {
            link.output.writeInt(payload.size + 1)
            link.output.writeByte(type)
            link.output.write(payload)
            link.output.flush()
        }
    }

    suspend fun sendMessage(payload: ByteArray) {
        sendFrame(MESSAGE_FRAME_TYPE, payload)
    }

    private fun startMessageReader() {
        if (!readerRunning.compareAndSet(false, true)) return
        channelScope.launch {
            try {
                while (!closed.get() && _linkReady.value) {
                    val (type, payload) = readFrame()
                    if (type != MESSAGE_FRAME_TYPE) throw IOException("Unexpected Wi-Fi Direct application frame type.")
                    _incomingMessages.emit(payload)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                // Framework/socket failures must never escape the transport reader coroutine.
                if (_linkReady.value) {
                    _error.value = failure.message ?: "The peer connection was interrupted."
                    closeLink()
                    if (!closed.get() && _connected.value && _groupInfo.value?.isGroupOwner == false) {
                        executor.execute {
                            try {
                                Thread.sleep(400L)
                                if (!closed.get() && _connected.value && !_linkReady.value) requestConnectionInfo()
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                            } catch (_: Throwable) {
                                // Transport is already shutting down.
                            }
                        }
                    }
                }
            } finally {
                readerRunning.set(false)
                if (!closed.get() && _linkReady.value) startMessageReader()
            }
        }
    }

    suspend fun readFrame(): Pair<Int, ByteArray> = withContext(Dispatchers.IO) {
        readMutex.withLock {
            val link = currentLink() ?: throw IOException("No Wi-Fi Direct data channel is connected.")
            try {
                val size = link.input.readInt()
                if (size !in 1..(MAX_FRAME_BYTES + 1)) throw IOException("Peer sent an invalid frame length.")
                val type = link.input.readUnsignedByte()
                ByteArray(size - 1).also { link.input.readFully(it) }.let { type to it }
            } catch (failure: IOException) {
                synchronized(lock) {
                    if (activeLink === link) {
                        runCatching { link.close() }
                        activeLink = null
                        _linkReady.value = false
                        _connectionStage.value = if (_connected.value) ConnectionStage.GROUP_CONNECTED else ConnectionStage.IDLE
                    }
                }
                if (!closed.get() && _connected.value && _groupInfo.value?.isGroupOwner == false) {
                    executor.execute {
                        try {
                            Thread.sleep(400L)
                            if (!closed.get() && _connected.value && !_linkReady.value) requestConnectionInfo()
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                        }
                    }
                }
                throw failure
            }
        }
    }

    fun currentLink(): Link? = activeLink?.takeIf { it.socket.isConnected && !it.socket.isClosed }

    fun closeLink() {
        synchronized(lock) { runCatching { activeLink?.close() }; activeLink = null }
        _linkReady.value = false
        if (!serverOnlyMode.get()) externalLink.set(false)
        releaseWifiLock()
        _connectionStage.value = if (_connected.value) ConnectionStage.GROUP_CONNECTED else ConnectionStage.IDLE
    }

    private fun closeServer() {
        synchronized(lock) {
            runCatching { server?.close() }
            server = null
        }
        serverStarting.set(false)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        closeLink()
        closeServer()
        runCatching { externalNetworkCallback?.let { (context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it) } }
        externalNetworkCallback = null
        runCatching { receiver?.let(context::unregisterReceiver) }
        receiver = null
        receiverRegistered.set(false)
        _connectionStage.value = ConnectionStage.IDLE
        channelScope.cancel()
        releaseWifiLock()
        executor.shutdownNow()
    }

    companion object {
        const val PORT = 39_417
        const val MAX_FRAME_BYTES = 1024 * 1024
        private const val MESSAGE_FRAME_TYPE = 1
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val SOCKET_TIMEOUT_MS = 0
    }
}
