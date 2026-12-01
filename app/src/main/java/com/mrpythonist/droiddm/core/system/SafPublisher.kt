package com.mrpythonist.droiddm.core.system

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

/**
 * Publishes a finished download to a folder the user picked with the
 * Storage Access Framework (Phase 7).
 *
 * The user picks the folder once in Settings; the app keeps a
 * persisted URI permission for it, so it can write there on later
 * launches without asking again. No storage permission is needed for
 * this route on any API level — the user's pick *is* the permission.
 *
 * Returns the Uri of the published file, or null when it could not
 * be published (permission revoked, folder deleted, write failed).
 * The caller keeps the app-private file when this returns null.
 */
object SafPublisher {

    /** True when the app still holds a persisted read+write grant for [treeUri]. */
    fun hasAccess(context: Context, treeUri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isReadPermission && it.isWritePermission
        }

    /** The folder's display name, or null when it cannot be read. */
    fun folderDisplayName(context: Context, treeUri: Uri): String? {
        return try {
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            context.contentResolver.query(
                documentUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun publish(
        context: Context,
        treeUri: Uri,
        file: File,
        fileName: String,
        mimeType: String?,
    ): Uri? {
        if (!hasAccess(context, treeUri)) return null
        return try {
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            val documentUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                mimeType ?: "application/octet-stream",
                fileName,
            ) ?: return null
            context.contentResolver.openOutputStream(documentUri)
                ?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                } ?: run {
                    DocumentsContract.deleteDocument(
                        context.contentResolver,
                        documentUri,
                    )
                    return null
                }
            documentUri
        } catch (_: Exception) {
            null
        }
    }
}
