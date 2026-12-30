package com.aolon.gtr3studio.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aolon.gtr3studio.ble.BleUiState
import com.aolon.gtr3studio.ble.Gtr3BleManager
import com.aolon.gtr3studio.data.WatchFaceStorage
import com.aolon.gtr3studio.model.BackgroundStyle
import com.aolon.gtr3studio.model.ComplicationSlot
import com.aolon.gtr3studio.model.ComplicationType
import com.aolon.gtr3studio.model.DialStyle
import com.aolon.gtr3studio.model.TickStyle
import com.aolon.gtr3studio.model.WatchFaceCategory
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchFacePresets
import com.aolon.gtr3studio.model.WatchTelemetry
import com.aolon.gtr3studio.render.ExportResult
import com.aolon.gtr3studio.render.WatchFaceExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = WatchFaceStorage(application)
    val bleManager = Gtr3BleManager(application)

    val bleState: StateFlow<BleUiState> = bleManager.state

    private val _selectedCategory = MutableStateFlow(WatchFaceCategory.ALL)
    val selectedCategory: StateFlow<WatchFaceCategory> = _selectedCategory.asStateFlow()

    private val _favoritePresetIds = MutableStateFlow(storage.loadFavoritePresetIds())
    val favoritePresetIds: StateFlow<Set<String>> = _favoritePresetIds.asStateFlow()

    private val _savedFaces = MutableStateFlow(storage.loadSavedFaces())
    val savedFaces: StateFlow<List<WatchFaceConfig>> = _savedFaces.asStateFlow()

    private val _draftFace = MutableStateFlow(WatchFacePresets.all.first().copy(id = "draft-initial", isBuiltIn = false))
    val draftFace: StateFlow<WatchFaceConfig> = _draftFace.asStateFlow()

    private val _telemetry = MutableStateFlow(WatchTelemetry())
    val telemetry: StateFlow<WatchTelemetry> = _telemetry.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    init {
        viewModelScope.launch {
            bleState.collect { ble ->
                _telemetry.update { current ->
                    current.copy(
                        batteryPercent = ble.batteryPercent ?: current.batteryPercent,
                        heartRateBpm = ble.heartRateBpm ?: current.heartRateBpm,
                        steps = ble.stepsToday ?: current.steps
                    )
                }
            }
        }
    }

    fun selectCategory(category: WatchFaceCategory) {
        _selectedCategory.value = category
    }

    fun filteredPresets(): List<WatchFaceConfig> {
        val cat = _selectedCategory.value
        val favs = _favoritePresetIds.value
        return WatchFacePresets.all
            .filter { cat == WatchFaceCategory.ALL || it.category == cat }
            .map { it.copy(isFavorite = favs.contains(it.id)) }
    }

    fun togglePresetFavorite(presetId: String) {
        _favoritePresetIds.update { current ->
            val next = if (current.contains(presetId)) current - presetId else current + presetId
            storage.saveFavoritePresetIds(next)
            next
        }
    }

    fun loadIntoStudio(config: WatchFaceConfig, asNewCopy: Boolean = false) {
        _draftFace.value = config.copy(
            id = if (asNewCopy || config.isBuiltIn) UUID.randomUUID().toString() else config.id,
            name = if (asNewCopy) "${config.name} Custom" else config.name,
            isBuiltIn = false,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun updateDraft(transform: (WatchFaceConfig) -> WatchFaceConfig) {
        _draftFace.update { transform(it).copy(updatedAtMillis = System.currentTimeMillis()) }
    }

    fun updateDraftDial(dial: DialStyle) {
        updateDraft { face ->
            val nextBg = if (dial == DialStyle.PHOTO_PORTRAIT && face.photoUri != null) {
                BackgroundStyle.CUSTOM_PHOTO
            } else {
                face.backgroundStyle
            }
            face.copy(dialStyle = dial, backgroundStyle = nextBg)
        }
    }

    fun updateDraftBackground(bg: BackgroundStyle) = updateDraft { it.copy(backgroundStyle = bg) }
    fun updateDraftAccent(colorHex: Long) = updateDraft { it.copy(accentColorHex = colorHex) }
    fun updateDraftTickStyle(tick: TickStyle) = updateDraft { it.copy(tickStyle = tick) }
    fun updateDraftName(name: String) = updateDraft { it.copy(name = name) }
    fun updateDraft24Hour(is24: Boolean) = updateDraft { it.copy(is24Hour = is24) }
    fun updateDraftSeconds(show: Boolean) = updateDraft { it.copy(showSeconds = show) }
    fun updateDraftDim(alpha: Float) = updateDraft { it.copy(photoDimAlpha = alpha.coerceIn(0f, 0.85f)) }

    fun setDraftPhoto(uriString: String?) {
        updateDraft {
            it.copy(
                photoUri = uriString,
                backgroundStyle = if (uriString != null) BackgroundStyle.CUSTOM_PHOTO else BackgroundStyle.OLED_BLACK
            )
        }
    }

    fun updateDraftComplication(slot: ComplicationSlot, type: ComplicationType) {
        updateDraft {
            when (slot) {
                ComplicationSlot.TOP -> it.copy(topComplication = type)
                ComplicationSlot.LEFT -> it.copy(leftComplication = type)
                ComplicationSlot.RIGHT -> it.copy(rightComplication = type)
                ComplicationSlot.BOTTOM -> it.copy(bottomComplication = type)
            }
        }
    }

    fun saveDraftToCollection() {
        val current = _draftFace.value
        val toSave = current.copy(
            id = if (current.id == "draft-initial") UUID.randomUUID().toString() else current.id,
            name = current.name.trim().ifEmpty { "GTR3 Custom" },
            subtitle = "${current.dialStyle.label} · 466×466",
            isBuiltIn = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        _draftFace.value = toSave
        _savedFaces.update { list ->
            val updated = list.filterNot { it.id == toSave.id }
                .let { listOf(toSave) + it }
            storage.saveAllFaces(updated)
            updated
        }
        _statusBanner.value = "Tersimpan ke Koleksi: ${toSave.name}"
    }

    fun toggleSavedFavorite(id: String) {
        _savedFaces.update { list ->
            val updated = list.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
            storage.saveAllFaces(updated)
            updated
        }
    }

    fun duplicateSavedFace(config: WatchFaceConfig) {
        val copy = config.copy(
            id = UUID.randomUUID().toString(),
            name = "${config.name} Copy",
            isBuiltIn = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        _savedFaces.update { list ->
            val updated = listOf(copy) + list
            storage.saveAllFaces(updated)
            updated
        }
        _statusBanner.value = "Duplikat dibuat: ${copy.name}"
    }

    fun deleteSavedFace(id: String) {
        _savedFaces.update { list ->
            val updated = list.filterNot { it.id == id }
            storage.saveAllFaces(updated)
            updated
        }
        _statusBanner.value = "Watch face dihapus dari Koleksi"
    }

    fun exportDraftPng(backgroundOnly: Boolean, circularMask: Boolean, onDone: (ExportResult) -> Unit = {}) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = WatchFaceExporter.exportPng466(
                context = getApplication(),
                config = _draftFace.value,
                telemetry = _telemetry.value,
                backgroundOnly = backgroundOnly,
                circularMask = circularMask
            )
            _isExporting.value = false
            _statusBanner.value = if (result.success) {
                "Berhasil export 466×466 ke ${result.displayPath}"
            } else {
                result.error ?: "Gagal export PNG"
            }
            onDone(result)
        }
    }

    fun exportDraftJson(onDone: (ExportResult) -> Unit = {}) {
        viewModelScope.launch {
            _isExporting.value = true
            val result = WatchFaceExporter.exportConfigJson(getApplication(), _draftFace.value)
            _isExporting.value = false
            _statusBanner.value = if (result.success) {
                "Bundle JSON disimpan: ${result.displayPath}"
            } else {
                result.error ?: "Gagal export JSON"
            }
            onDone(result)
        }
    }

    fun showMessage(message: String) {
        _statusBanner.value = message
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        bleManager.release()
    }
}
