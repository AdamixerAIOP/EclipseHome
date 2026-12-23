package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors

enum class LanProtocol(
    val id: String,
    val displayName: String,
    val defaultPort: Int,
    val subtitle: String
) {
    AUTO("auto", "Auto-Detect LAN", 80, "Tries Shelly, Tasmota, WLED, WiZ, Yeelight, TV & HTTP"),
    SHELLY("shelly", "Shelly (Gen1 / Gen2)", 80, "Local HTTP /rpc/Switch.Set & /relay/0"),
    TASMOTA("tasmota", "Tasmota", 80, "Local HTTP /cm?cmnd=Power"),
    WLED("wled", "WLED LED Strip", 80, "Local JSON /json/state"),
    WIZ_UDP("wiz", "WiZ Light (UDP)", 38899, "Local UDP port 38899 setPilot"),
    YEELIGHT_TCP("yeelight", "Yeelight (TCP)", 55443, "Local TCP port 55443 JSON-RPC"),
    ROKU_TV("roku", "Roku / Smart TV ECP", 8060, "Local HTTP :8060/keypress"),
    SAMSUNG_TIZEN("samsung_tizen", "Samsung Tizen TV", 8002, "Real WebSocket control + pairing token + Wake-on-LAN"),
    WAKE_ON_LAN("wol", "Wake-on-LAN (TV/PC)", 9, "UDP Magic Packet using MAC address"),
    CUSTOM_WEBHOOK("webhook", "Custom HTTP URL", 80, "Calls custom On/Off local webhook URL");

    companion object {
        fun fromId(raw: String?): LanProtocol =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

data class DiscoveredLanDevice(
    val name: String,
    val hostAddress: String,
    val port: Int,
    val serviceType: String,
    val suggestedProtocol: LanProtocol,
    val suggestedDeviceType: DeviceType
)

data class LanProbeResult(
    val reachable: Boolean,
    val latencyMs: Long?,
    val statusLabel: String,
    val detectedProtocol: LanProtocol? = null
)

data class LanCommandResult(
    val delivered: Boolean,
    val statusCode: Int?,
    val statusLabel: String,
    val usedProtocol: LanProtocol? = null
)

object LanDeviceClient {

    private const val TAG = "EclipseLanClient"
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

    fun isValidMac(raw: String): Boolean {
        val cleaned = raw.trim().replace("-", ":")
        val parts = cleaned.split(":")
        return parts.size == 6 && parts.all { it.length == 2 && it.all { ch -> ch.digitToIntOrNull(16) != null } }
    }

    fun parsePortOrDefault(raw: String, protocol: LanProtocol = LanProtocol.AUTO): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return protocol.defaultPort
        val parsed = trimmed.toIntOrNull() ?: return null
        return if (parsed in 1..65535) parsed else null
    }

    /**
     * Discovers local Wi-Fi smart devices advertising mDNS/DNS-SD services on the same LAN.
     * Returns a stop lambda that unregisters all active NSD listeners cleanly.
     */
    fun startLocalNsdDiscovery(
        context: Context,
        onDeviceFound: (DiscoveredLanDevice) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit {
        val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            onError("Local Wi-Fi discovery service unavailable on this device.")
            return {}
        }

        val serviceTypes = listOf(
            "_http._tcp.",
            "_shelly._tcp.",
            "_wled._tcp.",
            "_hap._tcp.",
            "_googlecast._tcp.",
            "_airplay._tcp."
        )
        val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
        val resolveExecutor = Executors.newSingleThreadExecutor()
        var stopped = false

        fun classifyService(serviceName: String, type: String, port: Int): Pair<LanProtocol, DeviceType> {
            val lower = "${serviceName.lowercase(Locale.US)} ${type.lowercase(Locale.US)}"
            return when {
                "shelly" in lower -> LanProtocol.SHELLY to if ("bulb" in lower || "dimmer" in lower) DeviceType.LIGHT else DeviceType.PLUG
                "wled" in lower -> LanProtocol.WLED to DeviceType.LIGHT
                "tasmota" in lower -> LanProtocol.TASMOTA to DeviceType.PLUG
                "wiz" in lower -> LanProtocol.WIZ_UDP to DeviceType.LIGHT
                "yeelight" in lower -> LanProtocol.YEELIGHT_TCP to DeviceType.LIGHT
                "roku" in lower || port == 8060 -> LanProtocol.ROKU_TV to DeviceType.TV
                "googlecast" in lower || "airplay" in lower || "tv" in lower -> LanProtocol.AUTO to DeviceType.TV
                "light" in lower || "lamp" in lower || "bulb" in lower || "hue" in lower -> LanProtocol.AUTO to DeviceType.LIGHT
                "speaker" in lower || "sonos" in lower || "audio" in lower -> LanProtocol.AUTO to DeviceType.SPEAKER
                else -> LanProtocol.AUTO to DeviceType.PLUG
            }
        }

        fun emitResolved(info: NsdServiceInfo) {
            if (stopped) return
            val host = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                info.hostAddresses.firstOrNull { it.hostAddress?.contains(':') == false }?.hostAddress
                    ?: info.hostAddresses.firstOrNull()?.hostAddress
            } else {
                @Suppress("DEPRECATION")
                info.host?.hostAddress
            }
            if (host.isNullOrBlank()) return
            val port = info.port.takeIf { it in 1..65535 } ?: DEFAULT_PORT
            val cleanName = info.serviceName.orEmpty().ifBlank { "LAN Device ($host)" }
            val (proto, devType) = classifyService(cleanName, info.serviceType.orEmpty(), port)
            onDeviceFound(
                DiscoveredLanDevice(
                    name = cleanName,
                    hostAddress = host,
                    port = port,
                    serviceType = info.serviceType.orEmpty(),
                    suggestedProtocol = proto,
                    suggestedDeviceType = devType
                )
            )
        }

        serviceTypes.forEach { svcType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (stopped) return
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            nsdManager.registerServiceInfoCallback(
                                serviceInfo,
                                resolveExecutor,
                                object : NsdManager.ServiceInfoCallback {
                                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                                    override fun onServiceUpdated(updated: NsdServiceInfo) {
                                        emitResolved(updated)
                                        runCatching { nsdManager.unregisterServiceInfoCallback(this) }
                                    }
                                    override fun onServiceLost() = Unit
                                    override fun onServiceInfoCallbackUnregistered() = Unit
                                }
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            nsdManager.resolveService(
                                serviceInfo,
                                object : NsdManager.ResolveListener {
                                    override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                                        emitResolved(resolved)
                                    }
                                }
                            )
                        }
                    } catch (e: Exception) {
                        Log.d(TAG, "NSD resolve skipped for ${serviceInfo.serviceName}: ${e.message}")
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    runCatching { nsdManager.stopServiceDiscovery(this) }
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }
            try {
                nsdManager.discoverServices(svcType, NsdManager.PROTOCOL_DNS_SD, listener)
                activeListeners.add(listener)
            } catch (e: Exception) {
                Log.w(TAG, "Failed NSD start for $svcType: ${e.message}")
            }
        }

        return {
            stopped = true
            activeListeners.forEach { listener ->
                runCatching { nsdManager.stopServiceDiscovery(listener) }
            }
            activeListeners.clear()
            runCatching { resolveExecutor.shutdownNow() }
        }
    }

    suspend fun testReachability(
        ip: String,
        port: Int,
        protocol: LanProtocol = LanProtocol.AUTO
    ): LanProbeResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (protocol == LanProtocol.CUSTOM_WEBHOOK) {
            return@withContext LanProbeResult(
                reachable = true,
                latencyMs = 1L,
                statusLabel = "Custom HTTP URL configured",
                detectedProtocol = LanProtocol.CUSTOM_WEBHOOK
            )
        }
        if (protocol == LanProtocol.WAKE_ON_LAN) {
            return@withContext LanProbeResult(
                reachable = true,
                latencyMs = 1L,
                statusLabel = "Wake-on-LAN ready (UDP Magic Packet)",
                detectedProtocol = LanProtocol.WAKE_ON_LAN
            )
        }
        if (!isValidIpv4(cleanIp) || port !in 1..65535) {
            return@withContext LanProbeResult(
                reachable = false,
                latencyMs = null,
                statusLabel = "Invalid IPv4 or port"
            )
        }

        if (protocol == LanProtocol.SAMSUNG_TIZEN || port == SamsungTizenTvClient.DEFAULT_SECURE_PORT || port == SamsungTizenTvClient.LEGACY_WS_PORT) {
            val startTv = System.currentTimeMillis()
            val info = SamsungTizenTvClient.probeTvInfo(cleanIp)
            val tvLatency = (System.currentTimeMillis() - startTv).coerceAtLeast(1L)
            if (info != null) {
                val stateLabel = if (info.isAwake) "ON" else "Standby"
                return@withContext LanProbeResult(
                    reachable = info.isAwake,
                    latencyMs = tvLatency,
                    statusLabel = "Reachable • ${info.name} ($stateLabel, ${tvLatency}ms)",
                    detectedProtocol = LanProtocol.SAMSUNG_TIZEN
                )
            }
        }

        if (protocol == LanProtocol.WIZ_UDP || port == 38899) {
            val wizOk = sendWizUdpProbe(cleanIp, if (port == 80) 38899 else port)
            return@withContext if (wizOk.first) {
                LanProbeResult(
                    reachable = true,
                    latencyMs = wizOk.second,
                    statusLabel = "Reachable • WiZ UDP (${wizOk.second}ms)",
                    detectedProtocol = LanProtocol.WIZ_UDP
                )
            } else {
                LanProbeResult(
                    reachable = false,
                    latencyMs = null,
                    statusLabel = "WiZ UDP no reply on $cleanIp:38899"
                )
            }
        }

        val startMs = System.currentTimeMillis()
        try {
            Socket().use { socket ->
                val address = InetAddress.getByName(cleanIp)
                socket.connect(InetSocketAddress(address, port), 2000)
            }
            val tcpLatency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

            val probeRes = try {
                val url = URL("http://$cleanIp:$port/")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1500
                    readTimeout = 1500
                    instanceFollowRedirects = false
                }
                try {
                    val code = conn.responseCode
                    val body = runCatching {
                        conn.inputStream.bufferedReader().use { it.readText().take(512) }
                    }.getOrDefault("")
                    code to body
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            val detected = detectProtocolFromBanner(port, probeRes?.second.orEmpty())
            val label = when {
                detected != null -> "Reachable • ${detected.displayName} (${tcpLatency}ms)"
                probeRes != null -> "Reachable • HTTP ${probeRes.first} (${tcpLatency}ms)"
                else -> "Reachable • TCP ${tcpLatency}ms"
            }
            LanProbeResult(
                reachable = true,
                latencyMs = tcpLatency,
                statusLabel = label,
                detectedProtocol = detected
            )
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

    private fun detectProtocolFromBanner(port: Int, body: String): LanProtocol? {
        val lower = body.lowercase(Locale.US)
        return when {
            port == 38899 -> LanProtocol.WIZ_UDP
            port == 55443 -> LanProtocol.YEELIGHT_TCP
            port == 8060 || "roku" in lower -> LanProtocol.ROKU_TV
            "shelly" in lower -> LanProtocol.SHELLY
            "tasmota" in lower -> LanProtocol.TASMOTA
            "wled" in lower -> LanProtocol.WLED
            else -> null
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
        val configuredProtocol = LanProtocol.fromId(tools["lanProtocol"])
        val customOn = tools["customOnUrl"].orEmpty().trim()
        val customOff = tools["customOffUrl"].orEmpty().trim()
        val macAddress = tools["macAddress"].orEmpty().trim()

        // 1. Custom Webhook takes priority if selected or if custom URLs exist without a valid IP
        if (configuredProtocol == LanProtocol.CUSTOM_WEBHOOK ||
            (ip.isBlank() && (customOn.isNotBlank() || customOff.isNotBlank()))
        ) {
            return@withContext dispatchCustomWebhook(
                customOnUrl = customOn,
                customOffUrl = customOff,
                powerOn = powerOn,
                numericValue = numericValue
            )
        }

        // 2. Wake-on-LAN (TV/PC wake packet)
        if (configuredProtocol == LanProtocol.WAKE_ON_LAN) {
            return@withContext if (powerOn) {
                sendWakeOnLan(ip.trim(), macAddress)
            } else {
                // If IP is also configured, try Roku/Eclipse power-off; otherwise acknowledge WoL wake-only
                if (isValidIpv4(ip.trim()) && deviceType == DeviceType.TV) {
                    dispatchRokuEcp(ip.trim(), 8060, powerOn = false, tools = tools)
                } else {
                    LanCommandResult(
                        delivered = true,
                        statusCode = null,
                        statusLabel = "WoL is wake-only (device power state updated)",
                        usedProtocol = LanProtocol.WAKE_ON_LAN
                    )
                }
            }
        }

        val cleanIp = ip.trim()
        if (!isValidIpv4(cleanIp) || port !in 1..65535) {
            return@withContext LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "No local LAN IP set — open Device Tools to connect"
            )
        }

        when (configuredProtocol) {
            LanProtocol.SHELLY -> dispatchShelly(cleanIp, port, deviceType, powerOn, numericValue)
            LanProtocol.TASMOTA -> dispatchTasmota(cleanIp, port, deviceType, powerOn, numericValue)
            LanProtocol.WLED -> dispatchWled(cleanIp, port, powerOn, numericValue, tools)
            LanProtocol.WIZ_UDP -> dispatchWizUdp(cleanIp, if (port == 80) 38899 else port, powerOn, numericValue)
            LanProtocol.YEELIGHT_TCP -> dispatchYeelightTcp(cleanIp, if (port == 80) 55443 else port, powerOn, numericValue)
            LanProtocol.ROKU_TV -> dispatchRokuEcp(cleanIp, if (port == 80) 8060 else port, powerOn, tools)
            LanProtocol.SAMSUNG_TIZEN -> LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Handled via Samsung Tizen WebSocket client",
                usedProtocol = LanProtocol.SAMSUNG_TIZEN
            )
            LanProtocol.AUTO -> dispatchAutoDetect(cleanIp, port, deviceName, deviceType, powerOn, numericValue, tools)
            LanProtocol.CUSTOM_WEBHOOK, LanProtocol.WAKE_ON_LAN -> LanCommandResult(false, null, "Protocol misconfigured")
        }
    }

    private fun dispatchAutoDetect(
        ip: String,
        port: Int,
        deviceName: String,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): LanCommandResult {
        if (port == 38899) return dispatchWizUdp(ip, port, powerOn, numericValue)
        if (port == 55443) return dispatchYeelightTcp(ip, port, powerOn, numericValue)
        if (port == 8060) return dispatchRokuEcp(ip, port, powerOn, tools)

        // Try user custom webhook first if supplied
        val customOn = tools["customOnUrl"].orEmpty().trim()
        val customOff = tools["customOffUrl"].orEmpty().trim()
        if (customOn.isNotBlank() || customOff.isNotBlank()) {
            val res = dispatchCustomWebhook(customOn, customOff, powerOn, numericValue)
            if (res.delivered) return res
        }

        // Device-type prioritized local protocol cascade
        val attempts: List<() -> LanCommandResult> = when (deviceType) {
            DeviceType.TV -> listOf(
                { dispatchRokuEcp(ip, if (port == 80) 8060 else port, powerOn, tools) },
                { dispatchEclipseRest(ip, port, deviceName, deviceType, powerOn, numericValue, tools) }
            )
            DeviceType.LIGHT -> listOf(
                { dispatchWled(ip, port, powerOn, numericValue, tools) },
                { dispatchShelly(ip, port, deviceType, powerOn, numericValue) },
                { dispatchTasmota(ip, port, deviceType, powerOn, numericValue) },
                { dispatchWizUdp(ip, 38899, powerOn, numericValue) },
                { dispatchYeelightTcp(ip, 55443, powerOn, numericValue) },
                { dispatchEclipseRest(ip, port, deviceName, deviceType, powerOn, numericValue, tools) }
            )
            else -> listOf(
                { dispatchShelly(ip, port, deviceType, powerOn, numericValue) },
                { dispatchTasmota(ip, port, deviceType, powerOn, numericValue) },
                { dispatchEclipseRest(ip, port, deviceName, deviceType, powerOn, numericValue, tools) }
            )
        }

        var lastResult: LanCommandResult? = null
        for (attempt in attempts) {
            val res = attempt()
            if (res.delivered) return res
            lastResult = res
        }
        return lastResult ?: LanCommandResult(
            delivered = false,
            statusCode = null,
            statusLabel = "Device at $ip:$port did not acknowledge local LAN command"
        )
    }

    private fun dispatchShelly(
        ip: String,
        port: Int,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long
    ): LanCommandResult {
        val brightness = numericValue.coerceIn(1L, 100L)
        // Shelly Gen2 RPC
        val rpcUrl = if (deviceType == DeviceType.LIGHT) {
            "http://$ip:$port/rpc/Light.Set"
        } else {
            "http://$ip:$port/rpc/Switch.Set"
        }
        val rpcBody = if (deviceType == DeviceType.LIGHT) {
            """{"id":0,"on":$powerOn,"brightness":$brightness}"""
        } else {
            """{"id":0,"on":$powerOn}"""
        }
        val gen2 = httpRequest(rpcUrl, method = "POST", jsonBody = rpcBody)
        if (gen2.delivered) {
            return gen2.copy(statusLabel = "Delivered via Shelly Gen2 OK", usedProtocol = LanProtocol.SHELLY)
        }

        // Shelly Gen1 HTTP REST
        val turn = if (powerOn) "on" else "off"
        val gen1Url = if (deviceType == DeviceType.LIGHT) {
            "http://$ip:$port/light/0?turn=$turn&brightness=$brightness"
        } else {
            "http://$ip:$port/relay/0?turn=$turn"
        }
        val gen1 = httpRequest(gen1Url, method = "GET")
        return if (gen1.delivered) {
            gen1.copy(statusLabel = "Delivered via Shelly Gen1 OK", usedProtocol = LanProtocol.SHELLY)
        } else {
            gen1.copy(statusLabel = "Shelly unreachable (${gen1.statusLabel})", usedProtocol = LanProtocol.SHELLY)
        }
    }

    private fun dispatchTasmota(
        ip: String,
        port: Int,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long
    ): LanCommandResult {
        val powerCmd = if (powerOn) "Power%20On" else "Power%20Off"
        val res = httpRequest("http://$ip:$port/cm?cmnd=$powerCmd", method = "GET")
        if (res.delivered && deviceType == DeviceType.LIGHT && powerOn) {
            val dim = numericValue.coerceIn(1L, 100L)
            httpRequest("http://$ip:$port/cm?cmnd=Dimmer%20$dim", method = "GET")
        }
        return if (res.delivered) {
            res.copy(statusLabel = "Delivered via Tasmota OK", usedProtocol = LanProtocol.TASMOTA)
        } else {
            res.copy(statusLabel = "Tasmota unreachable (${res.statusLabel})", usedProtocol = LanProtocol.TASMOTA)
        }
    }

    private fun dispatchWled(
        ip: String,
        port: Int,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): LanCommandResult {
        val bri = ((numericValue.coerceIn(0L, 100L) * 255L) / 100L).coerceIn(1L, 255L)
        val rgb = colorPresetToRgb(tools["colorPreset"])
        val body = if (rgb != null) {
            """{"on":$powerOn,"bri":$bri,"seg":[{"col":[[${rgb.first},${rgb.second},${rgb.third}]]}]}"""
        } else {
            """{"on":$powerOn,"bri":$bri}"""
        }
        val res = httpRequest("http://$ip:$port/json/state", method = "POST", jsonBody = body)
        return if (res.delivered) {
            res.copy(statusLabel = "Delivered via WLED OK", usedProtocol = LanProtocol.WLED)
        } else {
            res.copy(statusLabel = "WLED unreachable (${res.statusLabel})", usedProtocol = LanProtocol.WLED)
        }
    }

    private fun dispatchWizUdp(
        ip: String,
        port: Int,
        powerOn: Boolean,
        numericValue: Long
    ): LanCommandResult {
        val dim = numericValue.coerceIn(10L, 100L)
        val json = if (powerOn) {
            """{"id":1,"method":"setPilot","params":{"state":true,"dimming":$dim}}"""
        } else {
            """{"id":1,"method":"setPilot","params":{"state":false}}"""
        }
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                val bytes = json.toByteArray(Charsets.UTF_8)
                val target = InetAddress.getByName(ip)
                socket.send(DatagramPacket(bytes, bytes.size, target, port))
                val rxBuf = ByteArray(512)
                val rxPacket = DatagramPacket(rxBuf, rxBuf.size)
                socket.receive(rxPacket)
                LanCommandResult(
                    delivered = true,
                    statusCode = 200,
                    statusLabel = "Delivered via WiZ UDP OK",
                    usedProtocol = LanProtocol.WIZ_UDP
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "WiZ UDP timeout (${e.localizedMessage ?: "no reply"})",
                usedProtocol = LanProtocol.WIZ_UDP
            )
        }
    }

    private fun sendWizUdpProbe(ip: String, port: Int): Pair<Boolean, Long> {
        val start = System.currentTimeMillis()
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                val bytes = """{"method":"getPilot","params":{}}""".toByteArray(Charsets.UTF_8)
                val target = InetAddress.getByName(ip)
                socket.send(DatagramPacket(bytes, bytes.size, target, port))
                val rxBuf = ByteArray(512)
                socket.receive(DatagramPacket(rxBuf, rxBuf.size))
                true to (System.currentTimeMillis() - start).coerceAtLeast(1L)
            }
        } catch (_: Exception) {
            false to 0L
        }
    }

    private fun dispatchYeelightTcp(
        ip: String,
        port: Int,
        powerOn: Boolean,
        numericValue: Long
    ): LanCommandResult {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(InetAddress.getByName(ip), port), 1800)
                socket.soTimeout = 1800
                val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val stateStr = if (powerOn) "on" else "off"
                writer.write("""{"id":1,"method":"set_power","params":["$stateStr","smooth",400]}""" + "\r\n")
                if (powerOn) {
                    val bright = numericValue.coerceIn(1L, 100L)
                    writer.write("""{"id":2,"method":"set_bright","params":[$bright,"smooth",300]}""" + "\r\n")
                }
                writer.flush()
                reader.readLine()
                LanCommandResult(
                    delivered = true,
                    statusCode = 200,
                    statusLabel = "Delivered via Yeelight TCP OK",
                    usedProtocol = LanProtocol.YEELIGHT_TCP
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Yeelight TCP failed (${e.localizedMessage ?: e.javaClass.simpleName})",
                usedProtocol = LanProtocol.YEELIGHT_TCP
            )
        }
    }

    private fun dispatchRokuEcp(
        ip: String,
        port: Int,
        powerOn: Boolean,
        tools: Map<String, String>
    ): LanCommandResult {
        val key = when {
            tools["muted"] == "true" -> "VolumeMute"
            else -> when (tools["lastKey"]?.uppercase(Locale.US)) {
                "UP" -> "Up"
                "DOWN" -> "Down"
                "LEFT" -> "Left"
                "RIGHT" -> "Right"
                "OK" -> "Select"
                "BACK" -> "Back"
                "HOME" -> "Home"
                "PLAY_PAUSE" -> "Play"
                else -> if (powerOn) "PowerOn" else "PowerOff"
            }
        }
        val res = httpRequest("http://$ip:$port/keypress/$key", method = "POST")
        return if (res.delivered) {
            res.copy(statusLabel = "Delivered via TV ECP ($key) OK", usedProtocol = LanProtocol.ROKU_TV)
        } else {
            res.copy(statusLabel = "TV ECP unreachable (${res.statusLabel})", usedProtocol = LanProtocol.ROKU_TV)
        }
    }

    fun sendWakeOnLanPacket(ip: String, macRaw: String): LanCommandResult = sendWakeOnLan(ip, macRaw)

    private fun sendWakeOnLan(ip: String, macRaw: String): LanCommandResult {
        if (!isValidMac(macRaw)) {
            return LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Enter a valid MAC (AA:BB:CC:DD:EE:FF) for Wake-on-LAN",
                usedProtocol = LanProtocol.WAKE_ON_LAN
            )
        }
        return try {
            val macBytes = macRaw.trim().replace("-", ":").split(":").map { it.toInt(16).toByte() }.toByteArray()
            val packetBytes = ByteArray(6 + 16 * macBytes.size)
            for (i in 0 until 6) packetBytes[i] = 0xFF.toByte()
            for (i in 0 until 16) {
                System.arraycopy(macBytes, 0, packetBytes, 6 + i * 6, 6)
            }
            val broadcastHost = if (isValidIpv4(ip)) {
                val parts = ip.split(".")
                "${parts[0]}.${parts[1]}.${parts[2]}.255"
            } else {
                "255.255.255.255"
            }
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val address = InetAddress.getByName(broadcastHost)
                socket.send(DatagramPacket(packetBytes, packetBytes.size, address, 9))
            }
            LanCommandResult(
                delivered = true,
                statusCode = 200,
                statusLabel = "Wake-on-LAN Magic Packet sent OK",
                usedProtocol = LanProtocol.WAKE_ON_LAN
            )
        } catch (e: Exception) {
            LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Wake-on-LAN failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                usedProtocol = LanProtocol.WAKE_ON_LAN
            )
        }
    }

    private fun dispatchCustomWebhook(
        customOnUrl: String,
        customOffUrl: String,
        powerOn: Boolean,
        numericValue: Long
    ): LanCommandResult {
        val rawTemplate = if (powerOn) customOnUrl.ifBlank { customOffUrl } else customOffUrl.ifBlank { customOnUrl }
        if (rawTemplate.isBlank()) {
            return LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = "Set a Custom HTTP URL in Device Tools",
                usedProtocol = LanProtocol.CUSTOM_WEBHOOK
            )
        }
        val resolved = rawTemplate
            .replace("{power}", if (powerOn) "on" else "off")
            .replace("{state}", if (powerOn) "1" else "0")
            .replace("{value}", URLEncoder.encode(numericValue.toString(), "UTF-8"))
        val res = httpRequest(resolved, method = "GET")
        return if (res.delivered) {
            res.copy(statusLabel = "Delivered via Custom HTTP OK", usedProtocol = LanProtocol.CUSTOM_WEBHOOK)
        } else {
            res.copy(statusLabel = "Webhook failed (${res.statusLabel})", usedProtocol = LanProtocol.CUSTOM_WEBHOOK)
        }
    }

    private fun dispatchEclipseRest(
        ip: String,
        port: Int,
        deviceName: String,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): LanCommandResult {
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
        val res = httpRequest("http://$ip:$port/api/eclipse/command", method = "POST", jsonBody = payload)
        return if (res.delivered) {
            res.copy(statusLabel = "Delivered via LAN HTTP ${res.statusCode} OK", usedProtocol = LanProtocol.AUTO)
        } else {
            res
        }
    }

    private fun httpRequest(
        urlString: String,
        method: String,
        jsonBody: String? = null
    ): LanCommandResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 1800
                readTimeout = 2200
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                    writer.flush()
                }
            }
            val code = conn.responseCode
            if (code in 200..299) {
                LanCommandResult(delivered = true, statusCode = code, statusLabel = "HTTP $code OK")
            } else {
                LanCommandResult(delivered = false, statusCode = code, statusLabel = "HTTP $code")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LanCommandResult(
                delivered = false,
                statusCode = null,
                statusLabel = e.localizedMessage ?: e.javaClass.simpleName
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun colorPresetToRgb(preset: String?): Triple<Int, Int, Int>? = when (preset) {
        "Warm White" -> Triple(255, 214, 153)
        "Orchid Violet" -> Triple(186, 104, 255)
        "Cyan Ice" -> Triple(64, 224, 255)
        "Sunset Amber" -> Triple(255, 138, 42)
        "Night Red" -> Triple(220, 38, 38)
        else -> null
    }
}
