package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.playback.EqPresets
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateEq: (
        enabled: Boolean,
        presetName: String,
        bandsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        reverbPreset: Int
    ) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
    val reverbLabels = listOf("ללא", "חדר קטן", "אולם בינוני", "אולם גדול", "אצטדיון")
    val bands = List(5) { idx -> settings.eqBandLevelsMb.getOrElse(idx) { 0 } }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 110.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "חזרה")
                }
                Text("אקולייזר אולפן ועיבוד צליל", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Switch(
                checked = settings.eqEnabled,
                onCheckedChange = { enabled ->
                    onUpdateEq(
                        enabled,
                        settings.eqPresetName,
                        bands,
                        settings.bassBoostStrength,
                        settings.virtualizerStrength,
                        settings.reverbPreset
                    )
                },
                modifier = Modifier.testTag("eq_master_switch")
            )
        }

        // Frequency response curve with glowing under-fill
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(165.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                val midY = size.height / 2f
                drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 2f)
                drawLine(gridColor, Offset(0f, size.height * 0.2f), Offset(size.width, size.height * 0.2f), strokeWidth = 1f)
                drawLine(gridColor, Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.8f), strokeWidth = 1f)

                val points = bands.mapIndexed { idx, mb ->
                    val x = (idx.toFloat() / (bands.size - 1)) * size.width
                    val norm = (mb.toFloat() / 1500f).coerceIn(-1f, 1f)
                    val y = midY - norm * (size.height * 0.42f)
                    Offset(x, y)
                }

                val curvePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(points.last().x, size.height)
                    lineTo(points.first().x, size.height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            primaryColor.copy(alpha = if (settings.eqEnabled) 0.34f else 0.10f),
                            Color.Transparent
                        )
                    )
                )

                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                    style = Stroke(width = 7f, cap = StrokeCap.Round),
                    alpha = if (settings.eqEnabled) 1f else 0.45f
                )

                points.forEach { pt ->
                    drawCircle(
                        color = primaryColor.copy(alpha = if (settings.eqEnabled) 1f else 0.5f),
                        radius = 10f,
                        center = pt
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "פריסטים מקצועיים",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EqPresets.all, key = { it.nameHe }) { preset ->
                FilterChip(
                    selected = settings.eqPresetName == preset.nameHe,
                    onClick = {
                        onUpdateEq(
                            true,
                            preset.nameHe,
                            preset.bandOffsetsMb,
                            preset.bassBoost,
                            preset.virtualizer,
                            settings.reverbPreset
                        )
                    },
                    label = { Text(preset.nameHe) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bands.forEachIndexed { idx, mb ->
                    val db = mb / 100f
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bandLabels[idx], style = MaterialTheme.typography.labelLarge)
                            Text(
                                "${if (db > 0) "+" else ""}${"%.1f".format(db)} dB",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = mb.toFloat(),
                            onValueChange = { newVal ->
                                val next = bands.toMutableList()
                                next[idx] = newVal.roundToInt()
                                onUpdateEq(
                                    true,
                                    "מותאם אישית",
                                    next,
                                    settings.bassBoostStrength,
                                    settings.virtualizerStrength,
                                    settings.reverbPreset
                                )
                            },
                            valueRange = -1500f..1500f
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Bass Boost, Virtualizer & Room Reverb
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("חיזוק בס (Bass Boost)", style = MaterialTheme.typography.titleSmall)
                    Text("${(settings.bassBoostStrength / 10)}%", color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.bassBoostStrength.toFloat(),
                    onValueChange = { valInt ->
                        onUpdateEq(true, settings.eqPresetName, bands, valInt.roundToInt(), settings.virtualizerStrength, settings.reverbPreset)
                    },
                    valueRange = 0f..1000f
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("מרחב סראונד (Virtualizer)", style = MaterialTheme.typography.titleSmall)
                    Text("${(settings.virtualizerStrength / 10)}%", color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.virtualizerStrength.toFloat(),
                    onValueChange = { valInt ->
                        onUpdateEq(true, settings.eqPresetName, bands, settings.bassBoostStrength, valInt.roundToInt(), settings.reverbPreset)
                    },
                    valueRange = 0f..1000f
                )

                Text("הדהוד מרחבי (Reverb)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(reverbLabels) { idx, label ->
                        FilterChip(
                            selected = settings.reverbPreset == idx,
                            onClick = {
                                onUpdateEq(true, settings.eqPresetName, bands, settings.bassBoostStrength, settings.virtualizerStrength, idx)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("איזון עוצמה בין שירים", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "משווה את העוצמה בין הקלטות שקטות לחזקות לפי ניתוח השמע.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.volumeNormalizationEnabled,
                    onCheckedChange = onToggleNormalization
                )
            }
        }
    }
}
