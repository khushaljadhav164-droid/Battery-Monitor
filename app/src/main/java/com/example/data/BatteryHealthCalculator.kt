package com.example.data

import android.content.Context
import android.util.Log
import java.util.Locale

data class BatteryHealthResult(
    val healthPercentage: Int,
    val approximateCapacityMah: Int,
    val designCapacityMah: Int,
    val wearLevelPercentage: Int,
    val healthStatus: String,
    val drainRateNormalPercentPerHour: Float,
    val drainRateHighLoadPercentPerHour: Float,
    val drainRateIdlePercentPerHour: Float,
    val summaryText: String,
    val isBaselineComplete: Boolean = true,
    val baselineProgressPercent: Int = 100,
    val elapsedHours: Float = 72f
)

object BatteryHealthCalculator {
    private const val TAG = "BatteryHealthCalculator"

    // Estimates device's factory battery capacity using power profile
    fun getDesignCapacity(context: Context): Double {
        try {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val powerProfile = powerProfileClass.getConstructor(Context::class.java).newInstance(context)
            val batteryCapacity = powerProfileClass.getMethod("getBatteryCapacity").invoke(powerProfile)
            if (batteryCapacity is Double) {
                if (batteryCapacity > 100) {
                    return batteryCapacity
                }
            } else if (batteryCapacity is Float) {
                if (batteryCapacity > 100) {
                    return batteryCapacity.toDouble()
                }
            } else if (batteryCapacity is Number) {
                val cap = batteryCapacity.toDouble()
                if (cap > 100) {
                    return cap
                }
            }
        } catch (e: Throwable) {
            Log.d(TAG, "Could not fetch design capacity reflectively, using fallback: ${e.localizedMessage}")
        }
        return 4500.0 // Modern standard default capacity
    }

