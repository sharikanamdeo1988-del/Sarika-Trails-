package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface GarmentDao {
    @Query("SELECT * FROM user_garments ORDER BY createdAt DESC")
    fun getAllGarments(): Flow<List<UserGarmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGarment(entity: UserGarmentEntity)

    @Query("DELETE FROM user_garments WHERE id = :id")
    suspend fun deleteGarmentById(id: String)
}

@Dao
interface SavedLookDao {
    @Query("SELECT * FROM saved_looks ORDER BY createdAt DESC")
    fun getAllLooks(): Flow<List<SavedLookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLook(entity: SavedLookEntity)

    @Query("DELETE FROM saved_looks WHERE id = :id")
    suspend fun deleteLookById(id: String)
}

@Database(
    entities = [UserGarmentEntity::class, SavedLookEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AtelierDatabase : RoomDatabase() {
    abstract fun garmentDao(): GarmentDao
    abstract fun savedLookDao(): SavedLookDao

    companion object {
        @Volatile
        private var INSTANCE: AtelierDatabase? = null

        fun getInstance(context: Context): AtelierDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AtelierDatabase::class.java,
                    "drape_ar_atelier.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
