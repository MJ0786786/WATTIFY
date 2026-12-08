package com.wattify.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryMathTest {
    @Test fun computesBatterySideEstimateFromMillivoltsAndMilliamps() {
        assertEquals(15.132, BatteryMath.batterySideWatts(4_850, 3_120, true)!!, 0.0001)
    }

    @Test fun rejectsPowerWhenNotChargingOrReadingMissing() {
        assertNull(BatteryMath.batterySideWatts(4_000, 2_000, false))
        assertNull(BatteryMath.batterySideWatts(null, 2_000, true))
        assertNull(BatteryMath.batterySideWatts(4_000, null, true))
    }

    @Test fun rejectsImplausibleSensorValues() {
        assertNull(BatteryMath.batterySideWatts(0, 2_000, true))
        assertNull(BatteryMath.batterySideWatts(4_000, -2_000, true))
        assertNull(BatteryMath.batterySideWatts(4_000, 50_000, true))
    }
}
