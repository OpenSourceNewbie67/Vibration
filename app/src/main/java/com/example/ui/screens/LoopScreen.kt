package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LoopNode
import com.example.data.LoopPreset
import com.example.ui.components.LoopWaveformBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GridLine
import com.example.ui.theme.InstrumentSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PulseGold
import com.example.ui.theme.ScopeCyan
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LoopEditorUiState
import kotlin.math.roundToInt

@Composable
fun LoopScreen(
    state: LoopEditorUiState,
    savedLoops: List<LoopPreset>,
    onNameChange: (String) -> Unit,
    onAddNode: (Long, Int) -> Unit,
    onUpdateNode: (Long, Long?, Int?) -> Unit,
    onRemoveNode: (Long) -> Unit,
    onClearEditor: () -> Unit,
    onSaveLoop: () -> Unit,
    onTogglePlayCurrent: () -> Unit,
    onTogglePlaySaved: (LoopPreset) -> Unit,
    onLoadSaved: (LoopPreset) -> Unit,
    onDeleteSaved: (LoopPreset) -> Unit,
    onPublishCurrentToLibrary: () -> Unit,
    onPublishSavedToLibrary: (LoopPreset) -> Unit,
    onExportCurrentJson: () -> Unit,
    onExportSavedJson: (LoopPreset) -> Unit,
    onOpenImportJson: () -> Unit,
) {
    val totalMs = state.nodes.sumOf { it.durationMs }
    val isCurrentPlaying = state.isPlaying && state.playingPresetId == null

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
                    title = "震动循环",
                    subtitle = "自由组合多个节点的时间与强度（0 = 停顿间隔）",
                    trailing = {
                        Row {
                            IconButton(
                                onClick = onOpenImportJson,
                                modifier = Modifier.testTag("loop_import_json_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileUpload,
                                    contentDescription = "导入 JSON 配置",
                                    tint = ScopeCyan,
                                )
                            }
                            IconButton(
                                onClick = onExportCurrentJson,
                                modifier = Modifier.testTag("loop_export_json_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = "导出当前循环为 JSON",
                                    tint = SignalOrange,
                                )
                            }
                        }
                    },
                )
            }

            // Live timeline preview & controls card
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelemetryBadge(
                            label = "${state.nodes.size} 节点 · ${totalMs} ms",
                            accent = if (state.isPlaying) SignalOrange else ScopeCyan,
                            isActive = state.isPlaying,
                        )
                        if (state.isPlaying) {
                            Text(
                                text = "当前振幅 ${state.currentAmplitude}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = PulseGold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LoopWaveformBar(
                        nodes = state.nodes,
                        activeNodeIndex = if (isCurrentPlaying) state.activeNodeIndex else -1,
                        activeNodeProgress = state.nodeProgress,
                        modifier = Modifier.height(82.dp),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.name,
                        onValueChange = onNameChange,
                        label = { Text("循环名称") },
                        placeholder = { Text("例如：起床敲击、轻快三连") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loop_name_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onTogglePlayCurrent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loop_play_current_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCurrentPlaying) ErrorCoral else SignalOrange,
                            ),
                        ) {
                            Icon(
                                imageVector = if (isCurrentPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isCurrentPlaying) "停止" else "运行")
                        }
                        Button(
                            onClick = onSaveLoop,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loop_save_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ScopeCyan),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("保存", color = ObsidianBg)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = onPublishCurrentToLibrary,
                            modifier = Modifier.testTag("loop_publish_library_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("存入预设库")
                        }
                        TextButton(
                            onClick = onClearEditor,
                            modifier = Modifier.testTag("loop_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("新建空白")
                        }
                    }

                    AnimatedVisibility(visible = state.statusMessage != null) {
                        Surface(
                            color = PanelElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        ) {
                            Text(
                                text = state.statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = PulseGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Node list header + quick add buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "节点编辑 (${state.nodes.size}/20)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onAddNode(120L, 0) },
                            modifier = Modifier.testTag("loop_add_rest_node_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("停顿")
                        }
                        OutlinedButton(
                            onClick = { onAddNode(140L, 190) },
                            modifier = Modifier.testTag("loop_add_node_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("震动")
                        }
                    }
                }
            }

            // Individual node editors
            itemsIndexed(items = state.nodes, key = { _, node -> node.id }) { index, node ->
                LoopNodeCard(
                    index = index,
                    node = node,
                    isActive = isCurrentPlaying && state.activeNodeIndex == index,
                    canDelete = state.nodes.size > 1,
                    onDurationChange = { onUpdateNode(node.id, it, null) },
                    onAmplitudeChange = { onUpdateNode(node.id, null, it) },
                    onDelete = { onRemoveNode(node.id) },
                )
            }

            // Saved loops list
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "已保存循环 (${savedLoops.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }

            if (savedLoops.isEmpty()) {
                item {
                    StudioCard {
                        Text(
                            text = "还没有已保存的循环。填写名称后点击「保存」，即可自动保留在这里。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                items(items = savedLoops, key = { it.id }) { preset ->
                    SavedLoopItemCard(
                        preset = preset,
                        isPlaying = state.isPlaying && state.playingPresetId == preset.id,
                        onTogglePlay = { onTogglePlaySaved(preset) },
                        onLoad = { onLoadSaved(preset) },
                        onPublish = { onPublishSavedToLibrary(preset) },
                        onExport = { onExportSavedJson(preset) },
                        onDelete = { onDeleteSaved(preset) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun LoopNodeCard(
    index: Int,
    node: LoopNode,
    isActive: Boolean,
    canDelete: Boolean,
    onDurationChange: (Long) -> Unit,
    onAmplitudeChange: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val isRest = node.amplitude == 0
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) SignalOrangeDim.copy(alpha = 0.65f) else InstrumentSurface,
        border = BorderStroke(1.dp, if (isActive) SignalOrange else BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = if (isRest) PanelElevated else SignalOrangeDim,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRest) TextSecondary else SignalOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = if (isRest) "停顿间隔" else "震动强度 ${node.amplitude}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isRest) TextSecondary else TextPrimary,
                    )
                    Text(
                        text = "${node.durationMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = ScopeCyan,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    enabled = canDelete,
                    modifier = Modifier.testTag("loop_delete_node_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "删除节点 ${index + 1}",
                        tint = if (canDelete) ErrorCoral.copy(alpha = 0.85f) else TextSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("时长", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = node.durationMs.toFloat(),
                    onValueChange = { onDurationChange(it.roundToInt().toLong()) },
                    valueRange = 20f..1500f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = ScopeCyan,
                        activeTrackColor = ScopeCyan,
                        inactiveTrackColor = GridLine,
                    ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("强度", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = node.amplitude.toFloat(),
                    onValueChange = { onAmplitudeChange(it.roundToInt()) },
                    valueRange = 0f..255f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = if (isRest) TextSecondary else SignalOrange,
                        activeTrackColor = if (isRest) TextSecondary else SignalOrange,
                        inactiveTrackColor = GridLine,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SavedLoopItemCard(
    preset: LoopPreset,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onLoad: () -> Unit,
    onPublish: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    StudioCard(
        borderColor = if (isPlaying) SignalOrange else BorderHairline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${preset.nodes.size} 个节点 · 周期 ${preset.totalDurationMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("saved_loop_play_${preset.id}"),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "停止播放" else "运行循环",
                    tint = if (isPlaying) ErrorCoral else SignalOrange,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LoopWaveformBar(
            nodes = preset.nodes,
            modifier = Modifier.height(44.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onLoad) {
                Icon(Icons.Outlined.Edit, contentDescription = "载入编辑", tint = TextSecondary)
            }
            IconButton(onClick = onPublish) {
                Icon(Icons.Outlined.BookmarkAdd, contentDescription = "保存到预设库", tint = PulseGold)
            }
            IconButton(onClick = onExport) {
                Icon(Icons.Outlined.FileDownload, contentDescription = "导出 JSON", tint = ScopeCyan)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("saved_loop_delete_${preset.id}"),
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除循环", tint = ErrorCoral)
            }
        }
    }
}
