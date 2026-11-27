package com.homecare.app.feature_scan_domain.session

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Durable storage for work in progress (drafts, pending AI requests, unsaved results), so an
 * operation can continue after the user leaves a screen or the app is closed. Local only.
 */
interface SessionBackend {
    suspend fun read(key: String): String?

    /** `null` removes the value. */
    suspend fun write(key: String, value: String?)

    /** Binary values (photos) are kept as private files, not in the key-value store. */
    suspend fun readBlob(key: String): ByteArray?

    /** `null` deletes the file. */
    suspend fun writeBlob(key: String, bytes: ByteArray?)
}

/** Typed JSON access to [SessionBackend]. Failures never crash the app: a bad snapshot is ignored. */
class SessionStore(private val backend: SessionBackend) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun <T> load(key: String, serializer: KSerializer<T>): T? = guard {
        backend.read(key)?.let { json.decodeFromString(serializer, it) }
    }

    suspend fun <T> save(key: String, serializer: KSerializer<T>, value: T?) {
        guard { backend.write(key, value?.let { json.encodeToString(serializer, it) }) }
    }

    suspend fun loadBlob(key: String): ByteArray? = guard { backend.readBlob(key) }

    suspend fun saveBlob(key: String, bytes: ByteArray?) {
        guard { backend.writeBlob(key, bytes) }
    }

    private inline fun <T> guard(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** In-memory backend for tests and previews. */
class InMemorySessionBackend : SessionBackend {
    private val values = mutableMapOf<String, String>()
    private val blobs = mutableMapOf<String, ByteArray>()

    override suspend fun read(key: String) = values[key]
    override suspend fun write(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }

    override suspend fun readBlob(key: String) = blobs[key]
    override suspend fun writeBlob(key: String, bytes: ByteArray?) {
        if (bytes == null) blobs.remove(key) else blobs[key] = bytes
    }
}
