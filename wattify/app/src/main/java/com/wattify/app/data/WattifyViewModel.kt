package com.wattify.app.data

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wattify.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max

 data class MonitorState(
    val reading: BatteryReading? = null,
    val liveSamples: List<SessionSample> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val sessions: List<ChargingSession> = emptyList(),
    val estimateMinutes: Long? = null,
    val activeDurationSeconds: Long = 0
)

class WattifyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ChargingRepository(application)
    private val prefsRepo = PreferencesRepository(application)
    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state.asStateFlow()
    private var active: ActiveSession? = null
    private var checkedForOpenSession = false
    private val trend = ArrayDeque<Pair<Long, Int>>()
    private var last80Alert = false
    private var last100Alert = false
    private var previousPlugged: Boolean? = null

    init {
        viewModelScope.launch { repository.sessions.collect { rows -> _state.value = _state.value.copy(sessions = rows) } }
        viewModelScope.launch { prefsRepo.preferences.collect { value -> _state.value = _state.value.copy(preferences = value) } }
        viewModelScope.launch { repository.readings().collect { reading -> onReading(reading) } }
    }

    private suspend fun onReading(reading: BatteryReading) {
        val now = reading.sampledAt
        val prior = _state.value.reading
        val plugged = reading.source != null
        if (!checkedForOpenSession) {
            val open = repository.openSession()
            if (open != null) active = ActiveSession.restore(open, repository.getSamples(open.id))
            checkedForOpenSession = true
        }
        if (plugged && active == null) active = ActiveSession(UUID.randomUUID().toString(), now, reading.levelPercent, reading.source)
        val current = active
        if (current != null && plugged) {
            current.lastPercent = reading.levelPercent
            reading.estimatedBatteryPowerW?.let { power ->
                current.powerSum += power
                current.powerCount += 1
                current.maxPower = max(current.maxPower ?: 0.0, power)
            }
            reading.temperatureC?.let { temp ->
                current.minTemp = current.minTemp?.let { minOf(it, temp) } ?: temp
                current.maxTemp = current.maxTemp?.let { maxOf(it, temp) } ?: temp
            }
            if (now - current.lastSampleAt >= 10_000) {
                repository.saveSession(current.toEntity(now, endPercent = null))
                repository.addSample(
                    SessionSample(
                        sessionId = current.id,
                        sampledAt = now,
                        powerW = reading.estimatedBatteryPowerW,
                        voltageMv = reading.voltageMv,
                        currentMa = reading.currentMa,
                        temperatureC = reading.temperatureC,
                        levelPercent = reading.levelPercent
                    )
                )
                current.lastSampleAt = now
            }
        } else if (!plugged && current != null) {
            repository.saveSession(current.toEntity(now, reading.levelPercent).copy(endedAt = now))
            active = null
        }
        if (reading.isCharging && reading.levelPercent != null) {
            trend.addLast(now to reading.levelPercent)
            while (trend.isNotEmpty() && now - trend.first().first > 8 * 60_000) trend.removeFirst()
        } else if (!reading.isCharging) trend.clear()
        val estimate = estimateMinutes(reading.levelPercent, now)
        _state.value = _state.value.copy(
            reading = reading,
            liveSamples = appendLive(_state.value.liveSamples, reading),
            estimateMinutes = estimate,
            activeDurationSeconds = active?.let { (now - it.startedAt).coerceAtLeast(0) / 1_000 } ?: 0
        )
        maybeNotify(reading, prior)
    }

    private fun estimateMinutes(level: Int?, now: Long): Long? {
        if (level == null || trend.size < 2) return null
        val first = trend.first()
        val last = trend.last()
        val gained = last.second - first.second
        val elapsedMinutes = (last.first - first.first) / 60_000.0
        if (gained <= 0 || elapsedMinutes < 1.5 || level >= 100) return null
        val percentPerMinute = gained / elapsedMinutes
        if (percentPerMinute <= 0.02) return null
        return (((100 - level) / percentPerMinute).toLong()).takeIf { it in 1..1_440 }
    }

    private fun appendLive(existing: List<SessionSample>, r: BatteryReading): List<SessionSample> {
        val sample = SessionSample(
            sessionId = active?.id ?: "live",
            sampledAt = r.sampledAt,
            powerW = r.estimatedBatteryPowerW,
            voltageMv = r.voltageMv,
            currentMa = r.currentMa,
            temperatureC = r.temperatureC,
            levelPercent = r.levelPercent
        )
        return (existing + sample).takeLast(1_800)
    }

    private fun maybeNotify(reading: BatteryReading, prior: BatteryReading?) {
        val p = _state.value.preferences
        if (!p.alertsEnabled || !hasNotificationPermission(getApplication())) return
        val isPlugged = reading.source != null
        if (previousPlugged != null && previousPlugged != isPlugged) {
            postNotification(if (isPlugged) "Charging started" else "Charging disconnected", if (isPlugged) "WATTIFY is recording battery-side readings." else "Your charging session has ended.")
        }
        previousPlugged = isPlugged
        val level = reading.levelPercent
        if (p.alertAt80 && level != null && level >= 80 && prior?.levelPercent != level && !last80Alert) {
            postNotification("Battery at 80%", "Your battery has reached 80%.")
            last80Alert = true
        }
        if (level != null && level < 80) last80Alert = false
        if (p.alertAt100 && level == 100 && prior?.levelPercent != 100 && !last100Alert) {
            postNotification("Battery fully charged", "The battery level is 100%.")
            last100Alert = true
        }
        if (level != null && level < 100) last100Alert = false
        if (reading.temperatureC != null && reading.temperatureC >= 45f && (prior?.temperatureC ?: 0f) < 45f) {
            postNotification("Battery temperature is high", "Battery sensor reports ${"%.1f".format(reading.temperatureC)} °C. Consider disconnecting the charger and letting the device cool.")
        }
    }

    private fun postNotification(title: String, text: String) {
        val context = getApplication<Application>()
        if (!hasNotificationPermission(context)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Charging alerts", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wattify_status)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).notify(title.hashCode(), notification) }
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun setTheme(value: String) = prefsRepo.setTheme(value)
    suspend fun setHaptics(value: Boolean) = prefsRepo.setHaptics(value)
    suspend fun setAlerts(value: Boolean) = prefsRepo.setAlerts(value)
    suspend fun setAlert80(value: Boolean) = prefsRepo.setAlert80(value)
    suspend fun setAlert100(value: Boolean) = prefsRepo.setAlert100(value)
    suspend fun finishOnboarding() = prefsRepo.finishOnboarding()
    suspend fun deleteSession(id: String) = repository.deleteSession(id)
    suspend fun clearHistory() = repository.clearHistory()
    suspend fun loadSessionSamples(id: String): List<SessionSample> = repository.getSamples(id)

    private class ActiveSession(val id: String, val startedAt: Long, val startPercent: Int?, val source: String?) {
        var lastPercent: Int? = startPercent
        var powerSum = 0.0
        var powerCount = 0
        var maxPower: Double? = null
        var minTemp: Float? = null
        var maxTemp: Float? = null
        var lastSampleAt = startedAt - 10_000
        fun toEntity(now: Long, endPercent: Int?): ChargingSession = ChargingSession(
            id = id,
            startedAt = startedAt,
            endedAt = endPercent?.let { now },
            startPercent = startPercent,
            endPercent = endPercent,
            durationSeconds = ((now - startedAt).coerceAtLeast(0) / 1_000),
            averagePowerW = if (powerCount > 0) powerSum / powerCount else null,
            powerReadingCount = powerCount,
            maxPowerW = maxPower,
            minTemperatureC = minTemp,
            maxTemperatureC = maxTemp,
            source = source
        )

        companion object {
            fun restore(session: ChargingSession, samples: List<SessionSample>): ActiveSession = ActiveSession(
                id = session.id,
                startedAt = session.startedAt,
                startPercent = session.startPercent,
                source = session.source
            ).apply {
                powerCount = session.powerReadingCount
                powerSum = (session.averagePowerW ?: 0.0) * powerCount
                maxPower = session.maxPowerW ?: samples.mapNotNull { it.powerW }.maxOrNull()
                minTemp = session.minTemperatureC ?: samples.mapNotNull { it.temperatureC }.minOrNull()
                maxTemp = session.maxTemperatureC ?: samples.mapNotNull { it.temperatureC }.maxOrNull()
                lastPercent = samples.lastOrNull()?.levelPercent ?: session.endPercent ?: session.startPercent
                lastSampleAt = samples.lastOrNull()?.sampledAt ?: (session.startedAt - 10_000)
            }
        }
    }

    companion object { private const val CHANNEL_ID = "wattify_charging_alerts" }
}
