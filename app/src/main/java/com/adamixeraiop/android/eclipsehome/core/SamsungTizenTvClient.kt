package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

enum class SamsungTvKey(val keyCode: String, val label: String) {
    POWER("KEY_POWER", "Power"),
    POWER_OFF("KEY_POWEROFF", "Power Off"),
    VOL_UP("KEY_VOLUP", "Vol +"),
    VOL_DOWN("KEY_VOLDOWN", "Vol −"),
    MUTE("KEY_MUTE", "Mute"),
    CH_UP("KEY_CHUP", "CH +"),
    CH_DOWN("KEY_CHDOWN", "CH −"),
    CH_LIST("KEY_CH_LIST", "Channels"),
    UP("KEY_UP", "Up"),
    DOWN("KEY_DOWN", "Down"),
    LEFT("KEY_LEFT", "Left"),
    RIGHT("KEY_RIGHT", "Right"),
    ENTER("KEY_ENTER", "OK"),
    RETURN("KEY_RETURN", "Back"),
    HOME("KEY_HOME", "Home"),
    MENU("KEY_MENU", "Menu"),
    INFO("KEY_INFO", "Info"),
    EXIT("KEY_EXIT", "Exit"),
    SOURCE("KEY_SOURCE", "Source"),
    TV("KEY_TV", "Live TV"),
    HDMI1("KEY_HDMI1", "HDMI 1"),
    HDMI2("KEY_HDMI2", "HDMI 2"),
    HDMI3("KEY_HDMI3", "HDMI 3"),
    HDMI4("KEY_HDMI4", "HDMI 4"),
    PLAY("KEY_PLAY", "Play"),
    PAUSE("KEY_PAUSE", "Pause"),
    STOP("KEY_STOP", "Stop"),
    REWIND("KEY_REWIND", "Rewind"),
    FF("KEY_FF", "Fast Fwd");

    companion object {
        fun fromRawOrLabel(raw: String?): SamsungTvKey? {
            val clean = raw?.trim()?.uppercase(Locale.US).orEmpty()
            if (clean.isBlank()) return null
            return entries.firstOrNull { it.keyCode == clean || it.name == clean }
                ?: when (clean) {
                    "OK" -> ENTER
                    "BACK" -> RETURN
                    "HDMI 1" -> HDMI1
                    "HDMI 2" -> HDMI2
                    "HDMI 3" -> HDMI3
                    "HDMI 4" -> HDMI4
                    "APPS" -> HOME
                    "CAST" -> SOURCE
                    "LIVE TV" -> TV
                    "PLAY_PAUSE" -> PLAY
                    "VOL+" -> VOL_UP
                    "VOL-" -> VOL_DOWN
                    "CH+" -> CH_UP
                    "CH-" -> CH_DOWN
                    else -> null
                }
        }
    }
}

enum class SamsungTvApp(val appId: String, val label: String) {
    YOUTUBE("111299001912", "YouTube"),
    NETFLIX("3201907018807", "Netflix"),
    PRIME_VIDEO("3201910019365", "Prime Video"),
    DISNEY_PLUS("3201901017640", "Disney+"),
    BROWSER("org.tizen.browser", "Browser"),
    SMART_THINGS("com.samsung.tv.smartthings", "SmartThings");

