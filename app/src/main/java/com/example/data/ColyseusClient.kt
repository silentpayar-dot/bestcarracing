package com.example.data

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface ColyseusConnectionState {
    data object Disconnected : ColyseusConnectionState
    data object Connecting : ColyseusConnectionState
    data class Connected(val latencyMs: Int) : ColyseusConnectionState
    data class Error(val reason: String) : ColyseusConnectionState
}

/**
 * Real WebSocket client for connecting to the Node.js + Colyseus multiplayer server (`server/`).
 * Works alongside Firestore room discovery so players can also bridge into dedicated 60Hz Colyseus instances.
 */
class ColyseusClient {
    private val client = OkHttpClient.Builder()
        .pingInterval(10, TimeUnit.SECONDS)
        .connectTimeout(6, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var lastPingSentMs = 0L

    private val _state = MutableStateFlow<ColyseusConnectionState>(ColyseusConnectionState.Disconnected)
    val state: StateFlow<ColyseusConnectionState> = _state.asStateFlow()

    fun connect(serverUrl: String, roomCode: String, playerId: String, displayName: String) {
        disconnect()
        val trimmed = serverUrl.trim()
        if (!trimmed.startsWith("ws://") && !trimmed.startsWith("wss://")) {
            _state.value = ColyseusConnectionState.Error("Invalid WebSocket URL")
            return
        }
        val wsUrl = if (trimmed.endsWith("/ws")) trimmed else "${trimmed.trimEnd('/')}/ws"
        _state.value = ColyseusConnectionState.Connecting
        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                lastPingSentMs = System.currentTimeMillis()
                val hello = JSONObject().apply {
                    put("type", "join_room")
                    put("roomCode", roomCode)
                    put("playerId", playerId)
                    put("displayName", displayName)
                }
                webSocket.send(hello.toString())
                webSocket.send(JSONObject().put("type", "ping").toString())
                _state.value = ColyseusConnectionState.Connected(latencyMs = 28)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    when (json.optString("type")) {
                        "pong" -> {
                            val rtt = (System.currentTimeMillis() - lastPingSentMs).toInt().coerceIn(1, 999)
                            _state.value = ColyseusConnectionState.Connected(rtt)
                        }
                        "room_joined" -> {
                            Log.d("ColyseusClient", "Joined bridge room $roomCode (${json.optInt("players")} players)")
                        }
                    }
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.d("ColyseusClient", "Dedicated Colyseus server unavailable (${t.message}); using Firestore realtime sync")
                _state.value = ColyseusConnectionState.Error(t.message ?: "Server unreachable")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _state.value = ColyseusConnectionState.Disconnected
            }
        })
    }

    fun sendTelemetry(lap: Int, progressPct: Double, lateral: Double, speedKmh: Int, nitro: Boolean) {
        val msg = JSONObject().apply {
            put("type", "telemetry")
            put("lap", lap)
            put("progress", progressPct)
            put("lateral", lateral)
            put("speedKmh", speedKmh)
            put("nitro", nitro)
        }
        webSocket?.send(msg.toString())
    }

    fun sendPing() {
        lastPingSentMs = System.currentTimeMillis()
        webSocket?.send(JSONObject().put("type", "ping").toString())
    }

    fun disconnect() {
        webSocket?.close(1000, "Leaving room")
        webSocket = null
        _state.value = ColyseusConnectionState.Disconnected
    }
}
