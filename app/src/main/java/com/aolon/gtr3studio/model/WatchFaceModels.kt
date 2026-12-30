package com.aolon.gtr3studio.model

import org.json.JSONObject
import java.util.UUID

/** Native resolution of the Aolon GTR3 1.43-inch circular AMOLED display. */
const val GTR3_SCREEN_SIZE_PX = 466

enum class WatchFaceCategory(val label: String) {
    ALL("Semua"),
    MODULAR("Modular"),
    ACTIVITY("Activity"),
    ANALOG("Analog"),
    MINIMAL("Minimal"),
    PHOTO("Foto")
}

enum class DialStyle(val label: String, val description: String) {
    MODULAR_DIGITAL("Modular Digital", "Jam besar dengan 4 slot komplikasi ala Apple Watch Modular"),
    ACTIVITY_RINGS("Activity Rings", "Cincin Move / Exercise / Stand di sekeliling dial"),
    ANALOG_CLASSIC("Analog Classic", "Jarum analog halus dengan bezel indeks presisi"),
    CHRONOGRAPH("Chronograph", "Sub-dial olahraga & ring detik bergaya Apple Watch Chrono"),
    TYPOGRAPHY_BIG("Typography", "Angka jam bertumpuk artistik untuk layar AMOLED bulat"),
    PHOTO_PORTRAIT("Foto Custom", "Latar foto pilihan dengan jam kontras & vignette halus")
}

enum class BackgroundStyle(val label: String) {
    OLED_BLACK("OLED Hitam"),
    RADIAL_GLOW("Radial Glow"),
    NIGHT_GRADIENT("Aurora Malam"),
    SUNSET_GRADIENT("Sunset"),
    MESH_GRID("Bezel Grid"),
    CUSTOM_PHOTO("Foto Galeri")
}

enum class ComplicationType(val label: String, val shortLabel: String) {
    NONE("Kosong", "—"),
    DATE("Tanggal", "TGL"),
    STEPS("Langkah", "STEP"),
    HEART_RATE("Detak Jantung", "BPM"),
    SPO2("SpO2", "SpO2"),
    BATTERY("Baterai", "BAT"),
    WEATHER("Cuaca", "CUC"),
    CALORIES("Kalori", "KCAL")
}

enum class TickStyle(val label: String) {
    NONE("Polos"),
    MINIMAL_12("12 Indeks"),
    DETAILED_60("60 Tick")
}

enum class ComplicationSlot(val label: String) {
    TOP("Atas"),
    LEFT("Kiri"),
    RIGHT("Kanan"),
    BOTTOM("Bawah")
}

