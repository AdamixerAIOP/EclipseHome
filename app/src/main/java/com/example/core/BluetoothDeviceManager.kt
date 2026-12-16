package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.DeviceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class DiscoveredBluetoothDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isPaired: Boolean,
    val detectedType: DeviceType,
    val detectionReason: String
)

object BluetoothDeviceManager {
    private const val TAG = "EclipseBluetooth"
    private val AUTOMATION_IO_SERVICE = UUID.fromString("00001815-0000-1000-8000-00805f9b34fb")
    private val AUTOMATION_DIGITAL_CHAR = UUID.fromString("00002a56-0000-1000-8000-00805f9b34fb")

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    fun hasScanPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun getAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    fun isBluetoothHardwarePresent(context: Context): Boolean {
        val pm = context.packageManager
        val hasClassicOrBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) ||
            pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        return hasClassicOrBle && getAdapter(context) != null
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        return getAdapter(context)?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    fun readBondedDevices(context: Context): List<DiscoveredBluetoothDevice> {
        if (!hasScanPermissions(context)) return emptyList()
        val adapter = getAdapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty().mapNotNull { device ->
                val address = device.address ?: return@mapNotNull null
                val rawName = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Bluetooth Device ($address)" }
                val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                val uuids = runCatching {
                    device.uuids?.map { it.uuid.toString().lowercase(Locale.US) }.orEmpty()
                }.getOrDefault(emptyList())
                val (type, reason) = classifyDevice(rawName, btClass, uuids)
                DiscoveredBluetoothDevice(
                    name = rawName,
                    address = address,
                    rssi = -45,
                    isPaired = true,
                    detectedType = type,
                    detectionReason = reason
                )
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing permission reading bonded devices", se)
            emptyList()
        }
    }

