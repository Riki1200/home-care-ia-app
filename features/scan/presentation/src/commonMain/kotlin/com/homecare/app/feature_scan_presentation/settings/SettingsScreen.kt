package com.homecare.app.feature_scan_presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.settings.InferencePreference
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.SectionDivider
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.scan.PRIVACY_PROMISE
import com.mohamedrejeb.calf.ui.toggle.AdaptiveSwitch
import org.koin.compose.koinInject

@Composable
fun SettingsScreen(contentPadding: PaddingValues = PaddingValues(), store: SettingsStore = koinInject()) {
    val settings by store.settings.collectAsState()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.section),
    ) {
        Section(
            title = "AI processing",
            footer = "Text is always checked on this device for personal details before it can be sent to the cloud.",
        ) {
            InferencePreference.entries.forEachIndexed { index, pref ->
                if (index > 0) SectionDivider()
                val (title, desc) = when (pref) {
                    InferencePreference.AUTO -> "Automatic" to "On-device first. Ask before any text is sent to the cloud."
                    InferencePreference.ON_DEVICE_ONLY -> "On-device only" to "Never use the cloud."
                    InferencePreference.CLOUD_ALLOWED -> "Cloud allowed" to "Text that passes the privacy check can use the cloud without asking."
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = settings.inference == pref,
                            onClick = { store.update { it.copy(inference = pref) } },
                            role = Role.RadioButton,
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.bodyLarge)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    RadioButton(selected = settings.inference == pref, onClick = null)
                }
            }
        }

        Section(title = "Privacy", footer = PRIVACY_PROMISE) {
            SwitchRow(
                title = "Allow photos to the cloud",
                description = "Off by default. When off, photos are only analyzed on this device.",
                checked = settings.allowPhotosToCloud,
                onChange = { v -> store.update { it.copy(allowPhotosToCloud = v) } },
            )
        }

        Section(title = "Developer") {
            SwitchRow(
                title = "Show AI call log",
                description = "Shows which model answered each request and how long it took.",
                checked = settings.showDebug,
                onChange = { v -> store.update { it.copy(showDebug = v) } },
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        // Native UISwitch (Liquid Glass on iOS 26+), Material switch on Android.
        AdaptiveSwitch(checked = checked, onCheckedChange = onChange)
    }
}
