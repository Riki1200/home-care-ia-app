package com.homecare.app.feature_scan_data.session

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.homecare.app.feature_scan_domain.session.SessionBackend
import com.homecare.app.utils.datastore.AppDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Work-in-progress storage: small JSON snapshots in the app's DataStore, photos as files in the
 * app's private storage (never backed up to the cloud, deleted when the draft is cleared).
 */
class DataStoreSessionBackend(appDataStore: AppDataStore) : SessionBackend {
    private val dataStore = appDataStore.dataStore

    override suspend fun read(key: String): String? = dataStore.data.first()[prefKey(key)]

    override suspend fun write(key: String, value: String?) {
        dataStore.edit { if (value == null) it.remove(prefKey(key)) else it[prefKey(key)] = value }
    }

    override suspend fun readBlob(key: String): ByteArray? = withContext(Dispatchers.IO) { BlobFiles.read(fileName(key)) }

    override suspend fun writeBlob(key: String, bytes: ByteArray?) = withContext(Dispatchers.IO) {
        if (bytes == null) BlobFiles.delete(fileName(key)) else BlobFiles.write(fileName(key), bytes)
    }

    private fun prefKey(key: String) = stringPreferencesKey("session.$key")
    private fun fileName(key: String) = key.filter { it.isLetterOrDigit() || it == '.' || it == '_' } + ".bin"
}

/** Private, non-backed-up files for draft photos. */
internal expect object BlobFiles {
    fun read(name: String): ByteArray?
    fun write(name: String, bytes: ByteArray)
    fun delete(name: String)
}
