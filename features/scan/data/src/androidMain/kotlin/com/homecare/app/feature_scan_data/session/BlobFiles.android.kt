package com.homecare.app.feature_scan_data.session

import android.content.Context
import org.koin.mp.KoinPlatform
import java.io.File

internal actual object BlobFiles {
    // noBackupFilesDir: app-private and excluded from Auto Backup.
    private val dir: File by lazy {
        File(KoinPlatform.getKoin().get<Context>().noBackupFilesDir, "session").apply { mkdirs() }
    }

    actual fun read(name: String): ByteArray? = File(dir, name).takeIf { it.exists() }?.readBytes()

    actual fun write(name: String, bytes: ByteArray) {
        val target = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.delete(); tmp.renameTo(target)
        }
    }

    actual fun delete(name: String) {
        File(dir, name).delete()
    }
}
