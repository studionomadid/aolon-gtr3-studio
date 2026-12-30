package com.aolon.gtr3studio.ui.theme

import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF000000)
val SurfaceCard = Color(0xFF141418)
val SurfaceElevated = Color(0xFF1E1E24)
val SurfaceStroke = Color(0xFF2B2B33)

val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFF9898A2)

val WatchOrange = Color(0xFFFF6B2C)
val WatchGreen = Color(0xFF32D74B)
val WatchBlue = Color(0xFF0A84FF)
val WatchPink = Color(0xFFFF375F)
val WatchCyan = Color(0xFF64D2FF)
val WatchGold = Color(0xFFFFD60A)
val WatchPurple = Color(0xFFBF5AF2)
val WatchWhite = Color(0xFFFFFFFF)
val WatchMint = Color(0xFF66D4CF)
val WatchRed = Color(0xFFFF453A)

data class AccentPaletteItem(
    val id: String,
    val label: String,
    val color: Long
)

val AccentPalette = listOf(
    AccentPaletteItem("ultra_orange", "Ultra", 0xFFFF6B2C),
    AccentPaletteItem("mint", "Mint", 0xFF66D4CF),
    AccentPaletteItem("electric_blue", "Blue", 0xFF0A84FF),
    AccentPaletteItem("coral", "Coral", 0xFFFF375F),
    AccentPaletteItem("lime", "Lime", 0xFF32D74B),
    AccentPaletteItem("gold", "Gold", 0xFFFFD60A),
    AccentPaletteItem("lavender", "Purple", 0xFFBF5AF2),
    AccentPaletteItem("sky", "Cyan", 0xFF64D2FF),
    AccentPaletteItem("pure_white", "White", 0xFFFFFFFF)
)
