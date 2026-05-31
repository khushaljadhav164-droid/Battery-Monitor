package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.BatteryState
import com.example.util.NumberFormatter

class BatteryWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId, null)
        }
    }

    companion object {
        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, state: BatteryState?) {
            val views = RemoteViews(context.packageName, R.layout.battery_widget)

            if (state != null) {
                views.setTextViewText(R.id.widget_percentage, "${state.level}%")
                
                val speedDesc = if (state.isCharging) {
                    state.chargingSpeedType
                } else {
                    "Discharging"
                }
                views.setTextViewText(R.id.widget_status, speedDesc)
                views.setTextViewText(R.id.widget_extra, "${NumberFormatter.formatTemperature(state.temperature)}°C | ${NumberFormatter.formatPower(state.estimatedWattage)}W")
            } else {
                views.setTextViewText(R.id.widget_percentage, "--%")
                views.setTextViewText(R.id.widget_status, "Awaiting update")
                views.setTextViewText(R.id.widget_extra, "-- °C | -- W")
            }

            // Click targets link back to opening the Battery Monitor App
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 303, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun updateAllWidgets(context: Context, state: BatteryState) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context.applicationContext)
                val thisWidget = ComponentName(context.applicationContext, BatteryWidget::class.java)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                for (appWidgetId in appWidgetIds) {
                    updateAppWidget(context.applicationContext, appWidgetManager, appWidgetId, state)
                }
            } catch (e: Exception) {
                android.util.Log.e("BatteryWidget", "Error updating home widgets", e)
            }
        }
    }
}
