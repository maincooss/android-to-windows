package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.ConnectionStatus
import com.example.data.DiscoveredHost
import com.example.data.HostEntity
import com.example.data.ProtocolMode
import com.example.data.RemoteCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Ultra-low-latency unencrypted LAN transport supporting:
 * - UDP (zero-handshake, zero head-of-line blocking)
 * - TCP (persistent socket with TCP_NODELAY + IPTOS_LOWDELAY)
 * - HYBRID (continuous input via UDP, discrete commands via TCP)
 * Also includes delta coalescing for 120Hz+ trackpad responsiveness,
 * Wake-on-LAN magic packet broadcast, and UDP LAN discovery.
 */
class LanTransport(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _txPulse = MutableStateFlow(0L)
    val txPulse: StateFlow<Long> = _txPulse.asStateFlow()

    private val _rttMs = MutableStateFlow<Float?>(null)
    val rttMs: StateFlow<Float?> = _rttMs.asStateFlow()

    @Volatile private var activeHost: HostEntity? = null
    @Volatile private var cachedInetAddress: InetAddress? = null
    @Volatile private var protocolMode: ProtocolMode = ProtocolMode.HYBRID

    // Sockets
    @Volatile private var tcpSocket: Socket? = null
    @Volatile private var tcpOutput: OutputStream? = null
    private var udpSocket: DatagramSocket? = null
    private val udpLock = Any()
    private val tcpLock = Any()

    // Lock-free coalescing accumulators for ultra-smooth trackpad
    private val pendingMoveX = AtomicInteger(0)
    private val pendingMoveY = AtomicInteger(0)
    private val pendingScrollX = AtomicInteger(0)
    private val pendingScrollY = AtomicInteger(0)
    private val pendingZoom = AtomicInteger(0)
    private val hasContinuousPending = AtomicBoolean(false)

    // Discrete command queue
    private val discreteQueue = ConcurrentLinkedQueue<Pair<String, Boolean>>() // (encoded, forceTcp)
    private val wakeSignal = Object()
    private val running = AtomicBoolean(true)
    private val packetCounter = AtomicLong(0L)
    private val pingSeq = AtomicInteger(0)
    private val lastPingSentNanos = AtomicLong(0L)
    private val lastPingSeq = AtomicInteger(-1)

    private var pingJob: Job? = null
    private var tcpReaderJob: Job? = null
    private var udpListenerJob: Job? = null
    private var reconnectJob: Job? = null

    init {
        ensureUdpSocket()
        startDispatchThread()
        startUdpPongListener()
    }

    private fun ensureUdpSocket(): DatagramSocket {
        synchronized(udpLock) {
            val current = udpSocket
            if (current != null && !current.isClosed) return current
            return DatagramSocket().apply {
                trafficClass = 0x10 // IPTOS_LOWDELAY
                sendBufferSize = 16 * 1024
                soTimeout = 1000
                udpSocket = this
            }
        }
    }

    private fun startDispatchThread() {
        thread(name = "LanPad-Tx", isDaemon = true, priority = Thread.MAX_PRIORITY) {
            while (running.get()) {
                var didWork = false

                // 1. Flush coalesced high-frequency deltas first (zero queue buildup)
                if (hasContinuousPending.getAndSet(false)) {
                    val mx = pendingMoveX.getAndSet(0)
                    val my = pendingMoveY.getAndSet(0)
                    if (mx != 0 || my != 0) {
                        sendRaw("M:$mx,$my", isContinuous = true)
                        didWork = true
                    }

                    val sx = pendingScrollX.getAndSet(0)
                    val sy = pendingScrollY.getAndSet(0)
                    if (sx != 0 || sy != 0) {
                        sendRaw("S:$sx,$sy", isContinuous = true)
                        didWork = true
                    }

                    val z = pendingZoom.getAndSet(0)
                    if (z != 0) {
                        sendRaw("Z:$z", isContinuous = true)
                        didWork = true
                    }
                }

                // 2. Drain discrete commands in order
                while (true) {
                    val item = discreteQueue.poll() ?: break
                    sendRaw(item.first, isContinuous = !item.second)
                    didWork = true
                }

                if (!didWork) {
                    synchronized(wakeSignal) {
                        try {
                            wakeSignal.wait(12L)
                        } catch (_: InterruptedException) {
                        }
                    }
                } else {
                    // Brief pacing only when continuous events flood (prevents Wi-Fi micro-burst)
                    try {
                        Thread.sleep(3L)
                    } catch (_: InterruptedException) {
                    }
                }
            }
        }
    }

    private fun startUdpPongListener() {
        udpListenerJob?.cancel()
        udpListenerJob = scope.launch {
            val buf = ByteArray(256)
            while (isActive && running.get()) {
                try {
                    val sock = ensureUdpSocket()
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                    handlePong(msg, ProtocolMode.UDP)
                } catch (_: SocketTimeoutException) {
                    // Expected polling timeout
                } catch (_: Exception) {
                    delay(300)
                }
            }
        }
    }

    private fun handlePong(msg: String, via: ProtocolMode) {
        if (!msg.startsWith("PONG:")) return
        val parts = msg.split(":")
        val seq = parts.getOrNull(1)?.toIntOrNull() ?: return
        if (seq == lastPingSeq.get()) {
            val rtt = (System.nanoTime() - lastPingSentNanos.get()) / 1_000_000f
            val rounded = (rtt * 10f).toInt() / 10f
            _rttMs.value = rounded
            _status.value = if (via == ProtocolMode.UDP && protocolMode == ProtocolMode.UDP) {
                ConnectionStatus.UdpReady(rounded)
            } else {
                ConnectionStatus.Connected(rounded, protocolMode)
            }
        }
    }

    fun configure(host: HostEntity?, mode: ProtocolMode) {
        val hostChanged = host?.id != activeHost?.id ||
            host?.ipAddress != activeHost?.ipAddress ||
            host?.tcpPort != activeHost?.tcpPort ||
            host?.udpPort != activeHost?.udpPort
        val modeChanged = mode != protocolMode

        activeHost = host
        protocolMode = mode

        if (host == null) {
            closeTcp()
            cachedInetAddress = null
            _rttMs.value = null
            _status.value = ConnectionStatus.Disconnected
            pingJob?.cancel()
            reconnectJob?.cancel()
            return
        }

        if (hostChanged || modeChanged) {
            _rttMs.value = null
            scope.launch {
                resolveHostAddress(host.ipAddress)
                if (mode == ProtocolMode.UDP) {
                    closeTcp()
                    _status.value = ConnectionStatus.UdpReady(_rttMs.value)
                } else {
                    connectTcp(host)
                }
                startPingLoop()
            }
        }
    }

    private fun resolveHostAddress(ip: String) {
        cachedInetAddress = try {
            InetAddress.getByName(ip.trim())
        } catch (_: Exception) {
            null
        }
    }

    fun reconnectNow() {
        val host = activeHost ?: return
        scope.launch {
            resolveHostAddress(host.ipAddress)
            if (protocolMode == ProtocolMode.UDP) {
                _status.value = ConnectionStatus.UdpReady(_rttMs.value)
                sendPing()
            } else {
                connectTcp(host)
                sendPing()
            }
        }
    }

    private fun connectTcp(host: HostEntity) {
        if (host.ipAddress.isBlank()) {
            _status.value = ConnectionStatus.Error("IP 地址为空")
            return
        }
        _status.value = ConnectionStatus.Connecting
        closeTcp()
        try {
            val socket = Socket()
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.trafficClass = 0x10 // IPTOS_LOWDELAY
            socket.sendBufferSize = 8192
            socket.receiveBufferSize = 8192
            socket.connect(InetSocketAddress(host.ipAddress.trim(), host.tcpPort), 1800)
            socket.soTimeout = 0

            synchronized(tcpLock) {
                tcpSocket = socket
                tcpOutput = socket.getOutputStream()
            }
            _status.value = ConnectionStatus.Connected(_rttMs.value, protocolMode)
            startTcpReader(socket)
        } catch (_: Exception) {
            _status.value = ConnectionStatus.Error("TCP 无法连接 ${host.ipAddress}:${host.tcpPort}")
            scheduleReconnect()
        }
    }

    private fun startTcpReader(socket: Socket) {
        tcpReaderJob?.cancel()
        tcpReaderJob = scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    handlePong(line.trim(), ProtocolMode.TCP)
                }
            } catch (_: Exception) {
                // Disconnected
            } finally {
                if (protocolMode != ProtocolMode.UDP && tcpSocket === socket) {
                    closeTcp()
                    if (activeHost != null) {
                        _status.value = ConnectionStatus.Disconnected
                        scheduleReconnect()
                    }
                }
            }
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(2500L)
            val host = activeHost ?: return@launch
            if (protocolMode != ProtocolMode.UDP && tcpSocket == null) {
                connectTcp(host)
            }
        }
    }

    private fun closeTcp() {
        tcpReaderJob?.cancel()
        synchronized(tcpLock) {
            try {
                tcpOutput?.close()
            } catch (_: Exception) {
            }
            try {
                tcpSocket?.close()
            } catch (_: Exception) {
            }
            tcpOutput = null
            tcpSocket = null
        }
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            delay(150)
            while (isActive && activeHost != null) {
                sendPing()
                delay(2500L)
            }
        }
    }

    fun sendPing() {
        val host = activeHost ?: return
        val seq = pingSeq.incrementAndGet()
        lastPingSeq.set(seq)
        lastPingSentNanos.set(System.nanoTime())
        val payload = "PING:$seq"
        scope.launch {
            val useUdp = protocolMode == ProtocolMode.UDP ||
                (protocolMode == ProtocolMode.HYBRID && tcpOutput == null)
            if (useUdp) {
                sendUdpPayload(payload, host)
            } else {
                sendTcpPayload(payload)
            }
        }
    }

    /**
     * Public ultra-fast non-blocking command enqueue.
     * Safe to invoke from Compose pointerInput handlers on the main thread!
     */
    fun send(command: RemoteCommand) {
        when (command) {
            is RemoteCommand.MouseMove -> {
                if (command.dx == 0 && command.dy == 0) return
                pendingMoveX.addAndGet(command.dx)
                pendingMoveY.addAndGet(command.dy)
                hasContinuousPending.set(true)
                wakeDispatcher()
            }
            is RemoteCommand.Scroll -> {
                if (command.sx == 0 && command.sy == 0) return
                pendingScrollX.addAndGet(command.sx)
                pendingScrollY.addAndGet(command.sy)
                hasContinuousPending.set(true)
                wakeDispatcher()
            }
            is RemoteCommand.Zoom -> {
                if (command.delta == 0) return
                pendingZoom.addAndGet(command.delta)
                hasContinuousPending.set(true)
                wakeDispatcher()
            }
            else -> {
                discreteQueue.offer(command.encode() to !command.isContinuous)
                wakeDispatcher()
            }
        }
    }

    private fun wakeDispatcher() {
        synchronized(wakeSignal) {
            wakeSignal.notify()
        }
    }

    private fun sendRaw(encoded: String, isContinuous: Boolean) {
        val host = activeHost ?: return
        val useUdp = when (protocolMode) {
            ProtocolMode.UDP -> true
            ProtocolMode.TCP -> false
            ProtocolMode.HYBRID -> isContinuous
        }
        val sent = if (useUdp) {
            sendUdpPayload(encoded, host)
        } else {
            val ok = sendTcpPayload(encoded)
            // In Hybrid mode, don't silently drop user clicks if TCP socket dropped momentarily
            if (!ok && protocolMode == ProtocolMode.HYBRID) {
                sendUdpPayload(encoded, host)
            } else {
                ok
            }
        }
        if (sent) {
            _txPulse.value = packetCounter.incrementAndGet()
        }
    }

    private fun sendUdpPayload(payload: String, host: HostEntity): Boolean {
        return try {
            val addr = cachedInetAddress ?: InetAddress.getByName(host.ipAddress.trim()).also {
                cachedInetAddress = it
            }
            val bytes = (payload + "\n").toByteArray(Charsets.UTF_8)
            val packet = DatagramPacket(bytes, bytes.size, addr, host.udpPort)
            ensureUdpSocket().send(packet)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sendTcpPayload(payload: String): Boolean {
        synchronized(tcpLock) {
            val out = tcpOutput ?: return false
            return try {
                val bytes = (payload + "\n").toByteArray(Charsets.UTF_8)
                out.write(bytes)
                out.flush()
                true
            } catch (_: Exception) {
                closeTcp()
                if (protocolMode != ProtocolMode.UDP) {
                    _status.value = ConnectionStatus.Disconnected
                    scheduleReconnect()
                }
                false
            }
        }
    }

    suspend fun sendWakeOnLan(macAddress: String, ipHint: String = ""): Boolean = withContext(Dispatchers.IO) {
        val cleanMac = macAddress.replace(Regex("[^0-9A-Fa-f]"), "")
        if (cleanMac.length != 12) return@withContext false

        val macBytes = ByteArray(6) { i ->
            cleanMac.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val magicPacket = ByteArray(102)
        for (i in 0..5) magicPacket[i] = 0xFF.toByte()
        for (i in 6 until magicPacket.size step 6) {
            System.arraycopy(macBytes, 0, magicPacket, i, 6)
        }

        val targets = buildSet {
            add("255.255.255.255")
            computeBroadcastAddress()?.let { add(it) }
            val parts = ipHint.trim().split(".")
            if (parts.size == 4) {
                add("${parts[0]}.${parts[1]}.${parts[2]}.255")
            }
        }

        var sentAny = false
        DatagramSocket().use { socket ->
            socket.broadcast = true
            targets.forEach { target ->
                listOf(9, 7).forEach { port ->
                    try {
                        val pkt = DatagramPacket(
                            magicPacket,
                            magicPacket.size,
                            InetAddress.getByName(target),
                            port
                        )
                        socket.send(pkt)
                        sentAny = true
                    } catch (_: Exception) {
                    }
                }
            }
        }
        sentAny
    }

    suspend fun discoverHosts(discoveryPort: Int = 45680, timeoutMs: Int = 1800): List<DiscoveredHost> =
        withContext(Dispatchers.IO) {
            val found = linkedMapOf<String, DiscoveredHost>()
            val query = "LANPAD_DISCOVER\n".toByteArray(Charsets.UTF_8)
            val targets = buildSet {
                add("255.255.255.255")
                computeBroadcastAddress()?.let { add(it) }
            }

            try {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 350
                    val sentAt = System.nanoTime()

                    targets.forEach { target ->
                        try {
                            socket.send(
                                DatagramPacket(query, query.size, InetAddress.getByName(target), discoveryPort)
                            )
                        } catch (_: Exception) {
                        }
                    }

                    val buf = ByteArray(512)
                    val deadline = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            val pkt = DatagramPacket(buf, buf.size)
                            socket.receive(pkt)
                            val resp = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                            // Expected: LANPAD_OFFER|Hostname|45678|45679|AA:BB:CC:DD:EE:FF|Windows
                            if (resp.startsWith("LANPAD_OFFER|")) {
                                val parts = resp.split("|")
                                val ip = pkt.address.hostAddress ?: continue
                                val rtt = ((System.nanoTime() - sentAt) / 1_000_000f).coerceAtLeast(0.1f)
                                found[ip] = DiscoveredHost(
                                    name = parts.getOrNull(1)?.ifBlank { ip } ?: ip,
                                    ipAddress = ip,
                                    tcpPort = parts.getOrNull(2)?.toIntOrNull() ?: 45678,
                                    udpPort = parts.getOrNull(3)?.toIntOrNull() ?: 45679,
                                    macAddress = parts.getOrNull(4) ?: "",
                                    osInfo = parts.getOrNull(5) ?: "Windows",
                                    rttMs = (rtt * 10f).toInt() / 10f
                                )
                            }
                        } catch (_: SocketTimeoutException) {
                            // Continue until deadline
                        }
                    }
                }
            } catch (_: Exception) {
            }
            found.values.toList()
        }

    @Suppress("DEPRECATION")
    private fun computeBroadcastAddress(): String? {
        return try {
            val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
            val dhcp = wifiManager.dhcpInfo ?: return null
            val ip = dhcp.ipAddress
            val mask = dhcp.netmask
            if (ip == 0 || mask == 0) return null
            val broadcast = (ip and mask) or mask.inv()
            "${broadcast and 0xFF}.${broadcast shr 8 and 0xFF}.${broadcast shr 16 and 0xFF}.${broadcast shr 24 and 0xFF}"
        } catch (_: Exception) {
            null
        }
    }

    fun release() {
        running.set(false)
        wakeDispatcher()
        pingJob?.cancel()
        tcpReaderJob?.cancel()
        udpListenerJob?.cancel()
        reconnectJob?.cancel()
        closeTcp()
        synchronized(udpLock) {
            try {
                udpSocket?.close()
            } catch (_: Exception) {
            }
            udpSocket = null
        }
    }
}