    companion object {
        fun fromAppId(raw: String?): SamsungTvApp? =
            entries.firstOrNull { it.appId == raw?.trim() || it.label.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class SamsungTvInfo(
    val ip: String,
    val name: String,
    val modelName: String,
    val wifiMac: String,
    val powerState: String,
    val osName: String,
    val tokenAuthSupported: Boolean
) {
    val isAwake: Boolean
        get() = powerState.isBlank() || powerState.equals("on", ignoreCase = true)
}

data class SamsungPairingResult(
    val paired: Boolean,
    val tokenSaved: Boolean,
    val statusLabel: String,
    val usedPort: Int? = null
)

data class SamsungCommandResult(
    val delivered: Boolean,
    val statusLabel: String,
    val wokeTv: Boolean = false,
    val needsPairing: Boolean = false
)

/**
 * Device-local private store for Samsung Tizen TV pairing tokens.
 * Raw auth tokens stay on-device (MODE_PRIVATE) and are never uploaded to Firestore.
 */
object SamsungTvTokenStore {
    private const val PREFS_NAME = "eclipse_samsung_tv_tokens"

    private fun keyForHost(ip: String, mac: String): String {
        val normMac = mac.trim().uppercase(Locale.US).replace("-", ":")
        return if (LanDeviceClient.isValidMac(normMac)) "mac_$normMac" else "ip_${ip.trim()}"
    }

    fun saveToken(context: Context, ip: String, mac: String, token: String) {
        val clean = token.trim()
        if (clean.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putString(keyForHost(ip, mac), clean)
        if (ip.isNotBlank()) editor.putString("ip_${ip.trim()}", clean)
        editor.apply()
    }

    fun readToken(context: Context, ip: String, mac: String): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(keyForHost(ip, mac), null)
            ?: prefs.getString("ip_${ip.trim()}", null)
            ?: ""
    }

    fun clearToken(context: Context, ip: String, mac: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        editor.remove(keyForHost(ip, mac))
        if (ip.isNotBlank()) editor.remove("ip_${ip.trim()}")
        editor.apply()
    }

    fun hasToken(context: Context, ip: String, mac: String): Boolean =
        readToken(context, ip, mac).isNotBlank()
}

object SamsungTizenTvClient {
    private const val TAG = "EclipseSamsungTv"
    const val DEFAULT_SECURE_PORT = 8002
    const val LEGACY_WS_PORT = 8001
    private const val APP_NAME = "EclipseHome"
    private const val WAKE_POLL_TIMEOUT_MS = 18_000L
    private const val WAKE_POLL_INTERVAL_MS = 1_500L

    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun isPrivateLanIpv4(raw: String): Boolean {
        if (!LanDeviceClient.isValidIpv4(raw)) return false
        val parts = raw.trim().split('.').map { it.toInt() }
        return when {
            parts[0] == 10 -> true
            parts[0] == 192 && parts[1] == 168 -> true
            parts[0] == 172 && parts[1] in 16..31 -> true
            parts[0] == 127 -> true
            else -> false
        }
    }

    private val base64Alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encodeAppNameBase64(appName: String = APP_NAME): String {
        val bytes = appName.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(base64Alphabet[(triple shr 18) and 0x3F])
            out.append(base64Alphabet[(triple shr 12) and 0x3F])
            out.append(if (i + 1 < bytes.size) base64Alphabet[(triple shr 6) and 0x3F] else '=')
            out.append(if (i + 2 < bytes.size) base64Alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun buildWebSocketUrl(
        host: String,
        port: Int = DEFAULT_SECURE_PORT,
        useTls: Boolean = (port == DEFAULT_SECURE_PORT),
        appName: String = APP_NAME,
        token: String = ""
    ): String {
        val scheme = if (useTls) "wss" else "ws"
        val encodedName = encodeAppNameBase64(appName)
        val tokenParam = if (token.isNotBlank()) "&token=${token.trim()}" else ""
        return "$scheme://${host.trim()}:$port/api/v2/channels/samsung.remote.control?name=$encodedName$tokenParam"
    }

    fun buildRemoteKeyPayload(keyCode: String): String = buildJsonObject {
        put("method", "ms.remote.control")
        put("params", buildJsonObject {
            put("Cmd", "Click")
            put("DataOfCmd", keyCode.trim())
            put("Option", "false")
            put("TypeOfRemote", "SendRemoteKey")
        })
    }.toString()

    fun buildAppLaunchPayload(appId: String, actionType: String = "DEEP_LINK"): String = buildJsonObject {
        put("method", "ms.channel.emit")
        put("params", buildJsonObject {
            put("event", "ed.apps.launch")
            put("to", "host")
            put("data", buildJsonObject {
                put("appId", appId.trim())
                put("action_type", actionType)
            })
        })
    }.toString()

    fun parseTvInfoJson(rawJson: String, fallbackIp: String): SamsungTvInfo? {
        return try {
            val root = jsonParser.parseToJsonElement(rawJson).jsonObject
            val device = root["device"]?.jsonObject ?: return null
            val name = root["name"]?.jsonPrimitive?.contentOrNull
                ?: device["name"]?.jsonPrimitive?.contentOrNull
                ?: "Samsung TV"
            val modelName = device["modelName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val wifiMac = device["wifiMac"]?.jsonPrimitive?.contentOrNull.orEmpty()
                .takeIf { LanDeviceClient.isValidMac(it) }.orEmpty()
            val powerState = device["PowerState"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val osName = device["OS"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val tokenAuth = device["TokenAuthSupport"]?.jsonPrimitive?.contentOrNull
                ?.equals("true", ignoreCase = true) == true
            SamsungTvInfo(
                ip = fallbackIp.trim(),
                name = name.ifBlank { "Samsung Smart TV" },
                modelName = modelName,
                wifiMac = wifiMac,
                powerState = powerState,
                osName = osName,
                tokenAuthSupported = tokenAuth
            )
        } catch (_: Exception) {
            null
        }
    }

    fun extractTokenFromChannelMessage(rawMessage: String): String? {
        return try {
            val root = jsonParser.parseToJsonElement(rawMessage).jsonObject
            val event = root["event"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (event == "ms.channel.connect") {
                root["data"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isUnauthorizedEvent(rawMessage: String): Boolean {
        return try {
            val root = jsonParser.parseToJsonElement(rawMessage).jsonObject
            val event = root["event"]?.jsonPrimitive?.contentOrNull.orEmpty()
            event == "ms.channel.unauthorized" || event == "ms.channel.timeOut"
        } catch (_: Exception) {
            false
        }
    }

    fun isChannelConnectedEvent(rawMessage: String): Boolean {
        return try {
            val root = jsonParser.parseToJsonElement(rawMessage).jsonObject
            root["event"]?.jsonPrimitive?.contentOrNull == "ms.channel.connect"
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Scoped OkHttpClient trusting self-signed certificates ONLY for the configured
     * private local-LAN Samsung TV IP on its remote control WebSocket port.
     */
    private fun buildScopedTvClient(targetIp: String): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(3500, TimeUnit.MILLISECONDS)

        if (isPrivateLanIpv4(targetIp)) {
            val trustManager = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sslContext = SSLContext.getInstance("TLS").apply {
                init(null, arrayOf(trustManager), SecureRandom())
            }
            builder.sslSocketFactory(sslContext.socketFactory, trustManager)
            builder.hostnameVerifier { hostname, _ ->
                hostname.equals(targetIp.trim(), ignoreCase = true)
            }
        }
        return builder.build()
    }

    suspend fun probeTvInfo(ip: String): SamsungTvInfo? = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!LanDeviceClient.isValidIpv4(cleanIp)) return@withContext null
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("http://$cleanIp:$LEGACY_WS_PORT/api/v2/").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1500
                readTimeout = 1800
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText().take(4096) }
                parseTvInfoJson(body, cleanIp)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun discoverSamsungTvsSsdp(timeoutMs: Int = 2200): List<SamsungTvInfo> = withContext(Dispatchers.IO) {
        val discoveredIps = linkedSetOf<String>()
        val searchTargets = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:dial-multiscreen-org:service:dial:1"
        )
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 450
            }
            val group = InetAddress.getByName("239.255.255.250")
            for (st in searchTargets) {
                val query = buildString {
                    append("M-SEARCH * HTTP/1.1\r\n")
                    append("HOST: 239.255.255.250:1900\r\n")
                    append("MAN: \"ssdp:discover\"\r\n")
                    append("MX: 2\r\n")
                    append("ST: $st\r\n\r\n")
                }.toByteArray(Charsets.UTF_8)
                runCatching {
                    socket.send(DatagramPacket(query, query.size, group, 1900))
                }
            }

            val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(800, 5000)
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val host = packet.address?.hostAddress.orEmpty()
                    if (isPrivateLanIpv4(host)) {
                        discoveredIps.add(host)
                    }
                    val resp = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val locMatch = Regex("(?im)^LOCATION:\\s*https?://([0-9.]+)").find(resp)
                    val locIp = locMatch?.groupValues?.getOrNull(1).orEmpty()
                    if (isPrivateLanIpv4(locIp)) {
                        discoveredIps.add(locIp)
                    }
                } catch (_: Exception) {
                    // Timeout tick; continue until deadline
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "SSDP scan failed: ${e.message}")
        } finally {
            runCatching { socket?.close() }
        }

        val results = mutableListOf<SamsungTvInfo>()
        for (ip in discoveredIps.take(12)) {
            val info = probeTvInfo(ip)
            if (info != null) {
                results.add(info)
            }
        }
        results
    }

    suspend fun pairTv(
        context: Context,
        ip: String,
        port: Int = DEFAULT_SECURE_PORT,
        macAddress: String = "",
        onProgress: (String) -> Unit = {}
    ): SamsungPairingResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!LanDeviceClient.isValidIpv4(cleanIp)) {
            return@withContext SamsungPairingResult(false, false, "Enter a valid TV IPv4 address first")
        }
        val candidates = if (port == LEGACY_WS_PORT) {
            listOf(LEGACY_WS_PORT to false)
        } else {
            listOf(port to (port != LEGACY_WS_PORT), LEGACY_WS_PORT to false)
        }

        var lastError = "Could not reach Samsung TV at $cleanIp"
        for ((tryPort, useTls) in candidates) {
            onProgress("Waiting for Allow on TV ($cleanIp:$tryPort)…")
            val result = openAndAwaitChannel(
                ip = cleanIp,
                port = tryPort,
                useTls = useTls,
                token = "",
                timeoutMs = 25_000L,
                payloadToSend = null
            )
            if (result.connected) {
                val newToken = result.receivedToken.orEmpty()
                if (newToken.isNotBlank()) {
                    SamsungTvTokenStore.saveToken(context, cleanIp, macAddress, newToken)
                }
                return@withContext SamsungPairingResult(
                    paired = true,
                    tokenSaved = newToken.isNotBlank(),
                    statusLabel = if (newToken.isNotBlank()) "Paired with Samsung TV OK" else "Connected to Samsung TV OK",
                    usedPort = tryPort
                )
            }
            if (result.unauthorized) {
                return@withContext SamsungPairingResult(
                    paired = false,
                    tokenSaved = false,
                    statusLabel = "Denied on TV — tap Allow on your TV screen and retry"
                )
            }
            lastError = result.errorMessage ?: lastError
        }
        SamsungPairingResult(false, false, lastError)
    }

    suspend fun sendPowerCommand(
        context: Context,
        ip: String,
        port: Int,
        powerOn: Boolean,
        macAddress: String,
        onProgress: (String) -> Unit = {}
    ): SamsungCommandResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        val info = probeTvInfo(cleanIp)
        if (powerOn) {
            if (info != null && info.isAwake) {
                return@withContext SamsungCommandResult(true, "Samsung TV is already ON")
            }
            if (info != null && !info.isAwake) {
                return@withContext sendSinglePayload(
                    context = context,
                    ip = cleanIp,
                    port = port,
                    macAddress = macAddress,
                    payload = buildRemoteKeyPayload(SamsungTvKey.POWER.keyCode),
                    successLabel = "Sent Power ON OK",
                    wakeIfOff = true,
                    onProgress = onProgress
                )
            }
            if (!LanDeviceClient.isValidMac(macAddress)) {
                return@withContext SamsungCommandResult(
                    false,
                    "TV is off — add the TV MAC address to enable Wake-on-LAN"
                )
            }
            onProgress("Waking Samsung TV via Wake-on-LAN…")
            val wolRes = LanDeviceClient.sendWakeOnLanPacket(cleanIp, macAddress)
            if (!wolRes.delivered) {
                return@withContext SamsungCommandResult(false, wolRes.statusLabel)
            }
            val woke = waitForTvAwake(cleanIp, macAddress, onProgress)
            return@withContext if (woke) {
                SamsungCommandResult(true, "Woke Samsung TV via Wake-on-LAN OK", wokeTv = true)
            } else {
                SamsungCommandResult(true, "Wake-on-LAN packet sent (TV still booting)", wokeTv = true)
            }
        } else {
            if (info == null) {
                return@withContext SamsungCommandResult(true, "Samsung TV already offline/standby")
            }
            val offRes = sendSinglePayload(
                context = context,
                ip = cleanIp,
                port = port,
                macAddress = macAddress,
                payload = buildRemoteKeyPayload(SamsungTvKey.POWER_OFF.keyCode),
                successLabel = "Sent Power OFF OK",
                wakeIfOff = false,
                onProgress = onProgress
            )
            if (offRes.delivered || offRes.needsPairing) {
                offRes
            } else {
                sendSinglePayload(
                    context = context,
                    ip = cleanIp,
                    port = port,
                    macAddress = macAddress,
                    payload = buildRemoteKeyPayload(SamsungTvKey.POWER.keyCode),
                    successLabel = "Sent Power Toggle OK",
                    wakeIfOff = false,
                    onProgress = onProgress
                )
            }
        }
    }

    suspend fun sendRemoteKey(
        context: Context,
        ip: String,
        port: Int,
        key: SamsungTvKey,
        macAddress: String,
        wakeIfOff: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): SamsungCommandResult = sendSinglePayload(
        context = context,
        ip = ip,
        port = port,
        macAddress = macAddress,
        payload = buildRemoteKeyPayload(key.keyCode),
        successLabel = "Sent ${key.label} OK",
        wakeIfOff = wakeIfOff,
        onProgress = onProgress
    )

    suspend fun launchApp(
        context: Context,
        ip: String,
        port: Int,
        appId: String,
        appLabel: String,
        macAddress: String,
        wakeIfOff: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): SamsungCommandResult = sendSinglePayload(
        context = context,
        ip = ip,
        port = port,
        macAddress = macAddress,
        payload = buildAppLaunchPayload(appId),
        successLabel = "Launched $appLabel OK",
        wakeIfOff = wakeIfOff,
        onProgress = onProgress
    )

    private suspend fun sendSinglePayload(
        context: Context,
        ip: String,
        port: Int,
        macAddress: String,
        payload: String,
        successLabel: String,
        wakeIfOff: Boolean,
        onProgress: (String) -> Unit
    ): SamsungCommandResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!LanDeviceClient.isValidIpv4(cleanIp)) {
            return@withContext SamsungCommandResult(false, "Invalid Samsung TV IP address")
        }
        val effectivePort = if (port in 1..65535 && port != 80) port else DEFAULT_SECURE_PORT
        val savedToken = SamsungTvTokenStore.readToken(context, cleanIp, macAddress)
        var wokeTv = false

        // Fast check: try sending immediately if TV is reachable
        val info = probeTvInfo(cleanIp)
        if ((info == null || !info.isAwake) && wakeIfOff) {
            if (!LanDeviceClient.isValidMac(macAddress)) {
                return@withContext SamsungCommandResult(
                    delivered = false,
                    statusLabel = "TV is off — add the TV MAC address in Local Wi-Fi to wake & send commands"
                )
            }
            onProgress("TV is off — waking via Wake-on-LAN…")
            val wolRes = LanDeviceClient.sendWakeOnLanPacket(cleanIp, macAddress)
            if (!wolRes.delivered) {
                return@withContext SamsungCommandResult(false, wolRes.statusLabel)
            }
            val awake = waitForTvAwake(cleanIp, macAddress, onProgress)
            if (!awake) {
                return@withContext SamsungCommandResult(
                    delivered = false,
                    statusLabel = "TV did not wake within 18s (check Power On with Mobile on TV)"
                )
            }
            wokeTv = true
            delay(1_200L)
        }

        val candidates = if (effectivePort == LEGACY_WS_PORT) {
            listOf(LEGACY_WS_PORT to false)
        } else {
            listOf(effectivePort to (effectivePort != LEGACY_WS_PORT), LEGACY_WS_PORT to false)
        }

        var lastError = "Could not connect to Samsung TV"
        for ((tryPort, useTls) in candidates) {
            val res = openAndAwaitChannel(
                ip = cleanIp,
                port = tryPort,
                useTls = useTls,
                token = savedToken,
                timeoutMs = 8_000L,
                payloadToSend = payload
            )
            if (res.connected && res.sentPayload) {
                val updatedToken = res.receivedToken.orEmpty()
                if (updatedToken.isNotBlank()) {
                    SamsungTvTokenStore.saveToken(context, cleanIp, macAddress, updatedToken)
                }
                val prefix = if (wokeTv) "Woke TV • " else ""
                return@withContext SamsungCommandResult(true, "$prefix$successLabel", wokeTv = wokeTv)
            }
            if (res.unauthorized) {
                return@withContext SamsungCommandResult(
                    delivered = false,
                    statusLabel = "Pairing required — tap Pair on TV and select Allow",
                    wokeTv = wokeTv,
                    needsPairing = true
                )
            }
            lastError = res.errorMessage ?: lastError
        }
        SamsungCommandResult(false, lastError, wokeTv = wokeTv)
    }

    private suspend fun waitForTvAwake(
        ip: String,
        macAddress: String,
        onProgress: (String) -> Unit
    ): Boolean {
        val startMs = System.currentTimeMillis()
        var reSentWol = false
        while (System.currentTimeMillis() - startMs < WAKE_POLL_TIMEOUT_MS) {
            delay(WAKE_POLL_INTERVAL_MS)
            val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(1L)
            onProgress("Waking Samsung TV… (${elapsedSec}s)")
            if (!reSentWol && elapsedSec >= 3L && LanDeviceClient.isValidMac(macAddress)) {
                LanDeviceClient.sendWakeOnLanPacket(ip, macAddress)
                reSentWol = true
            }
            val tcpReady = runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(InetAddress.getByName(ip), DEFAULT_SECURE_PORT), 700)
                }
                true
            }.getOrDefault(false) || runCatching {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(InetAddress.getByName(ip), LEGACY_WS_PORT), 700)
                }
                true
            }.getOrDefault(false)

