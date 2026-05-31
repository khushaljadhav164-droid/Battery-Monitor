package com.example.data

import android.content.Context
import android.content.SharedPreferences

class BatteryPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "battery_monitor_prefs"
        private const val KEY_LOW_ALERT = "key_low_alert_percentage"
        private const val KEY_HIGH_ALERT = "key_high_alert_percentage"
        private const val KEY_VIBRATE = "key_vibration_enabled"
        private const val KEY_TTS_ENABLED = "key_tts_enabled"
        private const val KEY_TTS_VOLUME = "key_tts_volume"
        private const val KEY_CYCLE_COUNT_OFF = "key_cycle_offset"
        private const val KEY_ACCUMULATED_CHARGE = "key_accumulated_charge_mah"
        private const val KEY_DARK_MODE = "key_dark_mode"
        private const val KEY_HEALTH_PCT = "key_health_pct"
        private const val KEY_CAPACITY_MAH = "key_capacity_mah"
        private const val KEY_WEAR_LEVEL = "key_wear_level"
        private const val KEY_HEALTH_STATUS = "key_health_status"
        private const val KEY_DRAIN_NORMAL = "key_drain_normal"
        private const val KEY_DRAIN_HIGH = "key_drain_high"
        private const val KEY_DRAIN_IDLE = "key_drain_idle"
        private const val KEY_DRAIN_SUMMARY = "key_drain_summary"
        private const val KEY_LAST_BATTERY_LEVEL = "key_last_battery_level"
        private const val KEY_ACCUMULATED_CHARGE_PCT = "key_accumulated_charge_pct"
        private const val KEY_TRACKING_START_TIME = "key_tracking_start_time"
        private const val KEY_FORCE_BASELINE_COMPLETE = "key_force_baseline_complete"
        private const val KEY_BASELINE_COMPLETE = "key_baseline_complete"
        private const val KEY_BASELINE_PROGRESS = "key_baseline_progress"
        private const val KEY_SOUND_ALERTS_ENABLED = "key_sound_alerts_enabled"
        private const val KEY_LOW_ALERT_ENABLED = "key_low_alert_enabled"
        private const val KEY_HIGH_ALERT_ENABLED = "key_high_alert_enabled"
        private const val KEY_SETUP_COMPLETED = "key_onboarding_setup_completed"
        private const val KEY_DATA_RETENTION_DAYS = "key_data_retention_days"
    }

    var soundAlertsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ALERTS_ENABLED, true)
        set(value) { prefs.edit().putBoolean(KEY_SOUND_ALERTS_ENABLED, value).apply() }

    var lowAlertEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOW_ALERT_ENABLED, true)
        set(value) { prefs.edit().putBoolean(KEY_LOW_ALERT_ENABLED, value).apply() }

    var highAlertEnabled: Boolean
        get() = prefs.getBoolean(KEY_HIGH_ALERT_ENABLED, true)
        set(value) { prefs.edit().putBoolean(KEY_HIGH_ALERT_ENABLED, value).apply() }

    var estimatedHealthPercent: Int
        get() = prefs.getInt(KEY_HEALTH_PCT, 100)
        set(value) { prefs.edit().putInt(KEY_HEALTH_PCT, value).apply() }

    var estimatedCapacityMah: Int
        get() = prefs.getInt(KEY_CAPACITY_MAH, 4500)
        set(value) { prefs.edit().putInt(KEY_CAPACITY_MAH, value).apply() }

    var wearLevelPercentage: Int
        get() = prefs.getInt(KEY_WEAR_LEVEL, 0)
        set(value) { prefs.edit().putInt(KEY_WEAR_LEVEL, value).apply() }

    var healthStatus: String
        get() = prefs.getString(KEY_HEALTH_STATUS, "Excellent") ?: "Excellent"
        set(value) { prefs.edit().putString(KEY_HEALTH_STATUS, value).apply() }

    var drainRateNormal: Float
        get() = prefs.getFloat(KEY_DRAIN_NORMAL, 8.5f)
        set(value) { prefs.edit().putFloat(KEY_DRAIN_NORMAL, value).apply() }

    var drainRateHigh: Float
        get() = prefs.getFloat(KEY_DRAIN_HIGH, 18.0f)
        set(value) { prefs.edit().putFloat(KEY_DRAIN_HIGH, value).apply() }

    var drainRateIdle: Float
        get() = prefs.getFloat(KEY_DRAIN_IDLE, 1.5f)
        set(value) { prefs.edit().putFloat(KEY_DRAIN_IDLE, value).apply() }

    var drainTrendSummary: String
        get() = prefs.getString(KEY_DRAIN_SUMMARY, "Gathering hardware telemetry records. Awaiting next diagnostic check.") ?: "Gathering hardware telemetry records. Awaiting next diagnostic check."
        set(value) { prefs.edit().putString(KEY_DRAIN_SUMMARY, value).apply() }

    var darkModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, true)
        set(value) { prefs.edit().putBoolean(KEY_DARK_MODE, value).apply() }

    var lowAlertPercent: Int
        get() = prefs.getInt(KEY_LOW_ALERT, 20)
        set(value) { prefs.edit().putInt(KEY_LOW_ALERT, value).apply() }

    var highAlertPercent: Int
        get() = prefs.getInt(KEY_HIGH_ALERT, 80)
        set(value) { prefs.edit().putInt(KEY_HIGH_ALERT, value).apply() }

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE, true)
        set(value) { prefs.edit().putBoolean(KEY_VIBRATE, value).apply() }

    var ttsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, true)
        set(value) { prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply() }

    var ttsVolume: Float
        get() = prefs.getFloat(KEY_TTS_VOLUME, 1.0f)
        set(value) { prefs.edit().putFloat(KEY_TTS_VOLUME, value).apply() }

    var virtualCycleOffset: Int
        get() = prefs.getInt(KEY_CYCLE_COUNT_OFF, 218)
        set(value) { prefs.edit().putInt(KEY_CYCLE_COUNT_OFF, value).apply() }

    var accumulatedChargeMah: Float
        get() = prefs.getFloat(KEY_ACCUMULATED_CHARGE, 12800f)
        set(value) { prefs.edit().putFloat(KEY_ACCUMULATED_CHARGE, value).apply() }

    var lastBatteryLevel: Int
        get() = prefs.getInt(KEY_LAST_BATTERY_LEVEL, -1)
        set(value) { prefs.edit().putInt(KEY_LAST_BATTERY_LEVEL, value).apply() }

    var accumulatedChargePct: Int
        get() = prefs.getInt(KEY_ACCUMULATED_CHARGE_PCT, 0)
        set(value) { prefs.edit().putInt(KEY_ACCUMULATED_CHARGE_PCT, value).apply() }

    var trackingStartTime: Long
        get() = prefs.getLong(KEY_TRACKING_START_TIME, 0L)
        set(value) { prefs.edit().putLong(KEY_TRACKING_START_TIME, value).apply() }

    var forceBaselineComplete: Boolean
        get() = prefs.getBoolean(KEY_FORCE_BASELINE_COMPLETE, false)
        set(value) { prefs.edit().putBoolean(KEY_FORCE_BASELINE_COMPLETE, value).apply() }

    var isBaselineComplete: Boolean
        get() = prefs.getBoolean(KEY_BASELINE_COMPLETE, false)
        set(value) { prefs.edit().putBoolean(KEY_BASELINE_COMPLETE, value).apply() }

    var baselineProgressPercent: Int
        get() = prefs.getInt(KEY_BASELINE_PROGRESS, 0)
        set(value) { prefs.edit().putInt(KEY_BASELINE_PROGRESS, value).apply() }

    var isSetupCompleted: Boolean
        get() = prefs.getBoolean(KEY_SETUP_COMPLETED, false)
        set(value) { prefs.edit().putBoolean(KEY_SETUP_COMPLETED, value).apply() }

    var dataRetentionDays: Int
        get() = prefs.getInt(KEY_DATA_RETENTION_DAYS, 14) // default 14 days (or e.g. -1 for infinite)
        set(value) { prefs.edit().putInt(KEY_DATA_RETENTION_DAYS, value).apply() }
}
