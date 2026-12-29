package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.WavUtils
import com.example.data.local.StudioSettings
import com.example.data.local.VoiceCategory
import com.example.data.local.VoiceProfile
import com.example.data.model.AudioPlaybackState
import com.example.data.model.CharacterEffect
import java.io.File
import java.util.Locale

@Composable
fun AiCloneSection(
    settings: StudioSettings,
    voiceProfiles: List<VoiceProfile>,
    selectedOutputEffect: CharacterEffect,
    aiSpeed: Float,
    playbackState: AudioPlaybackState,
    isGenerating: Boolean,
    onSelectProfile: (VoiceProfile) -> Unit,
    onPlayProfile: (VoiceProfile) -> Unit,
    onImportAudio: (Uri, String, VoiceCategory, String) -> Unit,
    onUpdateProfile: (VoiceProfile, String, VoiceCategory, String) -> Unit,
    onDeleteProfile: (VoiceProfile) -> Unit,
    onSelectOutputEffect: (CharacterEffect) -> Unit,
    onAiSpeedChange: (Float) -> Unit,
    onGoRecordReference: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onGenerateAiClone: () -> Unit,
) {
    val hasServer = settings.customServerUrl.isNotBlank()
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var editingProfile by remember { mutableStateOf<VoiceProfile?>(null) }
    var categoryFilter by remember { mutableStateOf<VoiceCategory?>(null) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    val filteredProfiles = remember(voiceProfiles, categoryFilter) {
        if (categoryFilter == null) {
            voiceProfiles
        } else {
            voiceProfiles.filter { it.resolvedCategory == categoryFilter }
        }
    }

    pendingImportUri?.let { uri ->
        ProfileEditorDialog(
            dialogTitle = "Simpan Audio Referensi",
            initialName = "",
            initialCategory = VoiceCategory.FEMALE,
            initialTranscript = "",
            confirmLabel = "Simpan Profil",
            onConfirm = { name, category, transcript ->
                onImportAudio(uri, name, category, transcript)
                pendingImportUri = null
            },
            onDismiss = { pendingImportUri = null },
        )
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            dialogTitle = "Edit Profil Suara",
            initialName = profile.name,
            initialCategory = profile.resolvedCategory,
            initialTranscript = profile.transcript,
            confirmLabel = "Simpan",
            onConfirm = { name, category, transcript ->
                onUpdateProfile(profile, name, category, transcript)
                editingProfile = null
            },
            onDismiss = { editingProfile = null },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Step 1: Multi-profile Voice Selector + Upload Audio File from Phone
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "1. Pilih / Upload Profil Suara",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "${voiceProfiles.size} profil",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Upload & Record buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("upload_reference_audio_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload Audio", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onGoRecordReference,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("go_record_reference_button"),
                    ) {
                        Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rekam", maxLines = 1)
                    }
                }

                // Category filter chips (Cewe / Cowo / Anak Kecil / Narator / Karakter)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("Semua") },
                        )
                    }
                    items(VoiceCategory.entries, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(cat.label) },
                        )
                    }
                }

                // Saved Profiles List
                if (filteredProfiles.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (voiceProfiles.isEmpty()) {
                                "Belum ada profil suara. Tekan \"Upload Audio\" untuk memilih file WAV/MP3/M4A (Cewe / Cowo / Anak Kecil) dari HP, atau rekam di mode Dubbing."
                            } else {
                                "Tidak ada profil di kategori ini."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredProfiles.forEach { profile ->
                            val isSelected = settings.referenceAudioPath == profile.audioFilePath
                            val isPlaying = playbackState.activeRecordId == -(1000L + profile.id) &&
                                playbackState.isPlaying
                            val fileExists = File(profile.audioFilePath).exists()

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectProfile(profile) }
                                    .testTag("voice_profile_${profile.id}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    if (isSelected) 1.5.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            IconButton(onClick = { onPlayProfile(profile) }) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Putar profil",
                                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = profile.resolvedCategory.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                                if (profile.durationMs > 0L) {
                                                    Text(
                                                        text = WavUtils.formatDuration(profile.durationMs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (!fileExists) {
                                                Text(
                                                    text = "File audio tidak ditemukan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            } else if (profile.transcript.isNotBlank()) {
                                                Text(
                                                    text = "\"${profile.transcript}\"",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            } else {
                                                Text(
                                                    text = "Tip: isi transkrip agar AI tidak mengulang kata",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                "Aktif",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { editingProfile = profile }) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                "Edit profil",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onDeleteProfile(profile) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                "Hapus profil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Step 2: Character Effect & Speed tuning for AI output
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
                    Icon(Icons.Rounded.Face, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("2. Karakter & Kecepatan Hasil AI", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "Ubah hasil suara AI menjadi suara anak kecil, kartun lucu, berat/hero, atau monster.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CharacterEffect.entries, key = { it.id }) { effect ->
                        val active = selectedOutputEffect == effect
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectOutputEffect(effect) }
                                .testTag("ai_effect_${effect.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                if (active) 1.5.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(effect.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Text("Kecepatan Bicara AI", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        String.format(Locale.US, "%.2fx", aiSpeed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Slider(
                    value = aiSpeed,
                    onValueChange = onAiSpeedChange,
                    valueRange = 0.75f..1.25f,
                    modifier = Modifier.testTag("ai_speed_slider"),
                )
            }
        }

        // Step 3: Server Connection Status
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (hasServer) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (hasServer) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = if (hasServer) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasServer) "Server AI Terhubung" else "Server AI Belum Diatur",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (hasServer) settings.customServerUrl else "Tempel link Google Colab di Pengaturan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenServerSettings) {
                    Icon(Icons.Rounded.Settings, "Atur server AI")
                }
            }
        }

        // Generate Action Button
        Button(
            onClick = onGenerateAiClone,
            enabled = !isGenerating,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("generate_ai_clone_button"),
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Membuat Suara AI…")
            } else {
                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buat Suara AI dari Profil Terpilih")
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun ProfileEditorDialog(
    dialogTitle: String,
    initialName: String,
    initialCategory: VoiceCategory,
    initialTranscript: String,
    confirmLabel: String,
    onConfirm: (String, VoiceCategory, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var category by remember { mutableStateOf(initialCategory) }
    var transcript by remember { mutableStateOf(initialTranscript) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Profil Suara") },
                    placeholder = { Text("Contoh: Suara Anak Ceria") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Kategori Suara:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VoiceCategory.entries, key = { it.id }) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    label = { Text("Teks yang Diucapkan di Audio (Opsional)") },
                    placeholder = { Text("Tulis persis kata-katanya agar AI jernih") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, category, transcript) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
