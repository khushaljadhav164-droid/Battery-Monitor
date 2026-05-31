package com.example.receiver

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Vibrator
import android.os.VibrationEffect
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.BatteryPreferences
import com.example.data.BatteryRepository
import com.example.data.BatteryState
import com.example.widget.BatteryWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BatteryTriggerReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(Dispatchers.Default)

    companion object {
        private const val TAG = "BatteryTriggerReceiver"
        private const val ACTION_CHECK_LIMIT = "com.example.action.CHECK_CHARGING_LIMIT"
        private const val CHANNEL_ID = "battery_monitoring_alerts"
        
        private var lastLowAlertLevel = -1
        private var lastHighAlertSession = false
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.i(TAG, "BatteryTriggerReceiver received action: $action")

        val repository = BatteryRepository(context.applicationContext)
        val prefs = repository.prefs

        // If baseline is not complete, do not handle sleeping triggers (the foreground service covers it)
        if (!prefs.isBaselineComplete) {
            return
        }

        // Fetch battery status synchronously (sticky broadcast lookup, 0% CPU footprint)
        val batteryStatus = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val rawLevel = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percentage = if (rawLevel >= 0 && scale > 0) (rawLevel * 100 / scale) else -1
        val status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val temperature = batteryStatus.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0f
        val voltage = batteryStatus.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        
        // Notify any widgets of real-time update
        val state = BatteryState(
            level = percentage,
            isCharging = isCharging,
            status = status,
            temperature = temperature,
            voltage = voltage
        )
        BatteryWidget.updateAllWidgets(context, state)

        when (action) {
            Intent.ACTION_POWER_CONNECTED -> {
                lastHighAlertSession = false
                scheduleChargingCheck(context)
                triggerStatusNotification(context, "Charger Connected", "Monitoring active limit safeguard at ${prefs.highAlertPercent}%.")
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                cancelChargingCheck(context)
                lastHighAlertSession = false
                triggerStatusNotification(context, "Charger Disconnected", "Lifespan limit guard sitting dormant.")
            }
            Intent.ACTION_BATTERY_LOW, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                if (!isCharging && prefs.lowAlertEnabled && percentage <= prefs.lowAlertPercent) {
                    if (lastLowAlertLevel != percentage) {
                        triggerWarningAlert(context, prefs, "Critical Low Battery Warning", "Battery level is down to $percentage%. Please charge your device.")
                        lastLowAlertLevel = percentage
                    }
                } else if (isCharging || percentage > prefs.lowAlertPercent) {
                    lastLowAlertLevel = -1
                }
            }
            ACTION_CHECK_LIMIT -> {
                if (isCharging) {
                    val limit = prefs.highAlertPercent
                    if (percentage >= limit && prefs.highAlertEnabled) {
                        if (!lastHighAlertSession) {
                            triggerWarningAlert(context, prefs, "Lifespan Charge Limit Reached", "Battery reached $percentage%. Please unplug charger to protect custom health settings.")
                            lastHighAlertSession = true
                        }
                    } else {
                        // Check again in 5 minutes
                        scheduleChargingCheck(context)
                    }
                } else {
                    cancelChargingCheck(context)
                }
            }
            Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON" -> {
                if (isCharging) {
                    scheduleChargingCheck(context)
                }
            }
        }
    }

    private fun scheduleChargingCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, BatteryTriggerReceiver::class.java).apply {
            action = ACTION_CHECK_LIMIT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 501, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + 300000 
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
        Log.i(TAG, "Scheduled charging limit check alarm in 5 minutes")
    }

    private fun cancelChargingCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, BatteryTriggerReceiver::class.java).apply {
            action = ACTION_CHECK_LIMIT
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, 501, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        Log.i(TAG, "Cancelled charging limit check alarms")
    }

    private fun triggerWarningAlert(context: Context, prefs: BatteryPreferences, title: String, message: String) {
        if (prefs.vibrationEnabled) {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            scope.launch {
                for (i in 1..3) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(500)
                    }
                    delay(800)
                }
            }
        }

        if (prefs.soundAlertsEnabled) {
            scope.launch {
                val toneG = try {
                    ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
                } catch (e: Exception) {
                    null
                }
                if (toneG != null) {
                    for (i in 1..3) {
                        toneG.startTone(ToneGenerator.TONE_PROP_BEEP, 800)
                        delay(1200)
                    }
                    toneG.release()
                }
            }
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val appIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 203, appIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alertNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        manager.notify(1003, alertNotification)
    }

    private fun triggerStatusNotification(context: Context, title: String, message: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alertNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()
        manager.notify(1004, alertNotification)
    }
}
