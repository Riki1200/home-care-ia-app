package com.homecare.app.feature_scan_presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.settings.InferencePreference
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.components.HomeCareColors
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(store: SettingsStore = koinInject()) {
    val settings by store.settings.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = HomeCareColors.Primary)

        Text("AI preference", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        InferencePreference.entries.forEach { pref ->
            val (title, desc) = when (pref) {
                InferencePreference.AUTO -> "Auto" to "On-device first. Ask me before any text goes to the cloud."
                InferencePreference.ON_DEVICE_ONLY -> "On-device only" to "Never use the cloud."
                InferencePreference.CLOUD_ALLOWED -> "Cloud allowed" to "Text that passes the on-device privacy check can use the cloud without asking."
            }
            Row(
                Modifier.selectable(
                    selected = settings.inference == pref,
                    onClick = { store.update { it.copy(inference = pref) } },
                    role = Role.RadioButton,
                ).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = settings.inference == pref, onClick = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text(desc, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        HorizontalDivider()
        SwitchRow(
            title = "Allow photos to the cloud",
            description = "Off by default. When off, photos are only analyzed on this device.",
            checked = settings.allowPhotosToCloud,
            onChange = { v -> store.update { it.copy(allowPhotosToCloud = v) } },
        )
        HorizontalDivider()
        SwitchRow(
            title = "Show AI debug panel",
            description = "Shows which model answered (on-device or cloud) and latency.",
            checked = settings.showDebug,
            onChange = { v -> store.update { it.copy(showDebug = v) } },
        )
        HorizontalDivider()
        Text(
            "🔒 Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
