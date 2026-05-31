package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BatteryPreferences
import com.example.data.BatteryRecord
import com.example.data.BatteryRepository
import com.example.data.BatteryState
import com.example.service.BatteryMonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.example.data.BatteryHealthCalculator

class BatteryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BatteryRepository(application)
    val preferences: BatteryPreferences = repository.prefs

    // Expose calculated health fields as live streams
    private val _healthPercentage = MutableStateFlow(preferences.estimatedHealthPercent)
    val healthPercentage: StateFlow<Int> = _healthPercentage.asStateFlow()

    private val _approximateCapacity = MutableStateFlow(preferences.estimatedCapacityMah)
    val approximateCapacity: StateFlow<Int> = _approximateCapacity.asStateFlow()

    private val _wearLevelPercentage = MutableStateFlow(preferences.wearLevelPercentage)
    val wearLevelPercentage: StateFlow<Int> = _wearLevelPercentage.asStateFlow()

    private val _healthStatus = MutableStateFlow(preferences.healthStatus)
    val healthStatus: StateFlow<String> = _healthStatus.asStateFlow()

    private val _drainTrendSummary = MutableStateFlow(preferences.drainTrendSummary)
    val drainTrendSummary: StateFlow<String> = _drainTrendSummary.asStateFlow()

    private val _drainRateNormal = MutableStateFlow(preferences.drainRateNormal)
    val drainRateNormal: StateFlow<Float> = _drainRateNormal.asStateFlow()

    private val _drainRateHigh = MutableStateFlow(preferences.drainRateHigh)
    val drainRateHigh: StateFlow<Float> = _drainRateHigh.asStateFlow()

    private val _drainRateIdle = MutableStateFlow(preferences.drainRateIdle)
    val drainRateIdle: StateFlow<Float> = _drainRateIdle.asStateFlow()

    private val _isBaselineComplete = MutableStateFlow(preferences.isBaselineComplete)
    val isBaselineComplete: StateFlow<Boolean> = _isBaselineComplete.asStateFlow()

    private val _baselineProgressPercent = MutableStateFlow(preferences.baselineProgressPercent)
    val baselineProgressPercent: StateFlow<Int> = _baselineProgressPercent.asStateFlow()

    fun refreshBatteryHealth() {
        viewModelScope.launch(Dispatchers.IO) {
            val currentCycles = uiBatteryState.value.cycleCount
            // Run background analytical estimation
            repository.recalculateAndSaveHealth(getApplication(), currentCycles)
            // Update ui backing property values
            _healthPercentage.value = preferences.estimatedHealthPercent
            _approximateCapacity.value = preferences.estimatedCapacityMah
            _wearLevelPercentage.value = preferences.wearLevelPercentage
            _healthStatus.value = preferences.healthStatus
            _drainTrendSummary.value = preferences.drainTrendSummary
            _drainRateNormal.value = preferences.drainRateNormal
            _drainRateHigh.value = preferences.drainRateHigh
            _drainRateIdle.value = preferences.drainRateIdle
            _isBaselineComplete.value = preferences.isBaselineComplete
            _baselineProgressPercent.value = preferences.baselineProgressPercent
        }
    }

    // Real-Time Core States bound to the background service update loop
    val serviceBatteryState: StateFlow<BatteryState> = BatteryMonitorService.batteryState

    // Database Logs (History & analytics)
    val allHistoryLogs: StateFlow<List<BatteryRecord>> = repository.allRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val hourlyHistoryLogs: StateFlow<List<BatteryRecord>> = repository.recentRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Alert setting states for reactive view updating
    private val _lowAlertPercent = MutableStateFlow(preferences.lowAlertPercent)
    val lowAlertPercent: StateFlow<Int> = _lowAlertPercent.asStateFlow()

    private val _highAlertPercent = MutableStateFlow(preferences.highAlertPercent)
    val highAlertPercent: StateFlow<Int> = _highAlertPercent.asStateFlow()

    private val _vibrationEnabled = MutableStateFlow(preferences.vibrationEnabled)
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled.asStateFlow()

    private val _soundAlertsEnabled = MutableStateFlow(preferences.soundAlertsEnabled)
    val soundAlertsEnabled: StateFlow<Boolean> = _soundAlertsEnabled.asStateFlow()

    private val _lowAlertEnabled = MutableStateFlow(preferences.lowAlertEnabled)
    val lowAlertEnabled: StateFlow<Boolean> = _lowAlertEnabled.asStateFlow()

    private val _highAlertEnabled = MutableStateFlow(preferences.highAlertEnabled)
    val highAlertEnabled: StateFlow<Boolean> = _highAlertEnabled.asStateFlow()

    private val _darkModeEnabled = MutableStateFlow(preferences.darkModeEnabled)
    val darkModeEnabled: StateFlow<Boolean> = _darkModeEnabled.asStateFlow()

    fun setDarkModeEnabled(enabled: Boolean) {
        preferences.darkModeEnabled = enabled
        _darkModeEnabled.value = enabled
    }

    // SIMULATED EXPERIENCES (Allows users to try out warnings, safety triggers, or extreme stress tests instantly)
    private val _isSimulationActive = MutableStateFlow(false)
    val isSimulationActive: StateFlow<Boolean> = _isSimulationActive.asStateFlow()

    private val _simulatedTemp = MutableStateFlow(32.5f)
    val simulatedTemp: StateFlow<Float> = _simulatedTemp.asStateFlow()

    private val _simulatedLevel = MutableStateFlow(78)
    val simulatedLevel: StateFlow<Int> = _simulatedLevel.asStateFlow()

    private val _simulatedIsCharging = MutableStateFlow(false)
    val simulatedIsCharging: StateFlow<Boolean> = _simulatedIsCharging.asStateFlow()

    private val _simulatedChargingSpeed = MutableStateFlow("Fast Charging")
    val simulatedChargingSpeed: StateFlow<String> = _simulatedChargingSpeed.asStateFlow()

    // Combined UI state flow yielding either simulated or live metrics
    val uiBatteryState: StateFlow<BatteryState> = combine(
        serviceBatteryState,
        isSimulationActive,
        simulatedTemp,
        simulatedLevel,
        simulatedIsCharging,
        simulatedChargingSpeed
    ) { array ->
        val real = array[0] as BatteryState
        val simActive = array[1] as Boolean
        val simTmp = array[2] as Float
        val simLvl = array[3] as Int
        val simChrg = array[4] as Boolean
        val simSpeed = array[5] as String

        if (simActive) {
            val isSlowStr = simSpeed.contains("Slow", ignoreCase = true)
            val wattage = if (simChrg) {
                if (isSlowStr) 3.5f else 18.5f
            } else {
                0.8f
            }
            BatteryState(
                level = simLvl,
                isCharging = simChrg,
                status = if (simChrg) android.os.BatteryManager.BATTERY_STATUS_CHARGING else android.os.BatteryManager.BATTERY_STATUS_DISCHARGING,
                voltage = if (simChrg) (if (isSlowStr) 3900 else 4200) else 3700,
                temperature = simTmp,
                currentNow = if (simChrg) (if (isSlowStr) 900 else 2100) else -240,
                estimatedWattage = wattage,
                chargingSpeedType = if (simChrg) "$simSpeed (Simulated)" else "Discharging",
                health = if (simTmp > 42f) "Overheated!" else "Good",
                technology = real.technology,
                cycleCount = real.cycleCount,
                estimatedRemainingTime = if (simChrg) (if (isSlowStr) "2h 45m remaining" else "45m remaining") else "8h 15m remaining",
                wearPercentage = real.wearPercentage
            )
        } else {
            real
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BatteryState()
    )

    // Preferential setters
    fun setLowAlertPercent(percent: Int) {
        preferences.lowAlertPercent = percent
        _lowAlertPercent.value = percent
    }

    fun setHighAlertPercent(percent: Int) {
        preferences.highAlertPercent = percent
        _highAlertPercent.value = percent
    }

    fun setVibrationEnabled(enabled: Boolean) {
        preferences.vibrationEnabled = enabled
        _vibrationEnabled.value = enabled
    }

    fun setSoundAlertsEnabled(enabled: Boolean) {
        preferences.soundAlertsEnabled = enabled
        _soundAlertsEnabled.value = enabled
    }

    fun setLowAlertEnabled(enabled: Boolean) {
        preferences.lowAlertEnabled = enabled
        _lowAlertEnabled.value = enabled
    }

    fun setHighAlertEnabled(enabled: Boolean) {
        preferences.highAlertEnabled = enabled
        _highAlertEnabled.value = enabled
    }

    fun setForceBaselineComplete(force: Boolean) {
        preferences.forceBaselineComplete = force
        refreshBatteryHealth()
    }

    // Simulation Handlers
    fun enableSimulation(active: Boolean) {
        _isSimulationActive.value = active
    }

    fun setSimulatedTemp(temp: Float) {
        _simulatedTemp.value = temp
    }

    fun setSimulatedLevel(level: Int) {
        _simulatedLevel.value = level
    }

    fun setSimulatedIsCharging(isCharging: Boolean) {
        _simulatedIsCharging.value = isCharging
    }

    fun setSimulatedChargingSpeed(speed: String) {
        _simulatedChargingSpeed.value = speed
    }

    // History and Database Operations
    private val _dataRetentionDays = MutableStateFlow(preferences.dataRetentionDays)
    val dataRetentionDays: StateFlow<Int> = _dataRetentionDays.asStateFlow()

    fun setDataRetentionDays(days: Int) {
        preferences.dataRetentionDays = days
        _dataRetentionDays.value = days
        viewModelScope.launch(Dispatchers.IO) {
            repository.pruneOldRecords()
            refreshDatabaseStats()
        }
    }

    private val _dbSize = MutableStateFlow(0L)
    val dbSize: StateFlow<Long> = _dbSize.asStateFlow()

    private val _dbRecordCount = MutableStateFlow(0)
    val dbRecordCount: StateFlow<Int> = _dbRecordCount.asStateFlow()

    private val _dbLastUpdateTime = MutableStateFlow<Long?>(null)
    val dbLastUpdateTime: StateFlow<Long?> = _dbLastUpdateTime.asStateFlow()

    fun refreshDatabaseStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _dbSize.value = repository.getDatabaseSize(getApplication())
            _dbRecordCount.value = repository.getRecordsCount()
            _dbLastUpdateTime.value = repository.getLastUpdatedTime()
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
            refreshDatabaseStats()
        }
    }

    fun rebuildDatabaseIndexes() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.rebuildIndexes()
            refreshDatabaseStats()
        }
    }

    fun exportDatabaseToCache(context: Context, onResult: (Uri?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = repository.exportDatabaseToCache(context)
            if (file != null) {
                try {
                    val authorities = "${context.packageName}.fileprovider"
                    val contentUri = androidx.core.content.FileProvider.getUriForFile(context, authorities, file)
                    onResult(contentUri)
                } catch (e: Exception) {
                    android.util.Log.e("BatteryViewModel", "Error getting Uri for file", e)
                    onResult(null)
                }
            } else {
                onResult(null)
            }
        }
    }

    fun importDatabase(context: Context, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val success = repository.importDatabase(context, inputStream)
                    if (success) {
                        refreshDatabaseStats()
                        refreshBatteryHealth()
                    }
                    onResult(success)
                } ?: onResult(false)
            } catch (e: Exception) {
                android.util.Log.e("BatteryViewModel", "Error importing database from Uri", e)
                onResult(false)
            }
        }
    }

    fun injectTestRecord(level: Int, temp: Float, isCharging: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertRecord(
                BatteryRecord(
                    level = level,
                    temperature = temp,
                    voltage = if (isCharging) 4100 else 3700,
                    currentNow = if (isCharging) 1500 else -280,
                    wattage = if (isCharging) 6.1f else 0.9f,
                    state = if (isCharging) "charging" else "discharging",
                    isGaming = false
                )
            )
        }
    }

    // Helper functions for OS optimization exemptions
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent().apply {
                    action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                // fallback to settings
                val intent = Intent().apply {
                    action = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            }
        }
    }

    private val _isSetupCompleted = MutableStateFlow(preferences.isSetupCompleted)
    val isSetupCompleted: StateFlow<Boolean> = _isSetupCompleted.asStateFlow()

    fun completeSetup() {
        preferences.isSetupCompleted = true
        _isSetupCompleted.value = true
    }

    init {
        BatteryMonitorService.updateStateFromSystem(application)
        refreshBatteryHealth()
        refreshDatabaseStats()
        viewModelScope.launch(Dispatchers.IO) {
            repository.pruneOldRecords()
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}