data class WatchFaceConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val subtitle: String = "Aolon GTR3 · 466×466",
    val category: WatchFaceCategory = WatchFaceCategory.MODULAR,
    val dialStyle: DialStyle = DialStyle.MODULAR_DIGITAL,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.OLED_BLACK,
    val accentColorHex: Long = 0xFFFF6B2C,
    val secondaryColorHex: Long = 0xFF0A84FF,
    val bgPrimaryHex: Long = 0xFF000000,
    val bgSecondaryHex: Long = 0xFF1A1F3A,
    val tickStyle: TickStyle = TickStyle.MINIMAL_12,
    val is24Hour: Boolean = true,
    val showSeconds: Boolean = true,
    val topComplication: ComplicationType = ComplicationType.DATE,
    val leftComplication: ComplicationType = ComplicationType.HEART_RATE,
    val rightComplication: ComplicationType = ComplicationType.BATTERY,
    val bottomComplication: ComplicationType = ComplicationType.STEPS,
    val photoUri: String? = null,
    val photoDimAlpha: Float = 0.42f,
    val isFavorite: Boolean = false,
    val isBuiltIn: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("subtitle", subtitle)
        put("category", category.name)
        put("dialStyle", dialStyle.name)
        put("backgroundStyle", backgroundStyle.name)
        put("accentColorHex", accentColorHex)
        put("secondaryColorHex", secondaryColorHex)
        put("bgPrimaryHex", bgPrimaryHex)
        put("bgSecondaryHex", bgSecondaryHex)
        put("tickStyle", tickStyle.name)
        put("is24Hour", is24Hour)
        put("showSeconds", showSeconds)
        put("topComplication", topComplication.name)
        put("leftComplication", leftComplication.name)
        put("rightComplication", rightComplication.name)
        put("bottomComplication", bottomComplication.name)
        put("photoUri", photoUri ?: JSONObject.NULL)
        put("photoDimAlpha", photoDimAlpha.toDouble())
        put("isFavorite", isFavorite)
        put("isBuiltIn", isBuiltIn)
        put("updatedAtMillis", updatedAtMillis)
        put("targetDevice", "Aolon GTR3")
        put("resolutionPx", GTR3_SCREEN_SIZE_PX)
    }

    companion object {
        fun fromJson(json: JSONObject): WatchFaceConfig {
            fun <T : Enum<T>> enumOrDefault(key: String, default: T, values: Array<T>): T {
                val raw = json.optString(key, default.name)
                return values.firstOrNull { it.name == raw } ?: default
            }

            return WatchFaceConfig(
                id = json.optString("id", UUID.randomUUID().toString()),
                name = json.optString("name", "Custom Face"),
                subtitle = json.optString("subtitle", "Aolon GTR3 · 466×466"),
                category = enumOrDefault("category", WatchFaceCategory.MODULAR, WatchFaceCategory.entries.toTypedArray()),
                dialStyle = enumOrDefault("dialStyle", DialStyle.MODULAR_DIGITAL, DialStyle.entries.toTypedArray()),
                backgroundStyle = enumOrDefault("backgroundStyle", BackgroundStyle.OLED_BLACK, BackgroundStyle.entries.toTypedArray()),
                accentColorHex = json.optLong("accentColorHex", 0xFFFF6B2C),
                secondaryColorHex = json.optLong("secondaryColorHex", 0xFF0A84FF),
                bgPrimaryHex = json.optLong("bgPrimaryHex", 0xFF000000),
                bgSecondaryHex = json.optLong("bgSecondaryHex", 0xFF1A1F3A),
                tickStyle = enumOrDefault("tickStyle", TickStyle.MINIMAL_12, TickStyle.entries.toTypedArray()),
                is24Hour = json.optBoolean("is24Hour", true),
                showSeconds = json.optBoolean("showSeconds", true),
                topComplication = enumOrDefault("topComplication", ComplicationType.DATE, ComplicationType.entries.toTypedArray()),
                leftComplication = enumOrDefault("leftComplication", ComplicationType.HEART_RATE, ComplicationType.entries.toTypedArray()),
                rightComplication = enumOrDefault("rightComplication", ComplicationType.BATTERY, ComplicationType.entries.toTypedArray()),
                bottomComplication = enumOrDefault("bottomComplication", ComplicationType.STEPS, ComplicationType.entries.toTypedArray()),
                photoUri = if (json.isNull("photoUri")) null else json.optString("photoUri"),
                photoDimAlpha = json.optDouble("photoDimAlpha", 0.42).toFloat().coerceIn(0f, 0.85f),
                isFavorite = json.optBoolean("isFavorite", false),
                isBuiltIn = json.optBoolean("isBuiltIn", false),
                updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }
    }
}

/** Sample telemetry rendered inside previews (replaced by live BLE data when available). */
data class WatchTelemetry(
    val steps: Int = 8420,
    val stepsGoal: Int = 10000,
    val calories: Int = 468,
    val caloriesGoal: Int = 600,
    val exerciseMinutes: Int = 34,
    val exerciseGoal: Int = 30,
    val standHours: Int = 9,
    val standGoal: Int = 12,
    val heartRateBpm: Int = 72,
    val spo2Percent: Int = 98,
    val batteryPercent: Int = 84,
    val temperatureC: Int = 29,
    val weatherLabel: String = "Cerah"
)
