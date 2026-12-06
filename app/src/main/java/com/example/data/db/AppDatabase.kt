package com.example.data.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val folder: String,
    val isTemplate: Boolean,
    val componentCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val payloadJson: String
)

@Entity(tableName = "simulation_history")
data class SimHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val projectName: String,
    val mode: String,
    val converged: Boolean,
    val elapsedMs: Long,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_presets")
data class CustomPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val baseTypeId: String,
    val categoryName: String,
    val payloadJson: String
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("SELECT * FROM simulation_history ORDER BY timestamp DESC LIMIT 100")
    fun observeSimHistory(): Flow<List<SimHistoryEntity>>

    @Insert
    suspend fun insertSimHistory(entry: SimHistoryEntity)

    @Query("SELECT * FROM custom_presets ORDER BY name ASC")
    fun observeCustomPresets(): Flow<List<CustomPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomPreset(entity: CustomPresetEntity)

    @Query("DELETE FROM custom_presets WHERE id = :id")
    suspend fun deleteCustomPreset(id: String)
}

@Database(
    entities = [ProjectEntity::class, SimHistoryEntity::class, CustomPresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "perfect_simulator.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
