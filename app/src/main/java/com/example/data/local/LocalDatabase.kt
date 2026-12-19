package com.example.data.local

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
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Long = 3500L,
    val totalDistanceMeters: Long = 0L,
    val totalCoinsEarned: Long = 0L,
    val bestDistancesCsv: String = "",
    val selectedBuildId: Long = 1L,
    val selectedTrackId: String = "countryside",
    val unlockedChassisCsv: String = "buggy",
    val unlockedWheelsCsv: String = "all_terrain",
    val unlockedModulesCsv: String = "drive:rwd,aero:none,susp:standard,boost:stock,gadget:none",
    val unlockedTracksCsv: String = "countryside",
    val missionTiersCsv: String = "",
    val missionProgressCsv: String = "",
    val driverXp: Long = 0L,
    val winStreak: Int = 0,
    val chestsOpened: Int = 0,
    val dailyCompletedKey: String = "",
    val defeatedBossesCsv: String = ""
)

@Entity(tableName = "custom_builds")
data class CustomBuildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val chassisId: String,
    val wheelId: String,
    val driveModeId: String,
    val aeroId: String,
    val suspensionKitId: String,
    val boostModId: String,
    val gadgetId: String = "none",
    val paintHex: String,
    val engineLevel: Int = 1,
    val suspensionLevel: Int = 1,
    val tiresLevel: Int = 1,
    val fuelTankLevel: Int = 1,
    val nitroLevel: Int = 1,
    val exhaustFlameHex: String = "#00E5FF",
    val neonGlowHex: String = "#A855F7",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "race_runs")
data class RaceRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val buildName: String,
    val chassisId: String,
    val trackId: String,
    val distanceMeters: Long,
    val coinsCollected: Long,
    val airTimeBonus: Long,
    val flipsCount: Int,
    val endReason: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM custom_builds ORDER BY id ASC")
    fun observeBuilds(): Flow<List<CustomBuildEntity>>

    @Query("SELECT * FROM custom_builds ORDER BY id ASC")
    suspend fun getBuildsOnce(): List<CustomBuildEntity>

    @Query("SELECT * FROM custom_builds WHERE id = :buildId")
    suspend fun getBuildById(buildId: Long): CustomBuildEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuild(build: CustomBuildEntity): Long

    @Update
    suspend fun updateBuild(build: CustomBuildEntity)

    @Query("DELETE FROM custom_builds WHERE id = :buildId")
    suspend fun deleteBuildById(buildId: Long)

    @Query("SELECT * FROM race_runs ORDER BY createdAtMillis DESC LIMIT 30")
    fun observeRecentRuns(): Flow<List<RaceRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: RaceRunEntity)
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        CustomBuildEntity::class,
        RaceRunEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class HillRushDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: HillRushDatabase? = null

        fun getInstance(context: Context): HillRushDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HillRushDatabase::class.java,
                    "hill_rush_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
