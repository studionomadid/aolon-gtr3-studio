package com.aolon.gtr3studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import com.aolon.gtr3studio.ui.components.WatchFacePreview
import com.aolon.gtr3studio.ui.theme.OledBlack
import com.aolon.gtr3studio.ui.theme.SurfaceCard
import com.aolon.gtr3studio.ui.theme.SurfaceStroke
import com.aolon.gtr3studio.ui.theme.TextSecondary
import com.aolon.gtr3studio.ui.theme.WatchOrange
import com.aolon.gtr3studio.ui.theme.WatchPink

@Composable
fun CollectionScreen(
    savedFaces: List<WatchFaceConfig>,
    favoritePresets: List<WatchFaceConfig>,
    telemetry: WatchTelemetry,
    onEditFace: (WatchFaceConfig) -> Unit,
    onDuplicateFace: (WatchFaceConfig) -> Unit,
    onToggleSavedFavorite: (String) -> Unit,
    onDeleteFace: (String) -> Unit,
    onOpenStudio: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Koleksi Saya", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${savedFaces.size} desain tersimpan · ${favoritePresets.size} preset favorit",
                style = MaterialTheme.typography.labelMedium
            )
        }

        if (savedFaces.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Belum ada watch face custom", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Buat desain pertama kamu di Studio lalu ketuk Simpan agar mudah diedit ulang atau di-export kapan saja.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onOpenStudio,
                        colors = ButtonDefaults.buttonColors(containerColor = WatchOrange, contentColor = OledBlack),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Buka Studio", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            item {
                Text("DESAIN CUSTOM", style = MaterialTheme.typography.labelSmall.copy(color = WatchOrange))
            }
            items(savedFaces, key = { it.id }) { face ->
                SavedFaceRow(
                    face = face,
                    telemetry = telemetry,
                    onEdit = { onEditFace(face) },
                    onDuplicate = { onDuplicateFace(face) },
                    onToggleFavorite = { onToggleSavedFavorite(face.id) },
                    onDelete = { onDeleteFace(face.id) }
                )
            }
        }

        if (favoritePresets.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("PRESET FAVORIT", style = MaterialTheme.typography.labelSmall.copy(color = WatchPink))
            }
            items(favoritePresets, key = { "fav-${it.id}" }) { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(20.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WatchFacePreview(
                        config = preset,
                        telemetry = telemetry,
                        showBezelFrame = true,
                        liveTick = false,
                        modifier = Modifier.size(64.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, style = MaterialTheme.typography.titleMedium)
                        Text(preset.subtitle, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { onEditFace(preset) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Kustomisasi", tint = WatchOrange)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SavedFaceRow(
    face: WatchFaceConfig,
    telemetry: WatchTelemetry,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WatchFacePreview(
            config = face,
            telemetry = telemetry,
            showBezelFrame = true,
            liveTick = false,
            modifier = Modifier.size(68.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(face.name, style = MaterialTheme.typography.titleMedium)
            Text(face.dialStyle.label, style = MaterialTheme.typography.labelMedium)
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = WatchOrange, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplikat", tint = TextSecondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (face.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (face.isFavorite) WatchPink else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = Color(0xFFFF453A), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
