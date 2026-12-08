package com.wattify.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "charging_sessions")
data class ChargingSession(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val endedAt: Long?,
    val startPercent: Int?,
    val endPercent: Int?,
    val durationSeconds: Long,
    val averagePowerW: Double?,
    val powerReadingCount: Int,
    val maxPowerW: Double?,
    val minTemperatureC: Float?,
    val maxTemperatureC: Float?,
    val source: String?
)

@Entity(
    tableName = "session_samples",
    foreignKeys = [ForeignKey(entity = ChargingSession::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("sampledAt")]
)
data class SessionSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val sampledAt: Long,
    val powerW: Double?,
    val voltageMv: Int?,
    val currentMa: Int?,
    val temperatureC: Float?,
    val levelPercent: Int?
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM charging_sessions ORDER BY startedAt DESC")
    fun observeSessions(): Flow<List<ChargingSession>>

    @Query("SELECT * FROM charging_sessions WHERE id = :id LIMIT 1")
    suspend fun getSession(id: String): ChargingSession?

    @Query("SELECT * FROM charging_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getOpenSession(): ChargingSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ChargingSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: SessionSample)

    @Query("SELECT * FROM session_samples WHERE sessionId = :sessionId ORDER BY sampledAt ASC")
    suspend fun getSamples(sessionId: String): List<SessionSample>

    @Query("DELETE FROM session_samples WHERE sessionId = :sessionId")
    suspend fun deleteSamples(sessionId: String)

    @Query("DELETE FROM charging_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM charging_sessions")
    suspend fun clearAll()
}

@Database(entities = [ChargingSession::class, SessionSample::class], version = 1, exportSchema = true)
abstract class WattifyDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        @Volatile private var instance: WattifyDatabase? = null
        fun get(context: Context): WattifyDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WattifyDatabase::class.java, "wattify.db")
                .build().also { instance = it }
        }
    }
}
