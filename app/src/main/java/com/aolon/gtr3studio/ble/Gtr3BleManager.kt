package com.aolon.gtr3studio.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque
import java.util.UUID

data class ScannedWatch(
    val name: String,
    val address: String,
    val rssi: Int,
    val isLikelyGtr3: Boolean
)

data class DiscoveredCharacteristic(
    val uuid: String,
    val properties: List<String>,
    val label: String,
    val lastValueHex: String? = null
)

data class DiscoveredService(
    val uuid: String,
    val label: String,
    val characteristics: List<DiscoveredCharacteristic>
)

data class BleUiState(
    val isBluetoothAvailable: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val bondedDevices: List<ScannedWatch> = emptyList(),
    val scannedDevices: List<ScannedWatch> = emptyList(),
    val connectionStatus: String = "Belum terhubung",
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val isAppleDeviceWarning: Boolean = false,
    val batteryPercent: Int? = null,
    val heartRateBpm: Int? = null,
    val manufacturerName: String? = null,
    val modelNumber: String? = null,
    val firmwareRevision: String? = null,
    val services: List<DiscoveredService> = emptyList(),
    val logLines: List<String> = emptyList(),
    val lastError: String? = null
)

class Gtr3BleManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private var activeGatt: BluetoothGatt? = null
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()

    private val _state = MutableStateFlow(
        BleUiState(
            isBluetoothAvailable = bluetoothAdapter != null,
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
            hasPermissions = hasBlePermissions()
        )
    )
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!hasBlePermissions()) return
            val device = result.device ?: return
            val rawName = runCatching { device.name }.getOrNull()
                ?: result.scanRecord?.deviceName
                ?: "Perangkat BLE (tanpa nama)"
            val address = device.address ?: return
            val lower = rawName.lowercase()
            val isLikelyGtr3 = lower.contains("aolon") || lower.contains("gtr") || lower.contains("watch")

            val entry = ScannedWatch(
                name = rawName,
                address = address,
                rssi = result.rssi,
                isLikelyGtr3 = isLikelyGtr3
            )
            _state.update { current ->
                val updated = current.scannedDevices
                    .filterNot { it.address == address }
                    .plus(entry)
                    .sortedWith(
                        compareByDescending<ScannedWatch> { it.isLikelyGtr3 }
                            .thenByDescending { it.rssi }
                    )
                current.copy(scannedDevices = updated)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            appendLog("Scan BLE gagal (kode $errorCode)")
            _state.update { it.copy(isScanning = false, lastError = "Scan gagal (kode $errorCode)") }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val deviceName = if (hasBlePermissions()) {
                runCatching { gatt.device.name }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Perangkat BLE (tanpa nama)"
            } else "Perangkat BLE (tanpa nama)"

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    appendLog("Terhubung ke $deviceName (${gatt.device.address}), memulai discoverServices()")
                    _state.update {
                        it.copy(
                            connectionStatus = "Terhubung — membaca layanan GATT...",
                            connectedDeviceName = deviceName,
                            connectedDeviceAddress = gatt.device.address,
                            lastError = null
                        )
                    }
                    if (hasBlePermissions()) {
                        gatt.discoverServices()
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    appendLog("Koneksi terputus (status=$status)")
                    readQueue.clear()
                    activeGatt?.close()
                    activeGatt = null
                    _state.update {
                        it.copy(
                            connectionStatus = "Terputus",
                            connectedDeviceName = null,
                            connectedDeviceAddress = null,
                            services = emptyList()
                        )
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("discoverServices gagal (status=$status)")
                _state.update { it.copy(connectionStatus = "Gagal membaca GATT (status=$status)") }
                return
            }

            readQueue.clear()
            val discovered = gatt.services.map { service ->
                val svcUuid = service.uuid.toString().lowercase()
                val chars = service.characteristics.map { ch ->
                    val chUuid = ch.uuid.toString().lowercase()
                    val props = formatProperties(ch.properties)
                    if (shouldAutoRead(chUuid) && (ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                        readQueue.add(ch)
                    }
                    if (chUuid == CHAR_HEART_RATE && (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                        enableNotification(gatt, ch)
                    }
                    DiscoveredCharacteristic(
                        uuid = chUuid,
                        properties = props,
                        label = labelForCharacteristic(chUuid)
                    )
                }
                DiscoveredService(
                    uuid = svcUuid,
                    label = labelForService(svcUuid),
                    characteristics = chars
                )
            }

            val looksLikeApple = discovered.any {
                it.uuid.startsWith("d0611e78") || it.uuid.startsWith("9fa480e0") || it.uuid.startsWith("7905f431")
            }
            if (looksLikeApple) {
                appendLog("Peringatan: UUID Apple terdeteksi — kemungkinan ini iPhone/iPad, bukan Aolon GTR3")
            }
            appendLog("Ditemukan ${discovered.size} layanan GATT pada perangkat")
            _state.update {
                it.copy(
                    connectionStatus = if (looksLikeApple) {
                        "Terhubung ke perangkat Apple (${discovered.size} layanan)"
                    } else {
                        "Terhubung (${discovered.size} layanan)"
                    },
                    isAppleDeviceWarning = looksLikeApple,
                    services = discovered
                )
            }
            processNextRead(gatt)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                handleCharacteristicValue(characteristic.uuid.toString().lowercase(), characteristic.value)
            }
            processNextRead(gatt)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                handleCharacteristicValue(characteristic.uuid.toString().lowercase(), value)
            }
            processNextRead(gatt)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            handleCharacteristicValue(characteristic.uuid.toString().lowercase(), characteristic.value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleCharacteristicValue(characteristic.uuid.toString().lowercase(), value)
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshEnvironmentState() {
        val permsOk = hasBlePermissions()
        val bonded = if (permsOk && bluetoothAdapter != null) {
            runCatching {
                bluetoothAdapter?.bondedDevices.orEmpty().map { dev ->
                    val name = runCatching { dev.name }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Perangkat Ter-pair (tanpa nama)"
                    val lower = name.lowercase()
                    val likely = lower.contains("aolon") || lower.contains("gtr") || lower.contains("watch")
                    ScannedWatch(
                        name = name,
                        address = dev.address,
                        rssi = 0,
                        isLikelyGtr3 = likely
                    )
                }.sortedWith(
                    compareByDescending<ScannedWatch> { it.isLikelyGtr3 }
                        .thenBy { it.name.lowercase() }
                )
            }.getOrDefault(emptyList())
        } else emptyList()

        _state.update {
            it.copy(
                isBluetoothAvailable = bluetoothAdapter != null,
                isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
                hasPermissions = permsOk,
                bondedDevices = bonded
            )
        }
    }

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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

    fun hasBlePermissions(): Boolean =
        requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshEnvironmentState()
        val adapter = bluetoothAdapter ?: run {
            _state.update { it.copy(lastError = "Perangkat ini tidak memiliki Bluetooth") }
            return
        }
        if (!adapter.isEnabled) {
            _state.update { it.copy(lastError = "Aktifkan Bluetooth terlebih dahulu") }
            return
        }
        if (!hasBlePermissions()) {
            _state.update { it.copy(lastError = "Izin Bluetooth belum diberikan") }
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _state.update { it.copy(lastError = "BLE scanner tidak tersedia") }
            return
        }

        stopScan()
        _state.update { it.copy(isScanning = true, scannedDevices = emptyList(), lastError = null) }
        appendLog("Memulai scan BLE selama 12 detik...")
        scanner.startScan(scanCallback)

        mainHandler.postDelayed({
            if (_state.value.isScanning) {
                stopScan()
                appendLog("Scan BLE selesai (${_state.value.scannedDevices.size} perangkat)")
            }
        }, SCAN_TIMEOUT_MS)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (hasBlePermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (!hasBlePermissions()) {
            _state.update { it.copy(lastError = "Izin Bluetooth belum diberikan") }
            return
        }
        val adapter = bluetoothAdapter ?: return
        stopScan()
        disconnect()

        val device: BluetoothDevice = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: run {
            _state.update { it.copy(lastError = "Alamat BLE tidak valid: $address") }
            return
        }

        appendLog("Menghubungkan ke $address...")
        _state.update { it.copy(connectionStatus = "Menghubungkan ke $address...", lastError = null) }
        activeGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        readQueue.clear()
        if (hasBlePermissions()) {
            runCatching { activeGatt?.disconnect() }
            runCatching { activeGatt?.close() }
        }
        activeGatt = null
        _state.update {
            it.copy(
                connectionStatus = "Belum terhubung",
                connectedDeviceName = null,
                connectedDeviceAddress = null,
                isAppleDeviceWarning = false,
                manufacturerName = null,
                modelNumber = null,
                firmwareRevision = null,
                batteryPercent = null,
                heartRateBpm = null,
                services = emptyList()
            )
        }
    }

    /** Counts vendor-specific writable characteristics that might be used for custom dial transfer. */
    fun findCandidateVendorWriteCharacteristics(): List<DiscoveredCharacteristic> {
        return _state.value.services
            .filterNot { it.uuid.startsWith("000018") }
            .flatMap { it.characteristics }
            .filter { ch ->
                ch.properties.contains("WRITE") || ch.properties.contains("WRITE_NO_RESP")
            }
    }

    fun exportGattReport(): String {
        val s = _state.value
        return buildString {
            appendLine("=== Aolon GTR3 BLE GATT Report ===")
            appendLine("Device: ${s.connectedDeviceName ?: "Tidak terhubung"}")
            appendLine("Address: ${s.connectedDeviceAddress ?: "-"}")
            appendLine("Manufacturer: ${s.manufacturerName ?: "-"}")
            appendLine("Model: ${s.modelNumber ?: "-"}")
            appendLine("Firmware: ${s.firmwareRevision ?: "-"}")
            appendLine("Battery: ${s.batteryPercent?.let { "$it%" } ?: "-"}")
            appendLine("Heart Rate: ${s.heartRateBpm?.let { "$it BPM" } ?: "-"}")
            appendLine()
            appendLine("Services (${s.services.size}):")
            s.services.forEach { svc ->
                appendLine("- [${svc.label}] ${svc.uuid}")
                svc.characteristics.forEach { ch ->
                    appendLine("    • [${ch.label}] ${ch.uuid} (${ch.properties.joinToString(", ")})")
                    if (ch.lastValueHex != null) {
                        appendLine("      valueHex=${ch.lastValueHex}")
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun processNextRead(gatt: BluetoothGatt) {
        if (!hasBlePermissions()) return
        val next = readQueue.pollFirst() ?: return
        runCatching { gatt.readCharacteristic(next) }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotification(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        if (!hasBlePermissions()) return
        runCatching {
            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(UUID.fromString(DESCRIPTOR_CCCD)) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }
    }

    private fun handleCharacteristicValue(uuid: String, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) return
        val hex = bytes.joinToString(" ") { String.format("%02X", it) }

        _state.update { current ->
            val updatedServices = current.services.map { svc ->
                svc.copy(
                    characteristics = svc.characteristics.map { ch ->
                        if (ch.uuid == uuid) ch.copy(lastValueHex = hex) else ch
                    }
                )
            }
            var next = current.copy(services = updatedServices)
            when (uuid) {
                CHAR_BATTERY -> {
                    val level = bytes[0].toInt() and 0xFF
                    next = next.copy(batteryPercent = level.coerceIn(0, 100))
                }
                CHAR_MANUFACTURER -> {
                    val mfg = bytes.decodeToString().trim()
                    next = next.copy(
                        manufacturerName = mfg,
                        isAppleDeviceWarning = next.isAppleDeviceWarning || mfg.contains("Apple", ignoreCase = true)
                    )
                }
                CHAR_MODEL -> next = next.copy(modelNumber = bytes.decodeToString().trim())
                CHAR_FIRMWARE -> next = next.copy(firmwareRevision = bytes.decodeToString().trim())
                CHAR_HEART_RATE -> {
                    val flags = bytes[0].toInt() and 0xFF
                    val is16Bit = (flags and 0x01) != 0
                    val hr = if (is16Bit && bytes.size >= 3) {
                        ((bytes[2].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
                    } else if (bytes.size >= 2) {
                        bytes[1].toInt() and 0xFF
                    } else null
                    if (hr != null && hr in 30..240) {
                        next = next.copy(heartRateBpm = hr)
                    }
                }
            }
            next
        }
    }

    private fun appendLog(line: String) {
        _state.update { current ->
            current.copy(logLines = (listOf(line) + current.logLines).take(30))
        }
    }

    private fun shouldAutoRead(uuid: String): Boolean =
        uuid == CHAR_BATTERY || uuid == CHAR_MANUFACTURER || uuid == CHAR_MODEL || uuid == CHAR_FIRMWARE

    private fun formatProperties(props: Int): List<String> = buildList {
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("READ")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("WRITE")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WRITE_NO_RESP")
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add("NOTIFY")
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("INDICATE")
    }

    private fun labelForService(uuid: String): String = when {
        uuid.startsWith("00001800") -> "Generic Access"
        uuid.startsWith("00001801") -> "Generic Attribute"
        uuid.startsWith("0000180a") -> "Device Information"
        uuid.startsWith("0000180d") -> "Heart Rate Service"
        uuid.startsWith("0000180f") -> "Battery Service"
        uuid.startsWith("d0611e78") -> "Apple Continuity Service (bukan jam)"
        uuid.startsWith("9fa480e0") -> "Apple Nearby Service (bukan jam)"
        uuid.startsWith("7905f431") -> "Apple ANCS Service"
        uuid.startsWith("0000feea") -> "Vendor Wearable (FEEA / Da Fit-style)"
        uuid.startsWith("0000fee7") -> "Vendor Wearable (FEE7 / Realtek-style)"
        uuid.startsWith("0000fee0") -> "Vendor Wearable (FEE0 / Mi-style)"
        uuid.startsWith("0000ae00") || uuid.startsWith("0000ae30") -> "JieLi Wearable / OTA Service"
        uuid.startsWith("6e400001") -> "Nordic UART Service"
        uuid.startsWith("0000ff00") || uuid.startsWith("0000fff0") -> "OEM Custom Service"
        else -> "Custom / Proprietary"
    }

    private fun labelForCharacteristic(uuid: String): String = when (uuid) {
        CHAR_BATTERY -> "Battery Level"
        CHAR_MANUFACTURER -> "Manufacturer Name"
        CHAR_MODEL -> "Model Number"
        CHAR_FIRMWARE -> "Firmware Revision"
        CHAR_HEART_RATE -> "Heart Rate Measurement"
        else -> "Custom Characteristic"
    }

    fun release() {
        stopScan()
        disconnect()
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 12_000L
        private const val DESCRIPTOR_CCCD = "00002902-0000-1000-8000-00805f9b34fb"
        private const val CHAR_BATTERY = "00002a19-0000-1000-8000-00805f9b34fb"
        private const val CHAR_HEART_RATE = "00002a37-0000-1000-8000-00805f9b34fb"
        private const val CHAR_MANUFACTURER = "00002a29-0000-1000-8000-00805f9b34fb"
        private const val CHAR_MODEL = "00002a24-0000-1000-8000-00805f9b34fb"
        private const val CHAR_FIRMWARE = "00002a26-0000-1000-8000-00805f9b34fb"
    }
}
