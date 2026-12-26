package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FunctionPreset
import com.example.data.HapticJsonCodec
import com.example.data.HapticRepository
import com.example.data.ImportParseResult
import com.example.data.LibraryPreset
import com.example.data.LoopNode
import com.example.data.LoopPreset
import com.example.haptic.HapticEngine
import com.example.haptic.ParseResult
import com.example.haptic.SafeExpression
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ActiveVibrationMode {
    NONE,
    PULSE_HOLD,
    LOOP_PLAY,
    TOUCH_PAD,
    FUNCTION_SWEEP,
    FUNCTION_DRAG,
    LIBRARY_PREVIEW,
}

enum class LibraryFilter {
    ALL,
    LOOP,
    FUNCTION,
    USER,
}

data class PulseUiState(
    val amplitude: Int = 180,          // 1..255
    val tapDurationMs: Long = 65L,     // 20..300 ms
    val isPressed: Boolean = false,
    val isLongHolding: Boolean = false,
    val pulseCounter: Long = 0L,
)

data class LoopEditorUiState(
    val editingId: Long = 0L,
    val name: String = "",
    val nodes: List<LoopNode> = listOf(
        LoopNode(1L, 120L, 200),
        LoopNode(2L, 100L, 0),
        LoopNode(3L, 160L, 255),
        LoopNode(4L, 320L, 0),
    ),
    val isPlaying: Boolean = false,
    val playingPresetId: Long? = null,
    val activeNodeIndex: Int = -1,
    val nodeProgress: Float = 0f,
    val currentAmplitude: Int = 0,
    val statusMessage: String? = null,
)

data class TouchPadUiState(
    val isTouching: Boolean = false,
    val intensity: Float = 0f,         // X axis [0..1]
    val frequencyHz: Float = 1f,       // Y axis [1..40]
    val normX: Float = 0f,
    val normY: Float = 0f,
)

data class FunctionEditorUiState(
    val editingId: Long = 0L,
    val name: String = "",
    val expressionInput: String = "0.5*sin(x)+0.5",
    val parsedExpression: SafeExpression? = (SafeExpression.parse("0.5*sin(x)+0.5") as? ParseResult.Valid)?.expression,
    val validationError: String? = null,
    val xStart: Float = 0f,
    val xEnd: Float = 6.28f,
    val speed: Float = 1.6f,           // x units per second
    val isLoop: Boolean = true,
    val isRunning: Boolean = false,
    val runningPresetId: Long? = null,
    val isDraggingLine: Boolean = false,
    val cursorX: Float = 0f,
    val currentIntensity: Float = 0.5f,
    val currentRawY: Float = 0.5f,
    val statusMessage: String? = null,
)

data class LibraryUiState(
    val filter: LibraryFilter = LibraryFilter.ALL,
    val previewingId: Long? = null,
    val statusMessage: String? = null,
)

