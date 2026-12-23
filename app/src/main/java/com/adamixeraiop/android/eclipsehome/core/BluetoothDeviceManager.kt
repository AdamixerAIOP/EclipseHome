package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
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
    val detectionReason: String,
    val transportType: String = "BLE",
    val isUnnamed: Boolean = false,
    val bondState: Int = if (isPaired) BluetoothDevice.BOND_BONDED else BluetoothDevice.BOND_NONE,
    val serviceUuidCount: Int = 0
)

data class BluetoothCommandResult(
    val delivered: Boolean,
    val channelLabel: String,
    val detail: String
)

sealed class BluetoothPairingState {
    data object Idle : BluetoothPairingState()
    data class Bonding(val deviceName: String, val address: String) : BluetoothPairingState()
    data class Bonded(val deviceName: String, val address: String) : BluetoothPairingState()
    data class Failed(val reason: String) : BluetoothPairingState()
}

data class BluetoothVerificationResult(
    val verified: Boolean,
    val bonded: Boolean,
    val profileSummary: String,
    val discoveredServicesCount: Int = 0,
    val writableControlFound: Boolean = false,
    val errorDetail: String? = null
)

object BluetoothDeviceManager {
    private const val TAG = "EclipseBluetooth"

    // Standard Automation IO (0x1815 / 0x2A56)
    private val AUTOMATION_IO_SERVICE = UUID.fromString("00001815-0000-1000-8000-00805f9b34fb")
    private val AUTOMATION_DIGITAL_CHAR = UUID.fromString("00002a56-0000-1000-8000-00805f9b34fb")

    // Common BLE LED strips/bulbs: ELK-BLEDOM (0xFFF0 / 0xFFF3)
    private val BLEDOM_SERVICE = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    private val BLEDOM_WRITE_CHAR = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb")

    // Triones / HappyLighting / MagicHome BLE (0xFFD5 / 0xFFD9 and 0xFFE5 / 0xFFE9)
    private val TRIONES_SERVICE = UUID.fromString("0000ffd5-0000-1000-8000-00805f9b34fb")
    private val TRIONES_WRITE_CHAR = UUID.fromString("0000ffd9-0000-1000-8000-00805f9b34fb")
    private val MAGIC_HOME_SERVICE = UUID.fromString("0000ffe5-0000-1000-8000-00805f9b34fb")
    private val MAGIC_HOME_CHAR = UUID.fromString("0000ffe9-0000-1000-8000-00805f9b34fb")

    // Nordic UART Service (ESP32 / Arduino smart relays)
    private val NORDIC_UART_SERVICE = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    private val NORDIC_UART_RX_CHAR = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")

    private val GENERIC_ACCESS_SERVICE = UUID.fromString("00001800-0000-1000-8000-00805f9b34fb")
    private val GENERIC_ATTR_SERVICE = UUID.fromString("00001801-0000-1000-8000-00805f9b34fb")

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

    /**
     * On Android 11 and below, BLE scans return zero results unless device Location is enabled.
     */
    fun isLocationRequiredAndDisabled(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            !lm.isLocationEnabled
        } else {
            !lm.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
                !lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun buildLocationSettingsIntent(): Intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)

