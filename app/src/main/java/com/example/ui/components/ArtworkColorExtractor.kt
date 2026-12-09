package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DynamicArtPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color
)

object ArtworkColorExtractor {

    suspend fun extractPalette(context: Context, albumId: Long, fallbackPrimary: Color, fallbackSecondary: Color): DynamicArtPalette =
        withContext(Dispatchers.IO) {
            if (albumId <= 0L) return@withContext DynamicArtPalette(fallbackPrimary, fallbackSecondary)
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull() ?: return@withContext DynamicArtPalette(fallbackPrimary, fallbackSecondary)

            val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
            val hsv = FloatArray(3)
            var bestColor = fallbackPrimary
            var bestScore = -1f
            var secondColor = fallbackSecondary
            var secondScore = -1f

            for (y in 0 until 24 step 2) {
                for (x in 0 until 24 step 2) {
                    val px = scaled.getPixel(x, y)
                    android.graphics.Color.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (value < 0.15f || value > 0.96f) continue
                    val score = sat * 1.6f + (1f - kotlin.math.abs(value - 0.55f))
                    val candidate = Color.hsv(hsv[0], sat.coerceIn(0.35f, 0.92f), value.coerceIn(0.45f, 0.88f))
                    if (score > bestScore) {
                        secondScore = bestScore
                        secondColor = bestColor
                        bestScore = score
                        bestColor = candidate
                    } else if (score > secondScore && kotlin.math.abs(hsv[0] - bestColor.hueApprox()) > 25f) {
                        secondScore = score
                        secondColor = candidate
                    }
                }
            }
            if (scaled !== bitmap) scaled.recycle()
            DynamicArtPalette(bestColor, secondColor)
        }

    private fun Color.hueApprox(): Float {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (red * 255).toInt(),
            (green * 255).toInt(),
            (blue * 255).toInt(),
            hsv
        )
        return hsv[0]
    }
}

@Composable
fun rememberAnimatedArtworkPalette(albumId: Long): DynamicArtPalette {
    val context = LocalContext.current
    val fallbackPrimary = MaterialTheme.colorScheme.primary
    val fallbackSecondary = MaterialTheme.colorScheme.secondary
    var rawPalette by remember {
        mutableStateOf(DynamicArtPalette(fallbackPrimary, fallbackSecondary))
    }

    LaunchedEffect(albumId) {
        rawPalette = ArtworkColorExtractor.extractPalette(context, albumId, fallbackPrimary, fallbackSecondary)
    }

    val animPrimary by animateColorAsState(
        targetValue = rawPalette.primaryGlow,
        animationSpec = tween(650),
        label = "art_primary_glow"
    )
    val animSecondary by animateColorAsState(
        targetValue = rawPalette.secondaryGlow,
        animationSpec = tween(650),
        label = "art_secondary_glow"
    )

    return DynamicArtPalette(animPrimary, animSecondary)
}
