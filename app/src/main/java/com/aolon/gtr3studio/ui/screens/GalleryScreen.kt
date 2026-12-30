package com.aolon.gtr3studio.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aolon.gtr3studio.ble.BleUiState
import com.aolon.gtr3studio.model.WatchFaceCategory
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import com.aolon.gtr3studio.ui.components.WatchFacePreview
import com.aolon.gtr3studio.ui.theme.OledBlack
import com.aolon.gtr3studio.ui.theme.SurfaceCard
import com.aolon.gtr3studio.ui.theme.SurfaceElevated
import com.aolon.gtr3studio.ui.theme.SurfaceStroke
import com.aolon.gtr3studio.ui.theme.TextPrimary
import com.aolon.gtr3studio.ui.theme.TextSecondary
import com.aolon.gtr3studio.ui.theme.WatchGreen
import com.aolon.gtr3studio.ui.theme.WatchOrange
import com.aolon.gtr3studio.ui.theme.WatchPink

@Composable
fun GalleryScreen(
    presets: List<WatchFaceConfig>,
    selectedCategory: WatchFaceCategory,
    telemetry: WatchTelemetry,
    bleState: BleUiState,
    onSelectCategory: (WatchFaceCategory) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCustomizeFace: (WatchFaceConfig) -> Unit,
    onOpenDevice: () -> Unit
) {
    val featured = presets.firstOrNull()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Galeri Wajah",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp)
                    )
                    Text(
                        text = "Aolon GTR3 · 1.43\" AMOLED 466×466",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SurfaceElevated)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(50))
                        .clickable(onClick = onOpenDevice)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (bleState.connectedDeviceAddress != null) WatchGreen else WatchOrange)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (bleState.connectedDeviceAddress != null) "Terhubung" else "Hubungkan",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                    )
                }
            }
        }

        // Featured Hero Banner
        if (featured != null) {
            item(span = { GridItemSpan(2) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1D1512), Color(0xFF111319))
                            )
                        )
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        WatchFacePreview(
                            config = featured,
                            telemetry = telemetry,
                            showBezelFrame = true,
                            liveTick = true,
                            modifier = Modifier.size(126.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PILIHAN UTAMA",
                                style = MaterialTheme.typography.labelSmall.copy(color = WatchOrange)
                            )
                            Text(
                                text = featured.name,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = featured.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiniStatPill(Icons.Rounded.BatteryChargingFull, "${telemetry.batteryPercent}%", WatchGreen)
                                MiniStatPill(Icons.Rounded.Favorite, "${telemetry.heartRateBpm}", WatchPink)
                            }
                            Button(
                                onClick = { onCustomizeFace(featured) },
                                colors = ButtonDefaults.buttonColors(containerColor = WatchOrange, contentColor = OledBlack),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kustomisasi", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Row
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WatchFaceCategory.entries.forEach { category ->
                    val selected = category == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        label = {
                            Text(
                                text = category.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WatchOrange,
                            selectedLabelColor = OledBlack,
                            containerColor = SurfaceCard,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SurfaceStroke,
                            selectedBorderColor = WatchOrange
                        )
                    )
                }
            }
        }

        // Preset Cards Grid
        items(presets, key = { it.id }) { face ->
            WatchFaceGridCard(
                face = face,
                telemetry = telemetry,
                onToggleFavorite = { onToggleFavorite(face.id) },
                onClick = { onCustomizeFace(face) }
            )
        }

        item(span = { GridItemSpan(2) }) {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MiniStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
    }
}

@Composable
private fun WatchFaceGridCard(
    face: WatchFaceConfig,
    telemetry: WatchTelemetry,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WatchFacePreview(
                config = face,
                telemetry = telemetry,
                showBezelFrame = true,
                liveTick = false,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(118.dp)
                    .padding(top = 4.dp)
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(28.dp)
            ) {
                Icon(
                    imageVector = if (face.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorit",
                    tint = if (face.isFavorite) WatchPink else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = face.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = face.dialStyle.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}
