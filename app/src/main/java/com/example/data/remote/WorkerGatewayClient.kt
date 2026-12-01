package com.example.data.remote

import com.example.data.model.DeviceConnectionType
import com.example.data.model.DeviceNode
import com.example.data.model.DeviceSessionState
import com.example.data.model.RemoteGatewayStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Connects to a user-configured distributed Android Emulator / Appium Worker Gateway API
 * (e.g., GET {endpoint}/devices returning JSON array or { devices: [...] }).
 * Never fabricates online workers if unreachable or unconfigured.
 */
class WorkerGatewayClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun probeAndFetchDevices(endpointUrl: String): RemoteGatewayStatus =
        withContext(Dispatchers.IO) {
            val clean = endpointUrl.trim().trimEnd('/')
            if (clean.isBlank()) {
                return@withContext RemoteGatewayStatus(
                    configured = false,
                    connected = false,
                    message = "No remote worker gateway configured (Local Engine active)"
                )
            }
            if (!clean.startsWith("https://") && !clean.startsWith("http://")) {
                return@withContext RemoteGatewayStatus(
                    configured = true,
                    connected = false,
                    message = "Invalid gateway URL scheme (must start with https:// or http://)"
                )
            }

            try {
                val request = Request.Builder()
                    .url("$clean/devices")
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext RemoteGatewayStatus(
                            configured = true,
                            connected = false,
                            message = "Worker gateway returned HTTP ${response.code}"
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val devices = parseWorkerDevices(body)
                    RemoteGatewayStatus(
                        configured = true,
                        connected = true,
                        message = "Connected to worker gateway (${devices.size} remote devices)",
                        remoteDevices = devices
                    )
                }
            } catch (e: Exception) {
                RemoteGatewayStatus(
                    configured = true,
                    connected = false,
                    message = "Gateway unreachable: ${e.localizedMessage ?: "Connection failed"}"
                )
            }
        }

    private fun parseWorkerDevices(jsonText: String): List<DeviceNode> {
        if (jsonText.isBlank()) return emptyList()
        val array = try {
            val trimmed = jsonText.trim()
            if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("devices") ?: JSONArray()
            }
        } catch (_: Exception) {
            return emptyList()
        }

        val list = mutableListOf<DeviceNode>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val rawState = item.optString("status", "IDLE").uppercase()
            val state = when (rawState) {
                "RUNNING" -> DeviceSessionState.RUNNING
                "PAUSED" -> DeviceSessionState.PAUSED
                "STOPPED" -> DeviceSessionState.STOPPED
                "ERROR" -> DeviceSessionState.ERROR
                "OFFLINE" -> DeviceSessionState.OFFLINE
                else -> DeviceSessionState.IDLE
            }
            list.add(
                DeviceNode(
                    slotNumber = i + 2,
                    deviceId = item.optString("deviceId", "QF-WORKER-${i + 1}"),
                    label = item.optString("model", "Remote Android Worker"),
                    connectionType = DeviceConnectionType.REAL_REMOTE_WORKER,
                    sessionState = state,
                    currentUrl = item.optString("currentUrl", ""),
                    platform = item.optString("platform", ""),
                    countryCode = item.optString("countryCode", "US"),
                    osVersion = item.optString("osVersion", "Android")
                )
            )
        }
        return list
    }
}
