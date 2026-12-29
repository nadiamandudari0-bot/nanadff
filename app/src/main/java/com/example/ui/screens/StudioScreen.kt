package com.example.ui.screens

import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.WavUtils
import com.example.data.local.StudioSettings
import com.example.data.local.VoiceCategory
import com.example.data.local.VoiceProfile
import com.example.data.model.AudioPlaybackState
import com.example.data.model.CharacterEffect
import com.example.data.model.PreviewState
import com.example.data.model.RecordingState
import com.example.data.model.ScriptTemplate
import com.example.data.model.ScriptTemplates
import com.example.data.model.StudioMode
import com.example.data.model.StudioPresets
import com.example.data.model.TtsEngineState
import com.example.data.model.VoicePreset
import com.example.ui.StudioUiState
import com.example.ui.components.LiveStudioWaveform
import com.example.ui.components.UnlimitedBadge
import java.util.Locale

@Composable
fun StudioScreen(
    uiState: StudioUiState,
    settings: StudioSettings,
    voiceProfiles: List<VoiceProfile>,
    engineState: TtsEngineState,
    previewState: PreviewState,
    recordingState: RecordingState,
    playbackState: AudioPlaybackState,
    onSelectMode: (StudioMode) -> Unit,
    onToggleTeleprompterSize: () -> Unit,
    onTitleChange: (String) -> Unit,
    onScriptChange: (String) -> Unit,
    onAppendPause: () -> Unit,
    onClearScript: () -> Unit,
    onApplyTemplate: (ScriptTemplate) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectEffect: (CharacterEffect) -> Unit,
    onTogglePreviewTake: () -> Unit,
    onSaveDubbing: () -> Unit,
    onSaveAsReference: () -> Unit,
    onDiscardRecording: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onSelectProfile: (VoiceProfile) -> Unit,
    onPlayProfile: (VoiceProfile) -> Unit,
    onImportAudio: (Uri, String, VoiceCategory, String) -> Unit,
    onUpdateProfile: (VoiceProfile, String, VoiceCategory, String) -> Unit,
    onDeleteProfile: (VoiceProfile) -> Unit,
    onSelectAiOutputEffect: (CharacterEffect) -> Unit,
    onAiSpeedChange: (Float) -> Unit,
    onOpenServerSettings: () -> Unit,
    onGenerateAiClone: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onApplyPreset: (VoicePreset) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onResetTuning: () -> Unit,
    onSaveDefaultTuning: () -> Unit,
    onTogglePreview: () -> Unit,
    onExportWav: () -> Unit,
    onRetryEngine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                StudioHeroBanner(engineState = engineState, onRetryEngine = onRetryEngine)
            }

            // 3-Mode Studio Switcher
            item {
                StudioModeSwitcher(
                    activeMode = uiState.studioMode,
                    onSelectMode = onSelectMode,
                )
            }

            // Shared Script Editor Card
            item {
                ScriptEditorCard(
                    uiState = uiState,
                    onTitleChange = onTitleChange,
                    onScriptChange = onScriptChange,
                    onPaste = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val pasted = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (pasted.isNotBlank()) {
                            onScriptChange(
                                if (uiState.scriptText.isBlank()) pasted else "${uiState.scriptText}\n$pasted",
                            )
                        }
                    },
                    onAppendPause = onAppendPause,
                    onClearScript = onClearScript,
                )
            }

            // Animation & Voice Over Script Templates
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.studio_templates),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ScriptTemplates.all, key = { it.id }) { template ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onApplyTemplate(template) }
                                    .testTag("template_${template.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = template.category.uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mode-specific Engine Area
            when (uiState.studioMode) {
                StudioMode.DUBBING -> {
                    item {
                        DubbingSection(
                            scriptText = uiState.scriptText,
                            teleprompterLarge = uiState.teleprompterLarge,
                            recordingState = recordingState,
                            selectedEffect = uiState.selectedEffect,
                            playbackState = playbackState,
                            onToggleTeleprompterSize = onToggleTeleprompterSize,
                            onStartRecording = onStartRecording,
                            onStopRecording = onStopRecording,
                            onSelectEffect = onSelectEffect,
                            onTogglePreviewTake = onTogglePreviewTake,
                            onSaveDubbing = onSaveDubbing,
                            onSaveAsReference = onSaveAsReference,
                            onDiscardRecording = onDiscardRecording,
                            onPermissionDenied = onMicPermissionDenied,
                        )
                    }
                }

                StudioMode.AI_CLONE -> {
                    item {
                        AiCloneSection(
                            settings = settings,
                            voiceProfiles = voiceProfiles,
                            selectedOutputEffect = uiState.aiOutputEffect,
                            aiSpeed = uiState.aiSpeed,
                            playbackState = playbackState,
                            isGenerating = uiState.isGeneratingAiClone,
                            onSelectProfile = onSelectProfile,
                            onPlayProfile = onPlayProfile,
                            onImportAudio = onImportAudio,
                            onUpdateProfile = onUpdateProfile,
                            onDeleteProfile = onDeleteProfile,
                            onSelectOutputEffect = onSelectAiOutputEffect,
                            onAiSpeedChange = onAiSpeedChange,
                            onGoRecordReference = { onSelectMode(StudioMode.DUBBING) },
                            onOpenServerSettings = onOpenServerSettings,
                            onGenerateAiClone = onGenerateAiClone,
                        )
                    }
                }

                StudioMode.TTS -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                        ) {
                            Text(
                                text = "Catatan: Mode ini memakai Google TTS bawaan HP (cocok untuk draf cepat, tapi agak kaku untuk animasi). Untuk akting yang natural, gunakan tab Dubbing atau AI Klon.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    item {
                        AnimatedVisibility(visible = previewState.isSpeaking) {
                            LiveSpeakingCard(
                                scriptText = uiState.scriptText,
                                previewState = previewState,
                                onStop = onTogglePreview,
                            )
                        }
                    }
                    item {
                        VoiceConsoleCard(
                            uiState = uiState,
                            engineState = engineState,
                            onOpenVoicePicker = onOpenVoicePicker,
                            onApplyPreset = onApplyPreset,
                            onPitchChange = onPitchChange,
                            onSpeedChange = onSpeedChange,
                            onResetTuning = onResetTuning,
                            onSaveDefaultTuning = onSaveDefaultTuning,
                        )
                    }
                    item {
                        StudioActionDeck(
                            isSpeaking = previewState.isSpeaking,
                            isExporting = uiState.isExporting,
                            onTogglePreview = onTogglePreview,
                            onExportWav = onExportWav,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioModeSwitcher(
    activeMode: StudioMode,
    onSelectMode: (StudioMode) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                Triple(StudioMode.DUBBING, "Dubbing", Icons.Rounded.Mic),
                Triple(StudioMode.AI_CLONE, "AI Klon", Icons.Rounded.AutoAwesome),
                Triple(StudioMode.TTS, "TTS HP", Icons.Rounded.RecordVoiceOver),
            ).forEach { (mode, label, icon) ->
                val active = activeMode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("studio_mode_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimary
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

@Composable
private fun StudioHeroBanner(
    engineState: TtsEngineState,
    onRetryEngine: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7.2f)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        AsyncImage(
            model = R.drawable.img_studio_hero,
            contentDescription = "Ilustrasi mikrofon studio SuaraKu",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color(0xEE0B0E13),
                        0.60f to Color(0xCC0E1116),
                        1f to Color(0x330E1116),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            UnlimitedBadge(text = "UNLIMITED • STUDIO ANIMASI")
            Column(
                modifier = Modifier.fillMaxWidth(0.72f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.studio_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color(0xFFF7F8FA),
                )
                Text(
                    text = "Dubbing natural, efek karakter animasi, & kloning AI pribadimu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD2D8E2),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (engineState is TtsEngineState.Error) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onRetryEngine() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Muat ulang TTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSpeakingCard(
    scriptText: String,
    previewState: PreviewState,
    onStop: () -> Unit,
) {
    val start = previewState.spokenRangeStart
    val end = previewState.spokenRangeEnd
    val hasValidRange = start in 0..scriptText.length && end in start..scriptText.length && end > start
    val highlightColor = MaterialTheme.colorScheme.primary
    val highlightBg = MaterialTheme.colorScheme.primaryContainer

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Text(
                        text = "ON AIR • SEDANG MEMBACA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(
                    onClick = onStop,
                    modifier = Modifier.testTag("live_stop_button"),
                ) {
                    Text("Berhenti")
                }
            }
            Text(
                text = buildAnnotatedString {
                    append(scriptText)
                    if (hasValidRange) {
                        addStyle(
                            style = SpanStyle(
                                color = highlightColor,
                                background = highlightBg,
                                fontWeight = FontWeight.Bold,
                            ),
                            start = start,
                            end = end,
                        )
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            LiveStudioWaveform(
                isActive = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                barCount = 28,
            )
        }
    }
}

@Composable
private fun ScriptEditorCard(
    uiState: StudioUiState,
    onTitleChange: (String) -> Unit,
    onScriptChange: (String) -> Unit,
    onPaste: () -> Unit,
    onAppendPause: () -> Unit,
    onClearScript: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChange,
                label = { Text(stringResource(R.string.studio_label_title)) },
                placeholder = { Text("Contoh: Tokoh Utama Episode 1") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_title_input"),
            )

            OutlinedTextField(
                value = uiState.scriptText,
                onValueChange = onScriptChange,
                label = { Text(stringResource(R.string.studio_label_script)) },
                placeholder = { Text("Ketik dialog animasi atau naskah narasi…") },
                minLines = 3,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_script_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPaste() }
                        .testTag("paste_script_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.studio_paste), style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAppendPause() }
                        .testTag("add_pause_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.PauseCircle,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(stringResource(R.string.studio_add_pause), style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (uiState.scriptText.isNotEmpty() || uiState.title.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onClearScript() }
                            .testTag("clear_script_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                stringResource(R.string.studio_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${uiState.wordCount} kata • ${uiState.charCount} karakter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Est. ${WavUtils.formatDuration(uiState.estimatedDurationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceConsoleCard(
    uiState: StudioUiState,
    engineState: TtsEngineState,
    onOpenVoicePicker: () -> Unit,
    onApplyPreset: (VoicePreset) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onResetTuning: () -> Unit,
    onSaveDefaultTuning: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.studio_voice_section), style = MaterialTheme.typography.titleMedium)
                Row {
                    TextButton(
                        onClick = onSaveDefaultTuning,
                        modifier = Modifier.testTag("save_default_tuning_button"),
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Default")
                    }
                    TextButton(
                        onClick = onResetTuning,
                        modifier = Modifier.testTag("reset_tuning_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.studio_reset_controls))
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = engineState is TtsEngineState.Ready) { onOpenVoicePicker() }
                    .testTag("open_voice_picker_button"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.RecordVoiceOver,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (engineState) {
                                is TtsEngineState.Initializing -> "Menyiapkan suara perangkat…"
                                is TtsEngineState.Error -> "Mesin TTS belum tersedia"
                                is TtsEngineState.Ready -> uiState.selectedVoice?.displayName ?: "Pilih Suara"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (uiState.selectedVoice?.isOffline == true) {
                                Icon(
                                    Icons.Rounded.OfflinePin,
                                    null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Text(
                                text = when (engineState) {
                                    is TtsEngineState.Ready -> "${engineState.voices.size} suara lokal tersedia"
                                    is TtsEngineState.Initializing -> "Mohon tunggu sebentar"
                                    is TtsEngineState.Error -> engineState.message
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        stringResource(R.string.studio_voice_pick),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudioPresets.all, key = { it.id }) { preset ->
                    val active = uiState.selectedPresetId == preset.id
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyPreset(preset) }
                            .testTag("preset_${preset.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (active) 1.5.dp else 1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.studio_pitch), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        String.format(Locale.US, "%.2fx", uiState.pitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = uiState.pitch,
                    onValueChange = onPitchChange,
                    valueRange = 0.5f..1.8f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("pitch_slider"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.studio_speed), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        String.format(Locale.US, "%.2fx", uiState.speechRate),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Slider(
                    value = uiState.speechRate,
                    onValueChange = onSpeedChange,
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier.testTag("speed_slider"),
                )
            }
        }
    }
}

@Composable
private fun StudioActionDeck(
    isSpeaking: Boolean,
    isExporting: Boolean,
    onTogglePreview: () -> Unit,
    onExportWav: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                LiveStudioWaveform(
                    isActive = isSpeaking || isExporting,
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp),
                    barCount = 24,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onTogglePreview,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("preview_voice_button"),
                ) {
                    Icon(
                        if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        null,
                        tint = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isSpeaking) stringResource(R.string.studio_stop) else "Pratinjau",
                        color = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }

                Button(
                    onClick = onExportWav,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 52.dp)
                        .testTag("export_wav_button"),
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.studio_exporting), maxLines = 1)
                    } else {
                        Icon(Icons.Rounded.SaveAlt, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan .WAV", maxLines = 1)
                    }
                }
            }
        }
    }
}
