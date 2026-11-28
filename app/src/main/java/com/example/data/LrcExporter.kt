package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SavedLrcFile(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val content: String,
)

object LrcExporter {

    private const val INTERNAL_LRC_DIR = "lrc_exports"

    fun sanitizeFileName(rawTitle: String, artist: String? = null): String {
        val base = if (!artist.isNullOrBlank() && artist != "Unknown Artist") {
            "$artist - $rawTitle"
        } else {
            rawTitle
        }
        val cleaned = base
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .take(80)
            .ifBlank { "synced_lyrics" }
        return if (cleaned.endsWith(".lrc", ignoreCase = true)) cleaned else "$cleaned.lrc"
    }

    fun getInternalLrcDirectory(context: Context): File {
        return File(context.filesDir, INTERNAL_LRC_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Saves a properly formatted UTF-8 .lrc file into the app's private internal storage.
     */
    suspend fun saveToInternalStorage(
        context: Context,
        fileName: String,
        lrcContent: String,
    ): Result<SavedLrcFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(lrcContent.isNotBlank()) { "Cannot save an empty .lrc file" }
            val safeName = ensureLrcExtension(File(fileName).name)
            val dir = getInternalLrcDirectory(context)
            val target = File(dir, safeName)
            target.writeText(lrcContent, Charsets.UTF_8)
            SavedLrcFile(
                fileName = target.name,
                absolutePath = target.absolutePath,
                sizeBytes = target.length(),
                lastModifiedMs = target.lastModified(),
                content = lrcContent,
            )
        }
    }

    /**
     * Lists all .lrc files currently stored in the device's internal app storage.
     */
    suspend fun listInternalLrcFiles(context: Context): List<SavedLrcFile> =
        withContext(Dispatchers.IO) {
            val dir = getInternalLrcDirectory(context)
            val files = dir.listFiles { file ->
                file.isFile && file.name.endsWith(".lrc", ignoreCase = true)
            } ?: return@withContext emptyList()

            files
                .sortedByDescending { it.lastModified() }
                .mapNotNull { file ->
                    runCatching {
                        SavedLrcFile(
                            fileName = file.name,
                            absolutePath = file.absolutePath,
                            sizeBytes = file.length(),
                            lastModifiedMs = file.lastModified(),
                            content = file.readText(Charsets.UTF_8),
                        )
                    }.getOrNull()
                }
        }

    /**
     * Deletes an .lrc file from internal app storage by file name.
     */
    suspend fun deleteInternalLrcFile(context: Context, fileName: String): Boolean =
        withContext(Dispatchers.IO) {
            val safeName = File(fileName).name
            val target = File(getInternalLrcDirectory(context), safeName)
            target.exists() && target.delete()
        }

    suspend fun saveToDownloads(
        context: Context,
        fileName: String,
        lrcContent: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = ensureLrcExtension(File(fileName).name)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/LyricSync",
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }

                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create .lrc file in Downloads")

                try {
                    resolver.openOutputStream(uri)?.use { stream ->
                        stream.write(lrcContent.toByteArray(Charsets.UTF_8))
                    } ?: error("Failed to open output stream")

                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/LyricSync/$safeName"
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                    "LyricSync",
                ).apply { mkdirs() }
                val target = File(dir, safeName)
                target.writeText(lrcContent, Charsets.UTF_8)
                target.absolutePath
            }
        }
    }

    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        lrcContent: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                stream.write(lrcContent.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open selected file for writing")
            Unit
        }
    }

    private fun ensureLrcExtension(name: String): String {
        val cleaned = name.ifBlank { "synced_lyrics.lrc" }
        return if (cleaned.endsWith(".lrc", ignoreCase = true)) cleaned else "$cleaned.lrc"
    }
}
