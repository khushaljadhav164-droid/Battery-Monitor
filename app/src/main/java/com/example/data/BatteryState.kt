package com.example.data

data class BatteryState(
    val level: Int = 50,
    val status: Int = android.os.BatteryManager.BATTERY_STATUS_DISCHARGING,
    val isCharging: Boolean = false,
    val voltage: Int = 3800, // in mV
    val temperature: Float = 28.5f, // in °C
    val currentNow: Int = -150, // in mA
    val estimatedWattage: Float = 0.57f, // in Watts
    val chargingSpeedType: String = "Normal Charging", // "Slow", "Normal", "Fast", "Super Fast"
    val health: String = "Good",
    val technology: String = "Li-ion",
    val cycleCount: Int = 218,
    val estimatedRemainingTime: String = "Calculating...",
    val wearPercentage: Float = 4.2f, // Est Battery Wear
    val lastRecordedTime: Long = System.currentTimeMillis()
)
