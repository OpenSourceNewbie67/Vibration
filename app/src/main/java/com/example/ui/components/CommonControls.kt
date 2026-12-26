package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LoopNode
import com.example.haptic.ParseResult
import com.example.haptic.SafeExpression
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
import com.example.ui.theme.TextSecondary

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = InstrumentSurface,
    borderColor: Color = BorderHairline,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun TelemetryBadge(
    label: String,
    accent: Color,
    isActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (isActive) accent.copy(alpha = 0.16f) else PanelElevated)
            .border(1.dp, if (isActive) accent.copy(alpha = 0.55f) else BorderHairline, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isActive) accent else TextSecondary.copy(alpha = 0.45f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActive) accent else TextSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Proportional timeline bar visualizer for a vibration loop. */
@Composable
fun LoopWaveformBar(
    nodes: List<LoopNode>,
    activeNodeIndex: Int = -1,
    activeNodeProgress: Float = 0f,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, GridLine, RoundedCornerShape(12.dp))
    ) {
        if (nodes.isEmpty()) return@Canvas
        val pad = 8.dp.toPx()
        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
        val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
        val totalMs = nodes.sumOf { it.durationMs }.coerceAtLeast(1L).toFloat()

        // Baseline
        drawLine(
            color = GridLine,
            start = Offset(pad, size.height - pad),
            end = Offset(size.width - pad, size.height - pad),
            strokeWidth = 1.dp.toPx(),
        )

        var cursorX = pad
        nodes.forEachIndexed { index, node ->
            val segW = (node.durationMs / totalMs) * usableW
            val gap = if (segW > 8f) 2.5.dp.toPx() else 1.dp.toPx()
            val barW = (segW - gap).coerceAtLeast(2f)
            val isActive = index == activeNodeIndex
            val ampRatio = (node.amplitude / 255f).coerceIn(0f, 1f)

            if (ampRatio <= 0.01f) {
                // Rest segment marker
                drawLine(
                    color = if (isActive) PulseGold else GridLine.copy(alpha = 0.8f),
                    start = Offset(cursorX, size.height - pad),
                    end = Offset(cursorX + barW, size.height - pad),
                    strokeWidth = if (isActive) 3.dp.toPx() else 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            } else {
                val barH = (ampRatio * usableH).coerceAtLeast(6.dp.toPx())
                val topY = size.height - pad - barH
                drawRoundRect(
                    color = if (isActive) SignalOrange else SignalOrange.copy(alpha = 0.45f + ampRatio * 0.4f),
                    topLeft = Offset(cursorX, topY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }

            if (isActive) {
                val playheadX = cursorX + segW * activeNodeProgress.coerceIn(0f, 1f)
                drawLine(
                    color = PulseGold,
                    start = Offset(playheadX, pad * 0.6f),
                    end = Offset(playheadX, size.height - pad * 0.6f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            cursorX += segW
        }
    }
}

/** Compact curve preview thumbnail for function presets in the library or list. */
@Composable
fun FunctionCurveThumb(
    expression: String,
    xStart: Float,
    xEnd: Float,
    modifier: Modifier = Modifier,
    curveColor: Color = ScopeCyan,
) {
    val parsed = remember(expression) {
        (SafeExpression.parse(expression) as? ParseResult.Valid)?.expression
    }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, GridLine, RoundedCornerShape(12.dp))
    ) {
        val pad = 8.dp.toPx()
        val w = (size.width - pad * 2f).coerceAtLeast(1f)
        val h = (size.height - pad * 2f).coerceAtLeast(1f)

        // Subtle center guide
        drawLine(
            color = GridLine.copy(alpha = 0.55f),
            start = Offset(pad, size.height - pad),
            end = Offset(size.width - pad, size.height - pad),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = GridLine.copy(alpha = 0.35f),
            start = Offset(pad, pad + h * 0.5f),
            end = Offset(size.width - pad, pad + h * 0.5f),
            strokeWidth = 1.dp.toPx(),
        )

        if (parsed == null) return@Canvas
        val span = (xEnd - xStart).coerceAtLeast(0.5f)
        val steps = 48
        val path = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = xStart + span * t
            val yNorm = parsed.evaluateIntensity(x.toDouble())
            val px = pad + t * w
            val py = pad + (1f - yNorm) * h
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/** Dialog displaying exported JSON with copy, share, and save-as-file actions. */
@Composable
fun JsonExportDialog(
    title: String,
    jsonContent: String,
    onDismiss: () -> Unit,
    onSaveToFile: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = InstrumentSurface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "可保存为 JSON 文件备份，或复制分享给安装了震动工坊的朋友。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .border(1.dp, GridLine, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = jsonContent,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        ),
                        color = ScopeCyan,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_copy_json_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复制")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_share_json_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("分享")
                    }
                }
                Button(
                    onClick = onSaveToFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_save_file_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("导出为 JSON 文件")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

/** Dialog supporting importing JSON either by picking a file or pasting JSON text. */
@Composable
fun JsonImportDialog(
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onImportText: (String, (String) -> Unit) -> Unit,
) {
    var pastedText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = InstrumentSurface,
        title = {
            Text(
                text = "导入震动配置 (JSON)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onPickFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_pick_file_button"),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("从手机选择 JSON 文件")
                }
                Text(
                    text = "或者直接粘贴收到的 JSON 配置内容：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = {
                        pastedText = it
                        errorText = null
                    },
                    placeholder = {
                        Text(
                            text = "{\"type\": \"loop\", \"name\": \"...\", \"nodes\": [...]}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 180.dp)
                        .testTag("import_json_text_field"),
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorCoral,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onImportText(pastedText) { err ->
                        errorText = err
                    }
                },
                modifier = Modifier.testTag("import_confirm_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ScopeCyan),
            ) {
                Text("验证并导入", color = ObsidianBg)
            }
        },
    )
}
