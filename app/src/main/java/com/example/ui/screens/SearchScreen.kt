package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.SearchResultItem
import com.example.ui.components.TrackActionHandlers

@Composable
fun SearchScreen(
    query: String,
    results: List<SearchResultItem>,
    currentPlayingTrackId: Long?,
    handlers: TrackActionHandlers,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickFilters = listOf("ישראלי", "ראפ", "חסידי", "מזרחי", "הופעה חיה", "רמיקס", "קצבי", "שקט")
    val tracksOnly = results.map { it.track }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("חפש שיר, אמן, אלבום, סגנון או מתוך מילות השיר...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "נקה חיפוש")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("search_input")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickFilters) { tag ->
                FilterChip(
                    selected = query.equals(tag, ignoreCase = true),
                    onClick = {
                        onQueryChange(if (query.equals(tag, ignoreCase = true)) "" else tag)
                    },
                    label = { Text(tag) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (results.isEmpty()) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "לא נמצאו תוצאות עבור \"$query\"",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "נסו לחפש מילה משם השיר, האמן, תגית סגנון או שורה ממילות השיר.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 110.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { it.track.id }) { item ->
                    TrackRowFromHandlers(
                        track = item.track,
                        contextList = tracksOnly,
                        isPlaying = item.track.id == currentPlayingTrackId,
                        handlers = handlers,
                        lyricSnippet = item.matchedLyricSnippet
                    )
                }
            }
        }
    }
}
