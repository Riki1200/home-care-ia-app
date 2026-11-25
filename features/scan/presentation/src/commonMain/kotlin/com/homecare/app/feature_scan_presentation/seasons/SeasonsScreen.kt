package com.homecare.app.feature_scan_presentation.seasons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.SectionDivider
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.StatusChip
import com.homecare.app.feature_scan_presentation.components.Tone

/** Season Mode (Hurricane / Rainy season / Power outage) checklists are implemented in Milestone 6. */
@Composable
fun SeasonsScreen(contentPadding: PaddingValues = PaddingValues()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.section),
    ) {
        Text(
            "Preparation checklists personalized from your home inventory.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Section(title = "Seasons") {
            listOf(
                "Hurricane season" to "Secure the roof, water and backup power before storms.",
                "Rainy season" to "Gutters, drains, leaks and mold prevention.",
                "Power outage" to "Inverter, batteries, food and water readiness.",
            ).forEachIndexed { index, (title, body) ->
                if (index > 0) SectionDivider()
                Column(Modifier.padding(16.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusChip("Coming soon", Tone.Neutral, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
