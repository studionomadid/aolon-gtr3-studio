package com.aolon.gtr3studio.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.aolon.gtr3studio.model.GTR3_SCREEN_SIZE_PX
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ExportResult(
    val success: Boolean,
    val displayPath: String,
    val uri: Uri? = null,
    val error: String? = null
)

object WatchFaceExporter {

    suspend fun exportPng466(
        context: Context,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        backgroundOnly: Boolean,
        circularMask: Boolean
    ): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val photo = WatchFaceRenderer.loadCroppedPhotoBitmap(context, config.photoUri, GTR3_SCREEN_SIZE_PX)
            val bitmap = WatchFaceRenderer.renderToBitmap(
                config = config,
                telemetry = telemetry,
                photoBitmap = photo,
                sizePx = GTR3_SCREEN_SIZE_PX,
                circularMask = circularMask,
                backgroundOnly = backgroundOnly
            )
            photo?.recycle()

            val safeName = config.name
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "gtr3_face" }
            val suffix = if (backgroundOnly) "bg_466" else "full_466"
            val fileName = "${safeName}_${suffix}_${System.currentTimeMillis() / 1000}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AolonGTR3Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Gagal membuat entry MediaStore")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Gagal membuka stream output")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                bitmap.recycle()
                ExportResult(
                    success = true,
                    displayPath = "Pictures/AolonGTR3Studio/$fileName",
                    uri = uri
                )
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "AolonGTR3Studio"
                )
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bitmap.recycle()
                ExportResult(
                    success = true,
                    displayPath = outFile.absolutePath,
                    uri = Uri.fromFile(outFile)
                )
            }
        }.getOrElse { ex ->
            ExportResult(
                success = false,
                displayPath = "",
                error = ex.message ?: "Gagal menyimpan PNG 466×466"
            )
        }
    }

    suspend fun exportConfigJson(
        context: Context,
        config: WatchFaceConfig
    ): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = config.name
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "gtr3_face" }
            val fileName = "${safeName}_bundle.json"
            val outDir = File(context.getExternalFilesDir(null), "bundles")
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, fileName)
            outFile.writeText(config.toJson().toString(2))
            ExportResult(
                success = true,
                displayPath = outFile.absolutePath,
                uri = Uri.fromFile(outFile)
            )
        }.getOrElse { ex ->
            ExportResult(
                success = false,
                displayPath = "",
                error = ex.message ?: "Gagal menyimpan JSON bundle"
            )
        }
    }
}
