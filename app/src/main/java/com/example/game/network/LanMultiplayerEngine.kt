package com.example.game.network

import com.example.game.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * REAL LAN Multiplayer Engine (up to 16 players)
 * - UDP Broadcast on port 45678 for discovering nearby rooms on Wi-Fi/hotspot
 * - TCP Server/Client on port 45679 for reliable room join, room codes, roster & match start
 * - UDP State Sync on port 45680 for fast 20Hz live position, yaw, velocity & ragdoll state
 */
class LanMultiplayerEngine(
    private val onMatchStartFromHost: (levelNumber: Int, mode: GameMode, peers: List<LanPeerState>, obstacleSyncOffset: Float) -> Unit,
    private val onPeerStateUpdate: (LanPeerState) -> Unit
) {
    companion object {
        const val DISCOVERY_PORT = 45678
        const val CONTROL_PORT = 45679
        const val STATE_PORT = 45680
        const val MAX_PLAYERS = 16
    }

    val localPeerId: String = UUID.randomUUID().toString().take(8)
    private val _discoveredRooms = MutableStateFlow<List<LanRoomInfo>>(emptyList())
    val discoveredRooms: StateFlow<List<LanRoomInfo>> = _discoveredRooms

    private val _currentRoom = MutableStateFlow<LanRoomInfo?>(null)
    val currentRoom: StateFlow<LanRoomInfo?> = _currentRoom

    private val _peers = MutableStateFlow<List<LanPeerState>>(emptyList())
    val peers: StateFlow<List<LanPeerState>> = _peers

    private val _statusMessage = MutableStateFlow("Not connected")
    val statusMessage: StateFlow<String> = _statusMessage

    private val _isHost = MutableStateFlow(false)
    val isHost: StateFlow<Boolean> = _isHost

    @Volatile private var active = false
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var clientSocket: Socket? = null
    @Volatile private var stateSocket: DatagramSocket? = null
    @Volatile private var discoverySocket: DatagramSocket? = null
    private val clientWriters = ConcurrentHashMap<String, PrintWriter>()
    private val peerMap = ConcurrentHashMap<String, LanPeerState>()
    private val peerIps = ConcurrentHashMap<String, InetAddress>()
    private val discoveredMap = ConcurrentHashMap<String, LanRoomInfo>()
    @Volatile private var hostAddress: InetAddress? = null
    @Volatile private var matchStartedAtMs = 0L
    private val sendExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PP2-NetSend").apply { isDaemon = true }
    }

    fun getLocalIpAddress(): String {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..5).map { chars.random() }.joinToString("")
    }

    fun startDiscovery() {
        stopDiscovery()
        thread(isDaemon = true, name = "PP2-LanScan") {
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(DISCOVERY_PORT))
                    soTimeout = 1500
                }
                discoverySocket = sock
                val buf = ByteArray(512)
                while (discoverySocket == sock && !sock.isClosed) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        sock.receive(pkt)
                        val str = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val o = JSONObject(str)
                        if (o.optString("type") == "PP2_ROOM") {
                            val code = o.optString("code", "")
                            if (code.isEmpty()) continue
                            val info = LanRoomInfo(
                                roomCode = code,
                                hostIp = pkt.address?.hostAddress ?: o.optString("ip"),
                                hostName = o.optString("host", "Host"),
                                levelNumber = o.optInt("lvl", 1),
                                mode = GameMode.entries.firstOrNull { it.name == o.optString("mode") } ?: GameMode.CRAZY_RACE,
                                playerCount = o.optInt("cnt", 1),
                                maxPlayers = MAX_PLAYERS
                            )
                            discoveredMap[code] = info
                            _discoveredRooms.value = discoveredMap.values.toList()
                        }
                    } catch (_: SocketTimeoutException) {
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun stopDiscovery() {
        try { discoverySocket?.close() } catch (_: Exception) {}
        discoverySocket = null
    }

    fun hostRoom(hostName: String, custom: PlayerCustomization, levelNumber: Int, mode: GameMode) {
        leaveRoom()
        active = true
        _isHost.value = true
        val code = generateRoomCode()
        val ip = getLocalIpAddress()
        val hostPeer = LanPeerState(
            id = localPeerId,
            name = hostName,
            characterId = custom.characterId,
            colorHex = custom.bodyColorHex,
            isHost = true
        )
        peerMap.clear()
        peerMap[localPeerId] = hostPeer
        _peers.value = listOf(hostPeer)
        _currentRoom.value = LanRoomInfo(code, ip, hostName, levelNumber, mode, 1, MAX_PLAYERS)
        _statusMessage.value = "Hosting $code on $ip"

        startUdpStateLoop()

        // TCP Accept loop
        thread(isDaemon = true, name = "PP2-HostTCP") {
            try {
                val ss = ServerSocket(CONTROL_PORT)
                serverSocket = ss
                while (active && !ss.isClosed) {
                    val client = ss.accept()
                    handleClientConnection(client, code)
                }
            } catch (e: Exception) {
                if (active) _statusMessage.value = "Host error: ${e.message}"
            }
        }

        // UDP Broadcast heartbeat so nearby phones discover this room
        thread(isDaemon = true, name = "PP2-HostBeacon") {
            try {
                val bs = DatagramSocket().apply { broadcast = true }
                while (active) {
                    val r = _currentRoom.value ?: break
                    val json = JSONObject().apply {
                        put("type", "PP2_ROOM")
                        put("code", r.roomCode)
                        put("ip", ip)
                        put("host", r.hostName)
                        put("lvl", r.levelNumber)
                        put("mode", r.mode.name)
                        put("cnt", peerMap.size)
                    }.toString().toByteArray(Charsets.UTF_8)
                    val pkt = DatagramPacket(json, json.size, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT)
                    try { bs.send(pkt) } catch (_: Exception) {}
                    Thread.sleep(1000)
                }
                bs.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun handleClientConnection(socket: Socket, roomCode: String) {
        thread(isDaemon = true, name = "PP2-ClientHandler") {
            var pid = ""
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)
                val first = reader.readLine() ?: return@thread
                val req = JSONObject(first)
                if (req.optString("type") != "JOIN") return@thread
                val codeReq = req.optString("code")
                if (codeReq.isNotBlank() && !codeReq.equals(roomCode, ignoreCase = true)) {
                    writer.println(JSONObject().put("type", "ERROR").put("msg", "Invalid room code").toString())
                    socket.close()
                    return@thread
                }
                if (peerMap.size >= MAX_PLAYERS) {
                    writer.println(JSONObject().put("type", "ERROR").put("msg", "Room full (16/16)").toString())
                    socket.close()
                    return@thread
                }
                pid = req.optString("id", "")
                if (pid.isEmpty()) return@thread
                val peer = LanPeerState(
                    id = pid,
                    name = req.optString("name", "Player"),
                    characterId = req.optString("char", "momo"),
                    colorHex = req.optLong("color", 0xFFFF7A29),
                    isHost = false
                )
                peerMap[pid] = peer
                peerIps[pid] = socket.inetAddress
                clientWriters[pid] = writer
                broadcastRoster()

                while (active && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val msg = JSONObject(line)
                    if (msg.optString("type") == "FINISH") {
                        val ft = msg.optDouble("t", -1.0).toFloat()
                        peerMap[pid]?.let {
                            val updated = it.copy(finishTime = ft, animState = 4)
                            peerMap[pid] = updated
                            onPeerStateUpdate(updated)
                        }
                        broadcastTcp(line)
                    }
                }
            } catch (_: Exception) {
            } finally {
                if (pid.isNotEmpty()) {
                    peerMap.remove(pid)
                    peerIps.remove(pid)
                    clientWriters.remove(pid)
                    broadcastRoster()
                }
                try { socket.close() } catch (_: Exception) {}
            }
        }
    }

    fun joinRoomByIp(hostIp: String, roomCode: String, name: String, custom: PlayerCustomization) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isEmpty()) {
            _statusMessage.value = "Please enter a valid Host IP"
            return
        }
        leaveRoom()
        active = true
        _isHost.value = false
        _statusMessage.value = "Connecting to $cleanIp..."
        startUdpStateLoop()

        thread(isDaemon = true, name = "PP2-JoinTCP") {
            try {
                val addr = InetAddress.getByName(cleanIp)
                hostAddress = addr
                val sock = Socket()
                sock.connect(InetSocketAddress(addr, CONTROL_PORT), 4000)
                clientSocket = sock
                val writer = PrintWriter(sock.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                writer.println(
                    JSONObject().apply {
                        put("type", "JOIN")
                        put("code", roomCode.trim().uppercase())
                        put("id", localPeerId)
                        put("name", name)
                        put("char", custom.characterId)
                        put("color", custom.bodyColorHex)
                    }.toString()
                )
                _statusMessage.value = "Joined room!"
                while (active && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val msg = JSONObject(line)
                    when (msg.optString("type")) {
                        "ERROR" -> {
                            _statusMessage.value = msg.optString("msg", "Join failed")
                            leaveRoom()
                            return@thread
                        }
                        "ROSTER" -> {
                            val arr = msg.optJSONArray("peers") ?: continue
                            val list = mutableListOf<LanPeerState>()
                            for (i in 0 until arr.length()) {
                                val p = arr.optJSONObject(i) ?: continue
                                val id = p.optString("id", "")
                                if (id.isEmpty()) continue
                                list.add(
                                    LanPeerState(
                                        id = id,
                                        name = p.optString("name", "Player"),
                                        characterId = p.optString("char", "momo"),
                                        colorHex = p.optLong("color", 0xFF00D4FF),
                                        isHost = p.optBoolean("host", false)
                                    )
                                )
                            }
                            _peers.value = list
                            _currentRoom.value = LanRoomInfo(
                                roomCode = msg.optString("code", roomCode),
                                hostIp = cleanIp,
                                hostName = list.firstOrNull { it.isHost }?.name ?: "Host",
                                levelNumber = msg.optInt("lvl", 1),
                                mode = GameMode.entries.firstOrNull { it.name == msg.optString("mode") } ?: GameMode.CRAZY_RACE,
                                playerCount = list.size,
                                maxPlayers = MAX_PLAYERS
                            )
                        }
                        "START" -> {
                            val lvl = msg.optInt("lvl", 1)
                            val mode = GameMode.entries.firstOrNull { it.name == msg.optString("mode") } ?: GameMode.CRAZY_RACE
                            val offset = msg.optDouble("offset", 0.0).toFloat()
                            matchStartedAtMs = System.currentTimeMillis()
                            onMatchStartFromHost(lvl, mode, _peers.value, offset)
                        }
                        "FINISH" -> {
                            val pid = msg.optString("id")
                            val ft = msg.optDouble("t", -1.0).toFloat()
                            _peers.value.firstOrNull { it.id == pid }?.let {
                                onPeerStateUpdate(it.copy(finishTime = ft, animState = 4))
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (active) _statusMessage.value = "Could not connect: ${e.message}"
                active = false
            }
        }
    }

    fun startHostedMatch() {
        val room = _currentRoom.value ?: return
        if (!_isHost.value) return
        matchStartedAtMs = System.currentTimeMillis()
        val msg = JSONObject().apply {
            put("type", "START")
            put("lvl", room.levelNumber)
            put("mode", room.mode.name)
            put("offset", 0.0)
        }.toString()
        broadcastTcp(msg)
        onMatchStartFromHost(room.levelNumber, room.mode, peerMap.values.toList(), 0f)
    }

    fun sendLocalState(x: Float, y: Float, z: Float, yaw: Float, vx: Float, vy: Float, vz: Float, animState: Int) {
        if (!active || sendExecutor.isShutdown) return
        val sock = stateSocket ?: return
        val json = JSONObject().apply {
            put("id", localPeerId)
            put("x", x.toDouble()); put("y", y.toDouble()); put("z", z.toDouble())
            put("yaw", yaw.toDouble())
            put("vx", vx.toDouble()); put("vy", vy.toDouble()); put("vz", vz.toDouble())
            put("a", animState)
        }.toString().toByteArray(Charsets.UTF_8)

        try {
            sendExecutor.execute {
                try {
                    if (!active || sock.isClosed) return@execute
                    if (_isHost.value) {
                        peerIps.values.forEach { ip ->
                            sock.send(DatagramPacket(json, json.size, ip, STATE_PORT))
                        }
                    } else {
                        hostAddress?.let { ip ->
                            sock.send(DatagramPacket(json, json.size, ip, STATE_PORT))
                        }
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    fun sendFinish(timeSec: Float) {
        if (!active || sendExecutor.isShutdown) return
        val line = JSONObject().apply {
            put("type", "FINISH")
            put("id", localPeerId)
            put("t", timeSec.toDouble())
        }.toString()
        try {
            sendExecutor.execute {
                if (_isHost.value) broadcastTcp(line)
                else try { clientSocket?.getOutputStream()?.let { PrintWriter(it, true).println(line) } } catch (_: Exception) {}
            }
        } catch (_: Exception) {
        }
    }

    private fun startUdpStateLoop() {
        try { stateSocket?.close() } catch (_: Exception) {}
        stateSocket = null
        thread(isDaemon = true, name = "PP2-UdpSync") {
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(STATE_PORT))
                }
                stateSocket = sock
                val buf = ByteArray(512)
                while (active && !sock.isClosed) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        sock.receive(pkt)
                        val s = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val o = JSONObject(s)
                        val pid = o.optString("id", "")
                        if (pid.isEmpty() || pid == localPeerId) continue
                        val peer = (_peers.value.firstOrNull { it.id == pid } ?: LanPeerState(pid, "Player", "momo", 0xFF00D4FF, false)).copy(
                            x = o.optDouble("x", 0.0).toFloat(),
                            y = o.optDouble("y", 2.0).toFloat(),
                            z = o.optDouble("z", 0.0).toFloat(),
                            yaw = o.optDouble("yaw", 0.0).toFloat(),
                            vx = o.optDouble("vx", 0.0).toFloat(),
                            vy = o.optDouble("vy", 0.0).toFloat(),
                            vz = o.optDouble("vz", 0.0).toFloat(),
                            animState = o.optInt("a", 0)
                        )
                        onPeerStateUpdate(peer)
                        if (_isHost.value) {
                            peerIps.forEach { (otherId, addr) ->
                                if (otherId != pid) {
                                    try { sock.send(DatagramPacket(pkt.data, pkt.length, addr, STATE_PORT)) } catch (_: Exception) {}
                                }
                            }
                        }
                    } catch (_: Exception) {
                        if (!active || sock.isClosed) break
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun broadcastRoster() {
        val list = peerMap.values.toList()
        _peers.value = list
        val room = _currentRoom.value?.copy(playerCount = list.size)
        _currentRoom.value = room
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("char", p.characterId)
                    put("color", p.colorHex)
                    put("host", p.isHost)
                }
            )
        }
        val msg = JSONObject().apply {
            put("type", "ROSTER")
            put("code", room?.roomCode ?: "")
            put("lvl", room?.levelNumber ?: 1)
            put("mode", room?.mode?.name ?: GameMode.CRAZY_RACE.name)
            put("peers", arr)
        }.toString()
        broadcastTcp(msg)
    }

    private fun broadcastTcp(msg: String) {
        clientWriters.values.forEach { w ->
            try { w.println(msg) } catch (_: Exception) {}
        }
    }

    fun leaveRoom() {
        active = false
        _isHost.value = false
        try { serverSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        try { stateSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        clientSocket = null
        stateSocket = null
        hostAddress = null
        clientWriters.clear()
        peerMap.clear()
        peerIps.clear()
        _peers.value = emptyList()
        _currentRoom.value = null
        _statusMessage.value = "Not connected"
    }

    fun shutdown() {
        stopDiscovery()
        leaveRoom()
        try { sendExecutor.shutdownNow() } catch (_: Exception) {}
    }
}
