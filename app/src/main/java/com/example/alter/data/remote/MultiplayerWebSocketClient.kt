package com.example.alter.data.remote

import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.world.PeerPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class IncomingWorldMutation(val kind: String, val cardId: String, val actorName: String, val scope: String = "region", val expiresAtMs: Long = 0L)

enum class MultiplayerConnectionState {
    OFFLINE_LOCAL, CONNECTING, CONNECTED, RECONNECTING, ERROR
}

class MultiplayerWebSocketClient(private val scope: CoroutineScope) {

    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var activeUrl: String = ""
    private var activeToken: String = ""
    private var activeWorldId: String = "prime_alpha"
    private var activeUsername: String = "Player"
    private var reconnectAttempt = 0
    private var shouldReconnect = false

    private val _connectionState = MutableStateFlow(MultiplayerConnectionState.OFFLINE_LOCAL)
    val connectionState: StateFlow<MultiplayerConnectionState> = _connectionState.asStateFlow()

    private val _peers = MutableStateFlow<Map<String, PeerPlayer>>(emptyMap())
    val peers: StateFlow<Map<String, PeerPlayer>> = _peers.asStateFlow()

    private val _worldMutations = MutableSharedFlow<IncomingWorldMutation>(extraBufferCapacity = 64)
    val worldMutations: SharedFlow<IncomingWorldMutation> = _worldMutations.asSharedFlow()

    private val _serverLog = MutableStateFlow("Offline local sandbox — connect a custom multiplayer server under Settings > Advanced.")
    val serverLog: StateFlow<String> = _serverLog.asStateFlow()

    fun connect(wsUrl: String, authToken: String, worldId: String, username: String = "Player") {
        if (wsUrl.isBlank() || (!wsUrl.startsWith("ws://") && !wsUrl.startsWith("wss://"))) {
            _connectionState.value = MultiplayerConnectionState.OFFLINE_LOCAL
            _serverLog.value = "Multiplayer server address not set — playing in local mode."
            return
        }
        activeUrl = wsUrl.trim()
        activeToken = authToken
        activeWorldId = worldId
        activeUsername = username.take(24)
        shouldReconnect = true
        reconnectAttempt = 0
        openSocket()
    }

    private fun openSocket() {
        _connectionState.value = if (reconnectAttempt == 0) MultiplayerConnectionState.CONNECTING else MultiplayerConnectionState.RECONNECTING
        val request = Request.Builder().url(activeUrl).build()
        webSocket?.close(1000, "Reconnect")
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                _connectionState.value = MultiplayerConnectionState.CONNECTED
                _serverLog.value = "Authoritative server connected ($activeWorldId)."
                val authJson = JSONObject()
                    .put("type", "auth")
                    .put("token", activeToken)
                    .put("worldId", activeWorldId)
            .put("username", activeUsername)
                webSocket.send(authJson.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val json = JSONObject(text)
                    when (json.optString("type")) {
                        "peer_move" -> {
                            val pid = json.getString("playerId")
                            val peer = PeerPlayer(
                                id = pid,
                                username = json.optString("username", "Architect"),
                                position = Vec3(
                                    json.optDouble("x").toFloat(),
                                    json.optDouble("y").toFloat(),
                                    json.optDouble("z").toFloat()
                                ),
                                yawDegrees = json.optDouble("yaw").toFloat()
                            )
                            _peers.value = _peers.value + (pid to peer)
                        }
                        "peer_leave" -> {
                            val pid = json.getString("playerId")
                            _peers.value = _peers.value - pid
                        }
                        "world_snapshot" -> {
                            val cards = json.optJSONArray("activeCards")
                            if (cards != null) for (i in 0 until cards.length()) {
                                val item = cards.optJSONObject(i) ?: continue
                                _worldMutations.tryEmit(IncomingWorldMutation(
                                    "card_activate", item.optString("cardId"),
                                    item.optString("actorName", "Another player"),
                                    item.optString("scope", "region"), item.optLong("expiresAt", 0L)
                                ))
                            }
                        }
                        "world_mutation" -> {
                            val mutation = json.optJSONObject("mutation") ?: JSONObject()
                            _worldMutations.tryEmit(IncomingWorldMutation(
                                mutation.optString("kind"),
                                mutation.optString("cardId", mutation.optString("summary")),
                                json.optString("actorName", "Another player"),
                                mutation.optString("scope", "region"), mutation.optLong("expiresAt", 0L)
                            ))
                        }
                        "error" -> {
                            _serverLog.value = "Server notice: ${json.optString("code")}"
                        }
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _serverLog.value = "Connection lost (${t.message ?: "network"}). Retrying..."
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (!shouldReconnect) {
            _connectionState.value = MultiplayerConnectionState.OFFLINE_LOCAL
            return
        }
        reconnectAttempt++
        if (reconnectAttempt > 5) {
            _connectionState.value = MultiplayerConnectionState.ERROR
            return
        }
        _connectionState.value = MultiplayerConnectionState.RECONNECTING
        scope.launch(Dispatchers.IO) {
            delay(1000L * reconnectAttempt)
            if (shouldReconnect) openSocket()
        }
    }

    fun sendPlayerMove(pos: Vec3, yaw: Float) {
        val ws = webSocket ?: return
        if (_connectionState.value != MultiplayerConnectionState.CONNECTED) return
        val packet = JSONObject()
            .put("type", "move")
            .put("x", pos.x)
            .put("y", pos.y)
            .put("z", pos.z)
            .put("yaw", yaw)
        ws.send(packet.toString())
    }

    fun sendWorldMutation(
        kind: String,
        payloadSummary: String,
        scope: String = "region",
        durationSeconds: Int = 60
    ) {
        val ws = webSocket ?: return
        if (_connectionState.value != MultiplayerConnectionState.CONNECTED) return
        val packet = JSONObject()
            .put("type", "world_mutation")
            .put("mutation", JSONObject()
                .put("kind", kind)
                .put("summary", payloadSummary)
                .put("cardId", payloadSummary)
                .put("scope", scope)
                .put("durationSeconds", durationSeconds.coerceIn(1, 86400)))
        ws.send(packet.toString())
    }

    fun disconnect() {
        shouldReconnect = false
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _peers.value = emptyMap()
        _connectionState.value = MultiplayerConnectionState.OFFLINE_LOCAL
    }
}
