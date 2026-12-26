package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transform_history")
data class TransformHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val inputText: String,
    val outputText: String,
    val modeWire: String,
    val intensityWire: String,
    val rawJson: String,
    val latencyMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface TransformHistoryDao {
    @Query("SELECT * FROM transform_history ORDER BY createdAt DESC LIMIT 120")
    fun observeRecent(): Flow<List<TransformHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransformHistoryEntity)

    @Query("DELETE FROM transform_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transform_history")
    suspend fun clearAll()
}

@Database(
    entities = [TransformHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VibeKeyDatabase : RoomDatabase() {
    abstract fun historyDao(): TransformHistoryDao

    companion object {
        @Volatile
        private var instance: VibeKeyDatabase? = null

        fun getInstance(context: Context): VibeKeyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VibeKeyDatabase::class.java,
                    "vibekey_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
