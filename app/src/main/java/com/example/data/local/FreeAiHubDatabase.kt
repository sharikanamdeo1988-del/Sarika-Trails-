package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "ai_tools")
data class AiToolEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val description: String,
    val website: String,
    val free: Boolean,
    val pricing: String,
    val logo: String,
    val rating: Double,
    val featured: Boolean,
    val trending: Boolean,
    val isNew: Boolean,
    val previewGroup: String,
    val featuresSerialized: String,
    val tagsSerialized: String,
    val sortOrder: Int
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val toolId: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Dao
interface AiToolDao {
    @Query("SELECT * FROM ai_tools ORDER BY sortOrder ASC")
    fun observeAllTools(): Flow<List<AiToolEntity>>

    @Query("SELECT COUNT(*) FROM ai_tools")
    suspend fun getToolCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tools: List<AiToolEntity>)

    @Query("DELETE FROM ai_tools")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT toolId FROM bookmarks ORDER BY savedAt DESC")
    fun observeBookmarkedIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE toolId = :toolId")
    suspend fun deleteBookmark(toolId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE toolId = :toolId)")
    suspend fun isBookmarked(toolId: String): Boolean
}

@Database(
    entities = [AiToolEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FreeAiHubDatabase : RoomDatabase() {
    abstract fun aiToolDao(): AiToolDao
    abstract fun bookmarkDao(): BookmarkDao
}