    /**
     * Performs a bounded BLE + Classic discovery pass (6s BLE then 6s Classic) without
     * running both radios concurrently, respecting Android Bluetooth stack guidelines.
     */
    @SuppressLint("MissingPermission")
    fun startDiscoverySession(
        context: Context,
        scope: CoroutineScope,
        onDeviceDiscovered: (DiscoveredBluetoothDevice) -> Unit,
        onScanCompleted: (String?) -> Unit
    ): () -> Unit {
        if (!isBluetoothHardwarePresent(context)) {
            onScanCompleted("No Bluetooth adapter available on this device. Use Manual Setup below.")
            return {}
        }
        val adapter = getAdapter(context)
        if (adapter == null || !adapter.isEnabled) {
            onScanCompleted("Bluetooth is turned off. Enable Bluetooth or use Manual Setup below.")
            return {}
        }
        if (!hasScanPermissions(context)) {
            onScanCompleted("Grant Bluetooth permissions to scan nearby devices.")
            return {}
        }

        // Emit bonded devices immediately
        readBondedDevices(context).forEach(onDeviceDiscovered)

        var stopped = false
        var activeJob: Job? = null
        val bleScanner = adapter.bluetoothLeScanner
        var receiverRegistered = false

        val classicReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (stopped) return
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                        if (device != null) {
                            val address = device.address ?: return
                            val rawName = runCatching { device.name }.getOrNull().orEmpty()
                            if (rawName.isNotBlank()) {
                                val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                                val (type, reason) = classifyDevice(rawName, btClass, emptyList())
                                onDeviceDiscovered(
                                    DiscoveredBluetoothDevice(
                                        name = rawName,
                                        address = address,
                                        rssi = if (rssi == Short.MIN_VALUE.toInt()) -70 else rssi,
                                        isPaired = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false),
                                        detectedType = type,
                                        detectionReason = reason
                                    )
                                )
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        if (!stopped) {
                            stopped = true
                            onScanCompleted(null)
                        }
                    }
                }
            }
        }

        val bleCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (stopped) return
                val device = result.device ?: return
                val address = device.address ?: return
                val advName = result.scanRecord?.deviceName ?: runCatching { device.name }.getOrNull().orEmpty()
                val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                val serviceUuids = result.scanRecord?.serviceUuids
                    ?.map { it.uuid.toString().lowercase(Locale.US) }
                    .orEmpty()
                val joinedUuids = serviceUuids.joinToString(",")
                val hasKnownSmartUuid = "1815" in joinedUuids || "181a" in joinedUuids || "184e" in joinedUuids || "1853" in joinedUuids
                val displayName = advName.ifBlank {
                    if (hasKnownSmartUuid) "Smart BLE Device (${address.takeLast(5)})" else return
                }
                val (type, reason) = classifyDevice(displayName, btClass, serviceUuids)
                onDeviceDiscovered(
                    DiscoveredBluetoothDevice(
                        name = displayName,
                        address = address,
                        rssi = result.rssi,
                        isPaired = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false),
                        detectedType = type,
                        detectionReason = reason
                    )
                )
            }

            override fun onScanFailed(errorCode: Int) {
                Log.w(TAG, "BLE scan failed with code=$errorCode")
            }
        }

        fun cleanup() {
            stopped = true
            activeJob?.cancel()
            try {
                bleScanner?.stopScan(bleCallback)
            } catch (_: Exception) {
            }
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
            } catch (_: Exception) {
            }
            if (receiverRegistered) {
                try {
                    context.unregisterReceiver(classicReceiver)
                } catch (_: Exception) {
                }
                receiverRegistered = false
            }
        }

        activeJob = scope.launch(Dispatchers.Main) {
            try {
                if (bleScanner != null) {
                    bleScanner.startScan(bleCallback)
                    delay(6_000L)
                    bleScanner.stopScan(bleCallback)
                }
                if (stopped) return@launch

                val filter = IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_FOUND)
                    addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(classicReceiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    context.registerReceiver(classicReceiver, filter)
                }
                receiverRegistered = true
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                adapter.startDiscovery()
                delay(6_000L)
                if (!stopped) {
                    cleanup()
                    onScanCompleted(null)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Bluetooth scan security error", e)
                cleanup()
                onScanCompleted("Bluetooth permission denied.")
            } catch (e: Exception) {
                Log.w(TAG, "Bluetooth scan error", e)
                cleanup()
                onScanCompleted(e.localizedMessage ?: "Bluetooth scan stopped.")
            }
        }

        return { cleanup() }
    }

    fun classifyDevice(
        name: String,
        bluetoothDeviceClass: Int?,
        serviceUuids: List<String>
    ): Pair<DeviceType, String> {
        val lower = name.lowercase(Locale.US)
        val joinedUuids = serviceUuids.joinToString(",")

        // 1. Name heuristics (most accurate for consumer smart TVs, ACs, bulbs, locks)
        when {
            listOf("tv", "bravia", "oled", "qled", "webos", "tizen", "roku", "fire tv", "chromecast", "apple tv", "hisense", "tcl").any { it in lower } ->
                return DeviceType.TV to "Detected as TV (Bluetooth name signature)"

            listOf("air conditioner", "aircon", "air con", "daikin", "midea", "gree", "a/c", "mini-split", "hvac", "ac ").any { it in lower } || lower.endsWith(" ac") ->
                return DeviceType.AIR_CONDITIONER to "Detected as Air Conditioner (device signature)"

            listOf("thermostat", "nest", "ecobee", "honeywell", "tado", "climate").any { it in lower } ->
                return DeviceType.THERMOSTAT to "Detected as Thermostat (device signature)"

            listOf("purifier", "hepa", "levoit", "dyson", "coway", "fan").any { it in lower } ->
                return DeviceType.FAN_PURIFIER to "Detected as Air Purifier (device signature)"

            listOf("lock", "yale", "august", "schlage", "nuki", "kwikset", "deadbolt").any { it in lower } ->
                return DeviceType.LOCK to "Detected as Smart Lock (device signature)"

            listOf("cam", "camera", "ring", "arlo", "blink", "eufy", "wyze", "reolink", "doorbell").any { it in lower } ->
                return DeviceType.CAMERA to "Detected as Camera (device signature)"

            listOf("light", "lamp", "bulb", "hue", "lifx", "nanoleaf", "govee", "yeelight", "wiz", "led").any { it in lower } ->
                return DeviceType.LIGHT to "Detected as Smart Light (device signature)"

            listOf("plug", "outlet", "socket", "kasa", "tapo", "meross", "shelly", "switch").any { it in lower } ->
                return DeviceType.PLUG to "Detected as Smart Plug (device signature)"

            listOf("sensor", "temp", "humid", "aqi", "hygrometer", "thermometer", "meter", "motion").any { it in lower } ->
                return DeviceType.SENSOR_HUB to "Detected as Sensor Hub (telemetry signature)"

            listOf("speaker", "soundbar", "sonos", "bose", "jbl", "marshall", "echo", "homepod", "audio", "subwoofer").any { it in lower } ->
                return DeviceType.SPEAKER to "Detected as Speaker (audio signature)"
        }

        // 2. BLE GATT Service UUID classification
        when {
            "181a" in joinedUuids -> return DeviceType.SENSOR_HUB to "Detected as Sensor Hub (GATT 0x181A)"
            "1815" in joinedUuids -> return DeviceType.PLUG to "Detected as Smart Switch/Plug (GATT 0x1815)"
            "184e" in joinedUuids || "1853" in joinedUuids -> return DeviceType.SPEAKER to "Detected as Audio Device (BLE Audio)"
        }

        // 3. Bluetooth Classic Device Class inspection
        if (bluetoothDeviceClass != null) {
            when (bluetoothDeviceClass) {
                BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER,
                BluetoothClass.Device.AUDIO_VIDEO_SET_TOP_BOX,
                BluetoothClass.Device.AUDIO_VIDEO_VIDEO_MONITOR ->
                    return DeviceType.TV to "Detected as TV (Bluetooth Video Class)"

                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
                BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ->
                    return DeviceType.SPEAKER to "Detected as Speaker (Bluetooth Audio Class)"
            }
        }

        return DeviceType.PLUG to "Detected via Bluetooth (confirm device type)"
    }

    /**
     * Best-effort BLE GATT Automation IO write when controlling a real paired/discovered BLE device.
     * Waits for [BluetoothGattCallback.onCharacteristicWrite] (or a bounded 4s timeout) before
     * disconnecting so the BLE packet finishes transmitting over the air.
     */
    @SuppressLint("MissingPermission")
    fun sendBestEffortGattState(context: Context, address: String, powerOn: Boolean) {
        if (address.isBlank() || !hasScanPermissions(context)) return
        val adapter = getAdapter(context) ?: return
        if (!adapter.isEnabled) return
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

        try {
            var closed = false
            var gattRef: BluetoothGatt? = null
            val timeoutRunnable = Runnable {
                if (!closed) {
                    closed = true
                    runCatching { gattRef?.disconnect() }
                    runCatching { gattRef?.close() }
                }
            }
            mainHandler.postDelayed(timeoutRunnable, 4_500L)

            gattRef = device.connectGatt(context.applicationContext, false, object : BluetoothGattCallback() {
                private fun finishGatt(gatt: BluetoothGatt) {
                    if (!closed) {
                        closed = true
                        mainHandler.removeCallbacks(timeoutRunnable)
                        runCatching { gatt.disconnect() }
                        runCatching { gatt.close() }
                    }
                }

                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        gatt.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        finishGatt(gatt)
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        finishGatt(gatt)
                        return
                    }
                    val service = gatt.getService(AUTOMATION_IO_SERVICE)
                    val char = service?.getCharacteristic(AUTOMATION_DIGITAL_CHAR)
                    if (char == null) {
                        finishGatt(gatt)
                        return
                    }
                    val payload = byteArrayOf(if (powerOn) 0x01 else 0x00)
                    val started = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.writeCharacteristic(
                                char,
                                payload,
                                android.bluetooth.BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                            ) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                        } else {
                            @Suppress("DEPRECATION")
                            char.value = payload
                            @Suppress("DEPRECATION")
                            gatt.writeCharacteristic(char)
                        }
                    } catch (_: Exception) {
                        false
                    }
                    if (!started) {
                        finishGatt(gatt)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onCharacteristicWrite(
                    gatt: BluetoothGatt,
                    characteristic: android.bluetooth.BluetoothGattCharacteristic,
                    status: Int
                ) {
                    finishGatt(gatt)
                }
            })
        } catch (e: Exception) {
            Log.d(TAG, "Best-effort GATT write skipped for $address: ${e.message}")
        }
    }
}
