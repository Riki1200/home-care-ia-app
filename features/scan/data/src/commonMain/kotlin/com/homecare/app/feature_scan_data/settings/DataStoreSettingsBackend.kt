package com.homecare.app.feature_scan_data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.homecare.app.feature_scan_domain.settings.AppSettings
import com.homecare.app.feature_scan_domain.settings.SettingsBackend
import com.homecare.app.utils.datastore.AppDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/** Stores settings as JSON in the app's DataStore (on device only). */
class DataStoreSettingsBackend(appDataStore: AppDataStore) : SettingsBackend {
    private val dataStore = appDataStore.dataStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun load(): AppSettings? =
        dataStore.data.first()[KEY]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }

    override suspend fun save(settings: AppSettings) {
        dataStore.edit { it[KEY] = json.encodeToString(AppSettings.serializer(), settings) }
    }

    private companion object {
        val KEY = stringPreferencesKey("home_care_settings")
    }
}
