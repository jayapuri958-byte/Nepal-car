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

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val totalCoins: Int = 0,
    val selectedPlaceId: String = "pokhara",
    val selectedCarId: String = "sherpa_gt",
    val racesCompleted: Int = 0,
)

@Entity(tableName = "race_records")
data class RaceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val placeId: String,
    val carId: String,
    val distanceMeters: Float,
    val coinsEarned: Int,
    val collisions: Int,
    val completed: Boolean,
    val elapsedSeconds: Float,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Dao
interface GameDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgressOnce(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlayerProgressEntity)

    @Insert
    suspend fun insertRaceRecord(record: RaceRecordEntity)

    @Query("SELECT placeId, MIN(elapsedSeconds) as bestSeconds FROM race_records WHERE completed = 1 GROUP BY placeId")
    fun observeBestTimes(): Flow<List<PlaceBestTime>>

    @Query("DELETE FROM race_records")
    suspend fun clearRecords()

    @Query("DELETE FROM player_progress")
    suspend fun clearProgress()
}

data class PlaceBestTime(
    val placeId: String,
    val bestSeconds: Float,
)

@Database(
    entities = [PlayerProgressEntity::class, RaceRecordEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "car_racing_nepal.db",
                ).build().also { INSTANCE = it }
            }
    }
}

class GameRepository(private val dao: GameDao) {
    val progressFlow: Flow<PlayerProgressEntity?> = dao.observeProgress()
    val bestTimesFlow: Flow<List<PlaceBestTime>> = dao.observeBestTimes()

    suspend fun ensureInitialized() {
        if (dao.getProgressOnce() == null) {
            dao.upsertProgress(PlayerProgressEntity())
        }
    }

    suspend fun addCoins(earned: Int) {
        if (earned <= 0) return
        val current = dao.getProgressOnce() ?: PlayerProgressEntity()
        dao.upsertProgress(current.copy(totalCoins = current.totalCoins + earned))
    }

    suspend fun selectPlace(placeId: String) {
        val current = dao.getProgressOnce() ?: PlayerProgressEntity()
        dao.upsertProgress(current.copy(selectedPlaceId = placeId))
    }

    suspend fun selectCar(carId: String) {
        val current = dao.getProgressOnce() ?: PlayerProgressEntity()
        dao.upsertProgress(current.copy(selectedCarId = carId))
    }

    suspend fun recordRaceResult(
        placeId: String,
        carId: String,
        distanceMeters: Float,
        coinsEarned: Int,
        collisions: Int,
        completed: Boolean,
        elapsedSeconds: Float,
    ) {
        dao.insertRaceRecord(
            RaceRecordEntity(
                placeId = placeId,
                carId = carId,
                distanceMeters = distanceMeters,
                coinsEarned = coinsEarned,
                collisions = collisions,
                completed = completed,
                elapsedSeconds = elapsedSeconds,
            )
        )
        if (completed) {
            val current = dao.getProgressOnce() ?: PlayerProgressEntity()
            dao.upsertProgress(current.copy(racesCompleted = current.racesCompleted + 1))
        }
    }

    suspend fun resetAllProgress() {
        dao.clearRecords()
        dao.clearProgress()
        dao.upsertProgress(PlayerProgressEntity())
    }
}
