package com.example.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume

/**
 * MediaScanner service backed by Android MediaStore and MediaMetadataRetriever
 * to index, fetch all device audio files, and extract embedded/album cover art.
 */
object MediaScannerService {

    private val ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart")
    private val NO_ART_SENTINEL = ByteArray(0)

    // Cache up to ~12 MB of compressed cover art bytes keyed by audio content URI
    private val coverArtCache = object : LruCache<String, ByteArray>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    /**
     * Triggers MediaScannerConnection on standard Music and Download directories
     * so newly added audio files are indexed into MediaStore before querying.
     */
    suspend fun indexPublicAudioDirectories(context: Context) = withContext(Dispatchers.IO) {
        val candidateFiles = mutableListOf<String>()
        val dirs = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        )
        for (dir in dirs) {
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && isAudioFileName(file.name)) {
                        candidateFiles.add(file.absolutePath)
                    }
                }
            }
        }
        if (candidateFiles.isEmpty()) return@withContext

        suspendCancellableCoroutine { cont ->
            var remaining = candidateFiles.size
            MediaScannerConnection.scanFile(
                context.applicationContext,
                candidateFiles.toTypedArray(),
                null,
            ) { _, _ ->
                remaining -= 1
                if (remaining <= 0 && cont.isActive) {
                    cont.resume(Unit)
                }
            }
        }
    }

    /**
     * Queries MediaStore across available external audio volumes to fetch all audio files.
     */
    suspend fun scanAllAudioFiles(context: Context): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = LinkedHashMap<String, AudioTrack>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        // Include all audio files >= 1 second (not limited to IS_MUSIC so downloads/recordings appear too)
        val selection = "${MediaStore.Audio.Media.DURATION} >= 1000 OR ${MediaStore.Audio.Media.DURATION} IS NULL"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media.TITLE} ASC"

        val volumeUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                MediaStore.getExternalVolumeNames(context).map { volume ->
                    MediaStore.Audio.Media.getContentUri(volume)
                }
            }.getOrElse { listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) }
        } else {
            listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        }

        for (collectionUri in volumeUris) {
            try {
                context.contentResolver.query(
                    collectionUri,
                    projection,
                    selection,
                    null,
                    sortOrder,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val mimeTypeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                    } else {
                        -1
                    }

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val displayName = cursor.getString(displayNameCol).orEmpty()
                        val rawTitle = cursor.getString(titleCol).orEmpty()
                        val title = rawTitle.ifBlank {
                            displayName.substringBeforeLast('.').ifBlank { "Unknown Audio" }
                        }
                        val rawArtist = cursor.getString(artistCol).orEmpty()
                        val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") {
                            "Unknown Artist"
                        } else {
                            rawArtist
                        }
                        val rawAlbum = cursor.getString(albumCol).orEmpty()
                        val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") {
                            "Unknown Album"
                        } else {
                            rawAlbum
                        }
                        val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                        val albumId = cursor.getLong(albumIdCol)
                        val mimeType = cursor.getString(mimeTypeCol).orEmpty()
                        val folderName = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""

                        val contentUri = ContentUris.withAppendedId(collectionUri, id).toString()
                        val artUri = if (albumId > 0L) {
                            ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString()
                        } else {
                            null
                        }

                        tracks[contentUri] = AudioTrack(
                            id = contentUri,
                            contentUri = contentUri,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            albumArtUri = artUri,
                            mimeType = formatAudioLabel(mimeType, displayName),
                            folderName = folderName,
                            isPickedFile = false,
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Audio permission not granted yet
            } catch (_: Exception) {
                // Skip inaccessible secondary volume
            }
        }

        tracks.values.toList()
    }

    /**
     * Extracts metadata from a SAF-picked audio URI.
     */
    suspend fun extractMetadataFromUri(context: Context, uri: Uri): AudioTrack =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            var title = ""
            var artist = ""
            var album = ""
            var durationMs = 0L
            var mimeType = ""

            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                durationMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: 0L
            } catch (_: Exception) {
                // Fallback below
            } finally {
                runCatching { retriever.release() }
            }

            val displayName = queryDisplayName(context, uri).orEmpty()
            if (title.isBlank()) {
                title = displayName.substringBeforeLast('.').ifBlank { "Picked Audio Track" }
            }
            if (artist.isBlank()) artist = "Unknown Artist"
            if (album.isBlank()) album = "Local Audio File"

            AudioTrack(
                id = uri.toString(),
                contentUri = uri.toString(),
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                albumArtUri = null,
                mimeType = formatAudioLabel(mimeType, displayName),
                folderName = "Picked File",
                isPickedFile = true,
            )
        }

    /**
     * Loads embedded or MediaStore cover art bytes for any audio URI with in-memory LRU caching.
     */
    suspend fun loadCoverArtBytes(
        context: Context,
        contentUri: String,
        albumArtUri: String? = null,
    ): ByteArray? = withContext(Dispatchers.IO) {
        val cached = coverArtCache.get(contentUri)
        if (cached != null) {
            return@withContext if (cached === NO_ART_SENTINEL) null else cached
        }

        val parsedUri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return@withContext null

        // 1. Android 10+ MediaStore thumbnail loader (reads embedded cover art & album art natively)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumbBytes = runCatching {
                val bitmap = context.contentResolver.loadThumbnail(parsedUri, Size(256, 256), null)
                val stream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                bitmap.recycle()
                stream.toByteArray()
            }.getOrNull()

            if (thumbBytes != null && thumbBytes.isNotEmpty()) {
                coverArtCache.put(contentUri, thumbBytes)
                return@withContext thumbBytes
            }
        }

        // 2. Direct embedded picture extraction via MediaMetadataRetriever (works for SAF & older APIs)
        val embeddedBytes = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, parsedUri)
                retriever.embeddedPicture
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()

        if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
            coverArtCache.put(contentUri, embeddedBytes)
            return@withContext embeddedBytes
        }

        // 3. Fallback to legacy album art content URI
        if (!albumArtUri.isNullOrBlank()) {
            val legacyBytes = runCatching {
                context.contentResolver.openInputStream(Uri.parse(albumArtUri))?.use { it.readBytes() }
            }.getOrNull()
            if (legacyBytes != null && legacyBytes.isNotEmpty()) {
                coverArtCache.put(contentUri, legacyBytes)
                return@withContext legacyBytes
            }
        }

        coverArtCache.put(contentUri, NO_ART_SENTINEL)
        null
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun formatAudioLabel(mimeType: String, fileName: String): String {
        val lowerMime = mimeType.lowercase()
        return when {
            lowerMime.contains("mpeg") || lowerMime.contains("mp3") -> "MP3"
            lowerMime.contains("flac") -> "FLAC"
            lowerMime.contains("mp4") || lowerMime.contains("aac") || lowerMime.contains("m4a") -> "M4A"
            lowerMime.contains("wav") -> "WAV"
            lowerMime.contains("ogg") || lowerMime.contains("vorbis") -> "OGG"
            lowerMime.contains("opus") -> "OPUS"
            fileName.contains('.') -> fileName.substringAfterLast('.').uppercase().take(5)
            else -> "AUDIO"
        }
    }

    private fun isAudioFileName(name: String): Boolean {
        val ext = File(name).extension.lowercase()
        return ext in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "amr")
    }
}
