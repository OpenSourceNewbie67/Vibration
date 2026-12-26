package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

data class LoopNode(
    val id: Long,
    val durationMs: Long,
    val amplitude: Int, // 0 = rest/pause, 1..255 = strength
)

object LoopNodeCodec {
    fun encode(nodes: List<LoopNode>): String {
        return nodes.joinToString(";") {
            "${it.durationMs.coerceIn(20L, 5000L)}:${it.amplitude.coerceIn(0, 255)}"
        }
    }

    fun decode(encoded: String): List<LoopNode> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(";")
            .mapNotNull { pair ->
                val parts = pair.split(":")
                if (parts.size != 2) return@mapNotNull null
                val dur = parts[0].toLongOrNull()?.coerceIn(20L, 5000L) ?: return@mapNotNull null
                val amp = parts[1].toIntOrNull()?.coerceIn(0, 255) ?: return@mapNotNull null
                dur to amp
            }
            .mapIndexed { idx, (dur, amp) ->
                LoopNode(id = idx.toLong() + 1L, durationMs = dur, amplitude = amp)
            }
    }
}

@Entity(tableName = "loop_presets")
data class LoopPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val nodesSerialized: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "function_presets")
data class FunctionPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val expression: String,
    val xStart: Float,
    val xEnd: Float,
    val speed: Float,
    val isLoop: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "library_presets")
data class LibraryPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val category: String,      // "official" or "user"
    val kind: String,          // "loop" or "function"
    val tag: String,           // e.g. "节奏", "舒缓", "提醒", "机械"
    val nodesSerialized: String = "",
    val expression: String = "",
    val xStart: Float = 0f,
    val xEnd: Float = 6.28f,
    val speed: Float = 1.6f,
    val isLoop: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface LoopPresetDao {
    @Query("SELECT * FROM loop_presets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<LoopPresetEntity>>

    @Query("SELECT COUNT(*) FROM loop_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LoopPresetEntity): Long

    @Query("DELETE FROM loop_presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FunctionPresetDao {
    @Query("SELECT * FROM function_presets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<FunctionPresetEntity>>

    @Query("SELECT COUNT(*) FROM function_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FunctionPresetEntity): Long

    @Query("DELETE FROM function_presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LibraryPresetDao {
    @Query("SELECT * FROM library_presets ORDER BY category DESC, createdAt DESC")
    fun observeAll(): Flow<List<LibraryPresetEntity>>

    @Query("SELECT COUNT(*) FROM library_presets WHERE category = 'official'")
    suspend fun countOfficial(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LibraryPresetEntity): Long

    @Query("DELETE FROM library_presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [
        LoopPresetEntity::class,
        FunctionPresetEntity::class,
        LibraryPresetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HapticDatabase : RoomDatabase() {
    abstract fun loopPresetDao(): LoopPresetDao
    abstract fun functionPresetDao(): FunctionPresetDao
    abstract fun libraryPresetDao(): LibraryPresetDao
}
