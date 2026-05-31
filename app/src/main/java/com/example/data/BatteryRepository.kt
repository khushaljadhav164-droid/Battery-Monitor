package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class BatteryRepository(context: Context) {
    private val db = BatteryDatabase.getDatabase(context)
    private val dao = db.batteryDao
    val prefs = BatteryPreferences(context)

    val allRecords: Flow<List<BatteryRecord>> = dao.getAllRecords()
    val recentRecords: Flow<List<BatteryRecord>> = dao.getRecentRecords(100)

    fun getRecordsSince(since: Long): Flow<List<BatteryRecord>> {
        return dao.getRecordsSince(since)
    }

    suspend fun insertRecord(record: BatteryRecord) {
        dao.insertRecord(record)
    }

    suspend fun recalculateAndSaveHealth(context: Context, cycleCount: Int) {
        try {
            val records = dao.getAllRecordsDirect()
            val result = BatteryHealthCalculator.calculateBatteryHealth(context, records, prefs, cycleCount)
            
            prefs.estimatedHealthPercent = result.healthPercentage
            prefs.estimatedCapacityMah = result.approximateCapacityMah
            prefs.wearLevelPercentage = result.wearLevelPercentage
            prefs.healthStatus = result.healthStatus
            prefs.drainRateNormal = result.drainRateNormalPercentPerHour
            prefs.drainRateHigh = result.drainRateHighLoadPercentPerHour
            prefs.drainRateIdle = result.drainRateIdlePercentPerHour
            prefs.drainTrendSummary = result.summaryText
            prefs.isBaselineComplete = result.isBaselineComplete
            prefs.baselineProgressPercent = result.baselineProgressPercent
        } catch (e: Exception) {
            android.util.Log.e("BatteryRepository", "Error calculating battery health", e)
        }
    }

    suspend fun clearHistory() {
        dao.clearAllRecords()
    }

    fun getDatabaseSize(context: Context): Long {
        val dbFile = context.getDatabasePath("battery_monitor_db")
        return if (dbFile.exists()) dbFile.length() else 0L
    }

    suspend fun getRecordsCount(): Int {
        return dao.getRecordsCount()
    }

    suspend fun getLastUpdatedTime(): Long? {
        return dao.getLastUpdatedTime()
    }

    suspend fun pruneOldRecords() {
        val days = prefs.dataRetentionDays
        if (days > 0) {
            val cutoff = System.currentTimeMillis() - (days * 24L * 60L * 60L * 1000L)
            dao.pruneRecordsOlderThan(cutoff)
        }
    }

    suspend fun rebuildIndexes() {
        try {
            db.openHelper.writableDatabase.execSQL("VACUUM")
            db.openHelper.writableDatabase.execSQL("ANALYZE")
        } catch (e: Exception) {
            android.util.Log.e("BatteryRepository", "Error rebuilding database indexes", e)
        }
    }

    suspend fun exportDatabaseToCache(context: Context): java.io.File? {
        return try {
            val dbFile = context.getDatabasePath("battery_monitor_db")
            if (!dbFile.exists()) return null
            try {
                db.openHelper.writableDatabase.execSQL("PRAGMA wal_checkpoint(FULL)")
            } catch (e: Exception) {
                // Ignore if failed
            }
            val exportDir = java.io.File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val exportFile = java.io.File(exportDir, "battery_monitor_db_backup.sqlite")
            dbFile.inputStream().use { input ->
                exportFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            exportFile
        } catch (e: Exception) {
            android.util.Log.e("BatteryRepository", "Error exporting database", e)
            null
        }
    }

    suspend fun importDatabase(context: Context, inputStream: java.io.InputStream): Boolean {
        return try {
            db.close()
            val dbFile = context.getDatabasePath("battery_monitor_db")
            val dbWal = context.getDatabasePath("battery_monitor_db-wal")
            val dbShm = context.getDatabasePath("battery_monitor_db-shm")
            if (dbFile.exists()) dbFile.delete()
            if (dbWal.exists()) dbWal.delete()
            if (dbShm.exists()) dbShm.delete()
            inputStream.use { input ->
                dbFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            // Force re-init database
            BatteryDatabase.getDatabase(context)
            true
        } catch (e: Exception) {
            android.util.Log.e("BatteryRepository", "Error importing database", e)
            false
        }
    }
}
