package com.aolon.gtr3studio.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aolon.gtr3studio.ble.BleUiState
import com.aolon.gtr3studio.ble.Gtr3BleManager
import com.aolon.gtr3studio.ui.theme.OledBlack
import com.aolon.gtr3studio.ui.theme.SurfaceCard
import com.aolon.gtr3studio.ui.theme.SurfaceElevated
import com.aolon.gtr3studio.ui.theme.SurfaceStroke
import com.aolon.gtr3studio.ui.theme.TextPrimary
import com.aolon.gtr3studio.ui.theme.TextSecondary
import com.aolon.gtr3studio.ui.theme.WatchBlue
import com.aolon.gtr3studio.ui.theme.WatchGreen
import com.aolon.gtr3studio.ui.theme.WatchOrange
import com.aolon.gtr3studio.ui.theme.WatchRed

@Composable
fun DeviceScreen(
    bleState: BleUiState,
    bleManager: Gtr3BleManager,
    onMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        bleManager.refreshEnvironmentState()
        if (bleManager.hasBlePermissions()) {
            bleManager.startScan()
        } else {
            onMessage("Izin Bluetooth diperlukan untuk memindai Aolon GTR3")
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        bleManager.refreshEnvironmentState()
    }

    LaunchedEffect(Unit) {
        bleManager.refreshEnvironmentState()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Perangkat & BLE Inspector", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Hubungkan Aolon GTR3 untuk membaca info standar & memetakan UUID GATT watch face.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // Status Card
        item {
            val isConnected = bleState.connectedDeviceAddress != null
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (isConnected) WatchGreen.copy(alpha = 0.55f) else SurfaceStroke, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) WatchGreen.copy(alpha = 0.16f) else SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Watch,
                            contentDescription = null,
                            tint = if (isConnected) WatchGreen else WatchOrange
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bleState.connectedDeviceName ?: "Aolon GTR3",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = bleState.connectionStatus,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isConnected) WatchGreen else TextSecondary
                            )
                        )
                    }
                }

                if (isConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoBox(
                            "Baterai",
                            bleState.batteryPercent?.let { "$it%${if (bleState.isCharging) " ⚡" else ""}" } ?: "—",
                            Modifier.weight(1f)
                        )
                        InfoBox("Langkah", bleState.stepsToday?.toString() ?: "—", Modifier.weight(1f))
                        InfoBox("FW", bleState.firmwareRevision ?: "—", Modifier.weight(1f))
                    }
                    if (bleState.isGloryFitProtocol) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    bleManager.refreshWatchTelemetry()
                                    onMessage("Membaca Firmware, Baterai, Langkah & Dial Config...")
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sync Data", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    bleManager.syncWatchTime()
                                    onMessage("Mengirim waktu HP ke Aolon GTR3 (A3)")
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sync Waktu", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    bleManager.queryDialConfig()
                                    onMessage("Meminta Online Dial Config (26 01)...")
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cek Dial", fontSize = 11.sp)
                            }
                        }
                        if (bleState.dialConfigHex != null) {
                            Text(
                                "Dial Config (26 01): ${bleState.dialConfigHex}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = WatchGreen,
                                    fontSize = 10.sp
                                )
                            )
                        }
                        if (bleState.featureBitmapHex != null) {
                            Text(
                                "Features (33F1): ${bleState.featureBitmapHex}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                    if (!bleState.manufacturerName.isNullOrBlank() || !bleState.modelNumber.isNullOrBlank()) {
                        Text(
                            "Info: ${bleState.manufacturerName ?: "-"} · ${bleState.modelNumber ?: "-"}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (bleState.isAppleDeviceWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WatchOrange.copy(alpha = 0.14f))
                            .border(1.dp, WatchOrange.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WatchOrange, modifier = Modifier.size(18.dp))
                        Text(
                            "Ini terdeteksi sebagai perangkat Apple (iPhone/iPad), bukan Aolon GTR3. Pilih jam Aolon kamu dari daftar Ter-pair atau putuskan dulu dari app resmi Aolon lalu Scan ulang.",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                        )
                    }
                }

                if (bleState.lastError != null) {
                    Text(bleState.lastError, style = MaterialTheme.typography.labelMedium.copy(color = WatchRed))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            bleManager.refreshEnvironmentState()
                            when {
                                !bleManager.hasBlePermissions() ->
                                    permissionLauncher.launch(bleManager.requiredPermissions())
                                !bleState.isBluetoothEnabled ->
                                    enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                bleState.isScanning -> bleManager.stopScan()
                                else -> bleManager.startScan()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (bleState.isScanning) SurfaceElevated else WatchOrange,
                            contentColor = if (bleState.isScanning) TextPrimary else OledBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (bleState.isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = WatchOrange)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Stop")
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan BLE", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isConnected) {
                        OutlinedButton(
                            onClick = { bleManager.disconnect() },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Putuskan", color = WatchRed)
                        }
                    }
                }
            }
        }

        // Already paired (bonded) devices — helpful when Aolon app hides watch from BLE scan
        if (bleState.bondedDevices.isNotEmpty()) {
            item {
                Text(
                    "PERANGKAT TER-PAIR DI HP (${bleState.bondedDevices.size})",
                    style = MaterialTheme.typography.labelSmall.copy(color = WatchBlue)
                )
            }
            items(bleState.bondedDevices, key = { "bonded-${it.address}" }) { dev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(
                            width = 1.dp,
                            color = if (dev.isLikelyGtr3) WatchGreen.copy(alpha = 0.65f) else SurfaceStroke,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { bleManager.connect(dev.address) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Watch,
                        contentDescription = null,
                        tint = if (dev.isLikelyGtr3) WatchGreen else TextSecondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(dev.name, style = MaterialTheme.typography.titleMedium)
                            if (dev.isLikelyGtr3) {
                                Text(
                                    "PAIRED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = OledBlack,
                                        fontSize = 9.sp
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(WatchGreen)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(dev.address, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("Inspect", style = MaterialTheme.typography.labelSmall.copy(color = WatchGreen))
                }
            }
        }

        // Scanned devices
        if (bleState.scannedDevices.isNotEmpty()) {
            item {
                Text(
                    "PERANGKAT TERDETEKSI (${bleState.scannedDevices.size})",
                    style = MaterialTheme.typography.labelSmall.copy(color = WatchOrange)
                )
            }
            items(bleState.scannedDevices, key = { it.address }) { dev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(
                            width = 1.dp,
                            color = if (dev.isLikelyGtr3) WatchOrange.copy(alpha = 0.65f) else SurfaceStroke,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { bleManager.connect(dev.address) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (dev.isLikelyGtr3) WatchOrange else WatchBlue
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(dev.name, style = MaterialTheme.typography.titleMedium)
                            if (dev.isLikelyGtr3) {
                                Text(
                                    "COCOK",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = OledBlack,
                                        fontSize = 9.sp
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(WatchOrange)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text("${dev.address} · ${dev.rssi} dBm", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("Connect", style = MaterialTheme.typography.labelSmall.copy(color = WatchOrange))
                }
            }
        }

        // Discovered GATT Services
        if (bleState.services.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LAYANAN GATT (${bleState.services.size})",
                        style = MaterialTheme.typography.labelSmall.copy(color = WatchGreen)
                    )
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(bleManager.exportGattReport()))
                            onMessage("Laporan UUID GATT disalin ke clipboard")
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Salin Laporan", fontSize = 11.sp)
                    }
                }
            }
            items(bleState.services, key = { it.uuid }) { svc ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(svc.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
                    Text(
                        svc.uuid,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                    )
                    svc.characteristics.forEach { ch ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(8.dp)
                        ) {
                            Text(
                                "${ch.label} · ${ch.properties.joinToString("/")}",
                                style = MaterialTheme.typography.labelSmall.copy(color = WatchBlue)
                            )
                            Text(
                                ch.uuid,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            )
                            if (ch.lastValueHex != null) {
                                Text(
                                    "HEX: ${ch.lastValueHex}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = WatchGreen,
                                        fontFamily = FontFamily.Monospace
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // BLE Log
        if (bleState.logLines.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("LOG AKTIVITAS BLE", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                    bleState.logLines.take(8).forEach { line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = TextPrimary
                            )
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun InfoBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
    }
}
