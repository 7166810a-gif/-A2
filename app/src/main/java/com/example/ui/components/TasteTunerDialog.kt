package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasteTunerDialog(
    initialVibesCsv: String,
    initialBpmCategory: String,
    onDismiss: () -> Unit,
    onSave: (vibesCsv: String, bpmCategory: String) -> Unit
) {
    val presetVibes = listOf(
        "חסידי", "מזרחי", "פיוטים", "ישראלי", "ראפ", "קצבי", "רגוע", "רוק", "אקוסטי"
    )
    val bpmOptions = listOf(
        "all" to "הכל ללא העדפה",
        "slow" to "רגוע / איטי (<95 BPM)",
        "medium" to "בינוני (95-130 BPM)",
        "fast" to "קצבי וסוער (>130 BPM)"
    )

    val initialSet = remember(initialVibesCsv) {
        if (initialVibesCsv.isBlank()) emptySet()
        else initialVibesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    var selectedVibes by remember { mutableStateOf(initialSet) }
    var selectedBpmCategory by remember { mutableStateOf(initialBpmCategory.ifBlank { "all" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("כיוונון טעם אישי והמלצות")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "עזרו למנוע ההמלצות המקומי של Rhythm להבין בדיוק מה מתאים לכם, גם לפני צבירת השמעות רבות.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "סגנונות ואווירה מועדפת:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetVibes.forEach { vibe ->
                        val selected = vibe in selectedVibes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedVibes = if (selected) selectedVibes - vibe else selectedVibes + vibe
                            },
                            label = { Text(vibe) }
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "קצב שירים עיקרי:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bpmOptions.forEach { (catId, label) ->
                        FilterChip(
                            selected = selectedBpmCategory == catId,
                            onClick = { selectedBpmCategory = catId },
                            label = { Text(label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedVibes.joinToString(","), selectedBpmCategory)
                    onDismiss()
                }
            ) {
                Text("שמור העדפות")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ביטול")
            }
        }
    )
}
