package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.OutputStream

data class SavedFileResult(
    val uri: Uri,
    val displayLocation: String
)

class NeedsDocumentPickerException(
    val suggestedFileName: String,
    val mimeType: String
) : Exception("Select a folder in the Files app to save $suggestedFileName")

object FilesAppStorageHelper {
    private const val PREFS_NAME = "mkn_files_storage_prefs"
    private const val KEY_TREE_URI = "authorized_tree_uri"
    private const val KEY_TREE_LABEL = "authorized_tree_label"
    const val DEFAULT_PUBLIC_SUBFOLDER = "MKN Provision Store"

    fun saveAuthorizedFolder(context: Context, treeUri: Uri): String {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (_: SecurityException) {
            // Some OEM providers grant write-only or non-persistable; still try storing if usable
        }
        val label = formatTreeLabel(treeUri)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TREE_URI, treeUri.toString())
            .putString(KEY_TREE_LABEL, label)
            .apply()
        return label
    }

    fun clearAuthorizedFolder(context: Context) {
        val existing = getSavedTreeUri(context)
        if (existing != null) {
            try {
                context.contentResolver.releasePersistableUriPermission(
                    existing,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_TREE_URI)
            .remove(KEY_TREE_LABEL)
            .apply()
    }

    fun getSavedTreeUri(context: Context): Uri? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TREE_URI, null) ?: return null
        val uri = Uri.parse(raw)
        val hasPersistedGrant = context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isWritePermission
        }
        if (!hasPersistedGrant) {
            return null
        }
        return uri
    }

    fun hasAuthorizedFolder(context: Context): Boolean = getSavedTreeUri(context) != null

    fun getActiveStorageDescription(context: Context): String {
        val savedUri = getSavedTreeUri(context)
        if (savedUri != null) {
            val savedLabel = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TREE_LABEL, null)
                ?: formatTreeLabel(savedUri)
            return savedLabel
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Documents / $DEFAULT_PUBLIC_SUBFOLDER"
        } else {
            "Choose a folder via Files picker"
        }
    }

    fun saveFileToVisibleStorage(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Result<SavedFileResult> {
        val treeUri = getSavedTreeUri(context)
        if (treeUri != null) {
            val safResult = writeToSafTree(context, treeUri, fileName, mimeType, writer)
            if (safResult.isSuccess) return safResult
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return writeToPublicDocuments(context, fileName, mimeType, writer)
        }

        return Result.failure(NeedsDocumentPickerException(fileName, mimeType))
    }

    fun writeToPickedDocumentUri(
        context: Context,
        targetUri: Uri,
        displayLocation: String,
        writer: (OutputStream) -> Unit
    ): Result<SavedFileResult> {
        return try {
            val stream = context.contentResolver.openOutputStream(targetUri)
                ?: return Result.failure(IllegalStateException("Unable to open selected file for writing"))
            stream.use(writer)
            Result.success(SavedFileResult(targetUri, displayLocation))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeToSafTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Result<SavedFileResult> {
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                fileName
            ) ?: return Result.failure(IllegalStateException("Could not create file in chosen folder"))

            val stream = context.contentResolver.openOutputStream(createdUri)
                ?: return Result.failure(IllegalStateException("Could not write to chosen folder"))
            stream.use(writer)

            val label = getActiveStorageDescription(context)
            Result.success(SavedFileResult(createdUri, "$label / $fileName"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeToPublicDocuments(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Result<SavedFileResult> {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$DEFAULT_PUBLIC_SUBFOLDER"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val itemUri = resolver.insert(collection, values)
            ?: return Result.failure(IllegalStateException("Unable to create file in Documents/$DEFAULT_PUBLIC_SUBFOLDER"))

        return try {
            val out = resolver.openOutputStream(itemUri)
                ?: return Result.failure(IllegalStateException("Unable to open output stream in Documents"))
            out.use(writer)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            }
            Result.success(SavedFileResult(itemUri, "Documents / $DEFAULT_PUBLIC_SUBFOLDER / $fileName"))
        } catch (e: Exception) {
            try {
                resolver.delete(itemUri, null, null)
            } catch (_: Exception) {
            }
            Result.failure(e)
        }
    }

    private fun formatTreeLabel(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val clean = docId.substringAfter(':', docId).trim('/')
            if (clean.isBlank()) "Internal Storage" else clean.replace("/", " / ")
        } catch (_: Exception) {
            treeUri.lastPathSegment ?: "Selected Files Folder"
        }
    }
}
