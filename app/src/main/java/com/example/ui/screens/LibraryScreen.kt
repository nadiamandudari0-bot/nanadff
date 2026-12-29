package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.WavUtils
import com.example.data.local.VoiceOverRecord
import com.example.data.model.AudioPlaybackState
import com.example.data.model.VoiceSourceType
import com.example.ui.LibraryFilter
import com.example.ui.components.StaticAudioWaveform
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    records: List<VoiceOverRecord>,
    referenceAudioPath: String,
    searchQuery: String,
    activeFilter: LibraryFilter,
    playbackState: AudioPlaybackState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onTogglePlay: (VoiceOverRecord) -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: (VoiceOverRecord) -> Unit,
    onSetAsReference: (VoiceOverRecord) -> Unit,
    onLoadToStudio: (VoiceOverRecord) -> Unit,
    onExportMusic: (VoiceOverRecord) -> Unit,
    onShare: (VoiceOverRecord) -> Unit,
    onDelete: (VoiceOverRecord) -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<VoiceOverRecord?>(null) }

    val filteredRecords = remember(records, searchQuery, activeFilter) {
        records.filter { record ->
            val matchesFilter = when (activeFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.DUBBING -> record.resolvedSourceType == VoiceSourceType.DUBBING ||
                    record.resolvedSourceType == VoiceSourceType.REFERENCE
                LibraryFilter.AI_CLONE -> record.resolvedSourceType == VoiceSourceType.AI_CLONE
                LibraryFilter.FAVORITES -> record.isFavorite
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                record.title.contains(q, ignoreCase = true) ||
                record.scriptText.contains(q, ignoreCase = true) ||
                record.voiceLabel.contains(q, ignoreCase = true) ||
                record.effectName.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val totalDurationMs = remember(records) { records.sumOf { it.durationMs } }

    pendingDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.library_delete_confirm_title)) },
            text = { Text(stringResource(R.string.library_delete_confirm_body, record.title)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(record)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_button"),
                ) {
                    Text(stringResource(R.string.library_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.library_cancel))
                }
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.library_title), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = "Rekaman dubbing, sampel referensi AI, dan ekspor WAV lokal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.library_stat_total),
                        value = records.size.toString(),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.library_stat_duration),
                        value = WavUtils.formatDuration(totalDurationMs),
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.library_stat_credits),
                        value = "∞",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        isInfinite = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text(stringResource(R.string.library_search_hint)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input"),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LibraryFilter.entries) { filter ->
                            val label = when (filter) {
                                LibraryFilter.ALL -> "Semua"
                                LibraryFilter.DUBBING -> "Dubbing"
                                LibraryFilter.AI_CLONE -> "AI Klon"
                                LibraryFilter.FAVORITES -> "Favorit"
                            }
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { onFilterChange(filter) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            if (filteredRecords.isEmpty()) {
                item {
                    EmptyLibraryCard(hasRecords = records.isNotEmpty(), onOpenStudio = onOpenStudio)
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    val isActive = playbackState.activeRecordId == record.id
                    val isCurrentRef = referenceAudioPath.isNotBlank() &&
                        referenceAudioPath == record.audioFilePath
                    VoiceOverCard(
                        record = record,
                        isActive = isActive,
                        isPlaying = isActive && playbackState.isPlaying,
                        isReferenceSelected = isCurrentRef,
                        progress = if (isActive) playbackState.progress else 0f,
                        positionMs = if (isActive) playbackState.positionMs else 0L,
                        onTogglePlay = { onTogglePlay(record) },
                        onSeek = { fraction -> if (isActive) onSeek(fraction) else onTogglePlay(record) },
                        onToggleFavorite = { onToggleFavorite(record) },
                        onSetAsReference = { onSetAsReference(record) },
                        onLoadToStudio = { onLoadToStudio(record) },
                        onExportMusic = { onExportMusic(record) },
                        onShare = { onShare(record) },
                        onRequestDelete = { pendingDelete = record },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isInfinite: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (isInfinite) {
                Icon(Icons.Rounded.AllInclusive, "Tanpa batas", tint = accentColor, modifier = Modifier.size(22.dp))
            } else {
                Text(value, style = MaterialTheme.typography.titleLarge, color = accentColor, maxLines = 1)
            }
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    hasRecords: Boolean,
    onOpenStudio: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_library)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_library,
                contentDescription = "Ilustrasi headphone studio kosong",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Text(
                text = if (hasRecords) "Tidak Ada Hasil Cocok" else stringResource(R.string.library_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (hasRecords) {
                    "Coba ubah kata kunci pencarian atau pilih filter Semua."
                } else {
                    "Rekam dubbing suara aslimu atau buat audio WAV dari Studio untuk disimpan di sini."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!hasRecords) {
                Button(
                    onClick = onOpenStudio,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_library_cta"),
                ) {
                    Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.library_empty_cta))
                }
            }
        }
    }
}

@Composable
private fun VoiceOverCard(
    record: VoiceOverRecord,
    isActive: Boolean,
    isPlaying: Boolean,
    isReferenceSelected: Boolean,
    progress: Float,
    positionMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onSetAsReference: () -> Unit,
    onLoadToStudio: () -> Unit,
    onExportMusic: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val dateText = remember(record.createdAt) {
        SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("id-ID")).format(Date(record.createdAt))
    }
    val peaks = remember(record.waveformPeaks) { record.parsedWaveform() }
    val sourceType = record.resolvedSourceType

    val badgeContainerColor = when (sourceType) {
        VoiceSourceType.DUBBING -> MaterialTheme.colorScheme.primaryContainer
        VoiceSourceType.REFERENCE -> MaterialTheme.colorScheme.secondaryContainer
        VoiceSourceType.AI_CLONE -> MaterialTheme.colorScheme.tertiaryContainer
        VoiceSourceType.TTS -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeTextColor = when (sourceType) {
        VoiceSourceType.DUBBING -> MaterialTheme.colorScheme.onPrimaryContainer
        VoiceSourceType.REFERENCE -> MaterialTheme.colorScheme.onSecondaryContainer
        VoiceSourceType.AI_CLONE -> MaterialTheme.colorScheme.onTertiaryContainer
        VoiceSourceType.TTS -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voiceover_card_${record.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (isActive) 1.5.dp else 1.dp,
            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onTogglePlay() }
                        .testTag("play_record_${record.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda audio" else "Putar audio",
                        tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeContainerColor,
                        ) {
                            Text(
                                text = sourceType.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeTextColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (isReferenceSelected) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "REF AKTIF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${record.effectName.ifBlank { record.presetName }} • $dateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_record_${record.id}"),
                ) {
                    Icon(
                        imageVector = if (record.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (record.isFavorite) "Hapus dari favorit" else "Tandai favorit",
                        tint = if (record.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = record.scriptText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StaticAudioWaveform(
                    peaks = peaks,
                    progress = progress,
                    height = 30.dp,
                    onSeek = onSeek,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isActive) {
                            "${WavUtils.formatDuration(positionMs)} / ${WavUtils.formatDuration(record.durationMs)}"
                        } else {
                            WavUtils.formatDuration(record.durationMs)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${WavUtils.formatFileSize(record.fileSizeBytes)} • WAV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(
                        onClick = onLoadToStudio,
                        modifier = Modifier.testTag("edit_record_${record.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            stringResource(R.string.library_load_studio),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onSetAsReference,
                        modifier = Modifier.testTag("set_ref_${record.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.BookmarkAdded,
                            "Jadikan sampel referensi AI",
                            tint = if (isReferenceSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onExportMusic,
                        modifier = Modifier.testTag("export_music_${record.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.LibraryMusic,
                            stringResource(R.string.library_save_music),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_record_${record.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            stringResource(R.string.library_share),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("delete_record_${record.id}"),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        stringResource(R.string.library_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