            if (tcpReady) {
                val info = probeTvInfo(ip)
                if (info == null || info.isAwake) return true
            }
        }
        return false
    }

    private data class WsSessionResult(
        val connected: Boolean = false,
        val sentPayload: Boolean = false,
        val unauthorized: Boolean = false,
        val receivedToken: String? = null,
        val errorMessage: String? = null
    )

    private suspend fun openAndAwaitChannel(
        ip: String,
        port: Int,
        useTls: Boolean,
        token: String,
        timeoutMs: Long,
        payloadToSend: String?
    ): WsSessionResult {
        val client = buildScopedTvClient(ip)
        val url = buildWebSocketUrl(host = ip, port = port, useTls = useTls, token = token)
        val request = Request.Builder().url(url).build()
        val deferred = CompletableDeferred<WsSessionResult>()
        var webSocketRef: WebSocket? = null

        val listener = object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (isUnauthorizedEvent(text)) {
                    if (!deferred.isCompleted) {
                        deferred.complete(
                            WsSessionResult(
                                unauthorized = true,
                                errorMessage = "TV denied pairing — accept Allow on screen"
                            )
                        )
                    }
                    runCatching { webSocket.close(1000, "unauthorized") }
                    return
                }
                if (isChannelConnectedEvent(text)) {
                    val newToken = extractTokenFromChannelMessage(text)
                    var sentOk = false
                    if (payloadToSend != null) {
                        sentOk = runCatching { webSocket.send(payloadToSend) }.getOrDefault(false)
                    }
                    if (!deferred.isCompleted) {
                        deferred.complete(
                            WsSessionResult(
                                connected = true,
                                sentPayload = sentOk,
                                receivedToken = newToken
                            )
                        )
                    }
                    runCatching { webSocket.close(1000, "done") }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!deferred.isCompleted) {
                    deferred.complete(
                        WsSessionResult(
                            errorMessage = t.localizedMessage ?: "WebSocket connection failed ($port)"
                        )
                    )
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!deferred.isCompleted) {
                    deferred.complete(
                        WsSessionResult(
                            errorMessage = reason.ifBlank { "TV closed connection ($code)" }
                        )
                    )
                }
            }
        }

        return try {
            webSocketRef = client.newWebSocket(request, listener)
            withTimeoutOrNull(timeoutMs) {
                deferred.await()
            } ?: WsSessionResult(errorMessage = "Timed out waiting for Samsung TV ($ip:$port)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WsSessionResult(errorMessage = e.localizedMessage ?: e.javaClass.simpleName)
        } finally {
            runCatching { webSocketRef?.close(1000, "finished") }
            runCatching { client.dispatcher.executorService.shutdown() }
        }
    }
}
