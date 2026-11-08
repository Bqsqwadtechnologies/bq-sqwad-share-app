package com.bqsqwad.share.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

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
        }
        val broadcast = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                try {
                    when (intent?.action) {
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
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
            p2pManager().stopPeerDiscovery(p2pChannel(), listener("Could not stop discovery."))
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

    fun removeGroup() {
        if (closed.get()) return
        runCatching { p2pManager().removeGroup(p2pChannel(), listener("Could not close the Wi-Fi Direct group.")) }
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
        if (!hasWifiPermission() || closed.get()) return
        runCatching {
            p2pManager().requestConnectionInfo(p2pChannel()) { info ->
            if (info == null || closed.get()) return@requestConnectionInfo
            _groupInfo.value = info
            _connected.value = info.groupFormed
            _connectionStage.value = if (info.groupFormed) ConnectionStage.GROUP_CONNECTED else ConnectionStage.CONNECTING
            if (info.groupFormed && info.isGroupOwner) {
                startAccepting()
            } else if (info.groupFormed && clientConnectPending.compareAndSet(false, true)) {
                executor.execute {
                    try {
                        var failure: Exception? = null
                        repeat(8) {
                            if (_linkReady.value || closed.get()) return@execute
                            try {
                                val link = Socket()
                                val owner = info.groupOwnerAddress ?: throw IOException("Group owner address is unavailable.")
                                link.connect(InetSocketAddress(owner, PORT), CONNECT_TIMEOUT_MS)
                                link.tcpNoDelay = true
                                link.keepAlive = true
                                link.soTimeout = SOCKET_TIMEOUT_MS
                                val dataLink = Link(link, DataInputStream(BufferedInputStream(link.getInputStream())), DataOutputStream(BufferedOutputStream(link.getOutputStream())))
                                synchronized(lock) {
                                    if (closed.get() || _groupInfo.value?.groupFormed != true) {
                                        dataLink.close()
                                        return@execute
                                    }
                                    activeLink?.close()
                                    activeLink = dataLink
                                }
                                _linkReady.value = true
                                _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
                                _error.value = null
                                startMessageReader()
                                return@execute
                            } catch (e: Exception) {
                                failure = e
                                Thread.sleep(500)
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
                } catch (failure: IOException) {
                    if (!closed.get()) _error.value = failure.message ?: "Wi-Fi Direct listener stopped."
                } finally {
                    serverStarting.set(false)
                }
            }
        }
    }

    private fun adopt(socket: Socket) {
        try {
            val link = Link(socket, DataInputStream(BufferedInputStream(socket.getInputStream())),
                DataOutputStream(BufferedOutputStream(socket.getOutputStream())))
            synchronized(lock) {
                if (closed.get() || _groupInfo.value?.groupFormed != true ||
                    activeLink?.socket?.let { it.isConnected && !it.isClosed } == true
                ) {
                    link.close()
                    return
                }
                activeLink = link
            }
            _linkReady.value = true
            _connectionStage.value = ConnectionStage.DATA_CHANNEL_READY
            _error.value = null
            startMessageReader()
        } catch (failure: IOException) {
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
            Link(socket, DataInputStream(BufferedInputStream(socket.getInputStream())),
                DataOutputStream(BufferedOutputStream(socket.getOutputStream()))).also {
                synchronized(lock) {
                    if (closed.get() || _groupInfo.value?.groupFormed != true) {
                        it.close()
                        throw IOException("Wi-Fi Direct group disconnected while opening the data channel.")
                    }
                    activeLink?.close()
                    activeLink = it
                }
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
        runCatching { receiver?.let(context::unregisterReceiver) }
        receiver = null
        receiverRegistered.set(false)
        _connectionStage.value = ConnectionStage.IDLE
        channelScope.cancel()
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
