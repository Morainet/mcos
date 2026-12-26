package com.morainet.mcos.android.host

import android.os.BatteryManager
import com.morainet.mcos.sdk.BatteryChargeStatus
import com.morainet.mcos.sdk.BatteryInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryStatusTest {
    @Test
    fun chargeStateComesFromTheBroadcastEvenAtOneHundredPercent() {
        val cases = mapOf(
            BatteryManager.BATTERY_STATUS_FULL to BatteryChargeStatus.FULLY_CHARGED,
            BatteryManager.BATTERY_STATUS_CHARGING to BatteryChargeStatus.CHARGING,
            BatteryManager.BATTERY_STATUS_DISCHARGING to BatteryChargeStatus.DISCHARGING,
            BatteryManager.BATTERY_STATUS_NOT_CHARGING to BatteryChargeStatus.NOT_CHARGING,
            BatteryManager.BATTERY_STATUS_UNKNOWN to BatteryChargeStatus.UNKNOWN,
            -1 to BatteryChargeStatus.UNKNOWN,
        )
        for ((raw, expected) in cases) {
            val battery = BatteryInfo(100, batteryChargeStatus(raw))
            assertEquals(expected, battery.chargeStatus)
            assertEquals(raw == BatteryManager.BATTERY_STATUS_CHARGING, battery.charging)
        }
    }
}
