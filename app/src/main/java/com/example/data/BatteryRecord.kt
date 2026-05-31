package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "battery_records")
data class BatteryRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: Int,
    val temperature: Float,
    val voltage: Int, // in mV
    val currentNow: Int, // in mA
    val wattage: Float, // in W
    val state: String, // "charging", "discharging", "full", "not_charging"
    val isGaming: Boolean = false,
    val isScreenOn: Boolean = true
)
