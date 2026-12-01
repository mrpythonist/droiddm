package com.mrpythonist.droiddm.core.system

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import java.io.File

/**
 * Publishes a finished download to the public Downloads folder
 * (Phase 7).
 *
 * - Android 10+ (API 29): the MediaStore.Downloads collection. The
 *   file is inserted as pending, copied in, then un-pended, so it
 *   never appears half-written in the user's Downloads. No storage
 *   permission is needed.
 * - Android 8-9 (API 26-28): the MediaStore collection does not
 *   exist, so the file is copied to the legacy public Downloads
 *   directory. That needs WRITE_EXTERNAL_STORAGE, granted by the
 *   user; without it this returns null.
 *
 * Returns the Uri of the published file, or null when it could not
 * be published. The caller keeps the app-private file when this
 * returns null — a failed publish never loses the download.
 */
object MediaStorePublisher {

    fun publish(
        context: Context,
        file: File,
        fileName: String,
        mimeType: String?,
    ): Uri? {
        return if (PlatformCapabilities.mediaStoreDownloadsAvailable(Build.VERSION.SDK_INT)) {
            publishViaMediaStore(context, file, fileName, mimeType)
        } else {
            publishViaLegacyDir(context, file, fileName)
        }
    }

    private fun publishViaMediaStore(
        context: Context,
        file: File,
        fileName: String,
        mimeType: String?,
    ): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "application/octet-stream")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values,
        ) ?: return null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: run {
                resolver.delete(uri, null, null)
                return null
            }
            val done = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
            return uri
        } catch (_: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
                // Best effort: a pending entry left behind is invisible
                // to the user and the system cleans it up.
            }
            return null
        }
    }

    @Suppress("DEPRECATION")
    private fun publishViaLegacyDir(
        context: Context,
        file: File,
        fileName: String,
    ): Uri? {
        if (!PermissionManager.isWriteExternalStorageGranted(context)) return null
        val dir = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS,
        )
        if (!dir.exists() && !dir.mkdirs()) return null
        val destination = uniqueFile(dir, fileName) ?: return null
        return try {
            file.copyTo(destination, overwrite = false)
            Uri.fromFile(destination)
        } catch (_: Exception) {
            null
        }
    }

    /** A free name in [dir]: the name itself, or "name (1)", "name (2)", … */
    private fun uniqueFile(dir: File, fileName: String): File? {
        val base = fileName.substringBeforeLast('.', fileName)
        val extension = fileName.substringAfterLast('.', "")
        var candidate = File(dir, fileName)
        var n = 1
        while (candidate.exists()) {
            if (n > 999) return null
            val name = if (extension.isEmpty()) {
                "$base ($n)"
            } else {
                "$base ($n).$extension"
            }
            candidate = File(dir, name)
            n++
        }
        return candidate
    }
}
