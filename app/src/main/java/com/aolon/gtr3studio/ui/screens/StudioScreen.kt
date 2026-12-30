package com.aolon.gtr3studio.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aolon.gtr3studio.ble.BleUiState
import com.aolon.gtr3studio.model.BackgroundStyle
import com.aolon.gtr3studio.model.ComplicationSlot
import com.aolon.gtr3studio.model.ComplicationType
import com.aolon.gtr3studio.model.DialStyle
import com.aolon.gtr3studio.model.TickStyle
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import com.aolon.gtr3studio.ui.components.WatchFacePreview
import com.aolon.gtr3studio.ui.theme.AccentPalette
import com.aolon.gtr3studio.ui.theme.OledBlack
import com.aolon.gtr3studio.ui.theme.SurfaceCard
import com.aolon.gtr3studio.ui.theme.SurfaceElevated
import com.aolon.gtr3studio.ui.theme.SurfaceStroke
import com.aolon.gtr3studio.ui.theme.TextPrimary
import com.aolon.gtr3studio.ui.theme.TextSecondary
import com.aolon.gtr3studio.ui.theme.WatchBlue
import com.aolon.gtr3studio.ui.theme.WatchGreen
import com.aolon.gtr3studio.ui.theme.WatchOrange

@Composable
fun StudioScreen(
    draft: WatchFaceConfig,
    telemetry: WatchTelemetry,
    bleState: BleUiState,
    vendorWriteCount: Int,
    isExporting: Boolean,
    onNameChange: (String) -> Unit,
    onDialChange: (DialStyle) -> Unit,
    onBackgroundChange: (BackgroundStyle) -> Unit,
    onAccentChange: (Long) -> Unit,
    onTickChange: (TickStyle) -> Unit,
    on24HourChange: (Boolean) -> Unit,
    onSecondsChange: (Boolean) -> Unit,
    onDimChange: (Float) -> Unit,
    onPhotoSelected: (String?) -> Unit,
    onComplicationChange: (ComplicationSlot, ComplicationType) -> Unit,
    onSave: () -> Unit,
    onExportPng: (backgroundOnly: Boolean, circularMask: Boolean) -> Unit,
    onExportJson: () -> Unit,
    onOpenDevice: () -> Unit
) {
    var showExportDialog by remember { mutableStateOf(false) }
    var showPushDialog by remember { mutableStateOf(false) }
    var activeSlot by remember { mutableStateOf(ComplicationSlot.TOP) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri.toString())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Watch Face Studio", style = MaterialTheme.typography.headlineSmall)
                Text("Canvas 466×466 px · Live AMOLED", style = MaterialTheme.typography.labelMedium)
            }
            if (isExporting) {
                CircularProgressIndicator(color = WatchOrange, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }

        // Live circular watch preview stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(SurfaceCard)
                .border(1.dp, SurfaceStroke, RoundedCornerShape(26.dp))
                .padding(vertical = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            WatchFacePreview(
                config = draft,
                telemetry = telemetry,
                showBezelFrame = true,
                liveTick = true,
                modifier = Modifier.size(218.dp)
            )
        }

        // Primary action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSave,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Simpan", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { showExportDialog = true },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Export", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = { showPushDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = WatchOrange, contentColor = OledBlack),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1.1f)
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Kirim Jam", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Name field
        StudioCard("Nama Watch Face") {
            OutlinedTextField(
                value = draft.name,
                onValueChange = onNameChange,
                singleLine = true,
                placeholder = { Text("Contoh: Ultra Malam") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WatchOrange,
                    unfocusedBorderColor = SurfaceStroke,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SurfaceElevated,
                    unfocusedContainerColor = SurfaceElevated
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Dial Style Selector
        StudioCard("Gaya Dial (ala Apple Watch)") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialStyle.entries.forEach { dial ->
                    val selected = draft.dialStyle == dial
                    FilterChip(
                        selected = selected,
                        onClick = { onDialChange(dial) },
                        label = { Text(dial.label) },
                        colors = studioChipColors()
                    )
                }
            }
            Text(
                text = draft.dialStyle.description,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        // Background & Photo Picker
        StudioCard("Latar Belakang & Foto") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackgroundStyle.entries.forEach { bg ->
                    val selected = draft.backgroundStyle == bg
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (bg == BackgroundStyle.CUSTOM_PHOTO && draft.photoUri == null) {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            } else {
                                onBackgroundChange(bg)
                            }
                        },
                        label = { Text(bg.label) },
                        colors = studioChipColors()
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = TextPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (draft.photoUri == null) "Pilih Foto Galeri" else "Ganti Foto")
                }
                if (draft.photoUri != null) {
                    TextButton(onClick = { onPhotoSelected(null) }) {
                        Text("Hapus Foto", color = Color(0xFFFF453A))
                    }
                }
            }

            if (draft.backgroundStyle == BackgroundStyle.CUSTOM_PHOTO && draft.photoUri != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Gelapkan Foto: ${(draft.photoDimAlpha * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = draft.photoDimAlpha,
                    onValueChange = onDimChange,
                    valueRange = 0f..0.8f,
                    colors = SliderDefaults.colors(thumbColor = WatchOrange, activeTrackColor = WatchOrange)
                )
            }
        }

        // Accent Colors
        StudioCard("Warna Aksen") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AccentPalette.forEach { swatch ->
                    val isSelected = draft.accentColorHex == swatch.color
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.color))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) Color.White else SurfaceStroke,
                                    shape = CircleShape
                                )
                                .clickable { onAccentChange(swatch.color) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (swatch.color == 0xFFFFFFFF || swatch.color == 0xFFFFD60A) OledBlack else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(swatch.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Complications
        StudioCard("Komplikasi (Slot Data)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComplicationSlot.entries.forEach { slot ->
                    FilterChip(
                        selected = activeSlot == slot,
                        onClick = { activeSlot = slot },
                        label = { Text(slot.label, fontSize = 12.sp) },
                        colors = studioChipColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val currentType = when (activeSlot) {
                ComplicationSlot.TOP -> draft.topComplication
                ComplicationSlot.LEFT -> draft.leftComplication
                ComplicationSlot.RIGHT -> draft.rightComplication
                ComplicationSlot.BOTTOM -> draft.bottomComplication
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComplicationType.entries.forEach { type ->
                    FilterChip(
                        selected = currentType == type,
                        onClick = { onComplicationChange(activeSlot, type) },
                        label = { Text(type.label) },
                        colors = studioChipColors()
                    )
                }
            }
        }

        // Display & Ticks Options
        StudioCard("Detail Tampilan") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TickStyle.entries.forEach { tick ->
                    FilterChip(
                        selected = draft.tickStyle == tick,
                        onClick = { onTickChange(tick) },
                        label = { Text(tick.label) },
                        colors = studioChipColors()
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SettingToggleRow("Format 24 Jam", draft.is24Hour, on24HourChange)
            SettingToggleRow("Tampilkan Detik / Jarum Detik", draft.showSeconds, onSecondsChange)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onExportJson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export Konfigurasi JSON Bundle")
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = SurfaceCard,
            title = { Text("Export Watch Face 466×466") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Pilih format PNG yang akan disimpan ke folder Pictures/AolonGTR3Studio:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            showExportDialog = false
                            onExportPng(true, false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WatchOrange, contentColor = OledBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Background Saja (466×466 Kotak)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Paling cocok untuk di-upload ke fitur Custom Photo Dial di aplikasi resmi Aolon (tanpa angka dobel).",
                        style = MaterialTheme.typography.labelMedium
                    )
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            onExportPng(false, true)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Full Watch Face (466×466 Bulat)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showPushDialog) {
        val isConnected = bleState.connectedDeviceAddress != null
        AlertDialog(
            onDismissRequest = { showPushDialog = false },
            containerColor = SurfaceCard,
            icon = { Icon(Icons.Rounded.Watch, contentDescription = null, tint = WatchOrange) },
            title = { Text("Kirim ke Aolon GTR3") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isConnected) {
                        Text(
                            "Jam Aolon GTR3 belum terhubung lewat BLE. Hubungkan dulu di tab Perangkat untuk memeriksa UUID layanan watch face jam kamu.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            "Terhubung ke ${bleState.connectedDeviceName ?: bleState.connectedDeviceAddress}.\n" +
                                "Ditemukan $vendorWriteCount karakteristik WRITE proprietary. " +
                                "Karena format paket biner firmware Aolon GTR3 tertutup (belum dipetakan ke UUID tertentu), " +
                                "aplikasi ini belum mengirim byte mentah secara acak demi keamanan firmware jam.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "Langkah yang bisa langsung dipakai sekarang:\n" +
                            "1. Export Background 466×466 ke Galeri.\n" +
                            "2. Pasang lewat menu Custom Photo Dial di aplikasi resmi Aolon.\n" +
                            "3. (Opsional) Salin Laporan GATT di tab Perangkat untuk memetakan protokol upload langsung.",
                        style = MaterialTheme.typography.labelMedium.copy(color = TextPrimary)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPushDialog = false
                        onExportPng(true, false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WatchOrange, contentColor = OledBlack)
                ) {
                    Text("Export 466×466", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPushDialog = false
                        onOpenDevice()
                    }
                ) {
                    Text("Buka BLE Inspector", color = if (isConnected) WatchGreen else WatchBlue)
                }
            }
        )
    }
}

@Composable
private fun StudioCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OledBlack,
                checkedTrackColor = WatchOrange
            )
        )
    }
}

@Composable
private fun studioChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = WatchOrange,
    selectedLabelColor = OledBlack,
    containerColor = SurfaceElevated,
    labelColor = TextSecondary
)
