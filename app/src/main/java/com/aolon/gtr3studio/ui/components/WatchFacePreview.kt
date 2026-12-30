package com.aolon.gtr3studio.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aolon.gtr3studio.model.WatchFaceConfig
import com.aolon.gtr3studio.model.WatchTelemetry
import com.aolon.gtr3studio.render.WatchFaceRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun WatchFacePreview(
    config: WatchFaceConfig,
    telemetry: WatchTelemetry,
    modifier: Modifier = Modifier,
    showBezelFrame: Boolean = true,
    liveTick: Boolean = true
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(config.photoUri) {
        val loaded = withContext(Dispatchers.IO) {
            WatchFaceRenderer.loadCroppedPhotoBitmap(context, config.photoUri, 466)
        }
        photoBitmap?.recycle()
        photoBitmap = loaded
    }

    DisposableEffect(Unit) {
        onDispose {
            photoBitmap?.recycle()
            photoBitmap = null
        }
    }

    LaunchedEffect(liveTick) {
        while (liveTick) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        if (showBezelFrame) {
            // Subtle side crown button inspired by Aolon GTR3 round bezel
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 3.dp)
                    .size(width = 7.dp, height = 22.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF5A5C66), Color(0xFF282A30), Color(0xFF4D4F58))
                        )
                    )
            )
            // Circular metallic watch body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF464852), Color(0xFF15161A), Color(0xFF3A3C44))
                        )
                    )
                    .border(1.dp, Color(0xFF5D606B).copy(alpha = 0.55f), CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
            ) {
                WatchFaceCanvas(config, telemetry, photoBitmap, nowMillis)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color.Black)
            ) {
                WatchFaceCanvas(config, telemetry, photoBitmap, nowMillis)
            }
        }
    }
}

@Composable
private fun WatchFaceCanvas(
    config: WatchFaceConfig,
    telemetry: WatchTelemetry,
    photoBitmap: Bitmap?,
    nowMillis: Long
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val side = minOf(size.width, size.height)
        WatchFaceRenderer.drawWatchFace(
            canvas = drawContext.canvas.nativeCanvas,
            size = side,
            config = config,
            telemetry = telemetry,
            photoBitmap = photoBitmap,
            timeMillis = nowMillis,
            circularMask = true,
            backgroundOnly = false
        )
    }
}
