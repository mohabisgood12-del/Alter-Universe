package com.example.alter.data.local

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
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "world_states")
data class WorldStateEntity(
    @PrimaryKey val worldId: String,
    val worldMetaJson: String,
    val bodiesJson: String,
    val terrainDeltasJson: String,
    val activeCardIdsCsv: String,
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val playerPitch: Float,
    val discoveriesJson: String,
    val updatedAtMs: Long
)

@Entity(tableName = "user_prefs")
data class UserPrefsEntity(
    @PrimaryKey val id: Int = 0,
    val activeWorldId: String,
    val favoritesCsv: String,
    val unlockedCsv: String,
    val cameraMode: String,
    val visualTheme: String,
    val graphicsQuality: String,
    val privacyMode: String,
    val ageTier: String,
    val onboardingDone: Boolean,
    val timeOfDayHours: Float,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoDayNight: Boolean = true,
    val updatedAtMs: Long
)

@Entity(tableName = "world_snapshots")
data class WorldSnapshotEntity(
    @PrimaryKey val id: String,
    val worldId: String,
    val label: String,
    val payloadJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "world_events")
data class WorldEventEntity(
    @PrimaryKey val id: String,
    val worldId: String,
    val regionId: String,
    val actorName: String,
    val eventType: String,
    val summary: String,
    val previousSnapshotId: String?,
    val isReverted: Boolean,
    val timestampMs: Long
)

@Entity(tableName = "what_if_experiments")
data class WhatIfExperimentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val hypothesis: String,
    val sourceWorldId: String,
    val sourceRegionId: String,
    val branchName: String,
    val visibility: String,
    val payloadJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "world_notes")
data class WorldNoteEntity(
    @PrimaryKey val id: String,
    val worldId: String,
    val targetType: String,
    val targetId: String,
    val authorName: String,
    val title: String,
    val body: String,
    val posX: Float,
    val posY: Float,
    val posZ: Float,
    val isChallenge: Boolean,
    val isBookmarked: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "saved_combinations")
data class SavedCombinationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val cardIdsCsv: String,
    val synergyTitle: String,
    val summary: String
)

@Entity(tableName = "moderation_reports")
data class ModerationReportEntity(
    @PrimaryKey val id: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val details: String,
    val status: String,
    val createdAtMs: Long
)

@Dao
interface AlterDao {
    @Query("SELECT * FROM world_states ORDER BY updatedAtMs DESC")
    suspend fun getAllWorldStates(): List<WorldStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorldState(entity: WorldStateEntity)

    @Query("SELECT * FROM user_prefs WHERE id = 0 LIMIT 1")
    suspend fun getUserPrefs(): UserPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserPrefs(entity: UserPrefsEntity)

    @Query("SELECT * FROM world_snapshots WHERE worldId = :worldId ORDER BY createdAtMs DESC")
    fun observeSnapshots(worldId: String): Flow<List<WorldSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(entity: WorldSnapshotEntity)

    @Query("SELECT * FROM world_events WHERE worldId = :worldId ORDER BY timestampMs DESC LIMIT 100")
    fun observeEvents(worldId: String): Flow<List<WorldEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(entity: WorldEventEntity)

    @Query("SELECT * FROM what_if_experiments ORDER BY createdAtMs DESC")
    fun observeExperiments(): Flow<List<WhatIfExperimentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExperiment(entity: WhatIfExperimentEntity)

    @Query("DELETE FROM what_if_experiments WHERE id = :id")
    suspend fun deleteExperiment(id: String)

    @Query("SELECT * FROM world_notes WHERE worldId = :worldId ORDER BY createdAtMs DESC")
    fun observeNotes(worldId: String): Flow<List<WorldNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(entity: WorldNoteEntity)

    @Query("SELECT * FROM saved_combinations")
    fun observeCombinations(): Flow<List<SavedCombinationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCombination(entity: SavedCombinationEntity)

    @Query("SELECT * FROM moderation_reports ORDER BY createdAtMs DESC")
    fun observeReports(): Flow<List<ModerationReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(entity: ModerationReportEntity)

    @Query("DELETE FROM world_states")
    suspend fun deleteAllWorldStates()

    @Query("DELETE FROM user_prefs")
    suspend fun deleteAllUserPrefs()

    @Query("DELETE FROM world_snapshots")
    suspend fun deleteAllSnapshots()

    @Query("DELETE FROM world_events")
    suspend fun deleteAllEvents()

    @Query("DELETE FROM what_if_experiments")
    suspend fun deleteAllExperiments()

    @Query("DELETE FROM world_notes")
    suspend fun deleteAllNotes()

    @Query("DELETE FROM saved_combinations")
    suspend fun deleteAllCombinations()

    @Query("DELETE FROM moderation_reports")
    suspend fun deleteAllReports()

    @Transaction
    suspend fun clearAllLocalData() {
        deleteAllWorldStates()
        deleteAllUserPrefs()
        deleteAllSnapshots()
        deleteAllEvents()
        deleteAllExperiments()
        deleteAllNotes()
        deleteAllCombinations()
        deleteAllReports()
    }
}

@Database(
    entities = [
        WorldStateEntity::class,
        UserPrefsEntity::class,
        WorldSnapshotEntity::class,
        WorldEventEntity::class,
        WhatIfExperimentEntity::class,
        WorldNoteEntity::class,
        SavedCombinationEntity::class,
        ModerationReportEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AlterDatabase : RoomDatabase() {
    abstract fun alterDao(): AlterDao

    companion object {
        @Volatile
        private var INSTANCE: AlterDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_prefs ADD COLUMN soundEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_prefs ADD COLUMN hapticsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE user_prefs ADD COLUMN autoDayNight INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): AlterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlterDatabase::class.java,
                    "alter_universe_db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
