package com.example.haptic

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Hardware vibration engine wrapping Android Vibrator / VibratorManager.
 * Supports amplitude control with graceful fallback for motors without variable amplitude.
 */
class HapticEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    val hasVibrator: Boolean
        get() = vibrator?.hasVibrator() == true

    val hasAmplitudeControl: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.hasAmplitudeControl() == true
        } else {
            false
        }

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var continuousJob: Job? = null
    private var frequencyJob: Job? = null

    /** Single tactile pulse with strength in [0..255] and duration in milliseconds. */
    fun pulseOnce(amplitude: Int, durationMs: Long = 55L) {
        val amp = amplitude.coerceIn(0, 255)
        if (amp <= 0 || !hasVibrator) {
            cancelHardware()
            return
        }
        val safeDuration = durationMs.coerceIn(10L, 5000L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (hasAmplitudeControl) {
                VibrationEffect.createOneShot(safeDuration, amp)
            } else {
                VibrationEffect.createOneShot(safeDuration, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator?.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(safeDuration)
        }
    }

    /**
     * Drives continuous vibration until [stopAll] is called.
     * Uses repeating waveform chunks to stay alive across OEM motor duration caps.
     */
    fun startContinuous(amplitude: Int) {
        stopAll()
        val amp = amplitude.coerceIn(0, 255)
        if (amp <= 0 || !hasVibrator) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effectiveAmp = if (hasAmplitudeControl) amp else VibrationEffect.DEFAULT_AMPLITUDE
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0L, 1200L),
                intArrayOf(0, effectiveAmp),
                0,
            )
            vibrator?.vibrate(effect)
        } else {
            continuousJob = engineScope.launch {
                while (isActive) {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(500L)
                    delay(480L)
                }
            }
        }
    }

    /**
     * Real-time modulated pulse for TouchPad (X = intensity 0..1, Y = frequency Hz 1..40).
     * Lower Y produces sparse tactile thumps; higher Y drives rapid continuous buzzing.
     */
    @Volatile private var padIntensity: Float = 0f
    @Volatile private var padFrequencyHz: Float = 1f
    @Volatile private var padActive: Boolean = false

    fun updateTouchPad(intensity: Float, frequencyHz: Float) {
        padIntensity = intensity.coerceIn(0f, 1f)
        padFrequencyHz = frequencyHz.coerceIn(1f, 40f)
        if (padIntensity <= 0.01f) {
            padActive = false
            cancelHardware()
            return
        }
        if (!padActive) {
            padActive = true
            startTouchPadLoop()
        }
    }

    private fun startTouchPadLoop() {
        frequencyJob?.cancel()
        frequencyJob = engineScope.launch {
            while (isActive && padActive) {
                val intensity = padIntensity
                val freq = padFrequencyHz
                if (intensity <= 0.01f) {
                    cancelHardware()
                    delay(24L)
                    continue
                }
                val amp = (intensity * 255f).roundToInt().coerceIn(1, 255)
                if (freq >= 28f) {
                    // High frequency zone: smooth continuous motor buzz updated rapidly
                    pulseOnce(amp, 65L)
                    delay(45L)
                } else {
                    // Discrete frequency zone: period = 1000 / freq
                    val periodMs = (1000f / freq).toLong().coerceIn(32L, 1000L)
                    val dutyRatio = (0.30f + (freq / 40f) * 0.42f).coerceIn(0.25f, 0.72f)
                    val onMs = (periodMs * dutyRatio).toLong().coerceIn(16L, 220L)
                    pulseOnce(amp, onMs)
                    delay(periodMs)
                }
            }
        }
    }

    /**
     * Immediate intensity sample used by Function mode (both sweeping cursor & manual drag).
     * Returns quickly so callers can drive smooth 40ms-60ms frames.
     */
    fun applySample(intensityNormalized: Float, frameDurationMs: Long = 58L) {
        val clamped = intensityNormalized.coerceIn(0f, 1f)
        if (clamped <= 0.02f) {
            cancelHardware()
            return
        }
        val amp = (clamped * 255f).roundToInt().coerceIn(1, 255)
        pulseOnce(amp, frameDurationMs)
    }

    fun stopAll() {
        padActive = false
        continuousJob?.cancel()
        continuousJob = null
        frequencyJob?.cancel()
        frequencyJob = null
        cancelHardware()
    }

    private fun cancelHardware() {
        runCatching { vibrator?.cancel() }
    }
}
