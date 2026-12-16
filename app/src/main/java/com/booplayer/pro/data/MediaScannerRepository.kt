package com.booplayer.pro.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import com.booplayer.pro.model.AudioTrack
import com.booplayer.pro.model.PlayLog
import com.booplayer.pro.model.TrackBookmark
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaScannerRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("boo_player_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    suspend fun scanAudioFiles(allowedFolders: Set<String> = emptySet()): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val duration = cursor.getLong(durCol)
                if (duration < 10_000L) continue

                val path = cursor.getString(dataCol) ?: ""
                val parentFile = File(path).parentFile
                val folderPath = parentFile?.absolutePath ?: "/storage/emulated/0/Music"
                val folderName = parentFile?.name ?: "Music"

                if (allowedFolders.isNotEmpty() && allowedFolders.none { folderPath.startsWith(it, ignoreCase = true) }) {
                    continue
                }

                val uri = ContentUris.withAppendedId(collection, id)
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: File(path).nameWithoutExtension
                val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                val album = cursor.getString(albumCol) ?: folderName
                val size = cursor.getLong(sizeCol)
                val dateAdded = cursor.getLong(dateCol)
                val mime = cursor.getString(mimeCol) ?: "audio/mpeg"

                val estimatedBitrate = if (duration > 0) ((size * 8) / duration).toInt().coerceIn(64, 1411) else 320

                tracks.add(
                    AudioTrack(
                        id = id,
                        uri = uri,
                        title = title,
                        artist = artist,
                        album = album,
                        folderPath = folderPath,
                        folderName = folderName,
                        durationMs = duration,
                        sizeBytes = size,
                        dateAddedSec = dateAdded,
                        mimeType = mime,
                        bitrateKbps = estimatedBitrate,
                        sampleRateHz = if (mime.contains("flac", true)) 48000 else 44100
                    )
                )
            }
        }
        tracks
    }

    fun readExactAudioSpecs(uri: Uri): Pair<Int, Int> {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000) ?: 320
            val sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 44100
            retriever.release()
            bitrate to sampleRate
        } catch (_: Exception) {
            320 to 44100
        }
    }

    fun saveSelectedTheme(themeId: String) {
        prefs.edit().putString("theme_id", themeId).apply()
    }

    fun getSelectedTheme(): String = prefs.getString("theme_id", "amber") ?: "amber"

    fun saveBookmark(bm: TrackBookmark) {
        val current = getBookmarks().toMutableList()
        current.add(bm)
        prefs.edit().putString("bookmarks_json", gson.toJson(current)).apply()
    }

    fun getBookmarks(): List<TrackBookmark> {
        val json = prefs.getString("bookmarks_json", null) ?: return emptyList()
        val type = object : TypeToken<List<TrackBookmark>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }

    fun recordPlay(trackId: Long, listenedMs: Long) {
        if (listenedMs < 3000L) return
        val logs = getPlayLogs().toMutableList()
        logs.add(PlayLog(trackId, System.currentTimeMillis(), listenedMs))
        prefs.edit().putString("play_logs_json", gson.toJson(logs)).apply()
    }

    fun getPlayLogs(): List<PlayLog> {
        val json = prefs.getString("play_logs_json", null) ?: return emptyList()
        val type = object : TypeToken<List<PlayLog>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }
}
