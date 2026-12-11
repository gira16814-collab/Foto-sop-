package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.PhotoItem
import com.example.data.remote.PhotoApiClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

sealed interface DownloadProgressState {
    data object Idle : DownloadProgressState
    data class Downloading(val progressPercent: Int) : DownloadProgressState
    data class Success(val localUri: String, val localPath: String) : DownloadProgressState
    data class Error(val message: String) : DownloadProgressState
}

class PhotoDownloadManager(private val context: Context) {

    fun downloadToGallery(photo: PhotoItem): Flow<DownloadProgressState> = flow {
        val candidates = listOf(photo.downloadUrl, photo.photoUrl, photo.thumbnailUrl)
            .map { it.trim() }
            .filter { it.startsWith("https://") }
            .distinct()

        if (candidates.isEmpty()) {
            emit(DownloadProgressState.Error("Invalid photo URL. Only HTTPS sources are allowed."))
            return@flow
        }

        emit(DownloadProgressState.Downloading(5))

        var response: okhttp3.Response? = null
        var lastErrorMsg = "Unable to reach image server"
        for (candidateUrl in candidates) {
            val attempt = runCatching {
                val req = Request.Builder().url(candidateUrl).build()
                PhotoApiClients.okHttpClient.newCall(req).execute()
            }.getOrNull()

            if (attempt == null) {
                lastErrorMsg = "Connection failed for host"
                continue
            }
            val ct = attempt.header("Content-Type").orEmpty()
            if (attempt.isSuccessful && attempt.body != null && !ct.startsWith("text/", ignoreCase = true)) {
                response = attempt
                break
            } else {
                lastErrorMsg = "Server returned HTTP ${attempt.code}"
                attempt.close()
            }
        }

        if (response == null) {
            emit(DownloadProgressState.Error(lastErrorMsg))
            return@flow
        }

        val body = response.body
        if (body == null) {
            response.close()
            emit(DownloadProgressState.Error("Empty image response"))
            return@flow
        }

        val contentType = response.header("Content-Type") ?: "image/jpeg"
        val extension = when {
            contentType.contains("png", ignoreCase = true) -> "png"
            contentType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val mimeType = when (extension) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        val safeTitle = photo.title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(40)
            .ifBlank { "PhotoSearch" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.$extension"
        val relativeFolder = "${Environment.DIRECTORY_PICTURES}/PhotoSearch"

        val totalBytes = body.contentLength()
        var downloadedBytes = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, relativeFolder)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (imageUri == null) {
                response.close()
                emit(DownloadProgressState.Error("Could not create MediaStore gallery entry"))
                return@flow
            }

            try {
                resolver.openOutputStream(imageUri)?.use { outputStream ->
                    body.byteStream().use { inputStream ->
                        val buffer = ByteArray(8192)
                        var read: Int
                        while (inputStream.read(buffer).also { read = it } != -1) {
                            outputStream.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0) {
                                val pct = ((downloadedBytes * 90) / totalBytes).toInt().coerceIn(5, 95)
                                emit(DownloadProgressState.Downloading(pct))
                            }
                        }
                    }
                } ?: throw IllegalStateException("Failed to open gallery output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(imageUri, doneValues, null, null)
                response.close()
                emit(DownloadProgressState.Downloading(100))
                emit(DownloadProgressState.Success(imageUri.toString(), "$relativeFolder/$fileName"))
            } catch (e: Exception) {
                resolver.delete(imageUri, null, null)
                response.close()
                emit(DownloadProgressState.Error(e.localizedMessage ?: "Download failed"))
            }
        } else {
            @Suppress("DEPRECATION")
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val targetDir = File(picturesDir, "PhotoSearch")
            if (!targetDir.exists()) targetDir.mkdirs()
            val outFile = File(targetDir, fileName)

            try {
                FileOutputStream(outFile).use { outputStream ->
                    body.byteStream().use { inputStream ->
                        val buffer = ByteArray(8192)
                        var read: Int
                        while (inputStream.read(buffer).also { read = it } != -1) {
                            outputStream.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0) {
                                val pct = ((downloadedBytes * 90) / totalBytes).toInt().coerceIn(5, 95)
                                emit(DownloadProgressState.Downloading(pct))
                            }
                        }
                    }
                }
                response.close()
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(outFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )
                val fileUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                emit(DownloadProgressState.Downloading(100))
                emit(DownloadProgressState.Success(fileUri.toString(), "$relativeFolder/$fileName"))
            } catch (e: Exception) {
                if (outFile.exists()) outFile.delete()
                response.close()
                emit(DownloadProgressState.Error(e.localizedMessage ?: "Download failed"))
            }
        }
    }.flowOn(Dispatchers.IO)

    fun isLocalUriAvailable(localUri: String?): Boolean {
        if (localUri.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(localUri)
            context.contentResolver.openInputStream(uri)?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sharePhoto(photo: PhotoItem) {
        withContext(Dispatchers.IO) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                val localAvailable = isLocalUriAvailable(photo.localUri)
                if (localAvailable && photo.localUri != null) {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(photo.localUri))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    // Attempt caching photo/thumbnail to share_images for rich image share
                    val cachedUri = downloadTempShareImage(photo.photoUrl, photo.thumbnailUrl)
                    if (cachedUri != null) {
                        type = "image/*"
                        putExtra(Intent.EXTRA_STREAM, cachedUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        type = "text/plain"
                    }
                }
                putExtra(
                    Intent.EXTRA_TEXT,
                    "${photo.title}\nSource: ${photo.sourceName}\n${photo.photoUrl}"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Photo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }

    private fun downloadTempShareImage(primaryUrl: String, fallbackUrl: String): Uri? {
        val candidates = listOf(primaryUrl, fallbackUrl).filter { it.startsWith("https://") }.distinct()
        val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        for (url in candidates) {
            val outFile = File(shareDir, "share_${System.currentTimeMillis()}.jpg")
            val ok = runCatching {
                val request = Request.Builder().url(url).build()
                PhotoApiClients.okHttpClient.newCall(request).execute().use { resp ->
                    val ct = resp.header("Content-Type").orEmpty()
                    if (!resp.isSuccessful || ct.startsWith("text/", ignoreCase = true)) return@use false
                    val bytes = resp.body?.bytes() ?: return@use false
                    outFile.writeBytes(bytes)
                    true
                }
            }.getOrDefault(false)
            if (ok) {
                return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            }
        }
        return null
    }
}
