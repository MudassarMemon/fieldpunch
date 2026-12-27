package com.fieldpunch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.ui.theme.JobsiteColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationRoomField(
    value: String,
    projectLocations: List<String>,
    suggestionsOpen: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onPickLocation: (String) -> Unit,
) {
    val matches = remember(projectLocations, value) {
        ProjectLocations.matching(projectLocations, value)
    }
    val recentChips = remember(projectLocations) {
        ProjectLocations.recentChips(projectLocations)
    }
    val showSuggestions = suggestionsOpen && matches.isNotEmpty()

    Column(Modifier.fillMaxWidth()) {
        JobsiteOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Location / room") },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onFocusChanged(it.isFocused) },
        )
        if (showSuggestions) {
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(JobsiteCardShape)
                    .background(JobsiteColors.Card)
                    .border(BorderStroke(1.dp, JobsiteColors.Hairline), JobsiteCardShape),
            ) {
                matches.forEach { suggestion ->
                    Text(
                        text = suggestion,
                        color = JobsiteColors.OnCanvas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onPickLocation(suggestion) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
        if (recentChips.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recentChips.forEach { room ->
                    JobsiteFilterChip(
                        selected = ProjectLocations.matchesCurrent(value, room),
                        onClick = { onPickLocation(room) },
                        label = room,
                    )
                }
            }
        }
    }
}
