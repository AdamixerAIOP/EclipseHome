package com.adamixeraiop.android.eclipsehome

import com.adamixeraiop.android.eclipsehome.core.LanProtocol
import com.adamixeraiop.android.eclipsehome.core.SamsungTizenTvClient
import com.adamixeraiop.android.eclipsehome.core.SamsungTvApp
import com.adamixeraiop.android.eclipsehome.core.SamsungTvKey
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungTizenTvTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun isPrivateLanIpv4_acceptsPrivateRangesAndRejectsPublicOrInvalid() {
        assertTrue(SamsungTizenTvClient.isPrivateLanIpv4("192.168.1.42"))
        assertTrue(SamsungTizenTvClient.isPrivateLanIpv4("10.0.0.15"))
        assertTrue(SamsungTizenTvClient.isPrivateLanIpv4("172.16.0.1"))
        assertTrue(SamsungTizenTvClient.isPrivateLanIpv4("172.31.255.254"))
        assertTrue(SamsungTizenTvClient.isPrivateLanIpv4("127.0.0.1"))

        assertFalse(SamsungTizenTvClient.isPrivateLanIpv4("8.8.8.8"))
        assertFalse(SamsungTizenTvClient.isPrivateLanIpv4("172.15.0.1"))
        assertFalse(SamsungTizenTvClient.isPrivateLanIpv4("172.32.0.1"))
        assertFalse(SamsungTizenTvClient.isPrivateLanIpv4("not-an-ip"))
        assertFalse(SamsungTizenTvClient.isPrivateLanIpv4(""))
    }

    @Test
    fun encodeAppNameBase64_matchesRfc4648StandardEncoding() {
        assertEquals("RWNsaXBzZUhvbWU=", SamsungTizenTvClient.encodeAppNameBase64("EclipseHome"))
        assertEquals("TQ==", SamsungTizenTvClient.encodeAppNameBase64("M"))
        assertEquals("TWE=", SamsungTizenTvClient.encodeAppNameBase64("Ma"))
        assertEquals("TWFu", SamsungTizenTvClient.encodeAppNameBase64("Man"))
        assertEquals("", SamsungTizenTvClient.encodeAppNameBase64(""))
    }

    @Test
    fun buildWebSocketUrl_handlesTlsPortAndToken() {
        val secureWithToken = SamsungTizenTvClient.buildWebSocketUrl(
            host = "192.168.1.50",
            port = 8002,
            useTls = true,
            appName = "EclipseHome",
            token = "12345678"
        )
        assertEquals(
            "wss://192.168.1.50:8002/api/v2/channels/samsung.remote.control?name=RWNsaXBzZUhvbWU=&token=12345678",
            secureWithToken
        )

        val legacyWithoutToken = SamsungTizenTvClient.buildWebSocketUrl(
            host = "192.168.1.50",
            port = 8001,
            useTls = false,
            appName = "EclipseHome",
            token = ""
        )
        assertEquals(
            "ws://192.168.1.50:8001/api/v2/channels/samsung.remote.control?name=RWNsaXBzZUhvbWU=",
            legacyWithoutToken
        )
    }

    @Test
    fun buildRemoteKeyPayload_matchesSamsungProtocolSchema() {
        val raw = SamsungTizenTvClient.buildRemoteKeyPayload(SamsungTvKey.HDMI2.keyCode)
        val root = json.parseToJsonElement(raw).jsonObject
        assertEquals("ms.remote.control", root["method"]?.jsonPrimitive?.content)
        val params = root["params"]!!.jsonObject
        assertEquals("Click", params["Cmd"]?.jsonPrimitive?.content)
        assertEquals("KEY_HDMI2", params["DataOfCmd"]?.jsonPrimitive?.content)
        assertEquals("false", params["Option"]?.jsonPrimitive?.content)
        assertEquals("SendRemoteKey", params["TypeOfRemote"]?.jsonPrimitive?.content)
    }

    @Test
    fun buildAppLaunchPayload_matchesSamsungDeepLinkSchema() {
        val raw = SamsungTizenTvClient.buildAppLaunchPayload(SamsungTvApp.YOUTUBE.appId)
        val root = json.parseToJsonElement(raw).jsonObject
        assertEquals("ms.channel.emit", root["method"]?.jsonPrimitive?.content)
        val params = root["params"]!!.jsonObject
        assertEquals("ed.apps.launch", params["event"]?.jsonPrimitive?.content)
        assertEquals("host", params["to"]?.jsonPrimitive?.content)
        val data = params["data"]!!.jsonObject
        assertEquals("111299001912", data["appId"]?.jsonPrimitive?.content)
        assertEquals("DEEP_LINK", data["action_type"]?.jsonPrimitive?.content)
    }

    @Test
    fun parseTvInfoJson_extractsMetadataAndPowerState() {
        val sample = """
            {
              "name": "Living Room QLED",
              "device": {
                "modelName": "QE65Q70C",
                "wifiMac": "AA:BB:CC:DD:EE:FF",
                "PowerState": "standby",
                "OS": "Tizen",
                "TokenAuthSupport": "true"
              }
            }
        """.trimIndent()
        val info = SamsungTizenTvClient.parseTvInfoJson(sample, "192.168.1.99")
        assertNotNull(info)
        info!!
        assertEquals("192.168.1.99", info.ip)
        assertEquals("Living Room QLED", info.name)
        assertEquals("QE65Q70C", info.modelName)
        assertEquals("AA:BB:CC:DD:EE:FF", info.wifiMac)
        assertEquals("standby", info.powerState)
        assertEquals("Tizen", info.osName)
        assertTrue(info.tokenAuthSupported)
        assertFalse(info.isAwake)

        assertNull(SamsungTizenTvClient.parseTvInfoJson("{invalid", "192.168.1.99"))
        assertNull(SamsungTizenTvClient.parseTvInfoJson("""{"name":"NoDevice"}""", "192.168.1.99"))
    }

    @Test
    fun channelMessageHelpers_parseConnectTokenAndUnauthorizedEvents() {
        val connectWithToken = """{"event":"ms.channel.connect","data":{"token":"98765432","clients":[]}}"""
        assertTrue(SamsungTizenTvClient.isChannelConnectedEvent(connectWithToken))
        assertEquals("98765432", SamsungTizenTvClient.extractTokenFromChannelMessage(connectWithToken))
        assertFalse(SamsungTizenTvClient.isUnauthorizedEvent(connectWithToken))

        val connectNoToken = """{"event":"ms.channel.connect","data":{}}"""
        assertTrue(SamsungTizenTvClient.isChannelConnectedEvent(connectNoToken))
        assertNull(SamsungTizenTvClient.extractTokenFromChannelMessage(connectNoToken))

        val denied = """{"event":"ms.channel.unauthorized"}"""
        assertTrue(SamsungTizenTvClient.isUnauthorizedEvent(denied))
        assertFalse(SamsungTizenTvClient.isChannelConnectedEvent(denied))

        val timedOut = """{"event":"ms.channel.timeOut"}"""
        assertTrue(SamsungTizenTvClient.isUnauthorizedEvent(timedOut))
    }

    @Test
    fun samsungTvKeyFromRawOrLabel_resolvesCodesAndAliases() {
        assertEquals(SamsungTvKey.HDMI1, SamsungTvKey.fromRawOrLabel("HDMI 1"))
        assertEquals(SamsungTvKey.HDMI3, SamsungTvKey.fromRawOrLabel("KEY_HDMI3"))
        assertEquals(SamsungTvKey.ENTER, SamsungTvKey.fromRawOrLabel("OK"))
        assertEquals(SamsungTvKey.RETURN, SamsungTvKey.fromRawOrLabel("back"))
        assertEquals(SamsungTvKey.TV, SamsungTvKey.fromRawOrLabel("Live TV"))
        assertEquals(SamsungTvKey.VOL_UP, SamsungTvKey.fromRawOrLabel("vol+"))
        assertEquals(SamsungTvKey.CH_DOWN, SamsungTvKey.fromRawOrLabel("ch-"))
        assertNull(SamsungTvKey.fromRawOrLabel("UNKNOWN_KEY"))
        assertNull(SamsungTvKey.fromRawOrLabel(""))
    }

    @Test
    fun lanProtocolIncludesSamsungTizen() {
        assertEquals(8002, LanProtocol.SAMSUNG_TIZEN.defaultPort)
        assertEquals("samsung_tizen", LanProtocol.SAMSUNG_TIZEN.id)
        assertEquals(LanProtocol.SAMSUNG_TIZEN, LanProtocol.fromId("samsung_tizen"))
    }

    @Test
    fun controlDeviceRoutineAction_isBackwardsCompatibleWithOldAndNewJson() {
        val legacyJson = """
            {
              "type": "com.adamixeraiop.android.eclipsehome.data.model.RoutineAction.ControlDevice",
              "id": "act-1",
              "deviceId": "dev-1",
              "deviceName": "Living Room TV",
              "powerOn": true,
              "numericValue": 40
            }
        """.trimIndent()
        val decodedLegacy = json.decodeFromString<RoutineAction.ControlDevice>(
            legacyJson.replace(""""type": "com.adamixeraiop.android.eclipsehome.data.model.RoutineAction.ControlDevice",""", "")
        )
        assertEquals("", decodedLegacy.tvKey)
        assertEquals("", decodedLegacy.tvAppId)
        assertEquals("", decodedLegacy.tvAppName)
        assertTrue(decodedLegacy.wakeIfOff)

        val tvAction = RoutineAction.ControlDevice(
            id = "act-2",
            deviceId = "tv-1",
            deviceName = "Samsung Frame",
            powerOn = true,
            numericValue = null,
            tvAppId = SamsungTvApp.NETFLIX.appId,
            tvAppName = SamsungTvApp.NETFLIX.label,
            wakeIfOff = true
        )
        val encoded = json.encodeToString(tvAction)
        val decodedTv = json.decodeFromString<RoutineAction.ControlDevice>(encoded)
        assertEquals("3201907018807", decodedTv.tvAppId)
        assertEquals("Netflix", decodedTv.tvAppName)
        assertTrue(decodedTv.wakeIfOff)
    }
}
