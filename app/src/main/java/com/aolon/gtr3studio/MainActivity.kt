package com.aolon.gtr3studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aolon.gtr3studio.model.WatchFacePresets
import com.aolon.gtr3studio.ui.screens.CollectionScreen
import com.aolon.gtr3studio.ui.screens.DeviceScreen
import com.aolon.gtr3studio.ui.screens.GalleryScreen
import com.aolon.gtr3studio.ui.screens.StudioScreen
import com.aolon.gtr3studio.ui.theme.AolonGTR3StudioTheme
import com.aolon.gtr3studio.ui.theme.OledBlack
import com.aolon.gtr3studio.ui.theme.TextSecondary
import com.aolon.gtr3studio.ui.theme.WatchOrange
import com.aolon.gtr3studio.viewmodel.StudioViewModel

private enum class StudioTab(val label: String, val icon: ImageVector) {
    GALLERY("Galeri", Icons.Rounded.GridView),
    STUDIO("Studio", Icons.Rounded.Tune),
    COLLECTION("Koleksi", Icons.Rounded.CollectionsBookmark),
    DEVICE("Perangkat", Icons.Rounded.Watch)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AolonGTR3StudioTheme {
                AolonGtr3App()
            }
        }
    }
}

@Composable
private fun AolonGtr3App(vm: StudioViewModel = viewModel()) {
    var activeTab by remember { mutableStateOf(StudioTab.GALLERY) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedCategory by vm.selectedCategory.collectAsState()
    val favoritePresetIds by vm.favoritePresetIds.collectAsState()
    val savedFaces by vm.savedFaces.collectAsState()
    val draftFace by vm.draftFace.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val bleState by vm.bleState.collectAsState()
    val statusBanner by vm.statusBanner.collectAsState()
    val isExporting by vm.isExporting.collectAsState()

    val presets = remember(selectedCategory, favoritePresetIds) {
        vm.filteredPresets()
    }
    val favoritePresets = remember(favoritePresetIds) {
        WatchFacePresets.all.filter { favoritePresetIds.contains(it.id) }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearStatusBanner()
    }

    Scaffold(
        containerColor = OledBlack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0A0A0D),
                contentColor = TextSecondary
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OledBlack,
                            selectedTextColor = WatchOrange,
                            indicatorColor = WatchOrange,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (activeTab) {
                StudioTab.GALLERY -> GalleryScreen(
                    presets = presets,
                    selectedCategory = selectedCategory,
                    telemetry = telemetry,
                    bleState = bleState,
                    onSelectCategory = vm::selectCategory,
                    onToggleFavorite = vm::togglePresetFavorite,
                    onCustomizeFace = { face ->
                        vm.loadIntoStudio(face, asNewCopy = true)
                        activeTab = StudioTab.STUDIO
                    },
                    onOpenDevice = { activeTab = StudioTab.DEVICE }
                )

                StudioTab.STUDIO -> StudioScreen(
                    draft = draftFace,
                    telemetry = telemetry,
                    bleState = bleState,
                    vendorWriteCount = vm.bleManager.findCandidateVendorWriteCharacteristics().size,
                    isExporting = isExporting,
                    onNameChange = vm::updateDraftName,
                    onDialChange = vm::updateDraftDial,
                    onBackgroundChange = vm::updateDraftBackground,
                    onAccentChange = vm::updateDraftAccent,
                    onTickChange = vm::updateDraftTickStyle,
                    on24HourChange = vm::updateDraft24Hour,
                    onSecondsChange = vm::updateDraftSeconds,
                    onDimChange = vm::updateDraftDim,
                    onPhotoSelected = vm::setDraftPhoto,
                    onComplicationChange = vm::updateDraftComplication,
                    onSave = vm::saveDraftToCollection,
                    onExportPng = { bgOnly, mask -> vm.exportDraftPng(bgOnly, mask) },
                    onExportJson = { vm.exportDraftJson() },
                    onOpenDevice = { activeTab = StudioTab.DEVICE }
                )

                StudioTab.COLLECTION -> CollectionScreen(
                    savedFaces = savedFaces,
                    favoritePresets = favoritePresets,
                    telemetry = telemetry,
                    onEditFace = { face ->
                        vm.loadIntoStudio(face, asNewCopy = face.isBuiltIn)
                        activeTab = StudioTab.STUDIO
                    },
                    onDuplicateFace = vm::duplicateSavedFace,
                    onToggleSavedFavorite = vm::toggleSavedFavorite,
                    onDeleteFace = vm::deleteSavedFace,
                    onOpenStudio = { activeTab = StudioTab.STUDIO }
                )

                StudioTab.DEVICE -> DeviceScreen(
                    bleState = bleState,
                    bleManager = vm.bleManager,
                    onMessage = vm::showMessage
                )
            }
        }
    }
}
