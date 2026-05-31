package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Vibrator
import android.os.VibrationEffect
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.BatteryPreferences
import com.example.data.BatteryRecord
import com.example.data.BatteryRepository
import com.example.data.BatteryState
import com.example.widget.BatteryWidget
import com.example.util.NumberFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class BatteryMonitorService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)

    private lateinit var repository: BatteryRepository
    private lateinit var prefs: BatteryPreferences

    // Alert flag tracks to prevent repeating alerts on the same level charge/discharge cycle
    private var lastLowAlertSpoken = false
    private var lastHighAlertSpoken = false
    private var lastOverheatSpoken = false
    private var lastStateSpoken = ""

    private var lastSavedLogTime = 0L
    private var lastSavedLevel = -1

    companion object {
        private const val CHANNEL_ID = "battery_monitoring_alerts"
        private const val NOTIFICATION_ID = 1001
        private const val TAG = "BatteryMonitorService"

        // Expose Live State Flow to the UI
        private val _batteryState = MutableStateFlow(BatteryState())
        val batteryState: StateFlow<BatteryState> = _batteryState

        @Volatile
        var isServiceRunning = false
            private set

        fun queryBatteryState(context: Context): BatteryState {
            val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val intent = context.registerReceiver(null, intentFilter)
            if (intent == null) return BatteryState()

            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percentage = if (level >= 0 && scale > 0) (level * 100 / scale) else 50

            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            val temperature = tempRaw / 10.0f

            val chargeStatus = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isChargingStr = chargeStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
                    chargeStatus == BatteryManager.BATTERY_STATUS_FULL
            val plugType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)

            val healthIndex = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            val health = when (healthIndex) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Health: Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheated!"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead / Aged"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Overvoltage Error"
                BatteryManager.BATTERY_HEALTH_COLD -> "Unusually Cold"
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure Fault"
                else -> "Good"
            }
            val technology = getBatteryTechnologyFromSystem(context, intent)

            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            var currentmA = 0
            if (batteryManager != null) {
                try {
                    val currentMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                    currentmA = currentMicroAmps / 1000
                } catch (e: Exception) {
                    Log.d(TAG, "Could not fetch current battery property from hardware: ${e.localizedMessage}")
                }
            }
            if (currentmA == 0) {
                currentmA = if (isChargingStr) {
                    when (plugType) {
                        BatteryManager.BATTERY_PLUGGED_USB -> 500
                        BatteryManager.BATTERY_PLUGGED_AC -> 1500
                        BatteryManager.BATTERY_PLUGGED_WIRELESS -> 1000
                        else -> 1200
                    }
                } else {
                    -220
                }
            }

            val estimatedWattage = abs(currentmA / 1000.0f * (voltage / 1000.0f))
            val chargingSpeedType = if (!isChargingStr) {
                "Discharging"
            } else {
                val wattage = estimatedWattage
                when {
                    wattage < 4.5f -> "Slow Charging"
                    wattage < 12.0f -> "Normal Charging"
                    wattage < 28.0f -> "Fast Charging"
                    else -> "Super Fast Charging"
                }
            }

            val remainingTimeStr = if (isChargingStr) {
                val remainingMs = try {
                    batteryManager?.computeChargeTimeRemaining() ?: -1L
                } catch (e: Exception) {
                    Log.d(TAG, "Could not compute remaining charge time: ${e.localizedMessage}")
                    -1L
                }
                if (remainingMs > 0) {
                    val mins = remainingMs / 1000 / 60
                    val hrs = mins / 60
                    val remainingMins = mins % 60
                    if (hrs > 0) "${hrs}h ${remainingMins}m remaining" else "${remainingMins}m remaining"
                } else {
                    val missingPercent = 100 - percentage
                    val rate = if (currentmA > 0) currentmA else 1200
                    val estHours = (missingPercent * 40.0f) / rate
                    val remainingMins = (estHours * 60).toInt()
                    if (remainingMins > 0) {
                        if (remainingMins >= 60) "${remainingMins / 60}h ${remainingMins % 60}m remaining" else "${remainingMins}m remaining"
                    } else "Fully Charged"
                }
            } else {
                val drainRate = abs(currentmA)
                val currentCapacityFactor = percentage * 40.0f
                val estHours = if (drainRate > 0) currentCapacityFactor / drainRate else 15.0f
                val remainingMins = (estHours * 60).toInt()
                if (remainingMins >= 60) "${remainingMins / 60}h ${remainingMins % 60}m" else "${remainingMins}m"
            }

            val p = BatteryPreferences(context)
            val wearPercentage = p.estimatedHealthPercent.let { 100f - it.toFloat() }

            return BatteryState(
                level = percentage,
                status = chargeStatus,
                isCharging = isChargingStr,
                voltage = voltage,
                temperature = temperature,
                currentNow = currentmA,
                estimatedWattage = estimatedWattage,
                chargingSpeedType = chargingSpeedType,
                health = health,
                technology = technology,
                cycleCount = 0,
                estimatedRemainingTime = remainingTimeStr,
                wearPercentage = wearPercentage,
                lastRecordedTime = System.currentTimeMillis()
            )
        }

        fun getBatteryTechnologyFromSystem(context: Context, intent: Intent?): String {
            try {
                // Priority 1: Intended system extra
                val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
                if (!tech.isNullOrBlank()) {
                    return tech
                }

                // Priority 2: Direct Kernel File Scan (sysfs)
                try {
                    val file = java.io.File("/sys/class/power_supply/battery/technology")
                    if (file.exists() && file.canRead()) {
                        val kernelTech = file.readText().trim()
                        if (kernelTech.isNotEmpty()) {
                            return kernelTech
                        }
                    }
                } catch (e: Exception) {
                    // Ignore sysfs read errors
                }

                // Priority 3: Try alternate sysfs path
                try {
                    val file = java.io.File("/sys/class/power_supply/battery/type")
                    if (file.exists() && file.canRead()) {
                        val kernelTech = file.readText().trim()
                        if (kernelTech.isNotEmpty()) {
                            return kernelTech
                        }
                    }
                } catch (e: Exception) {
                    // Ignore sysfs read errors
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error resolving battery technology: ${t.localizedMessage}")
            }

            return "Li-ion" // Standard default if completely unavailable
        }

        fun updateStateFromSystem(context: Context) {
            val queried = queryBatteryState(context)
            _batteryState.value = queried
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                processBatteryUpdate(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate();
        repository = BatteryRepository(this)
        prefs = repository.prefs
        
        createNotificationChannel()
        startServiceForeground()
        
        if (prefs.isBaselineComplete) {
            Log.i(TAG, "onCreate: Calibration baseline complete. Removing foreground status and entering sleep mode.")
            stopForeground(true)
            stopSelf()
            return
        }
        
        isServiceRunning = true

        // Perform initial lightweight estimation calculation on background thread immediately
        scope.launch(Dispatchers.IO) {
            repository.recalculateAndSaveHealth(this@BatteryMonitorService, 0)
        }

        // Register receiver for real-time battery broadcasts
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(batteryReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(batteryReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startServiceForeground()
        if (prefs.isBaselineComplete) {
            Log.i(TAG, "onStartCommand: Calibration baseline complete. Aborting startup.")
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        try {
            unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // Ignored if never registered
        }
        job.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Live Battery Status"
            val desc = "Keeps battery protection active and updates statistics dynamically."
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = desc
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun startServiceForeground() {
        val notification = buildStatusNotification(_batteryState.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, 
                notification, 
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun processBatteryUpdate(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percentage = if (level >= 0 && scale > 0) (level * 100 / scale) else 50

        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) // in mV
        val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val temperature = tempRaw / 10.0f // in °C

        val chargeStatus = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isChargingStr = chargeStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
                chargeStatus == BatteryManager.BATTERY_STATUS_FULL
        val plugType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)

        val healthIndex = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val health = getHealthString(healthIndex)
        val technology = getBatteryTechnologyFromSystem(this, intent)

        // Current Measurement via BatteryManager (Android 5.0+)
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        var currentmA = 0
        if (batteryManager != null) {
            try {
                val currentMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                // On some devices, current is negative while discharging, positive while charging.
                // Make sure it matches charging state. If it returns 0 (emulator/device constraint), we fallback logically.
                currentmA = currentMicroAmps / 1000
            } catch (e: Exception) {
                Log.d(TAG, "Could not fetch current battery property from hardware: ${e.localizedMessage}")
            }
        }
        if (currentmA == 0) {
            currentmA = if (isChargingStr) {
                when (plugType) {
                    BatteryManager.BATTERY_PLUGGED_USB -> 500
                    BatteryManager.BATTERY_PLUGGED_AC -> 1500
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> 1000
                    else -> 1200
                }
            } else {
                -220 // standard discharge mA fallback
            }
        }

        // Wattage Calculation: Watts = Volts (voltage/1000) * Amps (mA/1000)
        val estimatedWattage = abs(currentmA / 1000.0f * (voltage / 1000.0f))

        // Charging Speed Categorization
        val chargingSpeedType = if (!isChargingStr) {
            "Discharging"
        } else {
            val wattage = estimatedWattage
            when {
                wattage < 4.5f -> "Slow Charging"
                wattage < 12.0f -> "Normal Charging"
                wattage < 28.0f -> "Fast Charging"
                else -> "Super Fast Charging"
            }
        }

        // Remaining charging or discharging time estimation helper
        val remainingTimeStr = if (isChargingStr) {
            val remainingMs = try {
                batteryManager?.computeChargeTimeRemaining() ?: -1L
            } catch (e: Exception) {
                Log.d(TAG, "Could not compute remaining charge time: ${e.localizedMessage}")
                -1L
            }
            if (remainingMs > 0) {
                val mins = remainingMs / 1000 / 60
                val hrs = mins / 60
                val remainingMins = mins % 60
                if (hrs > 0) "${hrs}h ${remainingMins}m remaining" else "${remainingMins}m remaining"
            } else {
                // Mathematical fallback: simple estimation
                val missingPercent = 100 - percentage
                val rate = if (currentmA > 0) currentmA else 1200 // mA rate
                val estHours = (missingPercent * 40.0f) / rate // 4000mAh base capacity factor
                val remainingMins = (estHours * 60).toInt()
                if (remainingMins > 0) {
                    if (remainingMins >= 60) "${remainingMins / 60}h ${remainingMins % 60}m remaining" else "${remainingMins}m remaining"
                } else "Fully Charged"
            }
        } else {
            // Discharging remaining estimate
            val drainRate = abs(currentmA)
            val currentCapacityFactor = percentage * 40.0f // 4000mAh capacity representation
            val estHours = if (drainRate > 0) currentCapacityFactor / drainRate else 15.0f
            val remainingMins = (estHours * 60).toInt()
            if (remainingMins >= 60) "${remainingMins / 60}h ${remainingMins % 60}m" else "${remainingMins}m"
        }

        // Calculate wear based on estimated capacity or simulation
        val wearPercentage = prefs.estimatedHealthPercent.let { 100f - it.toFloat() }

        // Prepare the state payload
        val newState = BatteryState(
            level = percentage,
            status = chargeStatus,
            isCharging = isChargingStr,
            voltage = voltage,
            temperature = temperature,
            currentNow = currentmA,
            estimatedWattage = estimatedWattage,
            chargingSpeedType = chargingSpeedType,
            health = health,
            technology = technology,
            cycleCount = 0,
            estimatedRemainingTime = remainingTimeStr,
            wearPercentage = wearPercentage,
            lastRecordedTime = System.currentTimeMillis()
        )

        // Update active flow
        _batteryState.value = newState

        // Manage Smart Sound/Speech Alerts
        checkSmartAlerts(newState)

        // Auto-save battery snapshot logs into Room DB
        saveBatterySnapshot(newState)

        // Direct Foreground Notification update
        updateStatusNotification(newState)

        // Direct Widget updates on state update
        BatteryWidget.updateAllWidgets(this, newState)
    }

    private fun checkSmartAlerts(state: BatteryState) {
        if (!prefs.isBaselineComplete) {
            return
        }
        val lowPercent = prefs.lowAlertPercent
        val highPercent = prefs.highAlertPercent

        // Low battery alert triggering on discharge
        if (!state.isCharging && state.level <= lowPercent && prefs.lowAlertEnabled) {
            if (!lastLowAlertSpoken) {
                triggerNotificationAlert("Low Battery Warning", "Battery level is down to ${state.level}%. Please charge your device.")
                triggerVibration()
                triggerSoundAlert()
                lastLowAlertSpoken = true
            }
        } else if (state.level > lowPercent) {
            lastLowAlertSpoken = false // reset flag when level is charging up
        }

        // High battery charge protection alert (above 80% standard)
        if (state.isCharging && state.level >= highPercent && prefs.highAlertEnabled) {
            if (!lastHighAlertSpoken) {
                triggerNotificationAlert("Charge Limit Protection Alert", "Battery reached ${state.level}%. Please unplug your charger to safeguard health.")
                triggerVibration()
                triggerSoundAlert()
                lastHighAlertSpoken = true
            }
        } else if (state.level < highPercent) {
            lastHighAlertSpoken = false // reset flag when level drops below high limit
        }
    
        // Overheat warning (>40°C represents high thermals, >42°C represents severe overheat warnings)
        if (state.temperature >= 42.0f) {
            if (!lastOverheatSpoken) {
                triggerNotificationAlert("CRITICAL OVERHEAT WARNING", "Battery is running hot at ${state.temperature}°C! Please unplug charger and cool down!")
                triggerVibration()
                triggerSoundAlert()
                lastOverheatSpoken = true
            }
        } else if (state.temperature < 40.0f) {
            lastOverheatSpoken = false
        }
    }

    private fun triggerSoundAlert() {
        if (!prefs.soundAlertsEnabled) return
        scope.launch(Dispatchers.Default) {
            val toneG = try {
                android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 90)
            } catch (e: Exception) {
                null
            }
            if (toneG != null) {
                for (i in 1..3) {
                    toneG.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 800)
                    kotlinx.coroutines.delay(1200)
                }
                toneG.release()
            }
        }
    }

    private fun triggerVibration() {
        if (!prefs.vibrationEnabled) return
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(800, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(800)
        }
    }

    private fun triggerNotificationAlert(title: String, message: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 202, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alertNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        manager.notify(1002, alertNotification)
    }

    private fun saveBatterySnapshot(state: BatteryState) {
        val currentTime = System.currentTimeMillis()
        // Save database logs when percentage changes, or every 5 minutes (300,000 ms) to keep tracking analytics rich
        if (lastSavedLevel != state.level || (currentTime - lastSavedLogTime) >= 300000) {
            scope.launch(Dispatchers.IO) {
                try {
                    val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                    val screenActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
                        pm.isInteractive
                    } else {
                        @Suppress("DEPRECATION")
                        pm.isScreenOn
                    }

                    repository.insertRecord(
                        BatteryRecord(
                            level = state.level,
                            temperature = state.temperature,
                            voltage = state.voltage,
                            currentNow = state.currentNow,
                            wattage = state.estimatedWattage,
                            state = if (state.isCharging) "charging" else "discharging",
                            isGaming = false,
                            isScreenOn = screenActive
                        )
                    )
                    lastSavedLevel = state.level
                    lastSavedLogTime = currentTime

                    // Automatically prune old records based on configuration in background thread
                    repository.pruneOldRecords()

                    // Periodically recalculated only when telemetry changes
                    repository.recalculateAndSaveHealth(this@BatteryMonitorService, state.cycleCount)
                    
                    if (prefs.isBaselineComplete) {
                        Log.i(TAG, "72-hour calibration complete! Switching service off and entering sleeping sleep mode.")
                        stopForeground(true)
                        stopSelf()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error writing battery snapshot record to Room", e)
                }
            }
        }
    }

    private fun buildStatusNotification(state: BatteryState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 101, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (state.isCharging) {
            "${state.chargingSpeedType} | ${NumberFormatter.formatPower(state.estimatedWattage)}W | ${NumberFormatter.formatVoltage(state.voltage)}V"
        } else {
            "Discharging | Current: ${abs(state.currentNow)}mA"
        }

        val formattedTemp = NumberFormatter.formatTemperature(state.temperature)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Battery: ${state.level}% (${state.chargingSpeedType})")
            .setContentText("Temp: ${formattedTemp}°C | $statusText")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Temp: ${formattedTemp}°C  •  $statusText"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateStatusNotification(state: BatteryState) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildStatusNotification(state))
    }

    private fun getHealthString(healthIndex: Int): String {
        return when (healthIndex) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Health: Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheated!"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead / Aged"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Overvoltage Error"
            BatteryManager.BATTERY_HEALTH_COLD -> "Unusually Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure Fault"
            else -> "Good"
        }
    }
}
