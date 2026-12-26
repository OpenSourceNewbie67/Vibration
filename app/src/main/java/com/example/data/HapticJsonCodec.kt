package com.example.data

import com.example.haptic.ParseResult
import com.example.haptic.SafeExpression
import org.json.JSONArray
import org.json.JSONObject

sealed interface ImportParseResult {
    data class Success(
        val loops: List<ImportedLoop>,
        val functions: List<ImportedFunction>,
    ) : ImportParseResult

    data class Error(val message: String) : ImportParseResult
}

data class ImportedLoop(
    val name: String,
    val nodes: List<LoopNode>,
)

data class ImportedFunction(
    val name: String,
    val expression: String,
    val xStart: Float,
    val xEnd: Float,
    val speed: Float,
    val isLoop: Boolean,
)

/**
 * Clean, strict JSON codec for exporting and importing HapticLab loops, functions,
 * preset library items, and full backups. Built on Android's native org.json API.
 */
object HapticJsonCodec {
    private const val APP_TAG = "HapticLab"
    private const val SCHEMA_VERSION = 1

    fun exportLoop(name: String, nodes: List<LoopNode>): String {
        val root = JSONObject()
            .put("app", APP_TAG)
            .put("schemaVersion", SCHEMA_VERSION)
            .put("type", "loop")
            .put("name", name.trim().ifEmpty { "未命名循环" })
            .put("nodes", encodeNodesJson(nodes))
        return root.toString(2)
    }

    fun exportFunction(
        name: String,
        expression: String,
        xStart: Float,
        xEnd: Float,
        speed: Float,
        isLoop: Boolean,
    ): String {
        val root = JSONObject()
            .put("app", APP_TAG)
            .put("schemaVersion", SCHEMA_VERSION)
            .put("type", "function")
            .put("name", name.trim().ifEmpty { "未命名函数" })
            .put("expression", expression.trim())
            .put("xStart", xStart.toDouble())
            .put("xEnd", xEnd.toDouble())
            .put("speed", speed.toDouble())
            .put("isLoop", isLoop)
        return root.toString(2)
    }

    fun exportLibraryPreset(preset: LibraryPreset): String {
        return when (preset.kind) {
            LibraryKind.LOOP -> exportLoop(preset.title, preset.nodes)
            LibraryKind.FUNCTION -> exportFunction(
                name = preset.title,
                expression = preset.expression,
                xStart = preset.xStart,
                xEnd = preset.xEnd,
                speed = preset.speed,
                isLoop = preset.isLoop,
            )
        }
    }

    fun exportBundle(
        loops: List<LoopPreset>,
        functions: List<FunctionPreset>,
    ): String {
        val loopsArray = JSONArray()
        loops.forEach { loop ->
            loopsArray.put(
                JSONObject()
                    .put("name", loop.name)
                    .put("nodes", encodeNodesJson(loop.nodes))
            )
        }
        val functionsArray = JSONArray()
        functions.forEach { fn ->
            functionsArray.put(
                JSONObject()
                    .put("name", fn.name)
                    .put("expression", fn.expression)
                    .put("xStart", fn.xStart.toDouble())
                    .put("xEnd", fn.xEnd.toDouble())
                    .put("speed", fn.speed.toDouble())
                    .put("isLoop", fn.isLoop)
            )
        }
        val root = JSONObject()
            .put("app", APP_TAG)
            .put("schemaVersion", SCHEMA_VERSION)
            .put("type", "bundle")
            .put("loops", loopsArray)
            .put("functions", functionsArray)
        return root.toString(2)
    }

