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
import java.util.Calendar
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
    val isGloryFitProtocol: Boolean = false,
    val mtuSize: Int = 23,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val heartRateBpm: Int? = null,
    val stepsToday: Int? = null,
    val manufacturerName: String? = null,
    val modelNumber: String? = null,
    val firmwareRevision: String? = null,
    val featureBitmapHex: String? = null,
    val maxDataPacketLen: Int? = null,
    val dialConfigHex: String? = null,
    val services: List<DiscoveredService> = emptyList(),
    val logLines: List<String> = emptyList(),
    val lastError: String? = null
)

private sealed interface GattTask {
    data class Read(val ch: BluetoothGattCharacteristic) : GattTask
    data class EnableNotify(val ch: BluetoothGattCharacteristic) : GattTask
    data class Write(val ch: BluetoothGattCharacteristic, val payload: ByteArray, val noResponse: Boolean, val label: String) : GattTask
    data class RequestMtu(val mtu: Int) : GattTask
}

class Gtr3BleManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var activeGatt: BluetoothGatt? = null
    private var cmdWriteChar: BluetoothGattCharacteristic? = null   // 000033f1
    private var cmdNotifyChar: BluetoothGattCharacteristic? = null  // 000033f2
    private var dataWriteChar: BluetoothGattCharacteristic? = null  // 000034f1
    private var dataNotifyChar: BluetoothGattCharacteristic? = null // 000034f2

    private val gattQueue = ArrayDeque<GattTask>()
    private var isQueueBusy = false
    private var latestStepsAccumulator = 0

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
                    appendLog("Terhubung ke $deviceName (${gatt.device.address}), discovering services...")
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
                    resetSessionRefs()
                    activeGatt?.close()
                    activeGatt = null
                    _state.update {
                        it.copy(
                            connectionStatus = "Terputus",
                            connectedDeviceName = null,
                            connectedDeviceAddress = null,
                            isGloryFitProtocol = false,
                            isAppleDeviceWarning = false,
                            services = emptyList()
                        )
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            appendLog("MTU aktif: $mtu (status=$status)")
            _state.update { it.copy(mtuSize = mtu) }
            finishCurrentTask(gatt)
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("discoverServices gagal (status=$status)")
                _state.update { it.copy(connectionStatus = "Gagal membaca GATT (status=$status)") }
                return
            }

            resetSessionRefs()
            val discovered = gatt.services.map { service ->
                val svcUuid = service.uuid.toString().lowercase()
                val chars = service.characteristics.map { ch ->
                    val chUuid = ch.uuid.toString().lowercase()
                    when (chUuid) {
                        CHAR_GF_CMD_WRITE -> cmdWriteChar = ch
                        CHAR_GF_CMD_NOTIFY -> cmdNotifyChar = ch
                        CHAR_GF_DATA_WRITE -> dataWriteChar = ch
                        CHAR_GF_DATA_NOTIFY -> dataNotifyChar = ch
                    }
                    DiscoveredCharacteristic(
                        uuid = chUuid,
                        properties = formatProperties(ch.properties),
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
            val isGloryFit = cmdWriteChar != null && cmdNotifyChar != null

            if (looksLikeApple) {
                appendLog("Peringatan: UUID Apple terdeteksi — bukan Aolon GTR3")
            }
            if (isGloryFit) {
                appendLog("Protokol GloryFit/UTE (55FF/56FF) terdeteksi! Menyiapkan sinkronisasi...")
            } else {
                appendLog("Ditemukan ${discovered.size} layanan GATT")
            }

            _state.update {
                it.copy(
                    connectionStatus = when {
                        isGloryFit -> "Terhubung · Protokol Aolon GTR3 Aktif"
                        looksLikeApple -> "Terhubung ke perangkat Apple (bukan jam)"
                        else -> "Terhubung (${discovered.size} layanan)"
                    },
                    isAppleDeviceWarning = looksLikeApple,
                    isGloryFitProtocol = isGloryFit,
                    services = discovered
                )
            }

            // Enqueue safe initialization tasks
            if (isGloryFit) {
                enqueueTask(gatt, GattTask.RequestMtu(247))
                cmdNotifyChar?.let { enqueueTask(gatt, GattTask.EnableNotify(it)) }
                dataNotifyChar?.let { enqueueTask(gatt, GattTask.EnableNotify(it)) }
                cmdWriteChar?.let {
                    if ((it.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                        enqueueTask(gatt, GattTask.Read(it))
                    }
                }
                dataWriteChar?.let {
                    if ((it.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                        enqueueTask(gatt, GattTask.Read(it))
                    }
                }
                // Safe read-only probes: firmware version (A1), battery (A2), online dial config (26 01)
                enqueueGloryFitCommand(gatt, byteArrayOf(0xA1.toByte()), "Query Firmware (A1)")
                enqueueGloryFitCommand(gatt, byteArrayOf(0xA2.toByte()), "Query Baterai (A2)")
                enqueueGloryFitCommand(gatt, byteArrayOf(0x26, 0x01), "Query Dial Config (26 01)")
            } else {
                // Standard BLE fallback reads
                gatt.services.forEach { svc ->
                    svc.characteristics.forEach { ch ->
                        val uuid = ch.uuid.toString().lowercase()
                        if (shouldAutoReadStandard(uuid) &&
                            (ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                        ) {
                            enqueueTask(gatt, GattTask.Read(ch))
                        }
                        if (uuid == CHAR_HEART_RATE &&
                            (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                        ) {
                            enqueueTask(gatt, GattTask.EnableNotify(ch))
                        }
                    }
                }
            }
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
            finishCurrentTask(gatt)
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
            finishCurrentTask(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            finishCurrentTask(gatt)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            appendLog("Notify aktif di ${descriptor.characteristic.uuid.toString().take(8)} (status=$status)")
            finishCurrentTask(gatt)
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

    /** Public safe GloryFit actions triggered by user buttons in DeviceScreen. */
    fun refreshWatchTelemetry() {
        val gatt = activeGatt ?: return
        enqueueGloryFitCommand(gatt, byteArrayOf(0xA1.toByte()), "Query Firmware (A1)")
        enqueueGloryFitCommand(gatt, byteArrayOf(0xA2.toByte()), "Query Baterai (A2)")
        enqueueGloryFitCommand(gatt, byteArrayOf(0x26, 0x01), "Query Dial Config (26 01)")
        latestStepsAccumulator = 0
        enqueueGloryFitCommand(gatt, byteArrayOf(0xB2.toByte(), 0xFA.toByte()), "Fetch Steps (B2 FA)")
    }

    fun syncWatchTime() {
        val gatt = activeGatt ?: return
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val payload = byteArrayOf(
            0xA3.toByte(),
            ((year shr 8) and 0xFF).toByte(),
            (year and 0xFF).toByte(),
            (cal.get(Calendar.MONTH) + 1).toByte(),
            cal.get(Calendar.DAY_OF_MONTH).toByte(),
            cal.get(Calendar.HOUR_OF_DAY).toByte(),
            cal.get(Calendar.MINUTE).toByte(),
            cal.get(Calendar.SECOND).toByte()
        )
        enqueueGloryFitCommand(gatt, payload, "Sync Waktu HP → Jam (A3)")
    }

    fun queryDialConfig() {
        val gatt = activeGatt ?: return
        enqueueGloryFitCommand(gatt, byteArrayOf(0x26, 0x01), "Query Dial Config (26 01)")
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
        resetSessionRefs()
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
                isGloryFitProtocol = false,
                manufacturerName = null,
                modelNumber = null,
                firmwareRevision = null,
                featureBitmapHex = null,
                maxDataPacketLen = null,
                dialConfigHex = null,
                batteryPercent = null,
                isCharging = false,
                heartRateBpm = null,
                stepsToday = null,
                services = emptyList()
            )
        }
    }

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
            appendLine("=== Aolon GTR3 BLE & Protocol Report ===")
            appendLine("Device: ${s.connectedDeviceName ?: "Tidak terhubung"}")
            appendLine("Address: ${s.connectedDeviceAddress ?: "-"}")
            appendLine("Protocol: ${if (s.isGloryFitProtocol) "GloryFit/UTE (55FF/56FF)" else "Standard/Unknown"}")
            appendLine("MTU: ${s.mtuSize}")
            appendLine("Firmware (A1): ${s.firmwareRevision ?: "-"}")
            appendLine("Battery (A2): ${s.batteryPercent?.let { "$it%${if (s.isCharging) " (charging)" else ""}" } ?: "-"}")
            appendLine("Steps Today (B2): ${s.stepsToday ?: "-"}")
            appendLine("Heart Rate: ${s.heartRateBpm?.let { "$it BPM" } ?: "-"}")
            appendLine("Feature Bitmap (33F1): ${s.featureBitmapHex ?: "-"}")
            appendLine("Max Data Packet (34F1): ${s.maxDataPacketLen ?: "-"}")
            appendLine("Dial Config (26 01): ${s.dialConfigHex ?: "-"}")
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

    private fun enqueueGloryFitCommand(gatt: BluetoothGatt, payload: ByteArray, label: String) {
        val target = cmdWriteChar ?: return
        val noResp = (target.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 &&
            (target.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) == 0
        enqueueTask(gatt, GattTask.Write(target, payload, noResp, label))
    }

    private fun enqueueTask(gatt: BluetoothGatt, task: GattTask) {
        gattQueue.add(task)
        if (!isQueueBusy) {
            runNextTask(gatt)
        }
    }

    private fun finishCurrentTask(gatt: BluetoothGatt) {
        isQueueBusy = false
        mainHandler.postDelayed({ runNextTask(gatt) }, 60L)
    }

    @SuppressLint("MissingPermission")
    private fun runNextTask(gatt: BluetoothGatt) {
        if (!hasBlePermissions() || activeGatt !== gatt) return
        val next = gattQueue.pollFirst() ?: return
        isQueueBusy = true
        val started = runCatching {
            when (next) {
                is GattTask.RequestMtu -> gatt.requestMtu(next.mtu)
                is GattTask.Read -> gatt.readCharacteristic(next.ch)
                is GattTask.EnableNotify -> {
                    gatt.setCharacteristicNotification(next.ch, true)
                    val descriptor = next.ch.getDescriptor(UUID.fromString(DESCRIPTOR_CCCD))
                    if (descriptor == null) {
                        false
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == 0
                    } else {
                        @Suppress("DEPRECATION")
                        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(descriptor)
                    }
                }
                is GattTask.Write -> {
                    appendLog("TX → ${next.label}: ${next.payload.toHex()}")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val writeType = if (next.noResponse) {
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        } else {
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        }
                        gatt.writeCharacteristic(next.ch, next.payload, writeType) == 0
                    } else {
                        @Suppress("DEPRECATION")
                        next.ch.writeType = if (next.noResponse) {
                            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                        } else {
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        }
                        @Suppress("DEPRECATION")
                        next.ch.value = next.payload
                        @Suppress("DEPRECATION")
                        gatt.writeCharacteristic(next.ch)
                    }
                }
            }
        }.getOrDefault(false)

        if (!started) {
            isQueueBusy = false
            mainHandler.postDelayed({ runNextTask(gatt) }, 60L)
        }
    }

    private fun handleCharacteristicValue(uuid: String, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) return
        val hex = bytes.toHex()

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
                CHAR_GF_CMD_WRITE -> {
                    next = next.copy(featureBitmapHex = hex)
                }
                CHAR_GF_DATA_WRITE -> {
                    val maxLen = if (bytes.size >= 2) {
                        ((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
                    } else null
                    next = next.copy(maxDataPacketLen = maxLen)
                }
                CHAR_GF_CMD_NOTIFY, CHAR_GF_DATA_NOTIFY -> {
                    next = parseGloryFitNotify(next, bytes, hex)
                }
            }
            next
        }
    }

    private fun parseGloryFitNotify(state: BleUiState, bytes: ByteArray, hex: String): BleUiState {
        val op = bytes[0].toInt() and 0xFF
        appendLog("RX ← 0x${op.toString(16).uppercase()}: $hex")

        return when (op) {
            // A1 <ascii firmware version>
            0xA1 -> {
                val payload = if (bytes.size > 2 && bytes[1] == 0x01.toByte()) {
                    bytes.copyOfRange(2, bytes.size)
                } else if (bytes.size > 1) {
                    bytes.copyOfRange(1, bytes.size)
                } else return state
                val fw = payload.takeWhile { (it.toInt() and 0xFF) in 32..126 }.toByteArray().decodeToString().trim()
                if (fw.isNotEmpty()) state.copy(firmwareRevision = fw) else state
            }
            // A2 <pct> [01=charging]
            0xA2 -> {
                if (bytes.size >= 2) {
                    val pct = (bytes[1].toInt() and 0xFF).coerceIn(0, 100)
                    val charging = bytes.size >= 3 && bytes[2] == 0x01.toByte()
                    state.copy(batteryPercent = pct, isCharging = charging)
                } else state
            }
            // A3 ack (echoed time)
            0xA3 -> {
                appendLog("Waktu jam berhasil disinkronkan!")
                state
            }
            // 26 01 ... Online Dial Config response (read-only!)
            0x26 -> {
                state.copy(dialConfigHex = hex)
            }
            // F7 03 ... <hr> or F7 04 ... summary
            0xF7 -> {
                if (bytes.size >= 9 && bytes[1] == 0x03.toByte()) {
                    val hr = bytes[8].toInt() and 0xFF
                    if (hr in 30..240) state.copy(heartRateBpm = hr) else state
                } else state
            }
            // B2 hourly step record (18 bytes) or B2 FD end marker
            0xB2 -> {
                if (bytes.size >= 2 && (bytes[1].toInt() and 0xFF) == 0xFD) {
                    state.copy(stepsToday = latestStepsAccumulator)
                } else if (bytes.size >= 8) {
                    val cal = Calendar.getInstance()
                    val recDay = bytes[4].toInt() and 0xFF
                    val steps = ((bytes[6].toInt() and 0xFF) shl 8) or (bytes[7].toInt() and 0xFF)
                    if (recDay == cal.get(Calendar.DAY_OF_MONTH) && steps in 0..100000) {
                        latestStepsAccumulator += steps
                        state.copy(stepsToday = latestStepsAccumulator)
                    } else state
                } else state
            }
            else -> state
        }
    }

    private fun resetSessionRefs() {
        gattQueue.clear()
        isQueueBusy = false
        cmdWriteChar = null
        cmdNotifyChar = null
        dataWriteChar = null
        dataNotifyChar = null
        latestStepsAccumulator = 0
    }

    private fun appendLog(line: String) {
        _state.update { current ->
            current.copy(logLines = (listOf(line) + current.logLines).take(40))
        }
    }

    private fun ByteArray.toHex(): String = joinToString(" ") { String.format("%02X", it) }

    private fun shouldAutoReadStandard(uuid: String): Boolean =
        uuid == CHAR_BATTERY || uuid == CHAR_MANUFACTURER || uuid == CHAR_MODEL || uuid == CHAR_FIRMWARE

    private fun formatProperties(props: Int): List<String> = buildList {
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("READ")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("WRITE")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WRITE_NO_RESP")
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add("NOTIFY")
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("INDICATE")
    }

    private fun labelForService(uuid: String): String = when {
        uuid.startsWith("000055ff") -> "Aolon/GloryFit Command (55FF)"
        uuid.startsWith("000056ff") -> "Aolon/GloryFit Data (56FF)"
        uuid.startsWith("0000ff12") -> "Vendor Aux/OTA Channel (FF12)"
        uuid.startsWith("00001800") -> "Generic Access"
        uuid.startsWith("00001801") -> "Generic Attribute"
        uuid.startsWith("0000180a") -> "Device Information"
        uuid.startsWith("0000180d") -> "Heart Rate Service"
        uuid.startsWith("0000180f") -> "Battery Service"
        uuid.startsWith("d0611e78") -> "Apple Continuity Service (bukan jam)"
        uuid.startsWith("9fa480e0") -> "Apple Nearby Service (bukan jam)"
        uuid.startsWith("7905f431") -> "Apple ANCS Service"
        else -> "Custom / Proprietary"
    }

    private fun labelForCharacteristic(uuid: String): String = when (uuid) {
        CHAR_GF_CMD_WRITE -> "GF Command Write / Feature Bitmap"
        CHAR_GF_CMD_NOTIFY -> "GF Command Notify"
        CHAR_GF_DATA_WRITE -> "GF Data Write / Max Packet Len"
        CHAR_GF_DATA_NOTIFY -> "GF Data Notify"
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

        private const val CHAR_GF_CMD_WRITE = "000033f1-0000-1000-8000-00805f9b34fb"
        private const val CHAR_GF_CMD_NOTIFY = "000033f2-0000-1000-8000-00805f9b34fb"
        private const val CHAR_GF_DATA_WRITE = "000034f1-0000-1000-8000-00805f9b34fb"
        private const val CHAR_GF_DATA_NOTIFY = "000034f2-0000-1000-8000-00805f9b34fb"

        private const val CHAR_BATTERY = "00002a19-0000-1000-8000-00805f9b34fb"
        private const val CHAR_HEART_RATE = "00002a37-0000-1000-8000-00805f9b34fb"
        private const val CHAR_MANUFACTURER = "00002a29-0000-1000-8000-00805f9b34fb"
        private const val CHAR_MODEL = "00002a24-0000-1000-8000-00805f9b34fb"
        private const val CHAR_FIRMWARE = "00002a26-0000-1000-8000-00805f9b34fb"
    }
}
