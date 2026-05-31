package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

object NumberFormatter {
    fun formatPower(value: Float): String {
        return try {
            BigDecimal(value.toString())
                .setScale(2, RoundingMode.DOWN)
                .toString()
        } catch (e: Exception) {
            String.format(Locale.US, "%.2f", value)
        }
    }

    fun formatVoltage(voltageMv: Int): String {
        val voltageV = voltageMv / 1000.0f
        return formatVoltageFloat(voltageV)
    }
    
    fun formatVoltageFloat(voltageV: Float): String {
        return try {
            BigDecimal(voltageV.toString())
                .setScale(2, RoundingMode.DOWN)
                .toString()
        } catch (e: Exception) {
            String.format(Locale.US, "%.2f", voltageV)
        }
    }

    fun formatTemperature(temp: Float): String {
        return try {
            BigDecimal(temp.toString())
                .setScale(1, RoundingMode.DOWN)
                .toString()
        } catch (e: Exception) {
            String.format(Locale.US, "%.1f", temp)
        }
    }
}
