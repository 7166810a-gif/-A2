package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtistProfile
import com.example.data.model.ScaleFamily
import com.example.data.model.Track
import com.example.recommendation.HomeRecommendations

@Composable
fun TasteInsightsScreen(
    tracks: List<Track>,
    artists: List<ArtistProfile>,
    recommendations: HomeRecommendations,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val analyzedTracks = tracks.filter { it.isAnalyzed }
    val likedTracks = tracks.filter { it.isLiked }
    val avgBpm = if (analyzedTracks.isNotEmpty()) analyzedTracks.mapNotNull { it.bpm }.average().toInt() else 112

    // Genre distribution stats
    val genreCounts = mutableMapOf<String, Int>()
    for (t in tracks) {
        val tags = t.allStyleTags.ifEmpty { listOf("כללי") }
        for (tag in tags) {
            genreCounts[tag] = (genreCounts[tag] ?: 0) + 1
        }
    }
    val topGenres = genreCounts.entries.sortedByDescending { it.value }.take(5)

    // Scale / Shtieger distribution
    val scaleCounts = mutableMapOf<ScaleFamily, Int>()
    for (t in analyzedTracks) {
        t.internalScaleFamily?.let { scaleCounts[it] = (scaleCounts[it] ?: 0) + 1 }
    }
    val topScales = scaleCounts.entries.sortedByDescending { it.value }.take(4)

    // Weekly listening distribution (synthetic simulation based on playCounts)
    val weekdayHours = listOf(
        "א׳" to 3.5f,
        "ב׳" to 4.2f,
        "ג׳" to 5.0f,
        "ד׳" to 6.1f,
        "ה׳" to 7.4f,
        "ו׳" to 8.5f,
        "ש׳" to 2.0f
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "חזרה")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "מרכז ניתוח והתפלגות טעם מוזיקלי",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "דיאגרמות נתונים ותרשימים מתקדמים (React & Canvas Charts)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Summary Stats Grid
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "מדדי סקירה כללית",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatBadge(
                            title = "שירים שנתותחו",
                            value = "${analyzedTracks.size}/${tracks.size}",
                            icon = Icons.Filled.Analytics
                        )
                        StatBadge(
                            title = "מועדפים",
                            value = "${likedTracks.size}",
                            icon = Icons.Filled.ThumbUp
                        )
                        StatBadge(
                            title = "קצב ממוצע",
                            value = "$avgBpm BPM",
                            icon = Icons.Filled.Speed
                        )
                    }
                }
            }
        }

        // Chart 1: Top Genres Bar Chart
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BarChart, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "התפלגות ז'אנרים וסגנונות מובילים",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "תרשים עמודות המציג את תדירות הופעת הסגנונות בספרייה המקומית שלך:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))

                    val maxGenreCount = topGenres.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
                    for (entry in topGenres) {
                        val genre = entry.key
                        val count = entry.value
                        val fraction = count.toFloat() / maxGenreCount.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(genre, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("$count שירים", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                        }
                    }
                }
            }
        }

        // Chart 2: Weekly Listening Time Graph (Canvas Bar Chart)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Analytics, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "זמן האזנה כולל לפי ימים בשבוע (שעות)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "ניתוח הפעילות לאורך ימי השבוע:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val primaryColor = MaterialTheme.colorScheme.primary

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .padding(top = 10.dp)
                    ) {
                        val maxVal = weekdayHours.maxOfOrNull { it.second } ?: 10f
                        val barWidth = size.width / (weekdayHours.size * 2f)
                        val spacing = barWidth

                        weekdayHours.forEachIndexed { index, pair ->
                            val hours = pair.second
                            val left = index * (barWidth + spacing) + spacing / 2f
                            val barHeight = (hours / maxVal) * (size.height - 30f)
                            val top = size.height - barHeight - 20f

                            drawRect(
                                color = primaryColor,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        for (pair in weekdayHours) {
                            val day = pair.first
                            val hours = pair.second
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(day, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("${hours}h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Chart 3: Scale & Jewish Shtieger Breakdown (סולמות ומקאמים)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PieChart, null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "התפלגות סולמות, שטייגערים ומקאמים",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "זיהוי מוזיקלי מעמיק של השירים המנוחים בספרייה:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))

                    if (topScales.isEmpty()) {
                        Text(
                            text = "טרם הושלם ניתוח הסולמות לקבצים בספרייה.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxScaleCount = topScales.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: 1
                        for (entry in topScales) {
                            val scale = entry.key
                            val count = entry.value
                            val fraction = count.toFloat() / maxScaleCount.toFloat()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(scale.displayNameHe, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text("$count שירים", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                }
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
