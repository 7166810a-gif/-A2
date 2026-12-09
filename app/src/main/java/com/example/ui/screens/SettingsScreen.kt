package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.HomeShelfType

@Composable
fun SettingsScreen(
    settings: AppSettings,
    pendingTagFixesCount: Int,
    duplicateCount: Int,
    crashCount: Int,
    onToggleHomeShelf: (HomeShelfType, Boolean) -> Unit,
    onSetVolumeNormalization: (Boolean) -> Unit,
    onSetPauseAtZeroVolume: (Boolean) -> Unit,
    onSetShowSeekButtons: (Boolean) -> Unit,
    onSetWriteTagsToFiles: (Boolean) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenTagFixer: () -> Unit,
    onOpenCrashDiagnostics: () -> Unit,
    onOpenTasteInsights: () -> Unit,
    onOpenAbout: () -> Unit,
    onRescanLibrary: () -> Unit,
    onImportAudioFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("הגדרות Rhythm", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        // Playback & Audio Settings
        item {
            SectionTitle("שמע וניגון")
            SettingsCard {
                SettingsToggleRow(
                    title = "איזון עוצמה בין שירים",
                    subtitle = "משווה עוצמה אוטומטית בין שירים חזקים לשקטים",
                    checked = settings.volumeNormalizationEnabled,
                    onCheckedChange = onSetVolumeNormalization
                )
                SettingsToggleRow(
                    title = "עצור שמע בווליום אפס והמשך אוטומטי",
                    subtitle = "כאשר עוצמת המדיה יורדת לאפס הנגן עוצר, וממשיך אוטומטית כשהיא עולה",
                    checked = settings.pauseAtZeroVolume,
                    onCheckedChange = onSetPauseAtZeroVolume,
                    testTag = "setting_pause_zero_vol"
                )
                SettingsToggleRow(
                    title = "הצג לחצני הרצה קדימה ואחורה (±10 שניות)",
                    subtitle = "מוסיף כפתורי קפיצה מהירה של 10 שניות במסך הנגן",
                    checked = settings.showSeekButtons,
                    onCheckedChange = onSetShowSeekButtons,
                    testTag = "setting_seek_buttons"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenEqualizer)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("אקולייזר משודרג ועיבוד צליל", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (settings.eqEnabled) "פעיל · ${settings.eqPresetName}" else "כבוי",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Home Screen Shelf Control
        item {
            SectionTitle("שליטה מלאה על מסך הבית")
            Text(
                "בחרו אילו מדפים יוצגו במסך הבית:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            SettingsCard {
                HomeShelfType.entries.forEach { shelf ->
                    val enabled = shelf in settings.visibleHomeShelves
                    SettingsToggleRow(
                        title = shelf.displayNameHe,
                        subtitle = shelf.descriptionHe,
                        checked = enabled,
                        onCheckedChange = { onToggleHomeShelf(shelf, it) },
                        testTag = "setting_shelf_${shelf.name.lowercase()}"
                    )
                }
            }
        }

        // Tag Fixer & Library Management
        item {
            SectionTitle("תגיות וספרייה")
            SettingsCard {
                SettingsToggleRow(
                    title = "כתוב תיקוני תגיות לתוך הקבצים עצמם",
                    subtitle = "כבוי כברירת מחדל. כשהאפשרות דלוקה העטיפה וכל שאר התגיות נשמרות",
                    checked = settings.writeTagsToFiles,
                    onCheckedChange = onSetWriteTagsToFiles,
                    testTag = "setting_write_tags_files"
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTagFixer)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AutoFixHigh, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("תיקון תגיות אוטומטי (תצוגה מקדימה)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (pendingTagFixesCount > 0) "$pendingTagFixesCount שירים זקוקים לתיקון" else "כל התגיות תקינות",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (duplicateCount > 0) {
                        "שירים כפולים: זוהו $duplicateCount עותקים כפולים והוסתרו אוטומטית מהרשימות."
                    } else {
                        "זיהוי כפילויות פעיל — לא נמצאו שירים כפולים."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRescanLibrary, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Refresh, null)
                        Spacer(Modifier.width(6.dp))
                        Text("סרוק מחדש")
                    }
                    OutlinedButton(onClick = onImportAudioFiles, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.FolderOpen, null)
                        Spacer(Modifier.width(6.dp))
                        Text("ייבא שירים")
                    }
                }
            }
        }

        // Theme
        item {
            SectionTitle("נראות")
            SettingsCard {
                SettingsToggleRow(
                    title = "ערכת נושא כהה (Studio Midnight)",
                    subtitle = "מראה כהה נעים לעיניים כמו ביוטיוב מיוזיק",
                    checked = settings.darkTheme,
                    onCheckedChange = onSetDarkTheme
                )
            }
        }

        // Taste Insights & About
        item {
            SectionTitle("טעם אישי ואודות")
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTasteInsights)
                        .padding(vertical = 8.dp)
                        .testTag("open_taste_insights"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Analytics, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("מרכז זיהוי טעם ו-DNA אקוסטי", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("צפו במדדי האזנה, קצב ממוצע וניתוח העדפות סגנוניות", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAbout)
                        .padding(vertical = 8.dp)
                        .testTag("open_about_screen"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Star, null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("אודות Rhythm (ספרדי גאה)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("על פיוטים, מקאמים, שטייגערים ויוצרי האפליקציה", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Privacy & Local Scale Engine Note
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("הטעם שלכם נשאר אצלכם", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "ניתוח המוזיקה (קצב, אנרגיה, גוון צליל וזיהוי סולמות כולל שטייגערים ומקאמים) ומנוע ההמלצות פועלים באופן מקומי בלבד על המכשיר — בלי אינטרנט ובלי חשבון. הערכת הסולם משמשת כסיגנל פנימי להמלצות.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
