package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryDao {
    @Query("SELECT * FROM battery_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<BatteryRecord>>

    @Query("SELECT * FROM battery_records ORDER BY timestamp DESC")
    suspend fun getAllRecordsDirect(): List<BatteryRecord>

    @Query("SELECT * FROM battery_records ORDER BY timestamp ASC LIMIT 1")
    suspend fun getOldestRecord(): BatteryRecord?

    @Query("SELECT * FROM battery_records ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentRecords(limit: Int): Flow<List<BatteryRecord>>

    @Query("SELECT * FROM battery_records WHERE timestamp >= :since ORDER BY timestamp ASC")
    fun getRecordsSince(since: Long): Flow<List<BatteryRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: BatteryRecord)

    @Query("DELETE FROM battery_records")
    suspend fun clearAllRecords()

    @Query("DELETE FROM battery_records WHERE timestamp < :cutoff")
    suspend fun pruneRecordsOlderThan(cutoff: Long)

    @Query("SELECT COUNT(*) FROM battery_records")
    suspend fun getRecordsCount(): Int

    @Query("SELECT MAX(timestamp) FROM battery_records")
    suspend fun getLastUpdatedTime(): Long?
}