    fun calculateBatteryHealth(
        context: Context,
        records: List<BatteryRecord>,
        prefs: BatteryPreferences,
        cycleCount: Int // Left in signature for backward compatibility but unused as requested
    ): BatteryHealthResult {
        val designCapacity = getDesignCapacity(context)
        val sortedRecords = records.sortedBy { it.timestamp }

        // 1. ELAPSED BASELINE DURATION ANALYSIS (72-Hour rule)
        val firstRecordTime = if (sortedRecords.isNotEmpty()) sortedRecords.first().timestamp else 0L

        // Initialize start time if not yet saved to support persistent 72-hour calculation
        if (prefs.trackingStartTime == 0L) {
            if (firstRecordTime > 0L) {
                prefs.trackingStartTime = firstRecordTime
            } else {
                prefs.trackingStartTime = System.currentTimeMillis()
            }
        }

        val trackingStart = prefs.trackingStartTime
        val elapsedMs = System.currentTimeMillis() - trackingStart
        val elapsedHrs = elapsedMs / 3600000.0f
        val thresholdHours = 72.0f
        val rawProgress = (elapsedHrs / thresholdHours) * 100f
        val progressPercent = rawProgress.coerceIn(0f, 100f).toInt()
        val isComplete = progressPercent >= 100 || prefs.forceBaselineComplete

        // 2. BATTERY DRAIN RATE ANALYSIS (Separating Screen ON vs Screen OFF Screen States)
        var screenOnTimes = 0L
        var screenOnDrop = 0
        var screenOffTimes = 0L
        var screenOffDrop = 0

        var highLoadTimes = 0L
        var highLoadDrop = 0

        for (i in 0 until sortedRecords.size - 1) {
            val current = sortedRecords[i]
            val next = sortedRecords[i + 1]

            val timeDeltaMs = next.timestamp - current.timestamp
            val levelDelta = current.level - next.level

            // Filter snapshots that are clean and contiguous within 30 minutes
            if (timeDeltaMs in 1000..1800000) {
                if (current.state == "discharging" && next.state == "discharging" && levelDelta >= 0) {
                    val isHighCurrent = current.isGaming || current.currentNow < -400 || current.temperature >= 38.0f
                    if (isHighCurrent) {
                        highLoadTimes += timeDeltaMs
                        highLoadDrop += levelDelta
                    } else if (current.isScreenOn) {
                        screenOnTimes += timeDeltaMs
                        screenOnDrop += levelDelta
                    } else {
                        screenOffTimes += timeDeltaMs
                        screenOffDrop += levelDelta
                    }
                }
            }
        }

        // Calculate average drain rates in percent per hour
        val rateOn = if (screenOnTimes > 0L) {
            (screenOnDrop.toFloat() / (screenOnTimes / 3600000.0f))
        } else {
            8.2f // baseline standard screen ON rate
        }

        val rateOff = if (screenOffTimes > 0L) {
            (screenOffDrop.toFloat() / (screenOffTimes / 3600000.0f))
        } else {
            1.2f // baseline standard screen OFF rate
        }

        val rateHigh = if (highLoadTimes > 0L) {
            (highLoadDrop.toFloat() / (highLoadTimes / 3600000.0f))
        } else {
            18.5f // high load rate
        }

        // Normalizing drain rate degradation score (0 to 1)
        // Standard expected rates: Screen ON ~ 8.0%, Screen OFF ~ 1.2%
        val screenOnDegradation = ((rateOn - 8.0f) / 10.0f).coerceIn(0f, 1f)
        val screenOffDegradation = ((rateOff - 1.2f) / 3.0f).coerceIn(0f, 1f)
        // Drain rate degradation weighted combination: 70% active, 30% standby
        val drainRateDegradationScore = (screenOnDegradation * 0.70f) + (screenOffDegradation * 0.30f)


        // 3. TEMPERATURE BEHAVIOR METRICS
        // Measure temperature rise (Delta T) in charging sessions and cooling down rates
        var totalDeltaT = 0f
        var deltaTCount = 0
        var sessionMinTemp = -1f
        var sessionMaxTemp = -1f

        var coolingSum = 0f
        var coolingCount = 0

        var secondsAbove38 = 0L

        for (i in 0 until sortedRecords.size - 1) {
            val r = sortedRecords[i]
            val nextR = sortedRecords[i + 1]

            // Exposure to elevated temperatures (>= 38 °C) adds thermal stress
            if (r.temperature >= 38.0f) {
                secondsAbove38 += (nextR.timestamp - r.timestamp).coerceIn(0, 300000)
            }

            // Delta T heating inside charging sessions
            if (r.state == "charging") {
                if (sessionMinTemp < 0f) {
                    sessionMinTemp = r.temperature
                    sessionMaxTemp = r.temperature
                } else {
                    sessionMinTemp = minOf(sessionMinTemp, r.temperature)
                    sessionMaxTemp = maxOf(sessionMaxTemp, r.temperature)
                }
            } else {
                if (sessionMinTemp >= 0f && sessionMaxTemp > sessionMinTemp) {
                    val delta = sessionMaxTemp - sessionMinTemp
                    if (delta >= 1.0f) {
                        totalDeltaT += delta
                        deltaTCount++
                    }
                }
                sessionMinTemp = -1f
                sessionMaxTemp = -1f
            }

            // Measure cooling rate when screen is OFF/standby and temperature drops
            if (!r.isScreenOn && r.state == "discharging" && r.temperature > nextR.temperature) {
                val tempDiff = r.temperature - nextR.temperature
                val durationMins = (nextR.timestamp - r.timestamp) / 60000.0f
                if (durationMins in 0.1f..30.0f) {
                    coolingSum += (tempDiff / durationMins)
                    coolingCount++
                }
            }
        }

        // Handle trailing session Delta T
        if (sessionMinTemp >= 0f && sessionMaxTemp > sessionMinTemp) {
            val delta = sessionMaxTemp - sessionMinTemp
            if (delta >= 1.0f) {
                totalDeltaT += delta
                deltaTCount++
            }
        }

        val avgDeltaT = if (deltaTCount > 0) totalDeltaT / deltaTCount else 6.0f
        val avgCoolingRate = if (coolingCount > 0) coolingSum / coolingCount else 0.45f

        // Normalize delta T stress (rise of 5°C is ideal, 15°C is maximum degradation)
        val deltaTStress = ((avgDeltaT - 5.0f) / 10.0f).coerceIn(0f, 1f)
        // Normalize cooling stress (0.5°C/min cooling is healthy, 0.1°C/min is severe heat retention)
        val coolingStress = ((0.5f - avgCoolingRate) / 0.4f).coerceIn(0f, 1f)
        // Cumulative raw thermal exposure stress
        val totalRecordedTimeMs = if (sortedRecords.isNotEmpty()) sortedRecords.last().timestamp - sortedRecords.first().timestamp else 1L
        val highTempRatio = if (totalRecordedTimeMs > 0) (secondsAbove38.toFloat() / totalRecordedTimeMs) else 0f
        val highTempStress = (highTempRatio / 0.05f).coerceIn(0f, 1f)

        // Temperature instability weighted score: 40% Delta T, 30% Cooling rate, 30% high temp exposure
        val temperatureInstabilityScore = (deltaTStress * 0.40f) + (coolingStress * 0.30f) + (highTempStress * 0.30f)


        // 4. EFFECTIVE BATTERY CAPACITY ESTIMATION (Discharging from 100% to 20% or proportional)
        // We find discharging segments with at least a 25% drop to estimate full capacity duration accurately
        val estimated80PercentDurations = mutableListOf<Float>()
        var dischargeStartLevel = -1
        var dischargeStartTime = -1L

        for (record in sortedRecords) {
            if (record.state == "discharging") {
                if (dischargeStartLevel == -1) {
                    dischargeStartLevel = record.level
                    dischargeStartTime = record.timestamp
                } else {
                    val levelDiff = dischargeStartLevel - record.level
                    val durationHours = (record.timestamp - dischargeStartTime) / 3600000.0f
                    if (levelDiff >= 25 && durationHours > 0.1f) {
                        // Extrapolate time required for full 80% discharge (100% to 20%)
                        val est80Hr = durationHours * 80.0f / levelDiff
                        if (est80Hr in 2.0f..24.0f) {
                            estimated80PercentDurations.add(est80Hr)
                        }
                    }
                }
            } else {
                dischargeStartLevel = -1
                dischargeStartTime = -1L
            }
        }

        val avg80PercentDuration = if (estimated80PercentDurations.isNotEmpty()) {
            estimated80PercentDurations.average().toFloat()
        } else {
            9.5f // expected healthy baseline is ~10.0 hours
        }
        val design80PercentDuration = 10.0f

        // Normalize capacity loss (ideal is 10.0 hours, 5.0 hours or less represents premium capacity degradation)
        val capacityLossScore = ((design80PercentDuration - avg80PercentDuration) / 5.0f).coerceIn(0f, 1f)


        // 5. WEIGHTED COMBINATION & STATE ASSIGNMENT
        // Formulas based on weighted score:
        // Drain rate degradation = 40%
        // Temperature instability = 30%
        // Capacity loss estimation = 30%
        val totalDegradationScore = (drainRateDegradationScore * 0.40f) +
                (temperatureInstabilityScore * 0.30f) +
                (capacityLossScore * 0.30f)

        val computedHealthPercentage = (100.0f * (1.0f - totalDegradationScore)).toInt().coerceIn(30, 100)
        val computedWearLevelPercentage = 100 - computedHealthPercentage
        val computedApproxCapacity = (designCapacity * (computedHealthPercentage / 100.0)).toInt()

        // Health categories wear classification:
        // 80–100 = Healthy
        // 50–79 = Moderate wear
        // below 50 = High degradation
        val computedHealthStatus = when {
            computedHealthPercentage >= 80 -> "Healthy"
            computedHealthPercentage >= 50 -> "Moderate wear"
            else -> "High degradation"
        }

        // Summary Narrative Text
        val summaries = mutableListOf<String>()
        if (sortedRecords.size < 5) {
            summaries.add("Gathering initial battery statistics baseline.")
        } else {
            summaries.add("Correlated diagnostics from ${sortedRecords.size} telemetry records over operational history.")
        }

        summaries.add("Continuous monitoring has loaded %.1f hours of active usage.".format(Locale.US, elapsedHrs))

        if (estimated80PercentDurations.isNotEmpty()) {
            summaries.add("Calculated %d full discharge snapshots to measure discharge capacity duration.".format(Locale.US, estimated80PercentDurations.size))
        }

        if (avgDeltaT > 9.5f) {
            summaries.add("High average charging thermals rise detected (+%.1f°C), reflecting increased internal battery impedance.".format(Locale.US, avgDeltaT))
        } else {
            summaries.add("Stable charging thermal delta maintained (+%.1f°C).".format(Locale.US, avgDeltaT))
        }

        if (avgCoolingRate < 0.25f) {
            summaries.add("Slow passive thermal ventilation observed (%.2f°C/min).".format(Locale.US, avgCoolingRate))
        }

        val summaryText = summaries.joinToString(" ")

        return BatteryHealthResult(
            healthPercentage = computedHealthPercentage,
            approximateCapacityMah = computedApproxCapacity,
            designCapacityMah = designCapacity.toInt(),
            wearLevelPercentage = computedWearLevelPercentage,
            healthStatus = computedHealthStatus,
            drainRateNormalPercentPerHour = rateOn,
            drainRateHighLoadPercentPerHour = rateHigh,
            drainRateIdlePercentPerHour = rateOff,
            summaryText = summaryText,
            isBaselineComplete = isComplete,
            baselineProgressPercent = progressPercent,
            elapsedHours = elapsedHrs
        )
    }
}