    fun observeBluetoothEnabled(
        context: Context,
        onStateChanged: (Boolean) -> Unit
    ): () -> Unit {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_ON) {
                        onStateChanged(true)
                    } else if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                        onStateChanged(false)
                    }
                }
            }
        }
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            true
        }.getOrDefault(false)

        return {
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun readBondedDevices(context: Context): List<DiscoveredBluetoothDevice> {
        if (!hasScanPermissions(context)) return emptyList()
        val adapter = getAdapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty().mapNotNull { device ->
                val address = device.address ?: return@mapNotNull null
                val rawName = runCatching { device.name }.getOrNull().orEmpty()
                val unnamed = rawName.isBlank()
                val displayName = rawName.ifBlank { "Paired Bluetooth (${address.takeLast(5)})" }
                val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                val uuids = runCatching {
                    device.uuids?.map { it.uuid.toString().lowercase(Locale.US) }.orEmpty()
                }.getOrDefault(emptyList())
                val transport = when (runCatching { device.type }.getOrDefault(BluetoothDevice.DEVICE_TYPE_UNKNOWN)) {
                    BluetoothDevice.DEVICE_TYPE_LE -> "BLE"
                    BluetoothDevice.DEVICE_TYPE_DUAL -> "BLE + Classic"
                    BluetoothDevice.DEVICE_TYPE_CLASSIC -> "Classic"
                    else -> "Paired"
                }
                val (type, reason) = classifyDevice(displayName, btClass, uuids)
                DiscoveredBluetoothDevice(
                    name = displayName,
                    address = address,
                    rssi = -45,
                    isPaired = true,
                    detectedType = type,
                    detectionReason = reason,
                    transportType = transport,
                    isUnnamed = unnamed,
                    bondState = BluetoothDevice.BOND_BONDED,
                    serviceUuidCount = uuids.size
                )
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing permission reading bonded devices", se)
            emptyList()
        }
    }

    /**
     * Performs a real two-phase scan:
     * 1) Immediately emits already-bonded Android Bluetooth devices.
     * 2) Low-latency BLE scan (8s) surfacing real scan failures & keeping unnamed smart devices visible.
     * 3) Classic Bluetooth inquiry discovery (8s) for TVs, speakers, and dual-mode appliances.
     */
    @SuppressLint("MissingPermission")
    fun startDiscoverySession(
        context: Context,
        scope: CoroutineScope,
        onDeviceDiscovered: (DiscoveredBluetoothDevice) -> Unit,
        onPhaseChanged: (String) -> Unit = {},
        onScanCompleted: (String?) -> Unit
    ): () -> Unit {
        if (!isBluetoothHardwarePresent(context)) {
            onScanCompleted("No Bluetooth radio found on this device. Switch to Manual Wi-Fi/LAN Setup.")
            return {}
        }
        val adapter = getAdapter(context)
        if (adapter == null || !adapter.isEnabled) {
            onScanCompleted("Bluetooth is turned off. Turn on Bluetooth to scan nearby devices.")
            return {}
        }
        if (!hasScanPermissions(context)) {
            onScanCompleted("Grant Nearby Devices / Bluetooth permissions to scan.")
            return {}
        }
        if (isLocationRequiredAndDisabled(context)) {
            onScanCompleted("Turn on Android Location Services so BLE devices can be discovered.")
            return {}
        }

        // Emit bonded devices immediately so already-paired hardware is always selectable
        readBondedDevices(context).forEach(onDeviceDiscovered)

        var stopped = false
        var activeJob: Job? = null
        val bleScanner = adapter.bluetoothLeScanner
        var receiverRegistered = false
        var bleErrorNote: String? = null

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
                            val unnamed = rawName.isBlank()
                            val displayName = rawName.ifBlank { "Bluetooth Device (${address.takeLast(5)})" }
                            val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                            val bond = runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
                            val (type, reason) = classifyDevice(displayName, btClass, emptyList())
                            onDeviceDiscovered(
                                DiscoveredBluetoothDevice(
                                    name = displayName,
                                    address = address,
                                    rssi = if (rssi == Short.MIN_VALUE.toInt()) -72 else rssi,
                                    isPaired = bond == BluetoothDevice.BOND_BONDED,
                                    detectedType = type,
                                    detectionReason = if (unnamed) "Classic Bluetooth broadcast ($address)" else reason,
                                    transportType = "Classic",
                                    isUnnamed = unnamed,
                                    bondState = bond
                                )
                            )
                        }
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        if (!stopped) {
                            stopped = true
                            onScanCompleted(bleErrorNote)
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
                val advName = result.scanRecord?.deviceName
                    ?: runCatching { device.name }.getOrNull().orEmpty()
                val btClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
                val serviceUuids = result.scanRecord?.serviceUuids
                    ?.map { it.uuid.toString().lowercase(Locale.US) }
                    .orEmpty()
                val unnamed = advName.isBlank()
                val displayName = advName.ifBlank {
                    "BLE Device (${address.takeLast(5)})"
                }
                val bond = runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
                val (type, reason) = classifyDevice(displayName, btClass, serviceUuids)
                val resolvedReason = if (unnamed && serviceUuids.isEmpty()) {
                    "Nearby BLE advertiser (${result.rssi} dBm)"
                } else {
                    reason
                }
                onDeviceDiscovered(
                    DiscoveredBluetoothDevice(
                        name = displayName,
                        address = address,
                        rssi = result.rssi,
                        isPaired = bond == BluetoothDevice.BOND_BONDED,
                        detectedType = type,
                        detectionReason = resolvedReason,
                        transportType = "BLE",
                        isUnnamed = unnamed,
                        bondState = bond,
                        serviceUuidCount = serviceUuids.size
                    )
                )
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                val reason = bleScanErrorMessage(errorCode)
                Log.w(TAG, "BLE scan failed: $reason (code=$errorCode)")
                bleErrorNote = reason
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
                if (adapter.isDiscovering) {
                    runCatching { adapter.cancelDiscovery() }
                }
                if (bleScanner != null) {
                    onPhaseChanged("Scanning BLE smart devices (Low Latency)…")
                    val settings = ScanSettings.Builder()
                        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                        .build()
                    bleScanner.startScan(null, settings, bleCallback)
                    delay(8_000L)
                    runCatching { bleScanner.stopScan(bleCallback) }
                } else {
                    bleErrorNote = "BLE scanner unavailable on this adapter; trying Classic discovery."
                }
                if (stopped) return@launch

                onPhaseChanged("Scanning Classic Bluetooth appliances & audio…")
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
                val startedClassic = adapter.startDiscovery()
                if (!startedClassic) {
                    val note = bleErrorNote ?: "Classic Bluetooth discovery could not start on this device."
                    cleanup()
                    onScanCompleted(note)
                    return@launch
                }
                delay(8_000L)
                if (!stopped) {
                    cleanup()
                    onScanCompleted(bleErrorNote)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Bluetooth scan security error", e)
                cleanup()
                onScanCompleted("Bluetooth permission denied by Android.")
            } catch (e: Exception) {
                Log.w(TAG, "Bluetooth scan error", e)
                cleanup()
                onScanCompleted(e.localizedMessage ?: "Bluetooth scan stopped unexpectedly.")
            }
        }

        return { cleanup() }
    }

    /**
     * Triggers real Android Bluetooth bonding (createBond) and observes ACTION_BOND_STATE_CHANGED.
     * Cancels active discovery first so Android's Bluetooth stack doesn't drop the pairing handshake.
     */
    @SuppressLint("MissingPermission")
    fun pairDevice(
        context: Context,
        address: String,
        fallbackName: String,
        onStateChanged: (BluetoothPairingState) -> Unit
    ): () -> Unit {
        if (!hasScanPermissions(context)) {
            onStateChanged(BluetoothPairingState.Failed("Grant Bluetooth Connect permission to pair."))
            return {}
        }
        val adapter = getAdapter(context)
        if (adapter == null || !adapter.isEnabled) {
            onStateChanged(BluetoothPairingState.Failed("Bluetooth is turned off."))
            return {}
        }
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            onStateChanged(BluetoothPairingState.Failed("Invalid Bluetooth address ($address)."))
            return {}
        }
        val label = runCatching { device.name }.getOrNull().orEmpty().ifBlank { fallbackName }
        val currentBond = runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
        if (currentBond == BluetoothDevice.BOND_BONDED) {
            onStateChanged(BluetoothPairingState.Bonded(label, address))
            return {}
        }

        // Cancel active discovery before createBond() to avoid Android stack rejection
        runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }

        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false
        var registered = false

        lateinit var receiver: BroadcastReceiver
        fun cleanup() {
            if (!finished) {
                finished = true
            }
            mainHandler.removeCallbacksAndMessages(null)
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
                registered = false
            }
        }

        receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (finished || intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
                val changedDevice: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
                if (changedDevice?.address != address) return

                val newState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                val prevState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothDevice.ERROR)
                when (newState) {
                    BluetoothDevice.BOND_BONDING -> {
                        onStateChanged(BluetoothPairingState.Bonding(label, address))
                    }

                    BluetoothDevice.BOND_BONDED -> {
                        cleanup()
                        onStateChanged(BluetoothPairingState.Bonded(label, address))
                    }

                    BluetoothDevice.BOND_NONE -> {
                        if (prevState == BluetoothDevice.BOND_BONDING) {
                            cleanup()
                            onStateChanged(
                                BluetoothPairingState.Failed(
                                    "Pairing cancelled or rejected by $label. Put the device in pairing mode and retry."
                                )
                            )
                        }
                    }
                }
            }
        }

        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            true
        }.getOrDefault(false)

        mainHandler.postDelayed({
            if (!finished) {
                cleanup()
                onStateChanged(
                    BluetoothPairingState.Failed("Pairing timed out (30s). Confirm the pairing prompt on both devices.")
                )
            }
        }, 30_000L)

        onStateChanged(BluetoothPairingState.Bonding(label, address))
        val initiated = runCatching { device.createBond() }.getOrDefault(false)
        if (!initiated) {
            cleanup()
            onStateChanged(
                BluetoothPairingState.Failed(
                    "Android could not start pairing with $label. Some BLE-only devices connect directly via GATT without OS bonding — tap Verify Connection below."
                )
            )
            return {}
        }

        return { cleanup() }
    }

    /**
     * Performs a real hardware connection check before linking:
     * - Cancels active discovery first (prevents Android GATT status 133).
     * - For audio speakers that are bonded, checks real A2DP/Headset connection profiles.
     * - For BLE & smart devices, opens a real TRANSPORT_LE GATT connection and discovers services.
     */
    @SuppressLint("MissingPermission")
    fun verifyDeviceConnection(
        context: Context,
        address: String,
        deviceType: DeviceType,
        onResult: (BluetoothVerificationResult) -> Unit
    ): () -> Unit {
        if (!hasScanPermissions(context)) {
            onResult(
                BluetoothVerificationResult(
                    verified = false,
                    bonded = false,
                    profileSummary = "Permission required",
                    errorDetail = "Grant Bluetooth permissions to verify connection."
                )
            )
            return {}
        }
        val adapter = getAdapter(context)
        if (adapter == null || !adapter.isEnabled) {
            onResult(
                BluetoothVerificationResult(
                    verified = false,
                    bonded = false,
                    profileSummary = "Bluetooth off",
                    errorDetail = "Turn on Bluetooth before verifying."
                )
            )
            return {}
        }
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            onResult(
                BluetoothVerificationResult(
                    verified = false,
                    bonded = false,
                    profileSummary = "Invalid MAC",
                    errorDetail = "Invalid Bluetooth address ($address)."
                )
            )
            return {}
        }

        runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }
        val isBonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)

        // Real Classic Audio profile verification for bonded Bluetooth speakers/headphones
        if (deviceType == DeviceType.SPEAKER && isBonded) {
            val a2dpState = runCatching { adapter.getProfileConnectionState(BluetoothProfile.A2DP) }
                .getOrDefault(BluetoothProfile.STATE_DISCONNECTED)
            val headsetState = runCatching { adapter.getProfileConnectionState(BluetoothProfile.HEADSET) }
                .getOrDefault(BluetoothProfile.STATE_DISCONNECTED)
            val audioConnected = a2dpState == BluetoothProfile.STATE_CONNECTED ||
                headsetState == BluetoothProfile.STATE_CONNECTED
            if (audioConnected) {
                onResult(
                    BluetoothVerificationResult(
                        verified = true,
                        bonded = true,
                        profileSummary = "Paired & Bluetooth Audio (A2DP/AVRCP) active",
                        discoveredServicesCount = 1,
                        writableControlFound = true
                    )
                )
                return {}
            }
        }

        val mainHandler = Handler(Looper.getMainLooper())
        var closed = false
        var gattRef: BluetoothGatt? = null

        fun finish(gatt: BluetoothGatt?, result: BluetoothVerificationResult) {
            if (!closed) {
                closed = true
                mainHandler.removeCallbacksAndMessages(null)
                runCatching { gatt?.disconnect() }
                runCatching { gatt?.close() }
                mainHandler.post { onResult(result) }
            }
        }

        mainHandler.postDelayed({
            finish(
                gattRef,
                BluetoothVerificationResult(
                    verified = false,
                    bonded = isBonded,
                    profileSummary = if (isBonded) "Paired (GATT timed out)" else "BLE GATT timeout",
                    errorDetail = if (isBonded) {
                        "Device is paired with Android, but did not respond to BLE GATT within 9s (it may be Classic-only or asleep)."
                    } else {
                        "No BLE GATT response within 9s. Move closer or put the device in pairing mode."
                    }
                )
            )
        }, 9_000L)

        try {
            val callback = object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                        val startedDiscovery = runCatching { gatt.discoverServices() }.getOrDefault(false)
                        if (!startedDiscovery) {
                            finish(
                                gatt,
                                BluetoothVerificationResult(
                                    verified = true,
                                    bonded = isBonded,
                                    profileSummary = "BLE connected (service discovery unavailable)",
                                    discoveredServicesCount = 0,
                                    writableControlFound = false
                                )
                            )
                        }
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        val hint = when (status) {
                            133 -> "GATT 133 — device busy, out of range, or Classic-only"
                            8 -> "Connection timeout (status 8) — device moved out of range"
                            19 -> "Remote device closed connection (status 19)"
                            22 -> "Local host terminated connection (status 22)"
                            else -> "Disconnected (GATT status $status)"
                        }
                        finish(
                            gatt,
                            BluetoothVerificationResult(
                                verified = false,
                                bonded = isBonded,
                                profileSummary = if (isBonded) "Paired (BLE unavailable)" else "Connection failed",
                                errorDetail = hint
                            )
                        )
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        finish(
                            gatt,
                            BluetoothVerificationResult(
                                verified = false,
                                bonded = isBonded,
                                profileSummary = "Service discovery failed",
                                errorDetail = "BLE connected, but service discovery failed (status $status)."
                            )
                        )
                        return
                    }
                    val services = gatt.services.orEmpty()
                    val writable = resolveWritableTarget(gatt, powerOn = true, numericValue = 100L)
                    val summary = when {
                        writable != null -> "Verified • ${services.size} GATT service(s) • ${writable.first} ready"
                        services.isNotEmpty() -> "Connected • ${services.size} GATT service(s) (read-only/proprietary)"
                        else -> "Connected • No public GATT services exposed"
                    }
                    finish(
                        gatt,
                        BluetoothVerificationResult(
                            verified = true,
                            bonded = isBonded,
                            profileSummary = summary,
                            discoveredServicesCount = services.size,
                            writableControlFound = writable != null
                        )
                    )
                }
            }

            gattRef = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context.applicationContext, false, callback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context.applicationContext, false, callback)
            }
        } catch (e: Exception) {
            finish(
                gattRef,
                BluetoothVerificationResult(
                    verified = false,
                    bonded = isBonded,
                    profileSummary = "Verification error",
                    errorDetail = e.localizedMessage ?: "Failed to open BLE GATT connection."
                )
            )
        }

        return {
            if (!closed) {
                closed = true
                mainHandler.removeCallbacksAndMessages(null)
                runCatching { gattRef?.disconnect() }
                runCatching { gattRef?.close() }
            }
        }
    }

    private fun bleScanErrorMessage(errorCode: Int): String = when (errorCode) {
        ScanCallback.SCAN_FAILED_ALREADY_STARTED -> "BLE scan already active — tap Rescan in a moment."
        ScanCallback.SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "Android Bluetooth stack busy (app registration failed). Toggle Bluetooth off and on."
        ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED -> "BLE scanning is not supported on this hardware."
        ScanCallback.SCAN_FAILED_INTERNAL_ERROR -> "Android Bluetooth internal error during BLE scan."
        ScanCallback.SCAN_FAILED_OUT_OF_HARDWARE_RESOURCES -> "Bluetooth radio out of hardware scan slots."
        ScanCallback.SCAN_FAILED_SCANNING_TOO_FREQUENTLY -> "Scanning too frequently (Android throttle). Wait 15 seconds and tap Rescan."
        else -> "BLE scan error (code $errorCode)."
    }

    fun classifyDevice(
        name: String,
        bluetoothDeviceClass: Int?,
        serviceUuids: List<String>
    ): Pair<DeviceType, String> {
        val lower = name.lowercase(Locale.US)
        val joinedUuids = serviceUuids.joinToString(",")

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

            listOf("light", "lamp", "bulb", "hue", "lifx", "nanoleaf", "govee", "yeelight", "wiz", "led", "elk-bledom", "triones").any { it in lower } ->
                return DeviceType.LIGHT to "Detected as Smart Light (device signature)"

            listOf("plug", "outlet", "socket", "kasa", "tapo", "meross", "shelly", "switch").any { it in lower } ->
                return DeviceType.PLUG to "Detected as Smart Plug (device signature)"

            listOf("sensor", "temp", "humid", "aqi", "hygrometer", "thermometer", "meter", "motion").any { it in lower } ->
                return DeviceType.SENSOR_HUB to "Detected as Sensor Hub (telemetry signature)"

            listOf("speaker", "soundbar", "sonos", "bose", "jbl", "marshall", "echo", "homepod", "audio", "subwoofer", "buds", "airpods", "headphone").any { it in lower } ->
                return DeviceType.SPEAKER to "Detected as Speaker (audio signature)"
        }

        when {
            "181a" in joinedUuids -> return DeviceType.SENSOR_HUB to "Detected as Sensor Hub (GATT 0x181A)"
            "1815" in joinedUuids -> return DeviceType.PLUG to "Detected as Smart Switch/Plug (GATT 0x1815)"
            "fff0" in joinedUuids -> return DeviceType.LIGHT to "Detected as Smart BLE LED (GATT 0xFFF0)"
            "184e" in joinedUuids || "1853" in joinedUuids -> return DeviceType.SPEAKER to "Detected as Audio Device (BLE Audio)"
        }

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
     * Legacy convenience wrapper kept for backwards compatibility.
     */
    @SuppressLint("MissingPermission")
    fun sendBestEffortGattState(context: Context, address: String, powerOn: Boolean) {
        sendDeviceCommand(
            context = context,
            address = address,
            deviceType = DeviceType.PLUG,
            powerOn = powerOn,
            numericValue = if (powerOn) 100L else 0L,
            tools = emptyMap(),
            onResult = {}
        )
    }

    /**
     * Multi-profile real Bluetooth controller:
     * 1. For Bluetooth speakers/audio devices: applies real system AudioManager volume, mute,
     *    and AVRCP Play/Pause/Next/Prev media key events.
     * 2. For BLE smart devices (lights, plugs, locks, fans, ESP32 relays): connects GATT using
     *    TRANSPORT_LE and writes protocol-accurate frames across Automation IO (0x1815),
     *    ELK-BLEDOM LED (0xFFF0), Triones/MagicHome LED (0xFFD5/0xFFE5), Nordic UART, or
     *    first writable custom characteristic.
     */
    @SuppressLint("MissingPermission")
    fun sendDeviceCommand(
        context: Context,
        address: String,
        deviceType: DeviceType,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>,
        onResult: (BluetoothCommandResult) -> Unit
    ) {
        // Real Bluetooth Audio / AVRCP control for speakers & media playback
        if (deviceType == DeviceType.SPEAKER) {
            val audioResult = dispatchBluetoothAudioControl(context, powerOn, numericValue, tools)
            if (audioResult.delivered) {
                onResult(audioResult)
                return
            }
        }

        if (address.isBlank()) {
            onResult(BluetoothCommandResult(false, "Bluetooth", "No Bluetooth address linked"))
            return
        }
        if (!hasScanPermissions(context)) {
            onResult(BluetoothCommandResult(false, "Bluetooth", "Grant Bluetooth permission to control"))
            return
        }
        val adapter = getAdapter(context)
        if (adapter == null || !adapter.isEnabled) {
            onResult(BluetoothCommandResult(false, "Bluetooth", "Turn on Bluetooth to control device"))
            return
        }

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            onResult(BluetoothCommandResult(false, "Bluetooth", "Invalid Bluetooth address ($address)"))
            return
        }

        // Cancel active discovery before opening GATT to prevent status 133 failures
        runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }

        val mainHandler = Handler(Looper.getMainLooper())
        try {
            var closed = false
            var gattRef: BluetoothGatt? = null

            fun finishGatt(gatt: BluetoothGatt?, result: BluetoothCommandResult) {
                if (!closed) {
                    closed = true
                    mainHandler.removeCallbacksAndMessages(null)
                    runCatching { gatt?.disconnect() }
                    runCatching { gatt?.close() }
                    mainHandler.post { onResult(result) }
                }
            }

            mainHandler.postDelayed({
                finishGatt(
                    gattRef,
                    BluetoothCommandResult(
                        delivered = false,
                        channelLabel = "BLE GATT",
                        detail = "BLE timeout — device out of range or asleep"
                    )
                )
            }, 8_000L)

            val callback = object : BluetoothGattCallback() {
                private var usedProfile = "BLE GATT"

                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                        gatt.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        finishGatt(
                            gatt,
                            BluetoothCommandResult(
                                delivered = false,
                                channelLabel = "BLE GATT",
                                detail = "BLE disconnected (status $status)"
                            )
                        )
                    }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        finishGatt(
                            gatt,
                            BluetoothCommandResult(false, "BLE GATT", "BLE service discovery failed ($status)")
                        )
                        return
                    }

                    val target = resolveWritableTarget(gatt, powerOn, numericValue)
                    if (target == null) {
                        finishGatt(
                            gatt,
                            BluetoothCommandResult(
                                delivered = false,
                                channelLabel = "BLE GATT",
                                detail = "Connected, no writable smart-control characteristic found"
                            )
                        )
                        return
                    }

                    usedProfile = target.first
                    val char = target.second
                    val payload = target.third
                    val writeType = if ((char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 &&
                        (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) == 0
                    ) {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    }

                    val started = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.writeCharacteristic(char, payload, writeType) ==
                                android.bluetooth.BluetoothStatusCodes.SUCCESS
                        } else {
                            @Suppress("DEPRECATION")
                            char.writeType = writeType
                            @Suppress("DEPRECATION")
                            char.value = payload
                            @Suppress("DEPRECATION")
                            gatt.writeCharacteristic(char)
                        }
                    } catch (_: Exception) {
                        false
                    }

                    if (!started) {
                        finishGatt(
                            gatt,
                            BluetoothCommandResult(false, usedProfile, "BLE write rejected by device")
                        )
                    } else if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) {
                        mainHandler.postDelayed({
                            finishGatt(
                                gatt,
                                BluetoothCommandResult(
                                    delivered = true,
                                    channelLabel = usedProfile,
                                    detail = "Delivered via $usedProfile OK"
                                )
                            )
                        }, 250L)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onCharacteristicWrite(
                    gatt: BluetoothGatt,
                    characteristic: BluetoothGattCharacteristic,
                    status: Int
                ) {
                    val ok = status == BluetoothGatt.GATT_SUCCESS
                    finishGatt(
                        gatt,
                        BluetoothCommandResult(
                            delivered = ok,
                            channelLabel = usedProfile,
                            detail = if (ok) "Delivered via $usedProfile OK" else "BLE write error ($status)"
                        )
                    )
                }
            }

            gattRef = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context.applicationContext, false, callback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context.applicationContext, false, callback)
            }
        } catch (e: Exception) {
            Log.d(TAG, "BLE control error for $address: ${e.message}")
            onResult(BluetoothCommandResult(false, "BLE", e.localizedMessage ?: "BLE control failed"))
        }
    }

    private fun resolveWritableTarget(
        gatt: BluetoothGatt,
        powerOn: Boolean,
        numericValue: Long
    ): Triple<String, BluetoothGattCharacteristic, ByteArray>? {
        // 1. Standard Automation IO
        gatt.getService(AUTOMATION_IO_SERVICE)?.getCharacteristic(AUTOMATION_DIGITAL_CHAR)?.let { ch ->
            return Triple("BLE Automation IO", ch, byteArrayOf(if (powerOn) 0x01 else 0x00))
        }

        // 2. ELK-BLEDOM smart LED strips & bulbs
        gatt.getService(BLEDOM_SERVICE)?.getCharacteristic(BLEDOM_WRITE_CHAR)?.let { ch ->
            val payload = if (powerOn) {
                byteArrayOf(0x7E, 0x00, 0x04, 0xF0.toByte(), 0x00, 0x01, 0xFF.toByte(), 0x00, 0xEF.toByte())
            } else {
                byteArrayOf(0x7E, 0x00, 0x04, 0x00, 0x00, 0x00, 0xFF.toByte(), 0x00, 0xEF.toByte())
            }
            return Triple("BLE Smart LED (BLEDOM)", ch, payload)
        }

        // 3. Triones / HappyLighting / MagicHome BLE bulbs
        val trionesChar = gatt.getService(TRIONES_SERVICE)?.getCharacteristic(TRIONES_WRITE_CHAR)
            ?: gatt.getService(MAGIC_HOME_SERVICE)?.getCharacteristic(MAGIC_HOME_CHAR)
        if (trionesChar != null) {
            val payload = if (powerOn) {
                byteArrayOf(0xCC.toByte(), 0x23, 0x33)
            } else {
                byteArrayOf(0xCC.toByte(), 0x24, 0x33)
            }
            return Triple("BLE Smart LED (Triones)", trionesChar, payload)
        }

        // 4. Nordic UART (ESP32 / Arduino relays)
        gatt.getService(NORDIC_UART_SERVICE)?.getCharacteristic(NORDIC_UART_RX_CHAR)?.let { ch ->
            val cmd = if (powerOn) "ON:$numericValue\n" else "OFF:0\n"
            return Triple("BLE Nordic UART", ch, cmd.toByteArray(Charsets.UTF_8))
        }

        // 5. Generic custom writable GATT characteristic fallback
        for (service in gatt.services.orEmpty()) {
            if (service.uuid == GENERIC_ACCESS_SERVICE || service.uuid == GENERIC_ATTR_SERVICE) continue
            for (ch in service.characteristics.orEmpty()) {
                val props = ch.properties
                val writable = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                if (writable) {
                    return Triple("BLE Custom GATT", ch, byteArrayOf(if (powerOn) 0x01 else 0x00))
                }
            }
        }
        return null
    }

    private fun dispatchBluetoothAudioControl(
        context: Context,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): BluetoothCommandResult {
        return try {
            val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return BluetoothCommandResult(false, "Audio", "AudioManager unavailable")

            val muted = tools["muted"] == "true" || !powerOn
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val targetVol = if (muted) {
                0
            } else {
                ((numericValue.coerceIn(0L, 100L) * maxVol) / 100L).toInt().coerceIn(0, maxVol)
            }
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)

            val mediaKey = when (tools["lastTrackAction"]) {
                "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
                "PREV" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                else -> when (tools["playback"]) {
                    "Playing" -> if (powerOn) KeyEvent.KEYCODE_MEDIA_PLAY else KeyEvent.KEYCODE_MEDIA_PAUSE
                    "Paused" -> KeyEvent.KEYCODE_MEDIA_PAUSE
                    else -> null
                }
            }
            if (mediaKey != null) {
                val now = SystemClock.uptimeMillis()
                audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, mediaKey, 0))
                audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, mediaKey, 0))
            }

            val volPct = if (muted) 0 else numericValue.coerceIn(0L, 100L)
            BluetoothCommandResult(
                delivered = true,
                channelLabel = "Bluetooth Audio / AVRCP",
                detail = "Delivered via Bluetooth Audio (Vol $volPct%) OK"
            )
        } catch (e: Exception) {
            BluetoothCommandResult(false, "Bluetooth Audio", e.localizedMessage ?: "Audio control error")
        }
    }
}
