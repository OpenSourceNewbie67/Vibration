package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LibraryKind
import com.example.ui.components.JsonExportDialog
import com.example.ui.components.JsonImportDialog
import com.example.ui.screens.FunctionScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LoopScreen
import com.example.ui.screens.PulseScreen
import com.example.ui.screens.TouchPadScreen
import com.example.ui.theme.InstrumentSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HapticViewModel

enum class HapticTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    PULSE("脉冲", Icons.Rounded.Vibration, Icons.Outlined.Vibration, "nav_pulse"),
    LOOP("循环", Icons.Rounded.Repeat, Icons.Outlined.Repeat, "nav_loop"),
    TOUCH_PAD("触控板", Icons.Rounded.GridOn, Icons.Outlined.GridOn, "nav_touch_pad"),
    FUNCTION("函数", Icons.Rounded.AutoGraph, Icons.Outlined.AutoGraph, "nav_function"),
    LIBRARY("预设库", Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, "nav_library"),
}

private data class ExportPayload(
    val title: String,
    val fileName: String,
    val json: String,
)

@Composable
fun HapticLabRoot(viewModel: HapticViewModel) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(HapticTab.PULSE) }
    var exportPayload by remember { mutableStateOf<ExportPayload?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    val pulseState by viewModel.pulseState.collectAsStateWithLifecycle()
    val loopState by viewModel.loopState.collectAsStateWithLifecycle()
    val touchPadState by viewModel.touchPadState.collectAsStateWithLifecycle()
    val functionState by viewModel.functionState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val savedLoops by viewModel.savedLoops.collectAsStateWithLifecycle()
    val savedFunctions by viewModel.savedFunctions.collectAsStateWithLifecycle()
    val libraryPresets by viewModel.libraryPresets.collectAsStateWithLifecycle()

    // Stop active motors and return to Pulse tab when pressing Back on secondary tabs
    BackHandler(enabled = currentTab != HapticTab.PULSE) {
        viewModel.stopAllVibration()
        currentTab = HapticTab.PULSE
    }

    // Zero-permission SAF file export launcher
    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val payload = exportPayload
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "已导出 JSON 文件：${payload.fileName}", Toast.LENGTH_SHORT).show()
                exportPayload = null
            }.onFailure {
                Toast.makeText(context, "导出失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Zero-permission SAF file import launcher
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                Toast.makeText(context, "无法读取所选 JSON 文件", Toast.LENGTH_SHORT).show()
            } else {
                viewModel.importFromJson(raw) { ok, message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    if (ok) showImportDialog = false
                }
            }
        }
    }

    fun selectTab(tab: HapticTab) {
        if (tab != currentTab) {
            viewModel.stopAllVibration()
            currentTab = tab
        }
    }

    fun openExport(title: String, rawBaseName: String, json: String) {
        val safeBase = rawBaseName.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .ifEmpty { "haptic_config" }
            .take(32)
        exportPayload = ExportPayload(
            title = title,
            fileName = "${safeBase}.json",
            json = json,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = InstrumentSurface,
                        tonalElevation = 2.dp,
                    ) {
                        HapticTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalOrange,
                                    selectedTextColor = SignalOrange,
                                    indicatorColor = SignalOrangeDim,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = InstrumentSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        HapticTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SignalOrange,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = SignalOrangeDim,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        HapticTab.PULSE -> PulseScreen(
                            state = pulseState,
                            hasVibrator = viewModel.hasVibrator,
                            hasAmplitudeControl = viewModel.hasAmplitudeControl,
                            onAmplitudeChange = viewModel::setPulseAmplitude,
                            onDurationChange = viewModel::setPulseTapDuration,
                            onPressDown = viewModel::onPulsePressDown,
                            onLongPressStart = viewModel::onPulseLongPressStart,
                            onRelease = viewModel::onPulseRelease,
                        )
                        HapticTab.LOOP -> LoopScreen(
                            state = loopState,
                            savedLoops = savedLoops,
                            onNameChange = viewModel::updateLoopName,
                            onAddNode = viewModel::addLoopNode,
                            onUpdateNode = viewModel::updateLoopNode,
                            onRemoveNode = viewModel::removeLoopNode,
                            onClearEditor = viewModel::clearLoopEditor,
                            onSaveLoop = viewModel::saveCurrentLoop,
                            onTogglePlayCurrent = viewModel::togglePlayCurrentLoop,
                            onTogglePlaySaved = viewModel::togglePlaySavedLoop,
                            onLoadSaved = viewModel::loadLoopPreset,
                            onDeleteSaved = viewModel::deleteLoopPreset,
                            onPublishCurrentToLibrary = { viewModel.publishCurrentLoopToLibrary() },
                            onPublishSavedToLibrary = viewModel::publishSavedLoopToLibrary,
                            onExportCurrentJson = {
                                openExport(
                                    title = "导出震动循环 JSON",
                                    rawBaseName = loopState.name.ifBlank { "haptic_loop" },
                                    json = viewModel.buildCurrentLoopJson(),
                                )
                            },
                            onExportSavedJson = { preset ->
                                openExport(
                                    title = "导出「${preset.name}」",
                                    rawBaseName = preset.name,
                                    json = viewModel.buildSavedLoopJson(preset),
                                )
                            },
                            onOpenImportJson = { showImportDialog = true },
                        )
                        HapticTab.TOUCH_PAD -> TouchPadScreen(
                            state = touchPadState,
                            onTouchChanged = viewModel::onTouchPadChanged,
                            onTouchRelease = viewModel::onTouchPadRelease,
                        )
                        HapticTab.FUNCTION -> FunctionScreen(
                            state = functionState,
                            savedFunctions = savedFunctions,
                            onNameChange = viewModel::updateFunctionName,
                            onExpressionChange = viewModel::updateFunctionExpression,
                            onApplyBuiltInPreset = viewModel::applyBuiltInFunctionPreset,
                            onRangeChange = viewModel::updateFunctionRange,
                            onSpeedChange = viewModel::updateFunctionSpeed,
                            onLoopModeChange = viewModel::setFunctionLoopMode,
                            onToggleRunCurrent = viewModel::toggleRunCurrentFunction,
                            onToggleRunSaved = viewModel::toggleRunSavedFunction,
                            onDragCursor = viewModel::onFunctionLineDrag,
                            onDragCursorEnd = viewModel::onFunctionLineDragEnd,
                            onSaveFunction = viewModel::saveCurrentFunction,
                            onLoadSaved = viewModel::loadFunctionPreset,
                            onDeleteSaved = viewModel::deleteFunctionPreset,
                            onPublishCurrentToLibrary = { viewModel.publishCurrentFunctionToLibrary() },
                            onPublishSavedToLibrary = viewModel::publishSavedFunctionToLibrary,
                            onExportCurrentJson = {
                                openExport(
                                    title = "导出震动函数 JSON",
                                    rawBaseName = functionState.name.ifBlank { "haptic_function" },
                                    json = viewModel.buildCurrentFunctionJson(),
                                )
                            },
                            onExportSavedJson = { preset ->
                                openExport(
                                    title = "导出「${preset.name}」",
                                    rawBaseName = preset.name,
                                    json = viewModel.buildSavedFunctionJson(preset),
                                )
                            },
                            onOpenImportJson = { showImportDialog = true },
                            onStopPlayback = viewModel::stopFunctionPlayback,
                        )
                        HapticTab.LIBRARY -> LibraryScreen(
                            state = libraryState,
                            presets = libraryPresets,
                            onFilterChange = viewModel::setLibraryFilter,
                            onTogglePreview = viewModel::togglePreviewLibraryPreset,
                            onApplyPreset = { preset ->
                                viewModel.applyLibraryPresetToEditor(preset) { kind ->
                                    currentTab = if (kind == LibraryKind.LOOP) HapticTab.LOOP else HapticTab.FUNCTION
                                }
                            },
                            onExportPresetJson = { preset ->
                                openExport(
                                    title = "导出「${preset.title}」",
                                    rawBaseName = preset.title,
                                    json = viewModel.buildLibraryPresetJson(preset),
                                )
                            },
                            onDeletePreset = viewModel::deleteLibraryPreset,
                            onOpenImportJson = { showImportDialog = true },
                            onExportFullBackup = {
                                openExport(
                                    title = "导出全部震动配置备份",
                                    rawBaseName = "haptic_lab_backup",
                                    json = viewModel.buildFullBackupJson(),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    // Export JSON Dialog
    exportPayload?.let { payload ->
        JsonExportDialog(
            title = payload.title,
            jsonContent = payload.json,
            onDismiss = { exportPayload = null },
            onSaveToFile = { exportFileLauncher.launch(payload.fileName) },
            onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("HapticLab JSON", payload.json))
                Toast.makeText(context, "已复制 JSON 到剪贴板", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, payload.title)
                    putExtra(Intent.EXTRA_TEXT, payload.json)
                }
                context.startActivity(Intent.createChooser(sendIntent, "分享震动配置"))
            },
        )
    }

    // Import JSON Dialog
    if (showImportDialog) {
        JsonImportDialog(
            onDismiss = { showImportDialog = false },
            onPickFile = {
                importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onImportText = { raw, onError ->
                viewModel.importFromJson(raw) { ok, message ->
                    if (ok) {
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        showImportDialog = false
                    } else {
                        onError(message)
                    }
                }
            },
        )
    }
}
