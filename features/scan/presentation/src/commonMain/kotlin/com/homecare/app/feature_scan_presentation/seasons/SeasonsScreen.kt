package com.homecare.app.feature_scan_presentation.seasons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_presentation.components.HomeCareColors

/** Season Mode (Hurricane / Rainy season / Power outage) is implemented in Milestone 6. */
@Composable
fun SeasonsScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Seasons", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = HomeCareColors.Primary)
        Text("🌀 Hurricane · 🌧️ Rainy season · 🔦 Power outage checklists, personalized from your home inventory. Coming soon.")
    }
}
