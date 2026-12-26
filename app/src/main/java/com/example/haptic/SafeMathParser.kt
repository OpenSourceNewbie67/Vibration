package com.example.haptic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class FunctionPresetItem(
    val name: String,
    val expression: String,
    val xStart: Float,
    val xEnd: Float,
    val speed: Float,
    val description: String,
)

sealed interface ParseResult {
    data class Valid(val expression: SafeExpression) : ParseResult
    data class Invalid(val message: String) : ParseResult
}

/**
 * Pure Kotlin safe recursive-descent math expression parser and evaluator.
 * Strictly guards against exponential blowups, division by zero, NaN/Infinity,
 * overly complex expressions, and unsupported tokens.
 */
class SafeExpression private constructor(
    val source: String,
    private val root: ExprNode,
) {
    /** Evaluates raw math value, safely clamped to [-10.0, 10.0] to prevent overflow bugs. */
    fun evaluateRaw(x: Double): Double {
        if (!x.isFinite()) return 0.0
        val raw = runCatching { root.eval(x) }.getOrDefault(0.0)
        if (!raw.isFinite()) return 0.0
        return raw.coerceIn(-10.0, 10.0)
    }

    /**
     * Maps the function value y directly into normalized vibration intensity [0f, 1f].
     * Negative values clamp to 0 (no vibration); values >= 1 clamp to 1 (max vibration).
     */
    fun evaluateIntensity(x: Double): Float {
        return evaluateRaw(x).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        const val MAX_EXPRESSION_LENGTH = 64
        const val MAX_NODE_COUNT = 40

        val BUILT_IN_PRESETS: List<FunctionPresetItem> = listOf(
            FunctionPresetItem(
                name = "正弦呼吸",
                expression = "0.5*sin(x)+0.5",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 1.6f,
                description = "柔和起伏的连续呼吸脉冲",
            ),
            FunctionPresetItem(
                name = "心跳双峰",
                expression = "abs(sin(x))^2",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 2.0f,
                description = "清晰利落的周期律动峰谷",
            ),
            FunctionPresetItem(
                name = "衰减余震",
                expression = "exp(-x/3)*abs(sin(3*x))",
                xStart = 0f,
                xEnd = 8f,
                speed = 2.0f,
                description = "由强到弱逐渐平息的余波",
            ),
            FunctionPresetItem(
                name = "方波节拍",
                expression = "sq(x)",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 2.0f,
                description = "干脆的 0/1 开关式敲击感",
            ),
            FunctionPresetItem(
                name = "三角渐强",
                expression = "tri(x)",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 1.8f,
                description = "线性升压后再线性回落",
            ),
            FunctionPresetItem(
                name = "锯齿蓄力",
                expression = "saw(x)",
                xStart = 0f,
                xEnd = 6f,
                speed = 1.8f,
                description = "持续拉升至峰值后瞬间清零",
            ),
            FunctionPresetItem(
                name = "抛物加速",
                expression = "(x/4)^2",
                xStart = 0f,
                xEnd = 4f,
                speed = 1.2f,
                description = "从静止缓缓加速到满强度",
            ),
        )

        val ALLOWED_FUNCTION_NAMES = setOf(
            "sin", "cos", "abs", "sqrt", "exp", "ln", "log", "sq", "tri", "saw", "step",
        )

        fun parse(rawInput: String): ParseResult {
            val cleaned = rawInput.trim().replace("×", "*").replace("÷", "/").replace("−", "-")
                .replace("（", "(").replace("）", ")")
                .lowercase()

            if (cleaned.isEmpty()) {
                return ParseResult.Invalid("请输入函数表达式，例如 0.5*sin(x)+0.5")
            }
            if (cleaned.length > MAX_EXPRESSION_LENGTH) {
                return ParseResult.Invalid("表达式过长（最多 $MAX_EXPRESSION_LENGTH 个字符）")
            }

            val tokens = try {
                tokenize(cleaned)
            } catch (e: IllegalArgumentException) {
                return ParseResult.Invalid(e.message ?: "存在不支持的字符")
            }

            if (tokens.isEmpty()) {
                return ParseResult.Invalid("表达式为空")
            }

            val parser = Parser(tokens)
            return try {
                val node = parser.parseExpression()
                if (!parser.isAtEnd()) {
                    return ParseResult.Invalid("语法错误：多余的符号 \"${parser.peekText()}\"")
                }
                if (parser.nodeCount > MAX_NODE_COUNT) {
                    return ParseResult.Invalid("函数过于复杂，请简化表达式（节点上限 $MAX_NODE_COUNT）")
                }
                // Sanity test across a small sample to ensure it never crashes
                listOf(0.0, 0.5, 1.0, 2.0, 3.14).forEach { node.eval(it) }
                ParseResult.Valid(SafeExpression(cleaned, node))
            } catch (e: IllegalArgumentException) {
                ParseResult.Invalid(e.message ?: "函数语法有误")
            }
        }

        private fun tokenize(input: String): List<Token> {
            val result = mutableListOf<Token>()
            var i = 0
            while (i < input.length) {
                val ch = input[i]
                when {
                    ch.isWhitespace() -> i++
                    ch.isDigit() || ch == '.' -> {
                        val start = i
                        var dotCount = 0
                        while (i < input.length && (input[i].isDigit() || input[i] == '.')) {
                            if (input[i] == '.') dotCount++
                            if (dotCount > 1) throw IllegalArgumentException("数字格式错误：小数点过多")
                            i++
                        }
                        val numText = input.substring(start, i)
                        val value = numText.toDoubleOrNull()
                            ?: throw IllegalArgumentException("无法解析数字 \"$numText\"")
                        if (abs(value) > 100.0) {
                            throw IllegalArgumentException("常数过大，请限制在 -100 ~ 100 之间")
                        }
                        result += Token.NumberLit(value)
                    }
                    ch.isLetter() -> {
                        val start = i
                        while (i < input.length && input[i].isLetter()) i++
                        val word = input.substring(start, i)
                        when (word) {
                            "x" -> result += Token.Variable
                            "pi" -> result += Token.NumberLit(PI)
                            "e" -> result += Token.NumberLit(Math.E)
                            in ALLOWED_FUNCTION_NAMES -> result += Token.Func(word)
                            else -> throw IllegalArgumentException(
                                "不支持的函数或变量 \"$word\"（可用：x, sin, cos, abs, sqrt, exp, ln, sq, tri, saw, step）"
                            )
                        }
                    }
                    ch == '+' -> { result += Token.Plus; i++ }
                    ch == '-' -> { result += Token.Minus; i++ }
                    ch == '*' -> { result += Token.Mul; i++ }
                    ch == '/' -> { result += Token.Div; i++ }
                    ch == '^' -> { result += Token.Pow; i++ }
                    ch == '(' -> { result += Token.LParen; i++ }
                    ch == ')' -> { result += Token.RParen; i++ }
                    else -> throw IllegalArgumentException("不支持的符号 \"$ch\"")
                }
            }
            return result
        }
    }

    private sealed interface Token {
        data class NumberLit(val value: Double) : Token
        data object Variable : Token
        data class Func(val name: String) : Token
        data object Plus : Token
        data object Minus : Token
        data object Mul : Token
        data object Div : Token
        data object Pow : Token
        data object LParen : Token
        data object RParen : Token
    }

    private sealed interface ExprNode {
        fun eval(x: Double): Double
    }

    private class ConstNode(private val value: Double) : ExprNode {
        override fun eval(x: Double): Double = value
    }

    private class VarNode : ExprNode {
        override fun eval(x: Double): Double = x
    }

    private class UnaryMinusNode(private val inner: ExprNode) : ExprNode {
        override fun eval(x: Double): Double = -inner.eval(x)
    }

    private class BinaryNode(
        private val op: String,
        private val left: ExprNode,
        private val right: ExprNode,
    ) : ExprNode {
        override fun eval(x: Double): Double {
            val l = left.eval(x)
            val r = right.eval(x)
            return when (op) {
                "+" -> l + r
                "-" -> l - r
                "*" -> l * r
                "/" -> if (abs(r) < 1e-6) 0.0 else (l / r).coerceIn(-10.0, 10.0)
                "^" -> {
                    val safeExp = r.coerceIn(-4.0, 4.0)
                    if (l < 0.0 && abs(safeExp - safeExp.toInt()) > 1e-6) {
                        0.0
                    } else if (abs(l) < 1e-6 && safeExp < 0.0) {
                        0.0
                    } else {
                        l.pow(safeExp).let { if (it.isFinite()) it.coerceIn(-10.0, 10.0) else 0.0 }
                    }
                }
                else -> 0.0
            }
        }
    }

    private class FuncNode(
        private val name: String,
        private val arg: ExprNode,
    ) : ExprNode {
        override fun eval(x: Double): Double {
            val v = arg.eval(x)
            return when (name) {
                "sin" -> sin(v)
                "cos" -> cos(v)
                "abs" -> abs(v)
                "sqrt" -> if (v <= 0.0) 0.0 else sqrt(v)
                "exp" -> exp(v.coerceIn(-10.0, 3.0))
                "ln", "log" -> if (v <= 1e-4) 0.0 else ln(v).coerceIn(-10.0, 10.0)
                // Safe periodic waves normalized to [0, 1]
                "sq" -> if (sin(v) >= 0.0) 1.0 else 0.0
                "tri" -> {
                    val period = 2.0 * PI
                    val phase = ((v % period) + period) % period / period
                    if (phase < 0.5) phase * 2.0 else (1.0 - phase) * 2.0
                }
                "saw" -> {
                    val period = 2.0
                    ((v % period) + period) % period / period
                }
                "step" -> if (v >= 0.0) 1.0 else 0.0
                else -> 0.0
            }
        }
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0
        var nodeCount = 0
            private set

        fun isAtEnd(): Boolean = pos >= tokens.size

        fun peekText(): String = when (val t = tokens.getOrNull(pos)) {
            is Token.NumberLit -> t.value.toString()
            Token.Variable -> "x"
            is Token.Func -> t.name
            Token.Plus -> "+"
            Token.Minus -> "-"
            Token.Mul -> "*"
            Token.Div -> "/"
            Token.Pow -> "^"
            Token.LParen -> "("
            Token.RParen -> ")"
            null -> ""
        }

        private fun bump(node: ExprNode): ExprNode {
            nodeCount++
            if (nodeCount > MAX_NODE_COUNT) {
                throw IllegalArgumentException("函数过于复杂，请简化表达式")
            }
            return node
        }

        fun parseExpression(): ExprNode {
            var left = parseTerm()
            while (pos < tokens.size) {
                when (tokens[pos]) {
                    Token.Plus -> {
                        pos++
                        left = bump(BinaryNode("+", left, parseTerm()))
                    }
                    Token.Minus -> {
                        pos++
                        left = bump(BinaryNode("-", left, parseTerm()))
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): ExprNode {
            var left = parseUnary()
            while (pos < tokens.size) {
                when (tokens[pos]) {
                    Token.Mul -> {
                        pos++
                        left = bump(BinaryNode("*", left, parseUnary()))
                    }
                    Token.Div -> {
                        pos++
                        left = bump(BinaryNode("/", left, parseUnary()))
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseUnary(): ExprNode {
            return when (tokens.getOrNull(pos)) {
                Token.Plus -> {
                    pos++
                    parseUnary()
                }
                Token.Minus -> {
                    pos++
                    bump(UnaryMinusNode(parseUnary()))
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): ExprNode {
            val base = parsePrimary()
            if (tokens.getOrNull(pos) == Token.Pow) {
                pos++
                val exponent = parseUnary()
                return bump(BinaryNode("^", base, exponent))
            }
            return base
        }

        private fun parsePrimary(): ExprNode {
            val token = tokens.getOrNull(pos)
                ?: throw IllegalArgumentException("表达式不完整，缺少数值或变量")
            return when (token) {
                is Token.NumberLit -> {
                    pos++
                    bump(ConstNode(token.value))
                }
                Token.Variable -> {
                    pos++
                    bump(VarNode())
                }
                is Token.Func -> {
                    pos++
                    if (tokens.getOrNull(pos) != Token.LParen) {
                        throw IllegalArgumentException("函数 \"${token.name}\" 后需要括号，例如 ${token.name}(x)")
                    }
                    pos++
                    val arg = parseExpression()
                    if (tokens.getOrNull(pos) != Token.RParen) {
                        throw IllegalArgumentException("括号未闭合：函数 \"${token.name}\" 缺少右括号")
                    }
                    pos++
                    bump(FuncNode(token.name, arg))
                }
                Token.LParen -> {
                    pos++
                    val expr = parseExpression()
                    if (tokens.getOrNull(pos) != Token.RParen) {
                        throw IllegalArgumentException("括号未闭合：缺少右括号 \")\"")
                    }
                    pos++
                    expr
                }
                else -> throw IllegalArgumentException("此处意外出现符号 \"${peekText()}\"")
            }
        }
    }
}
