package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class WavMetadata(
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaksCsv: String,
)

data class ImportedAudioResult(
    val file: File,
    val displayName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
)

object WavUtils {
    private const val DEFAULT_BAR_COUNT = 42

    fun voiceoversDir(context: Context): File {
        val dir = File(context.filesDir, "voiceovers")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
        return if (cleaned.isBlank()) "suaraku_audio" else cleaned
    }

    suspend fun importAudioFromUri(
        context: Context,
        uri: Uri,
    ): Result<ImportedAudioResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "Suara Impor"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val rawName = cursor.getString(idx)
                        if (!rawName.isNullOrBlank()) {
                            displayName = rawName
                        }
                    }
                }
            }

            val extFromName = displayName.substringAfterLast(".", "").lowercase(Locale.ROOT)
                .takeIf { it in listOf("wav", "mp3", "m4a", "ogg", "aac", "flac", "opus", "webm") }
            val mimeType = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
            val ext = extFromName ?: when {
                mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
                mimeType.contains("mp4") || mimeType.contains("m4a") || mimeType.contains("aac") -> "m4a"
                mimeType.contains("ogg") || mimeType.contains("opus") -> "ogg"
                else -> "wav"
            }

            val cleanTitle = displayName.substringBeforeLast(".").ifBlank { "Suara Impor" }
            val targetFile = File(
                voiceoversDir(context),
                "ref_import_${sanitizeFileName(cleanTitle)}_${System.currentTimeMillis()}.$ext",
            )

            resolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Tidak bisa membaca file audio yang dipilih.")

            if (!targetFile.exists() || targetFile.length() <= 100L) {
                targetFile.delete()
                error("File audio kosong atau rusak.")
            }

            val duration = readDurationMs(targetFile)
            ImportedAudioResult(
                file = targetFile,
                displayName = cleanTitle,
                durationMs = duration,
                fileSizeBytes = targetFile.length(),
            )
        }
    }

    suspend fun analyzeAudioFile(file: File): WavMetadata = withContext(Dispatchers.IO) {
        val sizeBytes = if (file.exists()) file.length() else 0L
        if (sizeBytes <= 44L) {
            return@withContext WavMetadata(
                durationMs = 0L,
                fileSizeBytes = sizeBytes,
                waveformPeaksCsv = "",
            )
        }

        val durationMs = readDurationMs(file)
        val peaks = extractWavPeaks(file, DEFAULT_BAR_COUNT)
        WavMetadata(
            durationMs = durationMs,
            fileSizeBytes = sizeBytes,
            waveformPeaksCsv = peaks.joinToString(",") { String.format(Locale.US, "%.2f", it) },
        )
    }

    fun readDurationMs(file: File): Long {
        val headerDuration = readWavHeaderDurationMs(file)
        if (headerDuration > 0L) return headerDuration

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readWavHeaderDurationMs(file: File): Long {
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(44)
                if (input.read(header) < 44) return 0L
                val riff = String(header, 0, 4, Charsets.US_ASCII)
                val wave = String(header, 8, 4, Charsets.US_ASCII)
                if (riff != "RIFF" || wave != "WAVE") return 0L
                val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val byteRate = buffer.getInt(28)
                val dataSize = file.length() - 44L
                if (byteRate <= 0 || dataSize <= 0L) return 0L
                (dataSize * 1000L) / byteRate.toLong()
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun extractWavPeaks(file: File, barCount: Int): List<Float> {
        return try {
            FileInputStream(file).use { input ->
                val totalLength = file.length()
                val headerOffset = findDataChunkOffset(file).coerceAtLeast(44L)
                val dataBytes = (totalLength - headerOffset).coerceAtLeast(0L)
                if (dataBytes < barCount * 4L) {
                    return List(barCount) { 0.25f }
                }

                input.skip(headerOffset)
                val bytesPerBar = dataBytes / barCount
                val rawPeaks = FloatArray(barCount)
                val sampleWindow = minOf(bytesPerBar, 4096L).toInt().let { if (it % 2 == 1) it - 1 else it }
                val windowBuffer = ByteArray(sampleWindow.coerceAtLeast(2))

                for (i in 0 until barCount) {
                    val readCount = input.read(windowBuffer)
                    if (readCount <= 1) break
                    var localPeak = 0
                    var pos = 0
                    while (pos + 1 < readCount) {
                        val low = windowBuffer[pos].toInt() and 0xFF
                        val high = windowBuffer[pos + 1].toInt()
                        val sample = (high shl 8) or low
                        val magnitude = abs(sample)
                        if (magnitude > localPeak) {
                            localPeak = magnitude
                        }
                        pos += 4
                    }
                    rawPeaks[i] = localPeak.toFloat()
                    val remainingToSkip = bytesPerBar - readCount
                    if (remainingToSkip > 0L) {
                        input.skip(remainingToSkip)
                    }
                }

                val maxPeak = max(rawPeaks.maxOrNull() ?: 1f, 1f)
                rawPeaks.map { value ->
                    val normalized = value / maxPeak
                    kotlin.math.sqrt(normalized.toDouble()).toFloat().coerceIn(0.10f, 1.0f)
                }
            }
        } catch (_: Exception) {
            List(barCount) { 0.30f }
        }
    }

    private fun findDataChunkOffset(file: File): Long {
        return try {
            FileInputStream(file).use { input ->
                val buf = ByteArray(256)
                val read = input.read(buf)
                if (read < 44) return 44L
                for (i in 12 until read - 8) {
                    if (buf[i] == 'd'.code.toByte() &&
                        buf[i + 1] == 'a'.code.toByte() &&
                        buf[i + 2] == 't'.code.toByte() &&
                        buf[i + 3] == 'a'.code.toByte()
                    ) {
                        return (i + 8).toLong()
                    }
                }
                44L
            }
        } catch (_: Exception) {
            44L
        }
    }

    suspend fun exportToMusicFolder(
        context: Context,
        sourceFile: File,
        displayTitle: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                error("File audio tidak ditemukan.")
            }
            val safeName = "${sanitizeFileName(displayTitle)}_${System.currentTimeMillis() % 10000}.wav"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/SuaraKu")
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Tidak bisa membuat file di folder Musik.")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Gagal membuka aliran data audio.")
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Music/SuaraKu/$safeName"
            } else {
                val musicDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                    "SuaraKu",
                )
                if (!musicDir.exists()) musicDir.mkdirs()
                val target = File(musicDir, safeName)
                sourceFile.copyTo(target, overwrite = true)
                target.absolutePath
            }
        }
    }

    fun buildShareIntent(context: Context, audioFile: File, title: String): Intent? {
        if (!audioFile.exists()) return null
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, audioFile)
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        return if (kb >= 1024.0) {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }
}
