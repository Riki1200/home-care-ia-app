package com.homecare.app.feature_scan_data.session

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal actual object BlobFiles {
    // Application Support/session, excluded from iCloud backup.
    private val dir: NSURL by lazy {
        val base = NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
        val url = requireNotNull(base).URLByAppendingPathComponent("session", isDirectory = true)!!
        NSFileManager.defaultManager.createDirectoryAtURL(url, withIntermediateDirectories = true, attributes = null, error = null)
        url.setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
        url
    }

    private fun file(name: String): NSURL = dir.URLByAppendingPathComponent(name)!!

    actual fun read(name: String): ByteArray? {
        val data = NSData.dataWithContentsOfURL(file(name)) ?: return null
        val size = data.length.toInt()
        val bytes = ByteArray(size)
        if (size > 0) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return bytes
    }

    actual fun write(name: String, bytes: ByteArray) {
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        data.writeToURL(file(name), atomically = true)
    }

    actual fun delete(name: String) {
        NSFileManager.defaultManager.removeItemAtURL(file(name), error = null)
    }
}
