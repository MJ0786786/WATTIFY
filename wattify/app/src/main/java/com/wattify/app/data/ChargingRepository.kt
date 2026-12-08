package com.wattify.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Coordinates Android battery sensors and the local Room store. */
class ChargingRepository(context: Context) {
    private val reader = BatteryReader(context.applicationContext)
    private val dao = WattifyDatabase.get(context).sessionDao()

    val sessions: Flow<List<ChargingSession>> = dao.observeSessions()

    fun readings(): Flow<BatteryReading> = flow {
        while (true) {
            emit(reader.read())
            delay(SAMPLE_PERIOD_MS)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun openSession(): ChargingSession? = dao.getOpenSession()
    suspend fun getSamples(sessionId: String): List<SessionSample> = dao.getSamples(sessionId)
    suspend fun saveSession(session: ChargingSession) = dao.upsertSession(session)
    suspend fun addSample(sample: SessionSample) = dao.insertSample(sample)
    suspend fun deleteSession(sessionId: String) = dao.deleteSession(sessionId)
    suspend fun clearHistory() = dao.clearAll()

    private companion object { const val SAMPLE_PERIOD_MS = 1_500L }
}
