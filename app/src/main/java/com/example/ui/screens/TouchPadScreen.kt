package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.GridLine
import com.example.ui.theme.GridLineSubtle
import com.example.ui.theme.InstrumentSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PulseGold
import com.example.ui.theme.ScopeCyan
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TouchPadUiState
import kotlin.math.roundToInt

private data class TrailPoint(val normX: Float, val normY: Float)

@Composable
fun TouchPadScreen(
    state: TouchPadUiState,
    onTouchChanged: (Float, Float) -> Unit,
    onTouchRelease: () -> Unit,
) {
    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    val trail = remember { mutableStateListOf<TrailPoint>() }

    DisposableEffect(Unit) {
        onDispose { onTouchRelease() }
    }

    val intensityPercent = (state.intensity * 100f).roundToInt()
    val freqLabel = String.format("%.1f Hz", state.frequencyHz)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Compact HUD header so the XY pad dominates almost the entire screen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "第一象限触控板",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Text(
                    text = "X 轴强度 · Y 轴频率 · 滑到哪震到哪",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryBadge(
                    label = "X $intensityPercent%",
                    accent = SignalOrange,
                    isActive = state.isTouching,
                )
                TelemetryBadge(
                    label = "Y $freqLabel",
                    accent = ScopeCyan,
                    isActive = state.isTouching,
                )
            }
        }

        // Almost full-screen interactive First Quadrant Coordinate Pad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(InstrumentSurface)
                .border(
                    width = if (state.isTouching) 1.5.dp else 1.dp,
                    color = if (state.isTouching) SignalOrange.copy(alpha = 0.7f) else BorderHairline,
                    shape = RoundedCornerShape(22.dp),
                )
                .testTag("xy_touch_pad")
                .pointerInput(Unit) {
                    val leftPadPx = 40.dp.toPx()
                    val rightPadPx = 18.dp.toPx()
                    val topPadPx = 24.dp.toPx()
                    val bottomPadPx = 34.dp.toPx()

                    fun mapPosition(pos: Offset): Pair<Float, Float> {
                        val plotW = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                        val plotH = (size.height - topPadPx - bottomPadPx).coerceAtLeast(1f)
                        val nx = ((pos.x - leftPadPx) / plotW).coerceIn(0f, 1f)
                        val ny = (1f - (pos.y - topPadPx) / plotH).coerceIn(0f, 1f)
                        return nx to ny
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        trail.clear()
                        val (sx, sy) = mapPosition(down.position)
                        trail.add(TrailPoint(sx, sy))
                        onTouchChanged(sx, sy)

                        try {
                            var active = true
                            while (active) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    active = false
                                } else {
                                    change.consume()
                                    val (nx, ny) = mapPosition(change.position)
                                    if (trail.size > 26) trail.removeAt(0)
                                    trail.add(TrailPoint(nx, ny))
                                    onTouchChanged(nx, ny)
                                }
                            }
                        } finally {
                            onTouchRelease()
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftPad = 40.dp.toPx()
                val rightPad = 18.dp.toPx()
                val topPad = 24.dp.toPx()
                val bottomPad = 34.dp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val originX = leftPad
                val originY = size.height - bottomPad

                // Quadrant background subtle glow
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            ScopeCyan.copy(alpha = 0.06f),
                            ObsidianBg.copy(alpha = 0.35f),
                            SignalOrange.copy(alpha = 0.07f),
                        ),
                        start = Offset(originX, topPad),
                        end = Offset(originX + plotW, originY),
                    ),
                    topLeft = Offset(originX, topPad),
                    size = androidx.compose.ui.geometry.Size(plotW, plotH),
                )

                // Minor gridlines (10x10)
                val majorSteps = 4
                val minorSteps = 8
                for (i in 1..minorSteps) {
                    val t = i.toFloat() / minorSteps
                    val gx = originX + plotW * t
                    val gy = originY - plotH * t
                    val isMajor = i % 2 == 0
                    val lineColor = if (isMajor) GridLine else GridLineSubtle
                    val strokeW = if (isMajor) 1.dp.toPx() else 0.7.dp.toPx()
                    drawLine(lineColor, Offset(gx, topPad), Offset(gx, originY), strokeW)
                    drawLine(lineColor, Offset(originX, gy), Offset(originX + plotW, gy), strokeW)
                }

                // Axes with arrows (First Quadrant)
                drawLine(
                    color = ScopeCyan.copy(alpha = 0.9f),
                    start = Offset(originX, originY),
                    end = Offset(originX, topPad - 8.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = SignalOrange.copy(alpha = 0.9f),
                    start = Offset(originX, originY),
                    end = Offset(originX + plotW + 8.dp.toPx(), originY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // Y Arrowhead
                drawLine(
                    ScopeCyan,
                    Offset(originX, topPad - 8.dp.toPx()),
                    Offset(originX - 5.dp.toPx(), topPad),
                    2.dp.toPx(),
                )
                drawLine(
                    ScopeCyan,
                    Offset(originX, topPad - 8.dp.toPx()),
                    Offset(originX + 5.dp.toPx(), topPad),
                    2.dp.toPx(),
                )
                // X Arrowhead
                drawLine(
                    SignalOrange,
                    Offset(originX + plotW + 8.dp.toPx(), originY),
                    Offset(originX + plotW, originY - 5.dp.toPx()),
                    2.dp.toPx(),
                )
                drawLine(
                    SignalOrange,
                    Offset(originX + plotW + 8.dp.toPx(), originY),
                    Offset(originX + plotW, originY + 5.dp.toPx()),
                    2.dp.toPx(),
                )

                // Tick labels
                val tickStyle = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    color = TextSecondary,
                )
                for (i in 0..majorSteps) {
                    val t = i.toFloat() / majorSteps
                    val xLabel = "${(t * 100).roundToInt()}"
                    val xText = textMeasurer.measure(xLabel, tickStyle)
                    drawText(
                        xText,
                        topLeft = Offset(
                            originX + plotW * t - xText.size.width / 2f,
                            originY + 8.dp.toPx(),
                        ),
                    )
                    if (i > 0) {
                        val yVal = (1f + t * 39f).roundToInt()
                        val yText = textMeasurer.measure("${yVal}", tickStyle)
                        drawText(
                            yText,
                            topLeft = Offset(
                                originX - yText.size.width - 7.dp.toPx(),
                                originY - plotH * t - yText.size.height / 2f,
                            ),
                        )
                    }
                }

                // Axis title captions inside corners
                val xTitle = textMeasurer.measure(
                    "强度 %",
                    TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SignalOrange,
                    ),
                )
                drawText(
                    xTitle,
                    topLeft = Offset(originX + plotW - xTitle.size.width - 4.dp.toPx(), originY - xTitle.size.height - 6.dp.toPx()),
                )
                val yTitle = textMeasurer.measure(
                    "频率 Hz",
                    TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ScopeCyan,
                    ),
                )
                drawText(
                    yTitle,
                    topLeft = Offset(originX + 8.dp.toPx(), topPad + 2.dp.toPx()),
                )

                // Draw fading motion trail
                for (i in 1 until trail.size) {
                    val prev = trail[i - 1]
                    val curr = trail[i]
                    val alpha = (i.toFloat() / trail.size) * 0.65f
                    drawLine(
                        color = if (state.isTouching) PulseGold.copy(alpha = alpha) else ScopeCyan.copy(alpha = alpha * 0.4f),
                        start = Offset(originX + prev.normX * plotW, originY - prev.normY * plotH),
                        end = Offset(originX + curr.normX * plotW, originY - curr.normY * plotH),
                        strokeWidth = (1.5f + (i.toFloat() / trail.size) * 3f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Active crosshair and tactile energy beacon
                if (state.normX > 0f || state.normY > 0f || state.isTouching) {
                    val px = originX + state.normX * plotW
                    val py = originY - state.normY * plotH
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    drawLine(
                        color = SignalOrange.copy(alpha = if (state.isTouching) 0.7f else 0.25f),
                        start = Offset(px, originY),
                        end = Offset(px, topPad),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dash,
                    )
                    drawLine(
                        color = ScopeCyan.copy(alpha = if (state.isTouching) 0.7f else 0.25f),
                        start = Offset(originX, py),
                        end = Offset(originX + plotW, py),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dash,
                    )

                    if (state.isTouching) {
                        val glowR = (28f + state.intensity * 44f).dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(SignalOrange.copy(alpha = 0.55f), Color.Transparent),
                                center = Offset(px, py),
                                radius = glowR,
                            ),
                            radius = glowR,
                            center = Offset(px, py),
                        )
                        drawCircle(
                            color = PulseGold,
                            radius = (14f + state.intensity * 10f).dp.toPx(),
                            center = Offset(px, py),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = if (state.isTouching) TextPrimary else ScopeCyan.copy(alpha = 0.55f),
                        radius = 7.dp.toPx(),
                        center = Offset(px, py),
                    )
                }
            }

            if (!state.isTouching) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBg.copy(alpha = 0.72f))
                        .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "在此区域任意滑动控制震动\n向右增强 · 向上加快频率 · 松手即停",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}
