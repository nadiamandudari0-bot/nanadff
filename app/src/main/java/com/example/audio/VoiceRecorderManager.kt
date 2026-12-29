package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

data class RecordedWavResult(
    val file: File,
    val durationMs: Long,
    val fileSizeBytes: Long,
)

class VoiceRecorderManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var currentOutputFile: File? = null
    @Volatile
    private var shouldRecord = false

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _liveAmplitude = MutableStateFlow(0f)
    val liveAmplitude: StateFlow<Float> = _liveAmplitude.asStateFlow()

    private val _liveBars = MutableStateFlow<List<Float>>(emptyList())
    val liveBars: StateFlow<List<Float>> = _liveBars.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(outputFile: File): Result<Unit> {
        if (_isRecording.value) {
            return Result.failure(IllegalStateException("Rekaman sedang berjalan."))
        }
        return runCatching {
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer == AudioRecord.ERROR || minBuffer == AudioRecord.ERROR_BAD_VALUE) {
                error("Mikrofon tidak mendukung format rekaman ini.")
            }
            val bufferSize = maxOf(minBuffer * 2, 4096)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                error("Gagal menginisialisasi mikrofon perangkat.")
            }

            outputFile.parentFile?.mkdirs()
            currentOutputFile = outputFile
            audioRecord = recorder
            shouldRecord = true
            _isRecording.value = true
            _elapsedMs.value = 0L
            _liveAmplitude.value = 0f
            _liveBars.value = emptyList()

            recorder.startRecording()
            recordingJob = scope.launch {
                val readBuffer = ShortArray(bufferSize / 2)
                val byteBuffer = ByteArray(readBuffer.size * 2)
                val rollingBars = ArrayDeque<Float>(MAX_LIVE_BARS)
                var totalDataBytes = 0L
                val startedAt = System.currentTimeMillis()
                var lastUiEmit = 0L

                FileOutputStream(outputFile).use { out ->
                    // Placeholder 44-byte RIFF/WAVE header (updated on stop)
                    out.write(ByteArray(44))

                    while (shouldRecord && isActive) {
                        val readSamples = recorder.read(readBuffer, 0, readBuffer.size)
                        if (readSamples > 0) {
                            var sumSquares = 0.0
                            var peak = 0
                            var bIdx = 0
                            for (i in 0 until readSamples) {
                                val sample = readBuffer[i]
                                val sInt = sample.toInt()
                                byteBuffer[bIdx++] = (sInt and 0xFF).toByte()
                                byteBuffer[bIdx++] = ((sInt shr 8) and 0xFF).toByte()
                                val mag = abs(sInt)
                                if (mag > peak) peak = mag
                                sumSquares += sInt.toDouble() * sInt.toDouble()
                            }
                            out.write(byteBuffer, 0, bIdx)
                            totalDataBytes += bIdx.toLong()

                            val now = System.currentTimeMillis()
                            if (now - lastUiEmit >= 65L) {
                                lastUiEmit = now
                                val rms = sqrt(sumSquares / readSamples.coerceAtLeast(1)).toFloat()
                                val normalized = ((rms / 9000f) * 0.85f + (peak / 32767f) * 0.35f)
                                    .coerceIn(0.06f, 1.0f)
                                if (rollingBars.size >= MAX_LIVE_BARS) {
                                    rollingBars.removeFirst()
                                }
                                rollingBars.addLast(normalized)
                                _liveAmplitude.value = normalized
                                _liveBars.value = rollingBars.toList()
                                _elapsedMs.value = (now - startedAt).coerceAtLeast(0L)
                            }
                        }
                    }
                    out.flush()
                }

                writeWavHeader(outputFile, totalDataBytes, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE)
            }
        }
    }

    suspend fun stopRecording(): Result<RecordedWavResult> = withContext(Dispatchers.IO) {
        if (!_isRecording.value) {
            return@withContext Result.failure(IllegalStateException("Tidak ada rekaman aktif."))
        }
        shouldRecord = false
        val job = recordingJob
        val recorder = audioRecord
        val file = currentOutputFile

        runCatching { recorder?.stop() }
        job?.join()
        runCatching { recorder?.release() }

        audioRecord = null
        recordingJob = null
        _isRecording.value = false
        _liveAmplitude.value = 0f

        if (file == null || !file.exists() || file.length() <= 44L) {
            return@withContext Result.failure(IllegalStateException("Rekaman kosong atau gagal disimpan."))
        }
        val durationMs = ((file.length() - 44L) * 1000L) / (SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8)).toLong()
        Result.success(
            RecordedWavResult(
                file = file,
                durationMs = durationMs.coerceAtLeast(300L),
                fileSizeBytes = file.length(),
            ),
        )
    }

    fun cancelRecording() {
        shouldRecord = false
        runCatching { audioRecord?.stop() }
        recordingJob?.cancel()
        runCatching { audioRecord?.release() }
        audioRecord = null
        recordingJob = null
        runCatching { currentOutputFile?.delete() }
        currentOutputFile = null
        _isRecording.value = false
        _liveAmplitude.value = 0f
        _liveBars.value = emptyList()
        _elapsedMs.value = 0L
    }

    fun release() {
        cancelRecording()
    }

    companion object {
        const val SAMPLE_RATE = 24000
        const val CHANNELS = 1
        const val BITS_PER_SAMPLE = 16
        private const val MAX_LIVE_BARS = 32

        fun writeWavHeader(
            file: File,
            pcmDataSize: Long,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int,
        ) {
            val byteRate = sampleRate * channels * (bitsPerSample / 8)
            val blockAlign = channels * (bitsPerSample / 8)
            val totalDataLen = pcmDataSize + 36L

            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen.toInt())
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1) // AudioFormat = PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmDataSize.toInt())
            }.array()

            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(header)
            }
        }
    }
}
