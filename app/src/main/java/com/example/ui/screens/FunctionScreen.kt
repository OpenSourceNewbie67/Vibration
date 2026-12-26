package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FunctionPreset
import com.example.haptic.SafeExpression
import com.example.ui.components.FunctionCurveThumb
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GridLine
import com.example.ui.theme.GridLineSubtle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PulseGold
import com.example.ui.theme.ScopeCyan
import com.example.ui.theme.ScopeCyanDim
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.FunctionEditorUiState
import kotlin.math.roundToInt

@Composable
fun FunctionScreen(
    state: FunctionEditorUiState,
    savedFunctions: List<FunctionPreset>,
    onNameChange: (String) -> Unit,
    onExpressionChange: (String) -> Unit,
    onApplyBuiltInPreset: (String, String, Float, Float, Float) -> Unit,
    onRangeChange: (Float, Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onLoopModeChange: (Boolean) -> Unit,
    onToggleRunCurrent: () -> Unit,
    onToggleRunSaved: (FunctionPreset) -> Unit,
    onDragCursor: (Float) -> Unit,
    onDragCursorEnd: () -> Unit,
    onSaveFunction: () -> Unit,
    onLoadSaved: (FunctionPreset) -> Unit,
    onDeleteSaved: (FunctionPreset) -> Unit,
    onPublishCurrentToLibrary: () -> Unit,
    onPublishSavedToLibrary: (FunctionPreset) -> Unit,
    onExportCurrentJson: () -> Unit,
    onExportSavedJson: (FunctionPreset) -> Unit,
    onOpenImportJson: () -> Unit,
    onStopPlayback: () -> Unit,
) {
    DisposableEffect(Unit) {
        onDispose { onStopPlayback() }
    }

    val isCurrentRunning = state.isRunning && state.runningPresetId == null
    val intensityPct = (state.currentIntensity * 100f).roundToInt()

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
                    title = "震动函数",
                    subtitle = "竖线与曲线交点即实时强度 · 可自动平移或手指拖拽",
                    trailing = {
                        Row {
                            IconButton(
                                onClick = onOpenImportJson,
                                modifier = Modifier.testTag("function_import_json_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileUpload,
                                    contentDescription = "导入 JSON 配置",
                                    tint = ScopeCyan,
                                )
                            }
                            IconButton(
                                onClick = onExportCurrentJson,
                                modifier = Modifier.testTag("function_export_json_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = "导出当前函数为 JSON",
                                    tint = SignalOrange,
                                )
                            }
                        }
                    },
                )
            }

            // Interactive function plot with draggable vertical scanline
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelemetryBadge(
                            label = "x=${String.format("%.2f", state.cursorX)} · y=${String.format("%.2f", state.currentRawY)}",
                            accent = if (state.isRunning || state.isDraggingLine) PulseGold else ScopeCyan,
                            isActive = state.isRunning || state.isDraggingLine,
                        )
                        TelemetryBadge(
                            label = "强度 $intensityPct%",
                            accent = SignalOrange,
                            isActive = state.currentIntensity > 0.02f && (state.isRunning || state.isDraggingLine),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FunctionGraphCanvas(
                        expression = state.parsedExpression,
                        xStart = state.xStart,
                        xEnd = state.xEnd,
                        cursorX = state.cursorX,
                        isInteractiveActive = state.isRunning || state.isDraggingLine,
                        onDragX = onDragCursor,
                        onDragEnd = onDragCursorEnd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .testTag("function_graph_canvas"),
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "提示：直接左右拖拽图中金色竖线，即可实时试震任意位置。",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Single choice run mode (once vs loop)
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("function_mode_selector"),
                    ) {
                        SegmentedButton(
                            selected = !state.isLoop,
                            onClick = { onLoopModeChange(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text("单次运行")
                        }
                        SegmentedButton(
                            selected = state.isLoop,
                            onClick = { onLoopModeChange(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text("循环运行")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onToggleRunCurrent,
                            enabled = state.parsedExpression != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("function_preview_run_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCurrentRunning) ErrorCoral else SignalOrange,
                            ),
                        ) {
                            Icon(
                                imageVector = if (isCurrentRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isCurrentRunning) "停止预览" else "预览运行")
                        }
                        Button(
                            onClick = onSaveFunction,
                            enabled = state.parsedExpression != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("function_save_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ScopeCyan),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("自动保存", color = ObsidianBg)
                        }
                    }

                    AnimatedVisibility(visible = state.statusMessage != null) {
                        Surface(
                            color = PanelElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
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

            // Expression input & safe preset chips card
            item {
                StudioCard {
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = onNameChange,
                        label = { Text("函数名称") },
                        placeholder = { Text("例如：柔和潮汐、弹簧余波") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("function_name_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = state.expressionInput,
                        onValueChange = onExpressionChange,
                        label = { Text("安全函数表达式 y = f(x)") },
                        placeholder = { Text("例如：0.5*sin(x)+0.5") },
                        isError = state.validationError != null,
                        supportingText = {
                            Text(
                                text = state.validationError
                                    ?: "输出自动钳制在 [0, 1] 强度区间，防爆增长与除零异常",
                                color = if (state.validationError != null) ErrorCoral else TextSecondary,
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("function_expression_input"),
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "快捷符号插入",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val quickTokens = listOf("sin(x)", "cos(x)", "abs(", "sqrt(", "exp(-x/3)", "sq(x)", "tri(x)", "saw(x)", "0.5+", "^2")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickTokens.forEach { token ->
                            AssistChip(
                                onClick = { onExpressionChange(state.expressionInput + token) },
                                label = {
                                    Text(
                                        text = token,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = PanelElevated,
                                    labelColor = ScopeCyan,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "安全预设函数（一键导入）",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafeExpression.BUILT_IN_PRESETS.forEach { preset ->
                            val selected = state.expressionInput == preset.expression
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onApplyBuiltInPreset(
                                        preset.name,
                                        preset.expression,
                                        preset.xStart,
                                        preset.xEnd,
                                        preset.speed,
                                    )
                                },
                                label = { Text(preset.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ScopeCyanDim,
                                    selectedLabelColor = ScopeCyan,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Range & speed sliders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "X 轴范围",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "[${String.format("%.1f", state.xStart)}, ${String.format("%.1f", state.xEnd)}]",
                            style = MaterialTheme.typography.labelMedium,
                            color = ScopeCyan,
                        )
                    }
                    RangeSlider(
                        value = state.xStart..state.xEnd,
                        onValueChange = { range ->
                            val start = range.start
                            val end = maxOf(range.endInclusive, start + 0.5f)
                            onRangeChange(start, end)
                        },
                        valueRange = -4f..12f,
                        modifier = Modifier.testTag("function_range_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = ScopeCyan,
                            activeTrackColor = ScopeCyan,
                            inactiveTrackColor = GridLine,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "扫描速度",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${String.format("%.1f", state.speed)} x/秒",
                            style = MaterialTheme.typography.labelMedium,
                            color = PulseGold,
                        )
                    }
                    Slider(
                        value = state.speed,
                        onValueChange = onSpeedChange,
                        valueRange = 0.2f..6f,
                        modifier = Modifier.testTag("function_speed_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = PulseGold,
                            activeTrackColor = PulseGold,
                            inactiveTrackColor = GridLine,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onPublishCurrentToLibrary,
                            modifier = Modifier.testTag("function_publish_library_button"),
                        ) {
                            Icon(Icons.Outlined.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("收录到预设库")
                        }
                    }
                }
            }

            // Saved Functions List
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "已保存函数 (${savedFunctions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }

            if (savedFunctions.isEmpty()) {
                item {
                    StudioCard {
                        Text(
                            text = "还没有已保存的函数。输入合法函数并命名后点击「自动保存」即可保留。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                items(items = savedFunctions, key = { it.id }) { preset ->
                    SavedFunctionItemCard(
                        preset = preset,
                        isRunning = state.isRunning && state.runningPresetId == preset.id,
                        onToggleRun = { onToggleRunSaved(preset) },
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
private fun FunctionGraphCanvas(
    expression: SafeExpression?,
    xStart: Float,
    xEnd: Float,
    cursorX: Float,
    isInteractiveActive: Boolean,
    onDragX: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    val span = (xEnd - xStart).coerceAtLeast(0.5f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBg)
            .border(
                width = 1.dp,
                color = if (isInteractiveActive) PulseGold.copy(alpha = 0.7f) else GridLine,
                shape = RoundedCornerShape(14.dp),
            )
            .pointerInput(xStart, xEnd, expression) {
                if (expression == null) return@pointerInput
                val leftPad = 34.dp.toPx()
                val rightPad = 14.dp.toPx()
                fun mapX(px: Float): Float {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val t = ((px - leftPad) / plotW).coerceIn(0f, 1f)
                    return xStart + t * (xEnd - xStart)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onDragX(mapX(down.position.x))
                    try {
                        var active = true
                        while (active) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                active = false
                            } else {
                                change.consume()
                                onDragX(mapX(change.position.x))
                            }
                        }
                    } finally {
                        onDragEnd()
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val leftPad = 34.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 16.dp.toPx()
            val bottomPad = 26.dp.toPx()
            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val bottomY = size.height - bottomPad

            // Display safe intensity zone [0, 1] directly
            val tickStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                color = TextSecondary,
            )

            for (i in 0..4) {
                val t = i / 4f
                val gy = bottomY - plotH * t
                val gx = leftPad + plotW * t
                drawLine(
                    color = if (i == 0 || i == 4) GridLine else GridLineSubtle,
                    start = Offset(leftPad, gy),
                    end = Offset(leftPad + plotW, gy),
                    strokeWidth = 1.dp.toPx(),
                )
                drawLine(
                    color = GridLineSubtle,
                    start = Offset(gx, topPad),
                    end = Offset(gx, bottomY),
                    strokeWidth = 1.dp.toPx(),
                )
                if (i == 0 || i == 2 || i == 4) {
                    val yLabel = textMeasurer.measure(String.format("%.1f", t), tickStyle)
                    drawText(
                        yLabel,
                        topLeft = Offset(leftPad - yLabel.size.width - 5.dp.toPx(), gy - yLabel.size.height / 2f),
                    )
                    val xLabel = textMeasurer.measure(String.format("%.1f", xStart + span * t), tickStyle)
                    drawText(
                        xLabel,
                        topLeft = Offset(gx - xLabel.size.width / 2f, bottomY + 5.dp.toPx()),
                    )
                }
            }

            if (expression != null) {
                val steps = 120
                val curvePath = Path()
                val fillPath = Path()
                fillPath.moveTo(leftPad, bottomY)
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = xStart + span * t
                    val yClamped = expression.evaluateIntensity(x.toDouble())
                    val px = leftPad + t * plotW
                    val py = bottomY - yClamped * plotH
                    if (i == 0) {
                        curvePath.moveTo(px, py)
                    } else {
                        curvePath.lineTo(px, py)
                    }
                    fillPath.lineTo(px, py)
                }
                fillPath.lineTo(leftPad + plotW, bottomY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(ScopeCyan.copy(alpha = 0.28f), Color.Transparent),
                        startY = topPad,
                        endY = bottomY,
                    ),
                )
                drawPath(
                    path = curvePath,
                    color = ScopeCyan,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )

                // Draggable vertical cursor line & intersection dot
                val cursorT = ((cursorX - xStart) / span).coerceIn(0f, 1f)
                val lineX = leftPad + cursorT * plotW
                val cursorYNorm = expression.evaluateIntensity(cursorX.toDouble())
                val intersectY = bottomY - cursorYNorm * plotH

                drawLine(
                    color = PulseGold,
                    start = Offset(lineX, topPad - 4.dp.toPx()),
                    end = Offset(lineX, bottomY + 4.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                )
                // Handle knob at top
                drawCircle(
                    color = PulseGold,
                    radius = 5.dp.toPx(),
                    center = Offset(lineX, topPad - 4.dp.toPx()),
                )
                // Glowing intersection marker
                drawCircle(
                    color = SignalOrange.copy(alpha = 0.35f),
                    radius = (10f + cursorYNorm * 10f).dp.toPx(),
                    center = Offset(lineX, intersectY),
                )
                drawCircle(
                    color = SignalOrange,
                    radius = 6.dp.toPx(),
                    center = Offset(lineX, intersectY),
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 2.5.dp.toPx(),
                    center = Offset(lineX, intersectY),
                )
            }
        }
    }
}

@Composable
private fun SavedFunctionItemCard(
    preset: FunctionPreset,
    isRunning: Boolean,
    onToggleRun: () -> Unit,
    onLoad: () -> Unit,
    onPublish: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    StudioCard(
        borderColor = if (isRunning) SignalOrange else BorderHairline,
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
                    text = "y = ${preset.expression} · ${if (preset.isLoop) "循环" else "单次"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = ScopeCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onToggleRun,
                modifier = Modifier.testTag("saved_function_run_${preset.id}"),
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = if (isRunning) "停止运行" else "运行函数",
                    tint = if (isRunning) ErrorCoral else SignalOrange,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        FunctionCurveThumb(
            expression = preset.expression,
            xStart = preset.xStart,
            xEnd = preset.xEnd,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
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
                modifier = Modifier.testTag("saved_function_delete_${preset.id}"),
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除函数", tint = ErrorCoral)
            }
        }
    }
}
