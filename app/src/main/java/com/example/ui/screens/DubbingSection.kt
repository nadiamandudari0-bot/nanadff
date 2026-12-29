package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.AudioPlayerManager
import com.example.audio.WavUtils
import com.example.data.model.AudioPlaybackState
import com.example.data.model.CharacterEffect
import com.example.data.model.RecordingState
import com.example.ui.components.StaticAudioWaveform

@Composable
fun DubbingSection(
    scriptText: String,
    teleprompterLarge: Boolean,
    recordingState: RecordingState,
    selectedEffect: CharacterEffect,
    playbackState: AudioPlaybackState,
    onToggleTeleprompterSize: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectEffect: (CharacterEffect) -> Unit,
    onTogglePreviewTake: () -> Unit,
    onSaveDubbing: () -> Unit,
    onSaveAsReference: () -> Unit,
    onDiscardRecording: () -> Unit,
    onPermissionDenied: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onStartRecording() else onPermissionDenied()
    }

    val triggerRecord: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onStartRecording()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isPreviewPlaying = playbackState.activeRecordId == AudioPlayerManager.PREVIEW_RECORD_ID &&
        playbackState.isPlaying
    val hasRecordedTake = !recordingState.lastProcessedFilePath.isNullOrBlank()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Teleprompter preview card while recording or preparing to read
        AnimatedVisibility(visible = scriptText.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (recordingState.isRecording) 1.5.dp else 1.dp,
                    color = if (recordingState.isRecording) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (recordingState.isRecording) "TELEPROMPTER • BACA NASKAH" else "TELEPROMPTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (recordingState.isRecording) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        TextButton(
                            onClick = onToggleTeleprompterSize,
                            modifier = Modifier.testTag("toggle_teleprompter_size_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (teleprompterLarge) "Normal" else "Besar")
                        }
                    }
                    Text(
                        text = scriptText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = if (teleprompterLarge) 21.sp else 16.sp,
                            lineHeight = if (teleprompterLarge) 30.sp else 24.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Real Microphone Recorder Deck
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (recordingState.isRecording) 1.5.dp else 1.dp,
                color = if (recordingState.isRecording) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (recordingState.isRecording) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                ),
                        )
                        Text(
                            text = if (recordingState.isRecording) {
                                "MEREKAM • ON AIR"
                            } else {
                                "SIAP DUBBING • 100% NATURAL"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (recordingState.isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        )
                    }
                    Text(
                        text = WavUtils.formatDuration(
                            if (recordingState.isRecording) {
                                recordingState.elapsedMs
                            } else {
                                recordingState.lastProcessedDurationMs
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Live mic waveform when recording OR real processed waveform preview
                if (recordingState.isRecording) {
                    LiveMicBars(
                        bars = recordingState.liveBars,
                        activeColor = MaterialTheme.colorScheme.error,
                        idleColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    )
                } else if (hasRecordedTake) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (recordingState.isProcessingEffect) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Menerapkan efek ${selectedEffect.label}…",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        } else {
                            StaticAudioWaveform(
                                peaks = recordingState.lastProcessedPeaks,
                                progress = if (playbackState.activeRecordId == AudioPlayerManager.PREVIEW_RECORD_ID) {
                                    playbackState.progress
                                } else {
                                    0f
                                },
                                height = 40.dp,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Rekam suara aslimu dengan ekspresi & emosi animasi yang natural, lalu pilih efek karakter di bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Big Record / Stop Button
                Button(
                    onClick = {
                        if (recordingState.isRecording) onStopRecording() else triggerRecord()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (recordingState.isRecording) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (recordingState.isRecording) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("dubbing_record_button"),
                ) {
                    Icon(
                        imageVector = if (recordingState.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            recordingState.isRecording -> "Hentikan Rekaman"
                            hasRecordedTake -> "Rekam Ulang"
                            else -> "Mulai Rekam Suara Asli"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                // Actions when a take exists
                if (hasRecordedTake && !recordingState.isRecording) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onTogglePreviewTake,
                            enabled = !recordingState.isProcessingEffect,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dubbing_preview_button"),
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isPreviewPlaying) "Jeda" else "Dengar", maxLines = 1)
                        }
                        Button(
                            onClick = onSaveDubbing,
                            enabled = !recordingState.isProcessingEffect,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("dubbing_save_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SaveAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simpan .WAV", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onSaveAsReference,
                            enabled = !recordingState.isProcessingEffect,
                            modifier = Modifier.testTag("save_as_reference_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdded,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Jadikan Sampel Referensi AI",
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        TextButton(
                            onClick = onDiscardRecording,
                            modifier = Modifier.testTag("discard_recording_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Buang rekaman",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Animation Character Effects Strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "Efek Karakter Animasi (DSP Asli)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Text(
                    text = "Pilih karakter untuk memproses file rekaman suaramu menjadi suara tokoh animasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CharacterEffect.entries, key = { it.id }) { effect ->
                        val active = selectedEffect == effect
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectEffect(effect) }
                                .testTag("effect_${effect.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = if (active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = effect.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = effect.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMicBars(
    bars: List<Float>,
    activeColor: Color,
    idleColor: Color,
    modifier: Modifier = Modifier,
) {
    val totalSlots = 32
    Canvas(modifier = modifier) {
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (totalSlots - 1)) / totalSlots).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f
        val padCount = (totalSlots - bars.size).coerceAtLeast(0)

        for (i in 0 until totalSlots) {
            val amplitude = if (i < padCount) 0.08f else bars[i - padCount].coerceIn(0.08f, 1f)
            val barHeight = (size.height * amplitude).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                color = if (i < padCount) idleColor else activeColor.copy(alpha = 0.6f + 0.4f * amplitude),
                topLeft = Offset(i * (barWidth + gap), centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
