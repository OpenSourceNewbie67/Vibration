package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class LoopPreset(
    val id: Long,
    val name: String,
    val nodes: List<LoopNode>,
    val updatedAt: Long,
) {
    val totalDurationMs: Long
        get() = nodes.sumOf { it.durationMs }
}

data class FunctionPreset(
    val id: Long,
    val name: String,
    val expression: String,
    val xStart: Float,
    val xEnd: Float,
    val speed: Float,
    val isLoop: Boolean,
    val updatedAt: Long,
)

enum class LibraryCategory(val key: String) {
    OFFICIAL("official"),
    USER("user"),
}

enum class LibraryKind(val key: String) {
    LOOP("loop"),
    FUNCTION("function"),
}

data class LibraryPreset(
    val id: Long,
    val title: String,
    val description: String,
    val category: LibraryCategory,
    val kind: LibraryKind,
    val tag: String,
    val nodes: List<LoopNode>,
    val expression: String,
    val xStart: Float,
    val xEnd: Float,
    val speed: Float,
    val isLoop: Boolean,
    val createdAt: Long,
)

class HapticRepository(
    private val loopDao: LoopPresetDao,
    private val functionDao: FunctionPresetDao,
    private val libraryDao: LibraryPresetDao,
) {
    val loopPresets: Flow<List<LoopPreset>> = loopDao.observeAll().map { entities ->
        entities.map { entity ->
            LoopPreset(
                id = entity.id,
                name = entity.name,
                nodes = LoopNodeCodec.decode(entity.nodesSerialized),
                updatedAt = entity.updatedAt,
            )
        }
    }

    val functionPresets: Flow<List<FunctionPreset>> = functionDao.observeAll().map { entities ->
        entities.map { entity ->
            FunctionPreset(
                id = entity.id,
                name = entity.name,
                expression = entity.expression,
                xStart = entity.xStart,
                xEnd = entity.xEnd,
                speed = entity.speed,
                isLoop = entity.isLoop,
                updatedAt = entity.updatedAt,
            )
        }
    }

    val libraryPresets: Flow<List<LibraryPreset>> = libraryDao.observeAll().map { entities ->
        entities.map { entity ->
            LibraryPreset(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                category = if (entity.category == LibraryCategory.USER.key) {
                    LibraryCategory.USER
                } else {
                    LibraryCategory.OFFICIAL
                },
                kind = if (entity.kind == LibraryKind.FUNCTION.key) {
                    LibraryKind.FUNCTION
                } else {
                    LibraryKind.LOOP
                },
                tag = entity.tag,
                nodes = LoopNodeCodec.decode(entity.nodesSerialized),
                expression = entity.expression,
                xStart = entity.xStart,
                xEnd = entity.xEnd,
                speed = entity.speed,
                isLoop = entity.isLoop,
                createdAt = entity.createdAt,
            )
        }
    }

    suspend fun saveLoopPreset(id: Long = 0L, name: String, nodes: List<LoopNode>): Long {
        val cleanName = name.trim().ifEmpty { "未命名循环" }
        return loopDao.upsert(
            LoopPresetEntity(
                id = id,
                name = cleanName,
                nodesSerialized = LoopNodeCodec.encode(nodes),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteLoopPreset(id: Long) {
        loopDao.deleteById(id)
    }

    suspend fun saveFunctionPreset(
        id: Long = 0L,
        name: String,
        expression: String,
        xStart: Float,
        xEnd: Float,
        speed: Float,
        isLoop: Boolean,
    ): Long {
        val cleanName = name.trim().ifEmpty { "未命名函数" }
        return functionDao.upsert(
            FunctionPresetEntity(
                id = id,
                name = cleanName,
                expression = expression.trim(),
                xStart = xStart,
                xEnd = xEnd,
                speed = speed,
                isLoop = isLoop,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteFunctionPreset(id: Long) {
        functionDao.deleteById(id)
    }

    suspend fun saveLoopToLibrary(
        title: String,
        description: String,
        tag: String,
        nodes: List<LoopNode>,
    ): Long {
        return libraryDao.upsert(
            LibraryPresetEntity(
                title = title.trim().ifEmpty { "我的循环创意" },
                description = description.trim().ifEmpty { "用户自定义保存的 ${nodes.size} 节点震动循环" },
                category = LibraryCategory.USER.key,
                kind = LibraryKind.LOOP.key,
                tag = tag.trim().ifEmpty { "创意" },
                nodesSerialized = LoopNodeCodec.encode(nodes),
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun saveFunctionToLibrary(
        title: String,
        description: String,
        tag: String,
        expression: String,
        xStart: Float,
        xEnd: Float,
        speed: Float,
        isLoop: Boolean,
    ): Long {
        return libraryDao.upsert(
            LibraryPresetEntity(
                title = title.trim().ifEmpty { "我的函数创意" },
                description = description.trim().ifEmpty { "自定义数学波形：$expression" },
                category = LibraryCategory.USER.key,
                kind = LibraryKind.FUNCTION.key,
                tag = tag.trim().ifEmpty { "波形" },
                expression = expression.trim(),
                xStart = xStart,
                xEnd = xEnd,
                speed = speed,
                isLoop = isLoop,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteLibraryPreset(id: Long) {
        libraryDao.deleteById(id)
    }

    suspend fun seedInitialPresetsIfEmpty() {
        if (loopDao.count() == 0) {
            loopDao.upsert(
                LoopPresetEntity(
                    name = "心跳双连击",
                    nodesSerialized = LoopNodeCodec.encode(
                        listOf(
                            LoopNode(1, 90, 210),
                            LoopNode(2, 110, 0),
                            LoopNode(3, 130, 255),
                            LoopNode(4, 480, 0),
                        )
                    ),
                )
            )
            loopDao.upsert(
                LoopPresetEntity(
                    name = "阶梯唤醒",
                    nodesSerialized = LoopNodeCodec.encode(
                        listOf(
                            LoopNode(1, 140, 80),
                            LoopNode(2, 80, 0),
                            LoopNode(3, 140, 150),
                            LoopNode(4, 80, 0),
                            LoopNode(5, 180, 240),
                            LoopNode(6, 260, 0),
                        )
                    ),
                )
            )
        }
        if (functionDao.count() == 0) {
            functionDao.upsert(
                FunctionPresetEntity(
                    name = "正弦呼吸",
                    expression = "0.5*sin(x)+0.5",
                    xStart = 0f,
                    xEnd = 6.28f,
                    speed = 1.6f,
                    isLoop = true,
                )
            )
            functionDao.upsert(
                FunctionPresetEntity(
                    name = "衰减余震",
                    expression = "exp(-x/3)*abs(sin(3*x))",
                    xStart = 0f,
                    xEnd = 8f,
                    speed = 2.0f,
                    isLoop = false,
                )
            )
        }
        if (libraryDao.countOfficial() == 0) {
            seedOfficialLibrary()
        }
    }

    private suspend fun seedOfficialLibrary() {
        val officialItems = listOf(
            LibraryPresetEntity(
                title = "SOS 求救信号",
                description = "标准摩斯电码三短、三长、三短节奏",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.LOOP.key,
                tag = "信号",
                nodesSerialized = LoopNodeCodec.encode(
                    listOf(
                        LoopNode(1, 90, 240), LoopNode(2, 80, 0),
                        LoopNode(3, 90, 240), LoopNode(4, 80, 0),
                        LoopNode(5, 90, 240), LoopNode(6, 180, 0),
                        LoopNode(7, 260, 255), LoopNode(8, 100, 0),
                        LoopNode(9, 260, 255), LoopNode(10, 100, 0),
                        LoopNode(11, 260, 255), LoopNode(12, 180, 0),
                        LoopNode(13, 90, 240), LoopNode(14, 80, 0),
                        LoopNode(15, 90, 240), LoopNode(16, 80, 0),
                        LoopNode(17, 90, 240), LoopNode(18, 520, 0),
                    )
                ),
            ),
            LibraryPresetEntity(
                title = "机械钟表滴答",
                description = "清脆均匀的低负荷短促微震节拍",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.LOOP.key,
                tag = "机械",
                nodesSerialized = LoopNodeCodec.encode(
                    listOf(
                        LoopNode(1, 35, 160),
                        LoopNode(2, 465, 0),
                        LoopNode(3, 28, 105),
                        LoopNode(4, 472, 0),
                    )
                ),
            ),
            LibraryPresetEntity(
                title = "雨滴渐密",
                description = "间隔越来越短、力度逐渐提升的落点脉冲",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.LOOP.key,
                tag = "节奏",
                nodesSerialized = LoopNodeCodec.encode(
                    listOf(
                        LoopNode(1, 60, 90), LoopNode(2, 340, 0),
                        LoopNode(3, 60, 130), LoopNode(4, 240, 0),
                        LoopNode(5, 70, 175), LoopNode(6, 150, 0),
                        LoopNode(7, 80, 220), LoopNode(8, 90, 0),
                        LoopNode(9, 120, 255), LoopNode(10, 320, 0),
                    )
                ),
            ),
            LibraryPresetEntity(
                title = "双击确认",
                description = "干脆利落的轻重双振交互反馈",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.LOOP.key,
                tag = "提醒",
                nodesSerialized = LoopNodeCodec.encode(
                    listOf(
                        LoopNode(1, 55, 165),
                        LoopNode(2, 70, 0),
                        LoopNode(3, 85, 255),
                        LoopNode(4, 520, 0),
                    )
                ),
            ),
            LibraryPresetEntity(
                title = "禅意呼吸引导",
                description = "柔和缓慢的正弦波，适合静心与呼吸节拍",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "舒缓",
                expression = "0.5*sin(x)+0.5",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 0.8f,
                isLoop = true,
            ),
            LibraryPresetEntity(
                title = "马达预热爬坡",
                description = "平方曲线平滑蓄力，由静至满强度",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "机械",
                expression = "(x/4)^2",
                xStart = 0f,
                xEnd = 4f,
                speed = 1.0f,
                isLoop = false,
            ),
            LibraryPresetEntity(
                title = "双峰心跳函数",
                description = "平滑紧致的双波峰周期脉动",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "节奏",
                expression = "abs(sin(x))^2",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 2.0f,
                isLoop = true,
            ),
            LibraryPresetEntity(
                title = "钟摆衰减余波",
                description = "瞬时爆发后指数衰减的弹簧余震",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "物理",
                expression = "exp(-x/3)*abs(sin(3*x))",
                xStart = 0f,
                xEnd = 8f,
                speed = 2.0f,
                isLoop = false,
            ),
            LibraryPresetEntity(
                title = "方波闹钟节拍",
                description = "高辨识度 0/1 切换强提醒波形",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "提醒",
                expression = "sq(x)",
                xStart = 0f,
                xEnd = 6.28f,
                speed = 3.2f,
                isLoop = true,
            ),
            LibraryPresetEntity(
                title = "锯齿蓄力扫描",
                description = "线性升压至顶峰后立即归零重来",
                category = LibraryCategory.OFFICIAL.key,
                kind = LibraryKind.FUNCTION.key,
                tag = "合成",
                expression = "saw(x)",
                xStart = 0f,
                xEnd = 6f,
                speed = 2.0f,
                isLoop = true,
            ),
        )
        officialItems.forEach { libraryDao.upsert(it) }
    }
}
