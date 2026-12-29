package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.data.local.VoiceOverRecord
import com.example.data.model.AudioPlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class AudioPlayerManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    fun togglePlay(record: VoiceOverRecord) {
        val current = _playbackState.value
        if (current.activeRecordId == record.id && mediaPlayer != null) {
            if (current.isPlaying) pause() else resume()
            return
        }
        playRecord(record)
    }

    fun playRecord(record: VoiceOverRecord): Boolean {
        return playFile(
            file = File(record.audioFilePath),
            recordId = record.id,
            title = record.title,
            voiceLabel = record.voiceLabel,
            fallbackDurationMs = record.durationMs,
        )
    }

    fun playPreviewFile(
        file: File,
        title: String,
        voiceLabel: String,
        previewKeyId: Long = PREVIEW_RECORD_ID,
    ): Boolean {
        val current = _playbackState.value
        if (current.activeRecordId == previewKeyId && current.activeTitle == title && mediaPlayer != null) {
            if (current.isPlaying) pause() else resume()
            return true
        }
        return playFile(
            file = file,
            recordId = previewKeyId,
            title = title,
            voiceLabel = voiceLabel,
            fallbackDurationMs = 0L,
        )
    }

    private fun playFile(
        file: File,
        recordId: Long,
        title: String,
        voiceLabel: String,
        fallbackDurationMs: Long,
    ): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        stop()
        return try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    tickerJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        positionMs = 0L,
                    )
                    runCatching { seekTo(0) }
                }
                start()
            }
            mediaPlayer = player
            _playbackState.value = AudioPlaybackState(
                activeRecordId = recordId,
                activeTitle = title,
                activeVoiceLabel = voiceLabel,
                isPlaying = true,
                positionMs = 0L,
                durationMs = player.duration.toLong().coerceAtLeast(fallbackDurationMs),
            )
            startTicker()
            true
        } catch (_: Exception) {
            stop()
            false
        }
    }

    fun pause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) runCatching { player.pause() }
        tickerJob?.cancel()
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
    }

    fun resume() {
        val player = mediaPlayer ?: return
        runCatching { player.start() }
        _playbackState.value = _playbackState.value.copy(isPlaying = true)
        startTicker()
    }

    fun seekTo(fraction: Float) {
        val player = mediaPlayer ?: return
        val duration = player.duration
        if (duration <= 0) return
        val target = (fraction.coerceIn(0f, 1f) * duration).toInt()
        runCatching { player.seekTo(target) }
        _playbackState.value = _playbackState.value.copy(positionMs = target.toLong())
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _playbackState.value = AudioPlaybackState()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && runCatching { player.isPlaying }.getOrDefault(false)) {
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = runCatching { player.currentPosition.toLong() }.getOrDefault(0L),
                    )
                }
                delay(120L)
            }
        }
    }

    fun release() {
        stop()
    }

    companion object {
        const val PREVIEW_RECORD_ID = -101L
        const val REFERENCE_RECORD_ID = -102L
    }
}
