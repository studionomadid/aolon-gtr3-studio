package com.aolon.gtr3studio.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import com.aolon.gtr3studio.model.BackgroundStyle
import com.aolon.gtr3studio.model.ComplicationType
import com.aolon.gtr3studio.model.DialStyle
import com.aolon.gtr3studio.model.GTR3_SCREEN_SIZE_PX
import com.aolon.gtr3studio.model.TickStyle
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object WatchFaceRenderer {

    fun loadCroppedPhotoBitmap(context: Context, uriString: String?, sizePx: Int = GTR3_SCREEN_SIZE_PX): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (min(srcW / sampleSize, srcH / sampleSize) > sizePx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val side = min(raw.width, raw.height)
            val x = (raw.width - side) / 2
            val y = (raw.height - side) / 2
            val square = Bitmap.createBitmap(raw, x, y, side, side)
            val scaled = Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
            if (square !== raw) square.recycle()
            if (scaled !== raw) raw.recycle()
            scaled
        }.getOrNull()
    }

    fun renderToBitmap(
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        photoBitmap: Bitmap? = null,
        sizePx: Int = GTR3_SCREEN_SIZE_PX,
        timeMillis: Long = System.currentTimeMillis(),
        circularMask: Boolean = true,
        backgroundOnly: Boolean = false
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawWatchFace(
            canvas = canvas,
            size = sizePx.toFloat(),
            config = config,
            telemetry = telemetry,
            photoBitmap = photoBitmap,
            timeMillis = timeMillis,
            circularMask = circularMask,
            backgroundOnly = backgroundOnly
        )
        return bitmap
    }

    fun drawWatchFace(
        canvas: Canvas,
        size: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        photoBitmap: Bitmap? = null,
        timeMillis: Long = System.currentTimeMillis(),
        circularMask: Boolean = true,
        backgroundOnly: Boolean = false
    ) {
        val cx = size / 2f
        val cy = size / 2f
        val radius = size / 2f

        canvas.save()
        if (circularMask) {
            val clipPath = Path().apply {
                addCircle(cx, cy, radius, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
        }

        drawBackground(canvas, size, cx, cy, radius, config, photoBitmap)

        if (!backgroundOnly) {
            drawTicks(canvas, size, cx, cy, radius, config)

            val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
            when (config.dialStyle) {
                DialStyle.MODULAR_DIGITAL -> drawModularDigital(canvas, size, cx, cy, radius, config, telemetry, cal)
                DialStyle.ACTIVITY_RINGS -> drawActivityRingsDial(canvas, size, cx, cy, radius, config, telemetry, cal)
                DialStyle.ANALOG_CLASSIC -> drawAnalogClassic(canvas, size, cx, cy, radius, config, telemetry, cal)
                DialStyle.CHRONOGRAPH -> drawChronograph(canvas, size, cx, cy, radius, config, telemetry, cal)
                DialStyle.TYPOGRAPHY_BIG -> drawTypographyBig(canvas, size, cx, cy, radius, config, telemetry, cal)
                DialStyle.PHOTO_PORTRAIT -> drawPhotoPortrait(canvas, size, cx, cy, radius, config, telemetry, cal)
            }
        }

        // Subtle inner rim vignette for authentic AMOLED depth
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.008f
            color = Color.argb(90, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, radius - rimPaint.strokeWidth / 2f, rimPaint)
        canvas.restore()
    }

    private fun drawBackground(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        photoBitmap: Bitmap?
    ) {
        val bgPrimary = config.bgPrimaryHex.toInt()
        val bgSecondary = config.bgSecondaryHex.toInt()
        val accent = config.accentColorHex.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Base pure black fill
        canvas.drawColor(Color.BLACK)

        if (config.backgroundStyle == BackgroundStyle.CUSTOM_PHOTO && photoBitmap != null) {
            val dest = Rect(0, 0, size.toInt(), size.toInt())
            canvas.drawBitmap(photoBitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            val dimAlpha = (config.photoDimAlpha * 255).toInt().coerceIn(0, 220)
            canvas.drawColor(Color.argb(dimAlpha, 0, 0, 0))
            val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(Color.TRANSPARENT, Color.argb(140, 0, 0, 0)),
                    floatArrayOf(0.55f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size, size, vignette)
            return
        }

        when (config.backgroundStyle) {
            BackgroundStyle.OLED_BLACK -> {
                canvas.drawColor(Color.BLACK)
            }
            BackgroundStyle.RADIAL_GLOW -> {
                paint.shader = RadialGradient(
                    cx, cy, radius * 0.95f,
                    intArrayOf(adjustAlpha(accent, 0.28f), bgSecondary, Color.BLACK),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, size, size, paint)
            }
            BackgroundStyle.NIGHT_GRADIENT -> {
                paint.shader = LinearGradient(
                    0f, 0f, size, size,
                    intArrayOf(Color.parseColor("#0B1026"), bgSecondary, Color.parseColor("#05060C")),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, size, size, paint)
            }
            BackgroundStyle.SUNSET_GRADIENT -> {
                paint.shader = LinearGradient(
                    0f, 0f, size * 0.4f, size,
                    intArrayOf(Color.parseColor("#FF5E3A"), Color.parseColor("#9C2767"), Color.parseColor("#120919")),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, size, size, paint)
            }
            BackgroundStyle.MESH_GRID -> {
                paint.shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(bgSecondary, bgPrimary, Color.BLACK),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, size, size, paint)
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(26, 255, 255, 255)
                    strokeWidth = size * 0.0025f
                }
                val step = size / 14f
                var pos = step
                while (pos < size) {
                    canvas.drawLine(pos, 0f, pos, size, gridPaint)
                    canvas.drawLine(0f, pos, size, pos, gridPaint)
                    pos += step
                }
            }
            BackgroundStyle.CUSTOM_PHOTO -> {
                // Fallback gradient when photo has not been selected yet
                paint.shader = LinearGradient(
                    0f, 0f, size, size,
                    intArrayOf(Color.parseColor("#25304A"), Color.parseColor("#0D111A")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, size, size, paint)
            }
        }
    }

    private fun drawTicks(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig
    ) {
        if (config.tickStyle == TickStyle.NONE) return

        val total = if (config.tickStyle == TickStyle.MINIMAL_12) 12 else 60
        val outerR = radius * 0.94f
        val accent = config.accentColorHex.toInt()
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
        }

        for (i in 0 until total) {
            val isMajor = if (total == 12) true else i % 5 == 0
            val isCardinal = if (total == 12) i % 3 == 0 else i % 15 == 0
            val angleRad = ((i.toFloat() / total.toFloat()) * 360f - 90f) * (PI / 180.0)
            val innerR = when {
                isCardinal -> radius * 0.855f
                isMajor -> radius * 0.88f
                else -> radius * 0.908f
            }

            tickPaint.strokeWidth = when {
                isCardinal -> size * 0.011f
                isMajor -> size * 0.007f
                else -> size * 0.0035f
            }
            tickPaint.color = when {
                isCardinal -> accent
                isMajor -> Color.argb(215, 255, 255, 255)
                else -> Color.argb(95, 255, 255, 255)
            }

            val sx = cx + cos(angleRad).toFloat() * innerR
            val sy = cy + sin(angleRad).toFloat() * innerR
            val ex = cx + cos(angleRad).toFloat() * outerR
            val ey = cy + sin(angleRad).toFloat() * outerR
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }
    }

    private fun drawModularDigital(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val secondary = config.secondaryColorHex.toInt()

        // Top complication pill
        drawComplicationBadge(
            canvas, cx, cy - radius * 0.56f, size,
            config.topComplication, telemetry, cal, accent
        )

        // Big modular digital time
        val hourText = formatHour(cal, config.is24Hour)
        val minText = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.23f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.04f
        }
        val baseline = cy + timePaint.textSize * 0.16f
        canvas.drawText("$hourText:$minText", cx, baseline, timePaint)

        // Subtle seconds or AM/PM pill
        val subText = buildString {
            if (!config.is24Hour) {
                append(if (cal.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM")
            }
            if (config.showSeconds) {
                if (isNotEmpty()) append(" · ")
                append(String.format(Locale.US, "%02d DET", cal.get(Calendar.SECOND)))
            }
        }
        if (subText.isNotEmpty()) {
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = size * 0.042f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.08f
            }
            canvas.drawText(subText, cx, baseline + size * 0.068f, secPaint)
        }

        // Left & Right circular mini complications
        drawComplicationCircle(
            canvas, cx - radius * 0.44f, cy + radius * 0.36f, radius * 0.19f, size,
            config.leftComplication, telemetry, cal, secondary
        )
        drawComplicationCircle(
            canvas, cx + radius * 0.44f, cy + radius * 0.36f, radius * 0.19f, size,
            config.rightComplication, telemetry, cal, accent
        )

        // Bottom pill complication
        drawComplicationBadge(
            canvas, cx, cy + radius * 0.62f, size,
            config.bottomComplication, telemetry, cal, Color.parseColor("#32D74B")
        )
    }

    private fun drawActivityRingsDial(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val ringStroke = size * 0.048f
        val moveR = radius * 0.76f
        val exR = moveR - ringStroke * 1.18f
        val standR = exR - ringStroke * 1.18f

        val moveProgress = (telemetry.calories.toFloat() / telemetry.caloriesGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
        val exProgress = (telemetry.exerciseMinutes.toFloat() / telemetry.exerciseGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
        val standProgress = (telemetry.standHours.toFloat() / telemetry.standGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

        drawRing(canvas, cx, cy, moveR, ringStroke, moveProgress, Color.parseColor("#FF375F"))
        drawRing(canvas, cx, cy, exR, ringStroke, exProgress, Color.parseColor("#32D74B"))
        drawRing(canvas, cx, cy, standR, ringStroke, standProgress, Color.parseColor("#64D2FF"))

        // Center crisp digital time inside the inner ring
        val hourText = formatHour(cal, config.is24Hour)
        val minText = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.145f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.03f
        }
        canvas.drawText("$hourText:$minText", cx, cy + timePaint.textSize * 0.18f, timePaint)

        // Date above time inside rings
        val dateText = formatDate(cal)
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.accentColorHex.toInt()
            textSize = size * 0.038f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(dateText, cx, cy - size * 0.105f, datePaint)

        // Summary below time inside rings
        val bottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
            textSize = size * 0.034f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(formatComplicationValue(config.bottomComplication, telemetry, cal), cx, cy + size * 0.115f, bottomPaint)
    }

    private fun drawRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeWidth: Float,
        progress: Float,
        color: Int
    ) {
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            this.color = adjustAlpha(color, 0.22f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(rect, -90f, 360f, false, trackPaint)

        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            this.color = color
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(rect, -90f, 360f * progress, false, progPaint)
    }

    private fun drawAnalogClassic(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val secondary = config.secondaryColorHex.toInt()

        // Classic 12 / 3 / 6 / 9 numerals
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = size * 0.088f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("12", cx, cy - radius * 0.62f + numPaint.textSize * 0.35f, numPaint)
        canvas.drawText("6", cx, cy + radius * 0.62f + numPaint.textSize * 0.35f, numPaint)
        canvas.drawText("9", cx - radius * 0.66f, cy + numPaint.textSize * 0.35f, numPaint)
        canvas.drawText("3", cx + radius * 0.66f, cy + numPaint.textSize * 0.35f, numPaint)

        // Subtle complications
        drawComplicationBadge(canvas, cx, cy - radius * 0.34f, size, config.topComplication, telemetry, cal, accent)
        drawComplicationBadge(canvas, cx, cy + radius * 0.35f, size, config.bottomComplication, telemetry, cal, secondary)

        drawAnalogHands(canvas, size, cx, cy, radius, config, cal)
    }

    private fun drawChronograph(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val secondary = config.secondaryColorHex.toInt()

        // Left, Right & Bottom sub-dials
        drawSubDial(
            canvas, cx - radius * 0.42f, cy, radius * 0.22f, size,
            config.leftComplication, telemetry, cal, accent
        )
        drawSubDial(
            canvas, cx + radius * 0.42f, cy, radius * 0.22f, size,
            config.rightComplication, telemetry, cal, secondary
        )
        drawSubDial(
            canvas, cx, cy + radius * 0.42f, radius * 0.20f, size,
            config.bottomComplication, telemetry, cal, Color.parseColor("#32D74B")
        )

        // Top date badge
        drawComplicationBadge(canvas, cx, cy - radius * 0.48f, size, config.topComplication, telemetry, cal, accent)

        drawAnalogHands(canvas, size, cx, cy, radius, config, cal)
    }

    private fun drawSubDial(
        canvas: Canvas,
        x: Float,
        y: Float,
        r: Float,
        size: Float,
        type: ComplicationType,
        telemetry: WatchTelemetry,
        cal: Calendar,
        accent: Int
    ) {
        if (type == ComplicationType.NONE) return
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 20, 24, 34)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(x, y, r, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(accent, 0.7f)
            style = Paint.Style.STROKE
            strokeWidth = size * 0.005f
        }
        canvas.drawCircle(x, y, r, borderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = size * 0.026f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(type.shortLabel, x, y - r * 0.22f, labelPaint)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.041f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(formatComplicationShortValue(type, telemetry, cal), x, y + r * 0.34f, valuePaint)
    }

    private fun drawAnalogHands(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val seconds = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val minutes = cal.get(Calendar.MINUTE) + seconds / 60f
        val hours = (cal.get(Calendar.HOUR) % 12) + minutes / 60f

        val hourAngle = (hours / 12f * 360f - 90f) * (PI / 180.0)
        val minAngle = (minutes / 60f * 360f - 90f) * (PI / 180.0)
        val secAngle = (seconds / 60f * 360f - 90f) * (PI / 180.0)

        // Hour hand
        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = size * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx, cy,
            cx + cos(hourAngle).toFloat() * radius * 0.48f,
            cy + sin(hourAngle).toFloat() * radius * 0.48f,
            hourPaint
        )

        // Minute hand
        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = size * 0.018f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            cx, cy,
            cx + cos(minAngle).toFloat() * radius * 0.72f,
            cy + sin(minAngle).toFloat() * radius * 0.72f,
            minPaint
        )

        // Second hand
        if (config.showSeconds) {
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                strokeWidth = size * 0.008f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx - cos(secAngle).toFloat() * radius * 0.14f,
                cy - sin(secAngle).toFloat() * radius * 0.14f,
                cx + cos(secAngle).toFloat() * radius * 0.80f,
                cy + sin(secAngle).toFloat() * radius * 0.80f,
                secPaint
            )
        }

        // Center pin
        val outerPin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val innerPin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(cx, cy, size * 0.025f, outerPin)
        canvas.drawCircle(cx, cy, size * 0.012f, innerPin)
    }

    private fun drawTypographyBig(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val hourText = formatHour(cal, config.is24Hour)
        val minText = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))

        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = size * 0.36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.05f
        }
        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.05f
        }

        canvas.drawText(hourText, cx, cy - size * 0.02f, hourPaint)
        canvas.drawText(minText, cx, cy + size * 0.28f, minPaint)

        drawComplicationBadge(canvas, cx, cy - radius * 0.72f, size, config.topComplication, telemetry, cal, Color.WHITE)
        drawComplicationBadge(canvas, cx, cy + radius * 0.72f, size, config.bottomComplication, telemetry, cal, accent)
    }

    private fun drawPhotoPortrait(
        canvas: Canvas,
        size: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        config: WatchFaceConfig,
        telemetry: WatchTelemetry,
        cal: Calendar
    ) {
        val accent = config.accentColorHex.toInt()
        val hourText = formatHour(cal, config.is24Hour)
        val minText = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))

        // Date above time (Apple Watch Portrait layout)
        if (config.topComplication != ComplicationType.NONE) {
            val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = adjustAlpha(accent, 0.92f)
                textSize = size * 0.048f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(size * 0.02f, 0f, size * 0.004f, Color.argb(180, 0, 0, 0))
            }
            canvas.drawText(
                formatComplicationValue(config.topComplication, telemetry, cal),
                cx,
                cy + radius * 0.16f,
                topPaint
            )
        }

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = size * 0.24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = -0.04f
            setShadowLayer(size * 0.03f, 0f, size * 0.008f, Color.argb(190, 0, 0, 0))
        }
        canvas.drawText("$hourText:$minText", cx, cy + radius * 0.56f, timePaint)

        if (config.bottomComplication != ComplicationType.NONE) {
            val botPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 255, 255, 255)
                textSize = size * 0.04f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(size * 0.02f, 0f, size * 0.004f, Color.argb(180, 0, 0, 0))
            }
            canvas.drawText(
                formatComplicationValue(config.bottomComplication, telemetry, cal),
                cx,
                cy + radius * 0.72f,
                botPaint
            )
        }
    }

    private fun drawComplicationBadge(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        type: ComplicationType,
        telemetry: WatchTelemetry,
        cal: Calendar,
        accent: Int
    ) {
        if (type == ComplicationType.NONE) return
        val label = formatComplicationValue(type, telemetry, cal)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.040f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textWidth = textPaint.measureText(label)
        val padH = size * 0.038f
        val pillH = size * 0.078f
        val rect = RectF(x - textWidth / 2f - padH, y - pillH / 2f, x + textWidth / 2f + padH, y + pillH / 2f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 26, 28, 34)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(accent, 0.55f)
            style = Paint.Style.STROKE
            strokeWidth = size * 0.004f
        }
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bgPaint)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, strokePaint)

        val fm = textPaint.fontMetrics
        val baseline = y - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, x, baseline, textPaint)
    }

    private fun drawComplicationCircle(
        canvas: Canvas,
        x: Float,
        y: Float,
        r: Float,
        size: Float,
        type: ComplicationType,
        telemetry: WatchTelemetry,
        cal: Calendar,
        accent: Int
    ) {
        if (type == ComplicationType.NONE) return
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 22, 24, 30)
        }
        canvas.drawCircle(x, y, r, bgPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(accent, 0.35f)
            style = Paint.Style.STROKE
            strokeWidth = size * 0.012f
        }
        canvas.drawCircle(x, y, r * 0.86f, ringPaint)

        val progress = when (type) {
            ComplicationType.STEPS -> telemetry.steps.toFloat() / telemetry.stepsGoal.coerceAtLeast(1)
            ComplicationType.BATTERY -> telemetry.batteryPercent / 100f
            ComplicationType.SPO2 -> telemetry.spo2Percent / 100f
            ComplicationType.CALORIES -> telemetry.calories.toFloat() / telemetry.caloriesGoal.coerceAtLeast(1)
            ComplicationType.HEART_RATE -> (telemetry.heartRateBpm - 40f) / 140f
            else -> 0.72f
        }.coerceIn(0.08f, 1f)

        val progPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.STROKE
            strokeWidth = size * 0.012f
            strokeCap = Paint.Cap.ROUND
        }
        val arcRect = RectF(x - r * 0.86f, y - r * 0.86f, x + r * 0.86f, y + r * 0.86f)
        canvas.drawArc(arcRect, -90f, 360f * progress, false, progPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.038f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(formatComplicationShortValue(type, telemetry, cal), x, y + valPaint.textSize * 0.16f, valPaint)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = size * 0.022f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(type.shortLabel, x, y + r * 0.48f, lblPaint)
    }

    private fun formatHour(cal: Calendar, is24Hour: Boolean): String {
        return if (is24Hour) {
            String.format(Locale.US, "%02d", cal.get(Calendar.HOUR_OF_DAY))
        } else {
            val h = cal.get(Calendar.HOUR)
            String.format(Locale.US, "%d", if (h == 0) 12 else h)
        }
    }

    private fun formatDate(cal: Calendar): String {
        val days = arrayOf("MIN", "SEN", "SEL", "RAB", "KAM", "JUM", "SAB")
        val dayName = days[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val dayNum = cal.get(Calendar.DAY_OF_MONTH)
        val months = arrayOf("JAN", "FEB", "MAR", "APR", "MEI", "JUN", "JUL", "AGU", "SEP", "OKT", "NOV", "DES")
        val monthName = months[cal.get(Calendar.MONTH)]
        return "$dayName $dayNum $monthName"
    }

    private fun formatComplicationValue(type: ComplicationType, t: WatchTelemetry, cal: Calendar): String =
        when (type) {
            ComplicationType.NONE -> ""
            ComplicationType.DATE -> formatDate(cal)
            ComplicationType.STEPS -> "${t.steps} langkah"
            ComplicationType.HEART_RATE -> "${t.heartRateBpm} BPM"
            ComplicationType.SPO2 -> "SpO2 ${t.spo2Percent}%"
            ComplicationType.BATTERY -> "BAT ${t.batteryPercent}%"
            ComplicationType.WEATHER -> "${t.temperatureC}°C ${t.weatherLabel}"
            ComplicationType.CALORIES -> "${t.calories} kcal"
        }

    private fun formatComplicationShortValue(type: ComplicationType, t: WatchTelemetry, cal: Calendar): String =
        when (type) {
            ComplicationType.NONE -> ""
            ComplicationType.DATE -> "${cal.get(Calendar.DAY_OF_MONTH)}"
            ComplicationType.STEPS -> if (t.steps >= 1000) String.format(Locale.US, "%.1fk", t.steps / 1000f) else "${t.steps}"
            ComplicationType.HEART_RATE -> "${t.heartRateBpm}"
            ComplicationType.SPO2 -> "${t.spo2Percent}%"
            ComplicationType.BATTERY -> "${t.batteryPercent}%"
            ComplicationType.WEATHER -> "${t.temperatureC}°"
            ComplicationType.CALORIES -> "${t.calories}"
        }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