class HapticViewModel(
    private val engine: HapticEngine,
    private val repository: HapticRepository,
) : ViewModel() {

    val hasVibrator: Boolean = engine.hasVibrator
    val hasAmplitudeControl: Boolean = engine.hasAmplitudeControl

    private val _activeMode = MutableStateFlow(ActiveVibrationMode.NONE)
    val activeMode: StateFlow<ActiveVibrationMode> = _activeMode.asStateFlow()

    private val _pulseState = MutableStateFlow(PulseUiState())
    val pulseState: StateFlow<PulseUiState> = _pulseState.asStateFlow()

    private val _loopState = MutableStateFlow(LoopEditorUiState())
    val loopState: StateFlow<LoopEditorUiState> = _loopState.asStateFlow()

    private val _touchPadState = MutableStateFlow(TouchPadUiState())
    val touchPadState: StateFlow<TouchPadUiState> = _touchPadState.asStateFlow()

    private val _functionState = MutableStateFlow(FunctionEditorUiState())
    val functionState: StateFlow<FunctionEditorUiState> = _functionState.asStateFlow()

    private val _libraryState = MutableStateFlow(LibraryUiState())
    val libraryState: StateFlow<LibraryUiState> = _libraryState.asStateFlow()

    val savedLoops: StateFlow<List<LoopPreset>> = repository.loopPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    val savedFunctions: StateFlow<List<FunctionPreset>> = repository.functionPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    val libraryPresets: StateFlow<List<LibraryPreset>> = repository.libraryPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    private var loopJob: Job? = null
    private var functionJob: Job? = null
    private var previewJob: Job? = null
    private var nextNodeId = 100L

    init {
        viewModelScope.launch {
            repository.seedInitialPresetsIfEmpty()
        }
    }

    // --- Global Stop ---
    fun stopAllVibration() {
        loopJob?.cancel()
        loopJob = null
        functionJob?.cancel()
        functionJob = null
        previewJob?.cancel()
        previewJob = null
        engine.stopAll()
        _activeMode.value = ActiveVibrationMode.NONE
        _pulseState.update { it.copy(isPressed = false, isLongHolding = false) }
        _loopState.update {
            it.copy(
                isPlaying = false,
                playingPresetId = null,
                activeNodeIndex = -1,
                nodeProgress = 0f,
                currentAmplitude = 0,
            )
        }
        _touchPadState.update { it.copy(isTouching = false) }
        _functionState.update {
            it.copy(isRunning = false, runningPresetId = null, isDraggingLine = false)
        }
        _libraryState.update { it.copy(previewingId = null) }
    }

    // --- 1. Pulse Screen Actions ---
    fun setPulseAmplitude(amplitude: Int) {
        val clamped = amplitude.coerceIn(1, 255)
        _pulseState.update { it.copy(amplitude = clamped) }
        if (_pulseState.value.isLongHolding) {
            engine.startContinuous(clamped)
        }
    }

    fun setPulseTapDuration(durationMs: Long) {
        _pulseState.update { it.copy(tapDurationMs = durationMs.coerceIn(20L, 300L)) }
    }

    fun onPulsePressDown() {
        stopOtherModesExcept(ActiveVibrationMode.PULSE_HOLD)
        val state = _pulseState.value
        _activeMode.value = ActiveVibrationMode.PULSE_HOLD
        _pulseState.update {
            it.copy(isPressed = true, isLongHolding = false, pulseCounter = it.pulseCounter + 1L)
        }
        engine.pulseOnce(state.amplitude, state.tapDurationMs)
    }

    fun onPulseLongPressStart() {
        val state = _pulseState.value
        _activeMode.value = ActiveVibrationMode.PULSE_HOLD
        _pulseState.update { it.copy(isPressed = true, isLongHolding = true) }
        engine.startContinuous(state.amplitude)
    }

    fun onPulseRelease() {
        val wasHolding = _pulseState.value.isLongHolding
        _pulseState.update { it.copy(isPressed = false, isLongHolding = false) }
        if (wasHolding) {
            engine.stopAll()
        }
        if (_activeMode.value == ActiveVibrationMode.PULSE_HOLD) {
            _activeMode.value = ActiveVibrationMode.NONE
        }
    }

    // --- 2. Loop Screen Actions ---
    fun updateLoopName(name: String) {
        _loopState.update { it.copy(name = name, statusMessage = null) }
    }

    fun addLoopNode(durationMs: Long = 150L, amplitude: Int = 180) {
        if (_loopState.value.nodes.size >= 20) {
            _loopState.update { it.copy(statusMessage = "单个循环最多支持 20 个节点") }
            return
        }
        val newNode = LoopNode(id = nextNodeId++, durationMs = durationMs, amplitude = amplitude)
        _loopState.update { it.copy(nodes = it.nodes + newNode, statusMessage = null) }
    }

    fun updateLoopNode(nodeId: Long, durationMs: Long? = null, amplitude: Int? = null) {
        _loopState.update { state ->
            state.copy(
                nodes = state.nodes.map { node ->
                    if (node.id == nodeId) {
                        node.copy(
                            durationMs = (durationMs ?: node.durationMs).coerceIn(20L, 3000L),
                            amplitude = (amplitude ?: node.amplitude).coerceIn(0, 255),
                        )
                    } else {
                        node
                    }
                },
                statusMessage = null,
            )
        }
    }

    fun removeLoopNode(nodeId: Long) {
        _loopState.update { state ->
            if (state.nodes.size <= 1) {
                state.copy(statusMessage = "至少保留 1 个震动节点")
            } else {
                state.copy(nodes = state.nodes.filterNot { it.id == nodeId }, statusMessage = null)
            }
        }
    }

    fun clearLoopEditor() {
        stopLoopPlayback()
        _loopState.update {
            LoopEditorUiState(
                nodes = listOf(
                    LoopNode(nextNodeId++, 120L, 200),
                    LoopNode(nextNodeId++, 120L, 0),
                )
            )
        }
    }

    fun loadLoopPreset(preset: LoopPreset) {
        stopLoopPlayback()
        val reindexed = preset.nodes.map { it.copy(id = nextNodeId++) }
        _loopState.update {
            it.copy(
                editingId = preset.id,
                name = preset.name,
                nodes = reindexed.ifEmpty { listOf(LoopNode(nextNodeId++, 150L, 180)) },
                statusMessage = "已载入「${preset.name}」",
            )
        }
    }

    fun saveCurrentLoop() {
        val state = _loopState.value
        val name = state.name.trim()
        if (name.isEmpty()) {
            _loopState.update { it.copy(statusMessage = "请先为循环输入一个名称") }
            return
        }
        viewModelScope.launch {
            val savedId = repository.saveLoopPreset(
                id = state.editingId,
                name = name,
                nodes = state.nodes,
            )
            _loopState.update {
                it.copy(
                    editingId = savedId,
                    statusMessage = "已自动保存循环「$name」",
                )
            }
        }
    }

    fun deleteLoopPreset(preset: LoopPreset) {
        if (_loopState.value.playingPresetId == preset.id) {
            stopLoopPlayback()
        }
        viewModelScope.launch {
            repository.deleteLoopPreset(preset.id)
            _loopState.update {
                it.copy(
                    editingId = if (it.editingId == preset.id) 0L else it.editingId,
                    statusMessage = "已删除「${preset.name}」",
                )
            }
        }
    }

    fun togglePlayCurrentLoop() {
        val state = _loopState.value
        if (state.isPlaying && state.playingPresetId == null) {
            stopLoopPlayback()
        } else {
            startLoopNodes(state.nodes, presetId = null)
        }
    }

    fun togglePlaySavedLoop(preset: LoopPreset) {
        val state = _loopState.value
        if (state.isPlaying && state.playingPresetId == preset.id) {
            stopLoopPlayback()
        } else {
            startLoopNodes(preset.nodes, presetId = preset.id)
        }
    }

    private fun startLoopNodes(nodes: List<LoopNode>, presetId: Long?) {
        if (nodes.isEmpty()) return
        stopAllVibration()
        _activeMode.value = ActiveVibrationMode.LOOP_PLAY
        _loopState.update {
            it.copy(isPlaying = true, playingPresetId = presetId, activeNodeIndex = 0, nodeProgress = 0f)
        }
        loopJob = viewModelScope.launch {
            val tickMs = 24L
            var index = 0
            while (isActive) {
                val node = nodes[index % nodes.size]
                val dur = node.durationMs.coerceAtLeast(20L)
                val amp = node.amplitude.coerceIn(0, 255)
                if (amp > 0) {
                    engine.pulseOnce(amp, dur)
                } else {
                    engine.pulseOnce(0, 0L)
                }
                val startTime = System.currentTimeMillis()
                while (isActive) {
                    val elapsed = System.currentTimeMillis() - startTime
                    val progress = (elapsed.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    _loopState.update {
                        it.copy(
                            activeNodeIndex = index % nodes.size,
                            nodeProgress = progress,
                            currentAmplitude = amp,
                        )
                    }
                    if (elapsed >= dur) break
                    delay(minOf(tickMs, dur - elapsed))
                }
                index++
            }
        }
    }

    fun stopLoopPlayback() {
        loopJob?.cancel()
        loopJob = null
        engine.stopAll()
        if (_activeMode.value == ActiveVibrationMode.LOOP_PLAY) {
            _activeMode.value = ActiveVibrationMode.NONE
        }
        _loopState.update {
            it.copy(
                isPlaying = false,
                playingPresetId = null,
                activeNodeIndex = -1,
                nodeProgress = 0f,
                currentAmplitude = 0,
            )
        }
    }

    fun clearLoopStatusMessage() {
        _loopState.update { it.copy(statusMessage = null) }
    }

    // --- 3. TouchPad Screen Actions (First Quadrant: X = Intensity, Y = Frequency) ---
    fun onTouchPadChanged(normX: Float, normY: Float) {
        stopOtherModesExcept(ActiveVibrationMode.TOUCH_PAD)
        val clampedX = normX.coerceIn(0f, 1f)
        val clampedY = normY.coerceIn(0f, 1f)
        val freqHz = 1f + clampedY * 39f // 1 Hz .. 40 Hz
        _activeMode.value = ActiveVibrationMode.TOUCH_PAD
        _touchPadState.value = TouchPadUiState(
            isTouching = true,
            intensity = clampedX,
            frequencyHz = freqHz,
            normX = clampedX,
            normY = clampedY,
        )
        engine.updateTouchPad(intensity = clampedX, frequencyHz = freqHz)
    }

    fun onTouchPadRelease() {
        engine.stopAll()
        _touchPadState.update { it.copy(isTouching = false) }
        if (_activeMode.value == ActiveVibrationMode.TOUCH_PAD) {
            _activeMode.value = ActiveVibrationMode.NONE
        }
    }

    // --- 4. Function Screen Actions ---
    fun updateFunctionName(name: String) {
        _functionState.update { it.copy(name = name, statusMessage = null) }
    }

    fun updateFunctionExpression(raw: String) {
        val result = SafeExpression.parse(raw)
        when (result) {
            is ParseResult.Valid -> {
                val expr = result.expression
                val currentX = _functionState.value.cursorX
                _functionState.update {
                    it.copy(
                        expressionInput = raw,
                        parsedExpression = expr,
                        validationError = null,
                        currentRawY = expr.evaluateRaw(currentX.toDouble()).toFloat(),
                        currentIntensity = expr.evaluateIntensity(currentX.toDouble()),
                        statusMessage = null,
                    )
                }
            }
            is ParseResult.Invalid -> {
                stopFunctionPlayback()
                _functionState.update {
                    it.copy(
                        expressionInput = raw,
                        parsedExpression = null,
                        validationError = result.message,
                        statusMessage = null,
                    )
                }
            }
        }
    }

    fun applyBuiltInFunctionPreset(
        name: String,
        expression: String,
        xStart: Float,
        xEnd: Float,
        speed: Float,
    ) {
        stopFunctionPlayback()
        val parsed = (SafeExpression.parse(expression) as? ParseResult.Valid)?.expression
        val safeStart = xStart.coerceIn(-10f, 20f)
        val safeEnd = xEnd.coerceAtLeast(safeStart + 0.5f).coerceIn(-10f, 20f)
        _functionState.update {
            it.copy(
                editingId = 0L,
                name = name,
                expressionInput = expression,
                parsedExpression = parsed,
                validationError = if (parsed == null) "预设函数解析失败" else null,
                xStart = safeStart,
                xEnd = safeEnd,
                speed = speed.coerceIn(0.2f, 8f),
                cursorX = safeStart,
                currentRawY = parsed?.evaluateRaw(safeStart.toDouble())?.toFloat() ?: 0f,
                currentIntensity = parsed?.evaluateIntensity(safeStart.toDouble()) ?: 0f,
                statusMessage = "已导入预设函数「$name」",
            )
        }
    }

    fun updateFunctionRange(xStart: Float, xEnd: Float) {
        val s = xStart.coerceIn(-10f, 19.5f)
        val e = xEnd.coerceIn(s + 0.5f, 20f)
        _functionState.update { state ->
            val clampedCursor = state.cursorX.coerceIn(s, e)
            state.copy(
                xStart = s,
                xEnd = e,
                cursorX = clampedCursor,
                currentRawY = state.parsedExpression?.evaluateRaw(clampedCursor.toDouble())?.toFloat() ?: 0f,
                currentIntensity = state.parsedExpression?.evaluateIntensity(clampedCursor.toDouble()) ?: 0f,
            )
        }
    }

    fun updateFunctionSpeed(speed: Float) {
        _functionState.update { it.copy(speed = speed.coerceIn(0.2f, 8f)) }
    }

    fun setFunctionLoopMode(isLoop: Boolean) {
        _functionState.update { it.copy(isLoop = isLoop) }
    }

    fun saveCurrentFunction() {
        val state = _functionState.value
        val name = state.name.trim()
        if (name.isEmpty()) {
            _functionState.update { it.copy(statusMessage = "请先为震动函数命名") }
            return
        }
        if (state.parsedExpression == null) {
            _functionState.update { it.copy(statusMessage = "请先输入合法的震动函数") }
            return
        }
        viewModelScope.launch {
            val savedId = repository.saveFunctionPreset(
                id = state.editingId,
                name = name,
                expression = state.expressionInput,
                xStart = state.xStart,
                xEnd = state.xEnd,
                speed = state.speed,
                isLoop = state.isLoop,
            )
            _functionState.update {
                it.copy(
                    editingId = savedId,
                    statusMessage = "已自动保存函数「$name」",
                )
            }
        }
    }

    fun loadFunctionPreset(preset: FunctionPreset) {
        stopFunctionPlayback()
        val parsed = (SafeExpression.parse(preset.expression) as? ParseResult.Valid)?.expression
        _functionState.update {
            it.copy(
                editingId = preset.id,
                name = preset.name,
                expressionInput = preset.expression,
                parsedExpression = parsed,
                validationError = if (parsed == null) "已保存函数无法解析" else null,
                xStart = preset.xStart,
                xEnd = preset.xEnd,
                speed = preset.speed,
                isLoop = preset.isLoop,
                cursorX = preset.xStart,
                currentRawY = parsed?.evaluateRaw(preset.xStart.toDouble())?.toFloat() ?: 0f,
                currentIntensity = parsed?.evaluateIntensity(preset.xStart.toDouble()) ?: 0f,
                statusMessage = "已载入「${preset.name}」",
            )
        }
    }

    fun deleteFunctionPreset(preset: FunctionPreset) {
        if (_functionState.value.runningPresetId == preset.id) {
            stopFunctionPlayback()
        }
        viewModelScope.launch {
            repository.deleteFunctionPreset(preset.id)
            _functionState.update { state ->
                state.copy(
                    editingId = if (state.editingId == preset.id) 0L else state.editingId,
                    statusMessage = "已删除「${preset.name}」",
                )
            }
        }
    }

    fun toggleRunCurrentFunction() {
        val state = _functionState.value
        if (state.isRunning && state.runningPresetId == null) {
            stopFunctionPlayback()
            return
        }
        val expr = state.parsedExpression ?: run {
            _functionState.update { it.copy(statusMessage = "函数语法有误，无法运行") }
            return
        }
        startFunctionSweep(
            expr = expr,
            xStart = state.xStart,
            xEnd = state.xEnd,
            speed = state.speed,
            isLoop = state.isLoop,
            presetId = null,
        )
    }

    fun toggleRunSavedFunction(preset: FunctionPreset) {
        val state = _functionState.value
        if (state.isRunning && state.runningPresetId == preset.id) {
            stopFunctionPlayback()
            return
        }
        loadFunctionPreset(preset)
        val expr = (SafeExpression.parse(preset.expression) as? ParseResult.Valid)?.expression ?: return
        startFunctionSweep(
            expr = expr,
            xStart = preset.xStart,
            xEnd = preset.xEnd,
            speed = preset.speed,
            isLoop = preset.isLoop,
            presetId = preset.id,
        )
    }

    private fun startFunctionSweep(
        expr: SafeExpression,
        xStart: Float,
        xEnd: Float,
        speed: Float,
        isLoop: Boolean,
        presetId: Long?,
    ) {
        stopAllVibration()
        _activeMode.value = ActiveVibrationMode.FUNCTION_SWEEP
        val span = (xEnd - xStart).coerceAtLeast(0.1f)
        _functionState.update {
            it.copy(
                isRunning = true,
                runningPresetId = presetId,
                isDraggingLine = false,
                cursorX = xStart,
            )
        }
        functionJob = viewModelScope.launch {
            val frameMs = 40L
            var currentX = xStart
            var lastNanos = System.nanoTime()
            while (isActive) {
                val now = System.nanoTime()
                val dtSec = ((now - lastNanos) / 1_000_000_000.0f).coerceIn(0f, 0.1f)
                lastNanos = now

                currentX += _functionState.value.speed * dtSec
                if (currentX >= xEnd) {
                    if (_functionState.value.isLoop) {
                        currentX = xStart + ((currentX - xStart) % span)
                    } else {
                        val finalRaw = expr.evaluateRaw(xEnd.toDouble()).toFloat()
                        val finalInt = expr.evaluateIntensity(xEnd.toDouble())
                        _functionState.update {
                            it.copy(
                                cursorX = xEnd,
                                currentRawY = finalRaw,
                                currentIntensity = finalInt,
                                isRunning = false,
                                runningPresetId = null,
                            )
                        }
                        engine.stopAll()
                        if (_activeMode.value == ActiveVibrationMode.FUNCTION_SWEEP) {
                            _activeMode.value = ActiveVibrationMode.NONE
                        }
                        break
                    }
                }
                val rawY = expr.evaluateRaw(currentX.toDouble()).toFloat()
                val intensity = expr.evaluateIntensity(currentX.toDouble())
                _functionState.update {
                    it.copy(
                        cursorX = currentX,
                        currentRawY = rawY,
                        currentIntensity = intensity,
                    )
                }
                engine.applySample(intensity, frameDurationMs = 55L)
                delay(frameMs)
            }
        }
    }

    fun onFunctionLineDrag(targetX: Float) {
        val state = _functionState.value
        val expr = state.parsedExpression ?: return
        if (state.isRunning) {
            functionJob?.cancel()
            functionJob = null
        }
        val clampedX = targetX.coerceIn(state.xStart, state.xEnd)
        val rawY = expr.evaluateRaw(clampedX.toDouble()).toFloat()
        val intensity = expr.evaluateIntensity(clampedX.toDouble())
        _activeMode.value = ActiveVibrationMode.FUNCTION_DRAG
        _functionState.update {
            it.copy(
                isRunning = false,
                runningPresetId = null,
                isDraggingLine = true,
                cursorX = clampedX,
                currentRawY = rawY,
                currentIntensity = intensity,
            )
        }
        engine.applySample(intensity, frameDurationMs = 70L)
    }

    fun onFunctionLineDragEnd() {
        engine.stopAll()
        _functionState.update { it.copy(isDraggingLine = false) }
        if (_activeMode.value == ActiveVibrationMode.FUNCTION_DRAG) {
            _activeMode.value = ActiveVibrationMode.NONE
        }
    }

    fun stopFunctionPlayback() {
        functionJob?.cancel()
        functionJob = null
        engine.stopAll()
        if (_activeMode.value == ActiveVibrationMode.FUNCTION_SWEEP ||
            _activeMode.value == ActiveVibrationMode.FUNCTION_DRAG
        ) {
            _activeMode.value = ActiveVibrationMode.NONE
        }
        _functionState.update {
            it.copy(isRunning = false, runningPresetId = null, isDraggingLine = false)
        }
    }

    fun clearFunctionStatusMessage() {
        _functionState.update { it.copy(statusMessage = null) }
    }

    // --- 5. Preset Library Actions ---
    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryState.update { it.copy(filter = filter) }
    }

    fun togglePreviewLibraryPreset(preset: LibraryPreset) {
        if (_libraryState.value.previewingId == preset.id) {
            stopAllVibration()
            return
        }
        stopAllVibration()
        _activeMode.value = ActiveVibrationMode.LIBRARY_PREVIEW
        _libraryState.update { it.copy(previewingId = preset.id) }
        previewJob = viewModelScope.launch {
            if (preset.kind == com.example.data.LibraryKind.LOOP) {
                if (preset.nodes.isEmpty()) return@launch
                var idx = 0
                while (isActive && idx < preset.nodes.size * 2) {
                    val node = preset.nodes[idx % preset.nodes.size]
                    val dur = node.durationMs.coerceAtLeast(20L)
                    if (node.amplitude > 0) {
                        engine.pulseOnce(node.amplitude, dur)
                    } else {
                        engine.pulseOnce(0, 0L)
                    }
                    delay(dur)
                    idx++
                }
            } else {
                val expr = (SafeExpression.parse(preset.expression) as? ParseResult.Valid)?.expression
                    ?: run {
                        stopAllVibration()
                        return@launch
                    }
                val start = preset.xStart
                val end = preset.xEnd.coerceAtLeast(start + 0.5f)
                val speed = preset.speed.coerceIn(0.2f, 8f)
                var currentX = start
                var lastNanos = System.nanoTime()
                while (isActive && currentX < end) {
                    val now = System.nanoTime()
                    val dtSec = ((now - lastNanos) / 1_000_000_000.0f).coerceIn(0f, 0.1f)
                    lastNanos = now
                    currentX += speed * dtSec
                    val intensity = expr.evaluateIntensity(currentX.toDouble())
                    engine.applySample(intensity, frameDurationMs = 55L)
                    delay(40L)
                }
            }
            engine.stopAll()
            _libraryState.update { it.copy(previewingId = null) }
            if (_activeMode.value == ActiveVibrationMode.LIBRARY_PREVIEW) {
                _activeMode.value = ActiveVibrationMode.NONE
            }
        }
    }

    fun applyLibraryPresetToEditor(preset: LibraryPreset, onNavigate: (com.example.data.LibraryKind) -> Unit) {
        stopAllVibration()
        if (preset.kind == com.example.data.LibraryKind.LOOP) {
            val reindexed = preset.nodes.map { it.copy(id = nextNodeId++) }
            _loopState.update {
                it.copy(
                    editingId = 0L,
                    name = preset.title,
                    nodes = reindexed.ifEmpty { listOf(LoopNode(nextNodeId++, 120L, 180)) },
                    statusMessage = "已从预设库导入「${preset.title}」",
                )
            }
            viewModelScope.launch {
                repository.saveLoopPreset(id = 0L, name = preset.title, nodes = preset.nodes)
            }
        } else {
            val parsed = (SafeExpression.parse(preset.expression) as? ParseResult.Valid)?.expression
            _functionState.update {
                it.copy(
                    editingId = 0L,
                    name = preset.title,
                    expressionInput = preset.expression,
                    parsedExpression = parsed,
                    validationError = if (parsed == null) "函数解析失败" else null,
                    xStart = preset.xStart,
                    xEnd = preset.xEnd,
                    speed = preset.speed,
                    isLoop = preset.isLoop,
                    cursorX = preset.xStart,
                    currentRawY = parsed?.evaluateRaw(preset.xStart.toDouble())?.toFloat() ?: 0f,
                    currentIntensity = parsed?.evaluateIntensity(preset.xStart.toDouble()) ?: 0f,
                    statusMessage = "已从预设库导入「${preset.title}」",
                )
            }
            viewModelScope.launch {
                repository.saveFunctionPreset(
                    id = 0L,
                    name = preset.title,
                    expression = preset.expression,
                    xStart = preset.xStart,
                    xEnd = preset.xEnd,
                    speed = preset.speed,
                    isLoop = preset.isLoop,
                )
            }
        }
        _libraryState.update { it.copy(statusMessage = "已导入并应用「${preset.title}」") }
        onNavigate(preset.kind)
    }

    fun publishCurrentLoopToLibrary(description: String = "", tag: String = "创意") {
        val state = _loopState.value
        val title = state.name.trim().ifEmpty { "自定义循环" }
        viewModelScope.launch {
            repository.saveLoopToLibrary(
                title = title,
                description = description,
                tag = tag,
                nodes = state.nodes,
            )
            _loopState.update { it.copy(statusMessage = "已将「$title」保存到预设库") }
            _libraryState.update { it.copy(statusMessage = "已添加新循环到预设库：「$title」") }
        }
    }

    fun publishSavedLoopToLibrary(preset: LoopPreset) {
        viewModelScope.launch {
            repository.saveLoopToLibrary(
                title = preset.name,
                description = "用户分享的 ${preset.nodes.size} 节点循环（总计 ${preset.totalDurationMs} ms）",
                tag = "创意",
                nodes = preset.nodes,
            )
            _loopState.update { it.copy(statusMessage = "已将「${preset.name}」收录到预设库") }
        }
    }

    fun publishCurrentFunctionToLibrary(description: String = "", tag: String = "波形") {
        val state = _functionState.value
        if (state.parsedExpression == null) {
            _functionState.update { it.copy(statusMessage = "请先输入合法的震动函数再保存到预设库") }
            return
        }
        val title = state.name.trim().ifEmpty { "自定义函数" }
        viewModelScope.launch {
            repository.saveFunctionToLibrary(
                title = title,
                description = description,
                tag = tag,
                expression = state.expressionInput,
                xStart = state.xStart,
                xEnd = state.xEnd,
                speed = state.speed,
                isLoop = state.isLoop,
            )
            _functionState.update { it.copy(statusMessage = "已将「$title」保存到预设库") }
            _libraryState.update { it.copy(statusMessage = "已添加新函数到预设库：「$title」") }
        }
    }

    fun publishSavedFunctionToLibrary(preset: FunctionPreset) {
        viewModelScope.launch {
            repository.saveFunctionToLibrary(
                title = preset.name,
                description = "自定义函数：${preset.expression}",
                tag = "波形",
                expression = preset.expression,
                xStart = preset.xStart,
                xEnd = preset.xEnd,
                speed = preset.speed,
                isLoop = preset.isLoop,
            )
            _functionState.update { it.copy(statusMessage = "已将「${preset.name}」收录到预设库") }
        }
    }

    fun deleteLibraryPreset(preset: LibraryPreset) {
        if (_libraryState.value.previewingId == preset.id) {
            stopAllVibration()
        }
        viewModelScope.launch {
            repository.deleteLibraryPreset(preset.id)
            _libraryState.update { it.copy(statusMessage = "已从预设库删除「${preset.title}」") }
        }
    }

    fun clearLibraryStatusMessage() {
        _libraryState.update { it.copy(statusMessage = null) }
    }

    // --- 6. JSON Export / Import ---
    fun buildCurrentLoopJson(): String {
        val s = _loopState.value
        return HapticJsonCodec.exportLoop(s.name.ifBlank { "未命名循环" }, s.nodes)
    }

    fun buildSavedLoopJson(preset: LoopPreset): String {
        return HapticJsonCodec.exportLoop(preset.name, preset.nodes)
    }

    fun buildCurrentFunctionJson(): String {
        val s = _functionState.value
        return HapticJsonCodec.exportFunction(
            name = s.name.ifBlank { "未命名函数" },
            expression = s.expressionInput,
            xStart = s.xStart,
            xEnd = s.xEnd,
            speed = s.speed,
            isLoop = s.isLoop,
        )
    }

    fun buildSavedFunctionJson(preset: FunctionPreset): String {
        return HapticJsonCodec.exportFunction(
            name = preset.name,
            expression = preset.expression,
            xStart = preset.xStart,
            xEnd = preset.xEnd,
            speed = preset.speed,
            isLoop = preset.isLoop,
        )
    }

    fun buildLibraryPresetJson(preset: LibraryPreset): String {
        return HapticJsonCodec.exportLibraryPreset(preset)
    }

    fun buildFullBackupJson(): String {
        return HapticJsonCodec.exportBundle(savedLoops.value, savedFunctions.value)
    }

    fun importFromJson(rawJson: String, onCompleted: (Boolean, String) -> Unit) {
        when (val result = HapticJsonCodec.parseImportJson(rawJson)) {
            is ImportParseResult.Error -> {
                onCompleted(false, result.message)
            }
            is ImportParseResult.Success -> {
                viewModelScope.launch {
                    result.loops.forEach { loop ->
                        repository.saveLoopPreset(id = 0L, name = loop.name, nodes = loop.nodes)
                    }
                    result.functions.forEach { fn ->
                        repository.saveFunctionPreset(
                            id = 0L,
                            name = fn.name,
                            expression = fn.expression,
                            xStart = fn.xStart,
                            xEnd = fn.xEnd,
                            speed = fn.speed,
                            isLoop = fn.isLoop,
                        )
                    }
                    // Also load the first imported item into its editor for instant preview
                    result.loops.firstOrNull()?.let { loop ->
                        val reindexed = loop.nodes.map { it.copy(id = nextNodeId++) }
                        _loopState.update {
                            it.copy(
                                editingId = 0L,
                                name = loop.name,
                                nodes = reindexed,
                                statusMessage = "已成功导入循环「${loop.name}」",
                            )
                        }
                    }
                    result.functions.firstOrNull()?.let { fn ->
                        val parsed = (SafeExpression.parse(fn.expression) as? ParseResult.Valid)?.expression
                        _functionState.update {
                            it.copy(
                                editingId = 0L,
                                name = fn.name,
                                expressionInput = fn.expression,
                                parsedExpression = parsed,
                                validationError = null,
                                xStart = fn.xStart,
                                xEnd = fn.xEnd,
                                speed = fn.speed,
                                isLoop = fn.isLoop,
                                cursorX = fn.xStart,
                                currentRawY = parsed?.evaluateRaw(fn.xStart.toDouble())?.toFloat() ?: 0f,
                                currentIntensity = parsed?.evaluateIntensity(fn.xStart.toDouble()) ?: 0f,
                                statusMessage = "已成功导入函数「${fn.name}」",
                            )
                        }
                    }
                    val summary = buildString {
                        append("导入成功：")
                        val parts = mutableListOf<String>()
                        if (result.loops.isNotEmpty()) parts += "${result.loops.size} 个循环"
                        if (result.functions.isNotEmpty()) parts += "${result.functions.size} 个函数"
                        append(parts.joinToString("、"))
                    }
                    _libraryState.update { it.copy(statusMessage = summary) }
                    onCompleted(true, summary)
                }
            }
        }
    }

    private fun stopOtherModesExcept(mode: ActiveVibrationMode) {
        if (_activeMode.value != ActiveVibrationMode.NONE && _activeMode.value != mode) {
            stopAllVibration()
        }
    }

    override fun onCleared() {
        stopAllVibration()
        super.onCleared()
    }

    class Factory(
        private val engine: HapticEngine,
        private val repository: HapticRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HapticViewModel(engine, repository) as T
        }
    }
}
