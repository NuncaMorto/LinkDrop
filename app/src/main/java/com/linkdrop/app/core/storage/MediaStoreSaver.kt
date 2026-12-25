package com.linkdrop.app.core.storage

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class SavedMediaResult(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

@Singleton
class MediaStoreSaver @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun saveToGallery(
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val isVideo = mimeType.startsWith("video/")
        val relativeDir = if (isVideo) {
            "${Environment.DIRECTORY_MOVIES}/LinkDrop"
        } else {
            "${Environment.DIRECTORY_PICTURES}/LinkDrop"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values)
                ?: throw IOException("Não foi possível criar registro no MediaStore para $displayName")

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IOException("Falha ao abrir OutputStream no MediaStore")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                val updated = resolver.update(itemUri, doneValues, null, null)
                if (updated <= 0) {
                    throw IOException("Falha ao finalizar registro no MediaStore para $displayName")
                }
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }

            SavedMediaResult(
                uri = itemUri,
                fileName = displayName,
                mimeType = mimeType,
                sizeBytes = sourceFile.length()
            )
        } else {
            @Suppress("DEPRECATION")
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            )
            val targetDir = File(baseDir, "LinkDrop").apply { if (!exists()) mkdirs() }
            val destFile = File(targetDir, displayName)
            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
            SavedMediaResult(
                uri = Uri.fromFile(destFile),
                fileName = displayName,
                mimeType = mimeType,
                sizeBytes = destFile.length()
            )
        }
    }

    suspend fun deleteFromGallery(uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                uri.path?.let { File(it).delete() } ?: false
            }
        }.getOrDefault(false)
    }
}