    fun parseImportJson(rawJson: String): ImportParseResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return ImportParseResult.Error("JSON 内容为空")
        }
        if (trimmed.length > 200_000) {
            return ImportParseResult.Error("JSON 文件过大，请确认是有效的震动配置")
        }
        return try {
            val root = JSONObject(trimmed)
            val type = root.optString("type", "").lowercase()
            when (type) {
                "loop" -> {
                    val loop = parseLoopObject(root)
                        ?: return ImportParseResult.Error("循环节点数据无效或为空")
                    ImportParseResult.Success(loops = listOf(loop), functions = emptyList())
                }
                "function" -> {
                    val fnResult = parseFunctionObject(root)
                    fnResult.fold(
                        onSuccess = { fn ->
                            ImportParseResult.Success(loops = emptyList(), functions = listOf(fn))
                        },
                        onFailure = { e ->
                            ImportParseResult.Error(e.message ?: "震动函数配置无效")
                        },
                    )
                }
                "bundle" -> {
                    val loops = mutableListOf<ImportedLoop>()
                    val functions = mutableListOf<ImportedFunction>()
                    val loopsArray = root.optJSONArray("loops")
                    if (loopsArray != null) {
                        for (i in 0 until minOf(loopsArray.length(), 100)) {
                            val obj = loopsArray.optJSONObject(i) ?: continue
                            parseLoopObject(obj)?.let { loops += it }
                        }
                    }
                    val fnArray = root.optJSONArray("functions")
                    if (fnArray != null) {
                        for (i in 0 until minOf(fnArray.length(), 100)) {
                            val obj = fnArray.optJSONObject(i) ?: continue
                            parseFunctionObject(obj).getOrNull()?.let { functions += it }
                        }
                    }
                    if (loops.isEmpty() && functions.isEmpty()) {
                        ImportParseResult.Error("备份包中未找到合法的循环或函数配置")
                    } else {
                        ImportParseResult.Success(loops = loops, functions = functions)
                    }
                }
                else -> {
                    // Best-effort auto detection if type was omitted
                    when {
                        root.has("nodes") -> {
                            val loop = parseLoopObject(root)
                                ?: return ImportParseResult.Error("未识别到有效的节点数据")
                            ImportParseResult.Success(listOf(loop), emptyList())
                        }
                        root.has("expression") -> {
                            parseFunctionObject(root).fold(
                                onSuccess = { ImportParseResult.Success(emptyList(), listOf(it)) },
                                onFailure = { ImportParseResult.Error(it.message ?: "函数配置无效") },
                            )
                        }
                        else -> ImportParseResult.Error("不支持的 JSON 配置类型（缺少 type 字段）")
                    }
                }
            }
        } catch (e: Exception) {
            ImportParseResult.Error("JSON 格式解析失败，请检查文件内容是否完整")
        }
    }

    private fun encodeNodesJson(nodes: List<LoopNode>): JSONArray {
        val arr = JSONArray()
        nodes.forEach { node ->
            arr.put(
                JSONObject()
                    .put("durationMs", node.durationMs.coerceIn(20L, 3000L))
                    .put("amplitude", node.amplitude.coerceIn(0, 255))
            )
        }
        return arr
    }

    private fun parseLoopObject(obj: JSONObject): ImportedLoop? {
        val nodesArray = obj.optJSONArray("nodes") ?: return null
        val nodes = mutableListOf<LoopNode>()
        val maxNodes = minOf(nodesArray.length(), 20)
        for (i in 0 until maxNodes) {
            val item = nodesArray.optJSONObject(i) ?: continue
            val duration = item.optLong("durationMs", -1L)
            val amplitude = item.optInt("amplitude", -1)
            if (duration < 0L || amplitude < 0) continue
            nodes += LoopNode(
                id = (i + 1).toLong(),
                durationMs = duration.coerceIn(20L, 3000L),
                amplitude = amplitude.coerceIn(0, 255),
            )
        }
        if (nodes.isEmpty()) return null
        val name = obj.optString("name", "导入循环").trim().ifEmpty { "导入循环" }.take(30)
        return ImportedLoop(name = name, nodes = nodes)
    }

    private fun parseFunctionObject(obj: JSONObject): Result<ImportedFunction> {
        val rawExpr = obj.optString("expression", "").trim()
        val parsed = SafeExpression.parse(rawExpr)
        if (parsed is ParseResult.Invalid) {
            return Result.failure(IllegalArgumentException("函数安全校验未通过：${parsed.message}"))
        }
        val xStart = obj.optDouble("xStart", 0.0).toFloat()
            .let { if (it.isFinite()) it.coerceIn(-10f, 19.5f) else 0f }
        val xEnd = obj.optDouble("xEnd", 6.28).toFloat()
            .let { if (it.isFinite()) it.coerceIn(xStart + 0.5f, 20f) else xStart + 6.28f }
        val speed = obj.optDouble("speed", 1.6).toFloat()
            .let { if (it.isFinite()) it.coerceIn(0.2f, 8f) else 1.6f }
        val isLoop = obj.optBoolean("isLoop", true)
        val name = obj.optString("name", "导入函数").trim().ifEmpty { "导入函数" }.take(30)
        return Result.success(
            ImportedFunction(
                name = name,
                expression = rawExpr,
                xStart = xStart,
                xEnd = xEnd,
                speed = speed,
                isLoop = isLoop,
            )
        )
    }
}
