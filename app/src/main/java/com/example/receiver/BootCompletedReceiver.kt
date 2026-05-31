package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.service.BatteryMonitorService

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.i("BootCompletedReceiver", "Received boot broadcast: $action")
        
        val repository = com.example.data.BatteryRepository(context.applicationContext)
        val prefs = repository.prefs
        if (prefs.isBaselineComplete) {
            Log.i("BootCompletedReceiver", "Calibration baseline complete. Keeping monitoring system dormant/sleeping.")
            return
        }
        
        if (action == Intent.ACTION_BOOT_COMPLETED || 
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED || 
            action == "android.intent.action.QUICKBOOT_POWERON") {
            
            val serviceIntent = Intent(context, BatteryMonitorService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
                Log.i("BootCompletedReceiver", "BatteryMonitorService launched successfully on boot.")
            } catch (e: Exception) {
                Log.e("BootCompletedReceiver", "Failed to auto-launch BatteryMonitorService", e)
            }
        }
    }
}
