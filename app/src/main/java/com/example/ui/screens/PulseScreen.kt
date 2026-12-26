package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.GridLine
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.PulseGold
import com.example.ui.theme.ScopeCyan
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangeDim
import com.example.ui.theme.SignalOrangeGlow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PulseUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PulseScreen(
    state: PulseUiState,
    hasVibrator: Boolean,
    hasAmplitudeControl: Boolean,
    onAmplitudeChange: (Int) -> Unit,
    onDurationChange: (Long) -> Unit,
    onPressDown: () -> Unit,
    onLongPressStart: () -> Unit,
    onRelease: () -> Unit,
) {
    val percent = ((state.amplitude / 255f) * 100f).roundToInt()
    val buttonScale by animateFloatAsState(
        targetValue = if (state.isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "pulse_button_scale",
    )
    val infinite = rememberInfiniteTransition(label = "pulse_waves")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (1100 - (percent * 5)).coerceIn(480, 1100),
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionHeader(
                title = "脉冲控制台",
                subtitle = "点按触发单次震动 · 长按持续输出直至松手",
                trailing = {
                    TelemetryBadge(
                        label = when {
                            !hasVibrator -> "无马达"
                            state.isLongHolding -> "持续震动"
                            state.isPressed -> "脉冲触发"
                            else -> "待机就绪"
                        },
                        accent = if (state.isLongHolding) SignalOrange else if (state.isPressed) PulseGold else ScopeCyan,
                        isActive = state.isPressed,
                    )
                },
            )

            // Hero interactive trigger pad with concentric ripple visualizer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = 86.dp.toPx()
                    val maxRadius = minOf(size.width, size.height) * 0.48f

                    // Precision outer reticle ring
                    drawCircle(
                        color = GridLine.copy(alpha = 0.7f),
                        radius = maxRadius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = GridLine.copy(alpha = 0.45f),
                        radius = (baseRadius + maxRadius) / 2f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Animated energy waves while pressed/holding
                    if (state.isPressed) {
                        val ringCount = if (state.isLongHolding) 3 else 2
                        for (i in 0 until ringCount) {
                            val progress = (wavePhase + i.toFloat() / ringCount) % 1f
                            val radius = baseRadius + progress * (maxRadius - baseRadius)
                            val alpha = (1f - progress) * (0.28f + 0.5f * (state.amplitude / 255f))
                            drawCircle(
                                color = SignalOrange.copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = (3.5f - progress * 2.2f).dp.toPx()),
                            )
                        }
                    }

                    // Soft radial core glow
                    val glowRadius = baseRadius * (1.25f + (state.amplitude / 255f) * 0.35f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SignalOrange.copy(alpha = if (state.isPressed) 0.42f else 0.14f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = center,
                    )
                }

                // Actual press-and-hold tactile button
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .scale(buttonScale)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.radialGradient(
                                colors = if (state.isPressed) {
                                    listOf(SignalOrangeGlow, SignalOrange, Color(0xFFD64B12))
                                } else {
                                    listOf(PanelElevated, Color(0xFF171E2A))
                                }
                            )
                        )
                        .border(
                            width = if (state.isPressed) 2.5.dp else 1.5.dp,
                            color = if (state.isPressed) PulseGold else SignalOrange.copy(alpha = 0.65f),
                            shape = CircleShape,
                        )
                        .semantics { contentDescription = "震动触发按键，点按震动一次，长按持续震动" }
                        .testTag("pulse_trigger_button")
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                onPressDown()

                                var released = false
                                val holdJob = scope.launch {
                                    delay(240L)
                                    if (!released) {
                                        onLongPressStart()
                                    }
                                }

                                // Wait until the pointer goes up or leaves
                                try {
                                    while (!released) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            released = true
                                        }
                                    }
                                } finally {
                                    released = true
                                    holdJob.cancel()
                                    onRelease()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = if (state.isPressed) ObsidianBg else SignalOrange,
                            modifier = Modifier.size(38.dp),
                        )
                        Text(
                            text = if (state.isLongHolding) "持续震动中" else if (state.isPressed) "触发中" else "按住 / 点按",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.isPressed) ObsidianBg else TextPrimary,
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isPressed) ObsidianBg.copy(alpha = 0.85f) else TextSecondary,
                        )
                    }
                }
            }

            // Strength control card
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = "震动强度",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (hasAmplitudeControl) "硬件支持 256 级线性振幅控制" else "当前设备使用兼容脉冲模式",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    Text(
                        text = "${state.amplitude}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = SignalOrange,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Slider(
                    value = state.amplitude.toFloat(),
                    onValueChange = { onAmplitudeChange(it.roundToInt()) },
                    valueRange = 1f..255f,
                    modifier = Modifier.testTag("pulse_strength_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = SignalOrange,
                        activeTrackColor = SignalOrange,
                        inactiveTrackColor = GridLine,
                    ),
                )

                Spacer(modifier = Modifier.height(6.dp))

                val presets = listOf("轻柔" to 64, "均衡" to 140, "强劲" to 210, "满载" to 255)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (label, amp) ->
                        val selected = kotlin.math.abs(state.amplitude - amp) <= 5
                        FilterChip(
                            selected = selected,
                            onClick = { onAmplitudeChange(amp) },
                            label = {
                                Text(
                                    text = label,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pulse_preset_$amp"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalOrangeDim,
                                selectedLabelColor = SignalOrangeGlow,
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

            // Single-tap duration & telemetry card
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "单次点按时长",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${state.tapDurationMs} ms",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                        color = ScopeCyan,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = state.tapDurationMs.toFloat(),
                    onValueChange = { onDurationChange(it.roundToInt().toLong()) },
                    valueRange = 20f..300f,
                    modifier = Modifier.testTag("pulse_duration_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = ScopeCyan,
                        activeTrackColor = ScopeCyan,
                        inactiveTrackColor = GridLine,
                    ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "累计触发 ${state.pulseCounter} 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = "长按判定阈值 240 ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
