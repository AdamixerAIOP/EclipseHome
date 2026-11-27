package com.example.core

import com.example.data.model.DeviceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

data class LanProbeResult(
    val reachable: Boolean,
    val latencyMs: Long?,
    val statusLabel: String
)

data class LanCommandResult(
    val delivered: Boolean,
    val statusCode: Int?,
    val statusLabel: String
)

object LanDeviceClient {

    const val DEFAULT_PORT = 80

    fun isValidIpv4(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 15) return false
        val parts = trimmed.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() &&
                part.length <= 3 &&
                part.all { it.isDigit() } &&
                (part.toIntOrNull()?.let { it in 0..255 } == true)
        }
    }

    fun parsePortOrDefault(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT_PORT
        val parsed = trimmed.toIntOrNull() ?: return null
        return if (parsed in 1..65535) parsed else null
    }

    suspend fun testReachability(ip: String, port: Int): LanProbeResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!isValidIpv4(cleanIp) || port !in 1..65535) {
            return@withContext LanProbeResult(
                reachable = false,
                latencyMs = null,
                statusLabel = "Invalid IPv4 or port"
            )
        }

        val startMs = System.currentTimeMillis()
        try {
            Socket().use { socket ->
                val address = InetAddress.getByName(cleanIp)
                socket.connect(InetSocketAddress(address, port), 2000)
            }
            val tcpLatency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            val httpCode = try {
                val url = URL("http://$cleanIp:$port/")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1500
                    readTimeout = 1500
                    instanceFollowRedirects = false
                }
                try {
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            val label = if (httpCode != null) {
                "Reachable • HTTP $httpCode (${tcpLatency}ms)"
            } else {
                "Reachable • TCP ${tcpLatency}ms"
            }
            LanProbeResult(reachable = true, latencyMs = tcpLatency, statusLabel = label)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LanProbeResult(
                reachable = false,
                latencyMs = null,
                statusLabel = "Unreachable (${e.localizedMessage ?: e.javaClass.simpleName})"
            )
        }
    }

    suspend fun sendDeviceCommand(
        ip: String,
        port: Int,
        deviceName: String,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): LanCommandResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!isValidIpv4(cleanIp) || port !in 1..65535) {
            return@withContext LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Invalid LAN endpoint"
            )
        }

        val toolsJson = JsonObject(tools.mapValues { JsonPrimitive(it.value) })
        val payload = JsonObject(
            mapOf(
                "device" to JsonPrimitive(deviceName),
                "type" to JsonPrimitive(deviceType.name),
                "powerOn" to JsonPrimitive(powerOn),
                "numericValue" to JsonPrimitive(numericValue),
                "tools" to toolsJson
            )
        ).toString()

        var conn: HttpURLConnection? = null
        try {
            val url = URL("http://$cleanIp:$port/api/eclipse/command")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 3000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            val code = conn.responseCode
            if (code in 200..299) {
                LanCommandResult(
                    delivered = true,
                    statusCode = code,
                    statusLabel = "LAN HTTP $code OK"
                )
            } else {
                LanCommandResult(
                    delivered = false,
                    statusCode = code,
                    statusLabel = "LAN HTTP $code"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "LAN send failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        } finally {
            conn?.disconnect()
        }
    }
}
