package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Input
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LibraryCategory
import com.example.data.LibraryKind
import com.example.data.LibraryPreset
import com.example.ui.components.FunctionCurveThumb
import com.example.ui.components.LoopWaveformBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PulseGold
import com.example.ui.theme.PulseGoldDim
import com.example.ui.theme.ScopeCyan
import com.example.ui.theme.ScopeCyanDim
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LibraryFilter
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    presets: List<LibraryPreset>,
    onFilterChange: (LibraryFilter) -> Unit,
    onTogglePreview: (LibraryPreset) -> Unit,
    onApplyPreset: (LibraryPreset) -> Unit,
    onExportPresetJson: (LibraryPreset) -> Unit,
    onDeletePreset: (LibraryPreset) -> Unit,
    onOpenImportJson: () -> Unit,
    onExportFullBackup: () -> Unit,
) {
    val filtered = presets.filter { preset ->
        when (state.filter) {
            LibraryFilter.ALL -> true
            LibraryFilter.LOOP -> preset.kind == LibraryKind.LOOP
            LibraryFilter.FUNCTION -> preset.kind == LibraryKind.FUNCTION
            LibraryFilter.USER -> preset.category == LibraryCategory.USER
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 660.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                SectionHeader(
                    title = "预设库",
                    subtitle = "精选震动循环与函数波形 · 一键试听导入与 JSON 分享备份",
                )
            }

            // Global JSON Backup & Import bar
            item {
                StudioCard(containerColor = PanelElevated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onOpenImportJson,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_import_json_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ScopeCyan),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileUpload,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("导入 JSON", color = ObsidianBg)
                        }
                        OutlinedButton(
                            onClick = onExportFullBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_backup_export_button"),
                            border = BorderStroke(1.dp, SignalOrange.copy(alpha = 0.7f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = null,
                                tint = SignalOrange,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("备份全部配置", color = SignalOrange)
                        }
                    }
                    AnimatedVisibility(visible = state.statusMessage != null) {
                        Text(
                            text = state.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseGold,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            // Filter chips
            item {
                val filterItems = listOf(
                    LibraryFilter.ALL to "全部 (${presets.size})",
                    LibraryFilter.LOOP to "循环",
                    LibraryFilter.FUNCTION to "函数",
                    LibraryFilter.USER to "我的收录",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filterItems.forEach { (filter, label) ->
                        val selected = state.filter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalOrangeDim,
                                selectedLabelColor = SignalOrange,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderHairline,
                                selectedBorderColor = SignalOrange,
                            ),
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    StudioCard {
                        Text(
                            text = if (state.filter == LibraryFilter.USER) {
                                "还没有自己收录的预设。在「循环」或「函数」页点击「存入预设库」，即可保存在这里随时调用或导出分享。"
                            } else {
                                "当前分类暂无预设。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                items(items = filtered, key = { it.id }) { preset ->
                    LibraryPresetCard(
                        preset = preset,
                        isPreviewing = state.previewingId == preset.id,
                        onTogglePreview = { onTogglePreview(preset) },
                        onApply = { onApplyPreset(preset) },
                        onExport = { onExportPresetJson(preset) },
                        onDelete = { onDeletePreset(preset) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun LibraryPresetCard(
    preset: LibraryPreset,
    isPreviewing: Boolean,
    onTogglePreview: () -> Unit,
    onApply: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val isUser = preset.category == LibraryCategory.USER
    val isLoop = preset.kind == LibraryKind.LOOP
    val accent = if (isLoop) SignalOrange else ScopeCyan

    StudioCard(
        borderColor = if (isPreviewing) accent else BorderHairline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    color = if (isUser) PulseGoldDim else if (isLoop) SignalOrangeDim else ScopeCyanDim,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = if (isUser) Icons.Outlined.PersonOutline else Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = if (isUser) PulseGold else accent,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = if (isUser) "我的创意" else "官方精选",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isUser) PulseGold else accent,
                        )
                    }
                }
                Surface(
                    color = PanelElevated,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = "${if (isLoop) "循环" else "函数"} · ${preset.tag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
            if (isUser) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("library_delete_${preset.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "从预设库删除",
                        tint = ErrorCoral,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = preset.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = preset.description,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(10.dp))
        if (isLoop) {
            LoopWaveformBar(
                nodes = preset.nodes,
                modifier = Modifier.height(50.dp),
            )
        } else {
            FunctionCurveThumb(
                expression = preset.expression,
                xStart = preset.xStart,
                xEnd = preset.xEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "y = ${preset.expression}  ·  区间 [${String.format("%.1f", preset.xStart)}, ${String.format("%.1f", preset.xEnd)}]",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = ScopeCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onTogglePreview,
                modifier = Modifier.testTag("library_preview_${preset.id}"),
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = if (isPreviewing) ErrorCoral else accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isPreviewing) "停止" else "试听", color = if (isPreviewing) ErrorCoral else accent)
            }
            Button(
                onClick = onApply,
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_apply_${preset.id}"),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Input,
                    contentDescription = null,
                    tint = ObsidianBg,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("导入应用", color = ObsidianBg)
            }
            IconButton(
                onClick = onExport,
                modifier = Modifier.testTag("library_export_${preset.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = "导出 JSON",
                    tint = TextSecondary,
                )
            }
        }
    }
}
