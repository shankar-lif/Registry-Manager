package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StoredFileResult(
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val localFilePath: String,
    val cloudStoragePath: String
)

/**
 * Modular private document storage manager.
 * Persists full-resolution PDFs and images inside app-private internal storage
 * (`filesDir/registry_docs/`) and assigns a canonical Firebase Cloud Storage path
 * (`users/{uid}/applications/{appId}/documents/{fileName}`) so enabling Firebase Storage
 * in Firebase Console plugs directly into this layer without changing UI or ViewModels.
 */
class DocumentStorageManager(private val context: Context) {
    private val appContext = context.applicationContext

    private fun docsRootDir(): File = File(appContext.filesDir, "registry_docs").apply {
        if (!exists()) mkdirs()
    }

    private fun cameraTempDir(): File = File(appContext.cacheDir, "camera_temp").apply {
        if (!exists()) mkdirs()
    }

    fun createCameraCaptureTarget(): Pair<File, Uri> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(cameraTempDir(), "PROP_${stamp}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun getFileProviderUri(file: File): Uri = FileProvider.getUriForFile(
        appContext,
        "${appContext.packageName}.fileprovider",
        file
    )

    suspend fun importFromUri(
        uid: String,
        applicationId: String,
        sourceUri: Uri,
        fallbackPrefix: String = "DOC"
    ): Result<StoredFileResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val detectedMime = normalizeMimeType(resolver.getType(sourceUri), sourceUri.toString())
            val originalName = queryDisplayName(sourceUri) ?: generateFileName(fallbackPrefix, detectedMime)
            val safeName = sanitizeFileName(originalName, detectedMime)

            val appDir = File(docsRootDir(), applicationId).apply { if (!exists()) mkdirs() }
            val uniqueName = "${System.currentTimeMillis()}_$safeName"
            val destFile = File(appDir, uniqueName)

            resolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file"))

            val sizeBytes = destFile.length()
            val cloudPath = "users/$uid/applications/$applicationId/documents/$uniqueName"
            Result.success(
                StoredFileResult(
                    fileName = safeName,
                    mimeType = detectedMime,
                    fileSizeBytes = sizeBytes,
                    localFilePath = destFile.absolutePath,
                    cloudStoragePath = cloudPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importCameraFile(
        uid: String,
        applicationId: String,
        tempFile: File
    ): Result<StoredFileResult> = withContext(Dispatchers.IO) {
        try {
            if (!tempFile.exists() || tempFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Captured photo file is empty"))
            }
            val appDir = File(docsRootDir(), applicationId).apply { if (!exists()) mkdirs() }
            val uniqueName = "${System.currentTimeMillis()}_${tempFile.name}"
            val destFile = File(appDir, uniqueName)
            tempFile.copyTo(destFile, overwrite = true)
            tempFile.delete()

            val cloudPath = "users/$uid/applications/$applicationId/documents/$uniqueName"
            Result.success(
                StoredFileResult(
                    fileName = tempFile.name,
                    mimeType = "image/jpeg",
                    fileSizeBytes = destFile.length(),
                    localFilePath = destFile.absolutePath,
                    cloudStoragePath = cloudPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteLocalFile(path: String) {
        if (path.isBlank()) return
        try {
            val file = File(path)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeMimeType(rawMime: String?, uriText: String): String {
        val lower = rawMime?.lowercase(Locale.US) ?: ""
        return when {
            lower == "application/pdf" || uriText.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            lower == "image/png" || uriText.endsWith(".png", ignoreCase = true) -> "image/png"
            lower == "image/jpg" -> "image/jpg"
            else -> "image/jpeg"
        }
    }

    private fun generateFileName(prefix: String, mime: String): String {
        val ext = when (mime) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            else -> "jpg"
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${prefix}_$stamp.$ext"
    }

    private fun sanitizeFileName(name: String, mime: String): String {
        val clean = name.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().take(120)
        val ext = when (mime) {
            "application/pdf" -> ".pdf"
            "image/png" -> ".png"
            else -> ".jpg"
        }
        return if (clean.contains(".")) clean else "$clean$ext"
    }
}
