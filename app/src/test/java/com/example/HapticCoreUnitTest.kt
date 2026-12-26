package com.example

import com.example.data.HapticJsonCodec
import com.example.data.ImportParseResult
import com.example.data.LoopNode
import com.example.data.LoopNodeCodec
import com.example.haptic.ParseResult
import com.example.haptic.SafeExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HapticCoreUnitTest {

    @Test
    fun safeMathParser_validExpressionsAndBounds() {
        val sinRes = SafeExpression.parse("0.5*sin(x)+0.5")
        assertTrue(sinRes is ParseResult.Valid)
        val expr = (sinRes as ParseResult.Valid).expression
        assertEquals(0.5f, expr.evaluateIntensity(0.0), 0.001f)
        assertEquals(1.0f, expr.evaluateIntensity(Math.PI / 2.0), 0.01f)
        assertEquals(0.0f, expr.evaluateIntensity(Math.PI * 1.5), 0.01f)
    }

    @Test
    fun safeMathParser_handlesDivisionByZeroAndOverflow() {
        val divZero = SafeExpression.parse("1/x") as ParseResult.Valid
        assertEquals(0f, divZero.expression.evaluateIntensity(0.0), 0.001f)

        val hugeExp = SafeExpression.parse("exp(99)") as ParseResult.Valid
        assertTrue(hugeExp.expression.evaluateIntensity(0.0) in 0f..1f)

        val badPower = SafeExpression.parse("x^99") as ParseResult.Valid
        assertTrue(badPower.expression.evaluateIntensity(5.0) in 0f..1f)
    }

    @Test
    fun safeMathParser_rejectsUnsafeTokensAndLongExpressions() {
        assertTrue(SafeExpression.parse("system(1)") is ParseResult.Invalid)
        assertTrue(SafeExpression.parse("sin(x") is ParseResult.Invalid)
        assertTrue(SafeExpression.parse("") is ParseResult.Invalid)
        val tooLong = "x+".repeat(40) + "x"
        assertTrue(SafeExpression.parse(tooLong) is ParseResult.Invalid)
    }

    @Test
    fun safeMathParser_allBuiltInPresetsParseCleanly() {
        SafeExpression.BUILT_IN_PRESETS.forEach { preset ->
            val result = SafeExpression.parse(preset.expression)
            assertTrue("Preset ${preset.name} failed to parse", result is ParseResult.Valid)
        }
    }

    @Test
    fun loopNodeCodec_roundTrip() {
        val nodes = listOf(
            LoopNode(1, 120, 200),
            LoopNode(2, 80, 0),
            LoopNode(3, 250, 255),
        )
        val encoded = LoopNodeCodec.encode(nodes)
        val decoded = LoopNodeCodec.decode(encoded)
        assertEquals(3, decoded.size)
        assertEquals(120L, decoded[0].durationMs)
        assertEquals(200, decoded[0].amplitude)
        assertEquals(0, decoded[1].amplitude)
    }

    @Test
    fun jsonCodec_exportAndImportLoopAndFunction() {
        val loopJson = HapticJsonCodec.exportLoop(
            name = "测试节奏",
            nodes = listOf(LoopNode(1, 100, 180), LoopNode(2, 60, 0)),
        )
        val loopImport = HapticJsonCodec.parseImportJson(loopJson)
        assertTrue(loopImport is ImportParseResult.Success)
        val loopSuccess = loopImport as ImportParseResult.Success
        assertEquals(1, loopSuccess.loops.size)
        assertEquals("测试节奏", loopSuccess.loops.first().name)
        assertEquals(2, loopSuccess.loops.first().nodes.size)

        val fnJson = HapticJsonCodec.exportFunction(
            name = "正弦波",
            expression = "0.5*sin(x)+0.5",
            xStart = 0f,
            xEnd = 6.28f,
            speed = 2.0f,
            isLoop = true,
        )
        val fnImport = HapticJsonCodec.parseImportJson(fnJson)
        assertTrue(fnImport is ImportParseResult.Success)
        val fnSuccess = fnImport as ImportParseResult.Success
        assertEquals(1, fnSuccess.functions.size)
        assertEquals("正弦波", fnSuccess.functions.first().name)
        assertTrue(fnSuccess.functions.first().isLoop)
    }

    @Test
    fun jsonCodec_rejectsUnsafeFunctionInJson() {
        val badJson = """{"type":"function","name":"bad","expression":"eval(x)"}"""
        val res = HapticJsonCodec.parseImportJson(badJson)
        assertTrue(res is ImportParseResult.Error)
    }
}
