package com.wattify.app.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs

/** A single set of values read from Android's battery APIs; nullable fields mean unavailable. */
data class BatteryReading(
    val sampledAt: Long = System.currentTimeMillis(),
    val levelPercent: Int?,
    val voltageMv: Int?,
    val currentMa: Int?,
    val temperatureC: Float?,
    val status: ChargeStatus,
    val source: String?,
    val technology: String?,
    val chargeCounterMah: Float?
) {
    val isCharging: Boolean get() = status == ChargeStatus.CHARGING || status == ChargeStatus.FULL
    val estimatedBatteryPowerW: Double?
        get() = BatteryMath.batterySideWatts(voltageMv, currentMa, isCharging)
}

enum class ChargeStatus { CHARGING, DISCHARGING, FULL, NOT_CHARGING, UNKNOWN }

object BatteryMath {
    /** Returns an estimated battery-side power in watts; this is not charger output. */
    fun batterySideWatts(voltageMv: Int?, currentMa: Int?, isCharging: Boolean): Double? {
        if (!isCharging || voltageMv == null || currentMa == null) return null
        if (voltageMv !in 2_000..20_000 || currentMa !in 1..20_000) return null
        return voltageMv.toDouble() * currentMa.toDouble() / 1_000_000.0
    }
}

class BatteryReader(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    fun read(): BatteryReading {
        val intent = appContext.registerReceiver(null, filter)
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else null
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> ChargeStatus.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeStatus.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> ChargeStatus.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> ChargeStatus.NOT_CHARGING
            else -> ChargeStatus.UNKNOWN
        }
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when {
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> "USB"
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> "AC power"
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> "Wireless"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && plugged and BatteryManager.BATTERY_PLUGGED_DOCK != 0 -> "Dock"
            plugged != 0 -> "Other"
            else -> null
        }
        val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it in 2_000..20_000 }
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temperature = tempTenths.takeIf { it in 0..1_000 }?.div(10f)
        val rawCurrentMicroAmps = runCatching { manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrNull()
        val currentMa = rawCurrentMicroAmps
            ?.takeIf { it != Int.MIN_VALUE && it != 0 }
            ?.let { (abs(it.toLong()) / 1_000L).toInt() }
            ?.takeIf { it in 1..20_000 }
        val rawCounterMicroAh = runCatching { manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }.getOrNull()
        val chargeCounterMah = rawCounterMicroAh
            ?.takeIf { it > 0 && it != Int.MAX_VALUE }
            ?.div(1_000f)
            ?.takeIf { it in 1f..20_000f }
        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.trim()?.takeIf { it.isNotEmpty() }
        return BatteryReading(
            levelPercent = percent,
            voltageMv = voltage,
            currentMa = currentMa,
            temperatureC = temperature,
            status = status,
            source = source,
            technology = technology,
            chargeCounterMah = chargeCounterMah
        )
    }
}
