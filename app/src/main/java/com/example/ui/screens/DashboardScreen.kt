package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.example.data.BatteryState
import com.example.data.BatteryRecord
import com.example.util.NumberFormatter
import com.example.ui.components.BatteryIndicator
import com.example.data.BatteryHealthCalculator
import com.example.viewmodel.BatteryViewModel
import java.util.Locale
import kotlin.math.abs

enum class DashboardSubScreen {
    TEMPERATURE,
    VOLTAGE,
    CHARGING,
    HEALTH,
    BATTERY_SECTION
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    var activeSubScreen by remember { mutableStateOf<DashboardSubScreen?>(null) }

    // Intercept hardware/gesture system back moves and go back to primary live list
    BackHandler(enabled = activeSubScreen != null) {
        activeSubScreen = null
    }

    AnimatedContent(
        targetState = activeSubScreen,
        transitionSpec = {
            if (targetState == null) {
                // Back transition: slides screen content left to right
                (slideInHorizontally { width -> -width } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> width } + fadeOut())
            } else {
                // Forward transition: slides screen content right to left
                (slideInHorizontally { width -> width } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -width } + fadeOut())
            }
        },
        label = "DashboardSubScreenTransition"
    ) { screen ->
        when (screen) {
            null -> {
                LiveDashboardView(
                    viewModel = viewModel,
                    modifier = modifier,
                    onNavigateToSubScreen = { activeSubScreen = it }
                )
            }
            DashboardSubScreen.TEMPERATURE -> {
                TemperatureHistoryScreen(
                    viewModel = viewModel,
                    onBack = { activeSubScreen = null }
                )
            }
            DashboardSubScreen.VOLTAGE -> {
                VoltageHistoryScreen(
                    viewModel = viewModel,
                    onBack = { activeSubScreen = null }
                )
            }
            DashboardSubScreen.CHARGING -> {
                ChargingAnalyticsScreen(
                    viewModel = viewModel,
                    onBack = { activeSubScreen = null }
                )
            }
            DashboardSubScreen.HEALTH -> {
                BatteryHealthAnalyticsScreen(
                    viewModel = viewModel,
                    onBack = { activeSubScreen = null }
                )
            }
            DashboardSubScreen.BATTERY_SECTION -> {
                BatterySectionScreen(
                    viewModel = viewModel,
                    onBack = { activeSubScreen = null }
                )
            }
        }
    }
}

@Composable
fun LiveDashboardView(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier,
    onNavigateToSubScreen: (DashboardSubScreen) -> Unit
) {
    val state by viewModel.uiBatteryState.collectAsState()
    val healthPct by viewModel.healthPercentage.collectAsState()
    val healthStatusStr by viewModel.healthStatus.collectAsState()
    val isBaselineComplete by viewModel.isBaselineComplete.collectAsState()
    val baselineProgressPercent by viewModel.baselineProgressPercent.collectAsState()
    val approxCapacity by viewModel.approximateCapacity.collectAsState()

    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    val currentCapacity = if (isBaselineComplete) approxCapacity else BatteryHealthCalculator.getDesignCapacity(context).toInt()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // High impact header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Power Sentinel",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    val isDarkMode by viewModel.darkModeEnabled.collectAsState()
                    IconButton(
                        onClick = { viewModel.setDarkModeEnabled(!isDarkMode) }
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme Mode",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = "Protection is active in background",
                    fontSize = 12.sp,
                    color = subTextColor
                )
            }
        }

        // Animated Battery Central dial (making the dial itself click to battery section!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigateToSubScreen(DashboardSubScreen.BATTERY_SECTION) },
                contentAlignment = Alignment.Center
            ) {
                BatteryIndicator(
                    level = state.level,
                    isCharging = state.isCharging,
                    chargingSpeedType = state.chargingSpeedType
                )
            }
        }

        // Core Realtime Diagnostics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        value = "${state.temperature}°C",
                        label = "Temperature",
                        icon = Icons.Default.Thermostat,
                        color = when {
                            state.temperature >= 42.0f -> Color(0xFFFF5252)
                            state.temperature >= 39.0f -> Color(0xFFFFC107)
                            else -> Color(0xFF2196F3)
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.TEMPERATURE) }
                    )
                    StatCard(
                        value = if (state.isCharging) "${NumberFormatter.formatPower(state.estimatedWattage)} W" else "${abs(state.currentNow)} mA",
                        label = if (state.isCharging) "Charging Wattage" else "Discharge Rate",
                        icon = if (state.isCharging) Icons.Default.Bolt else Icons.Default.TrendingDown,
                        color = if (state.isCharging) Color(0xFF00E676) else Color(0xFFFFB300),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.CHARGING) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        value = "${NumberFormatter.formatVoltage(state.voltage)} V",
                        label = "Voltage Level",
                        icon = Icons.Default.ElectricBolt,
                        color = Color(0xFF2196F3),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.VOLTAGE) }
                    )
                    StatCard(
                        value = state.estimatedRemainingTime,
                        label = if (state.isCharging) "Est. Charge Done" else "Battery Remaining",
                        icon = Icons.Default.Timer,
                        color = Color(0xFF81C784),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.CHARGING) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        value = if (isBaselineComplete) "$healthPct% ($healthStatusStr)" else "Baseline: $baselineProgressPercent%",
                        label = if (isBaselineComplete) "Battery Health" else "Baseline Collecting",
                        icon = Icons.Default.Favorite,
                        color = if (isBaselineComplete) {
                            when {
                                healthPct >= 80 -> Color(0xFF00C853)
                                healthPct >= 50 -> Color(0xFFFFB300)
                                else -> Color(0xFFD32F2F)
                            }
                        } else {
                            Color(0xFF0288D1)
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.HEALTH) }
                    )
                    StatCard(
                        value = "${(state.level * currentCapacity) / 100} mAh",
                        label = "Battery Capacity",
                        icon = Icons.Default.BatteryChargingFull,
                        color = Color(0xFF00E676),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onNavigateToSubScreen(DashboardSubScreen.BATTERY_SECTION) }
                    )
                }
            }
        }

        // Safety Assessment Section
        if (isBaselineComplete) {
            item {
                SafetyAssessmentCard(state = state)
            }
        }
    }
}

@Composable
fun StatCard(
    value: String,
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    ElevatedCard(
        modifier = modifier.testTag("stat_card_${label.lowercase().replace(" ", "_")}").clickable { onClick() },
        colors = CardDefaults.elevatedCardColors(
            containerColor = cardBg
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.12f))
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column {
                Text(
                    text = value,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = subTextColor,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun SafetyAssessmentCard(
    state: BatteryState
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    
    val cardBg = if (isDark) {
        when {
            state.temperature >= 42.0f -> Color(0xFFE53935).copy(alpha = 0.12f)
            state.temperature >= 39.0f -> Color(0xFFFFB300).copy(alpha = 0.12f)
            else -> Color(0xFF00C853).copy(alpha = 0.08f)
        }
    } else {
        when {
            state.temperature >= 42.0f -> Color(0xFFFFEBEE)
            state.temperature >= 39.0f -> Color(0xFFFFF8E1)
            else -> Color(0xFFE8F5E9)
        }
    }

    val (label, icon, textContent, actionGuide) = when {
        state.temperature >= 42.0f -> {
            listOf(
                "CRITICAL TEMPERATURE",
                Icons.Default.Dangerous,
                "Warning! At ${state.temperature}°C, battery thermal degradation accelerates and represents active strain on lithium cells.",
                "URGENT ACTIONS:\n• Immediately unplug charger! \n• Stop heavy usage & close background game apps.\n• Lower screen brightness to zero."
            )
        }
        state.temperature >= 39.0f -> {
            listOf(
                "MODERATE THERMAL STRESS",
                Icons.Default.Warning,
                "Device temperature has risen to ${state.temperature}°C. Minor thermal slowdown is normal, but avoid simultaneous heavy gaming while fast charging.",
                "PROTECTION ADVICE:\n• Rest device until the temperature settles below 35°C.\n• Avoid soft insulated cases which trap temperature."
            )
        }
        else -> {
            listOf(
                "OPTIMUM SAFETY STATUS",
                Icons.Default.Verified,
                "The battery is safely operating inside its prime thermal and electric envelope. Charging rate, temperature, and wear indices are solid.",
                "STABILISATION TIP:\n• To expand longevity, try to keep battery between 20% and 80% using the customized smart alerts."
            )
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon as ImageVector,
                    contentDescription = null,
                    tint = when {
                        state.temperature >= 42.0f -> Color(0xFFFF5252)
                        state.temperature >= 39.0f -> if (isDark) Color(0xFFFFC107) else Color(0xFFE65100)
                        else -> if (isDark) Color(0xFF00C853) else Color(0xFF2E7D32)
                    },
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = label as String,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = when {
                        state.temperature >= 42.0f -> Color(0xFFFF5252)
                        state.temperature >= 39.0f -> if (isDark) Color(0xFFFFD54F) else Color(0xFFE65100)
                        else -> if (isDark) Color(0xFF22FF88) else Color(0xFF1B5E20)
                    },
                    letterSpacing = 0.5.sp
                )
            }

            Text(
                text = textContent as String,
                fontSize = 12.sp,
                color = if (isDark) Color.White else Color(0xFF1A1D24),
                lineHeight = 16.sp
            )

            HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.15f))

            Text(
                text = actionGuide as String,
                fontSize = 11.sp,
                color = if (isDark) Color.LightGray else Color(0xFF424242),
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ---------------------- SUB-SCREEN 1: TEMPERATURE HISTORY ----------------------
@Composable
fun TemperatureHistoryScreen(
    viewModel: BatteryViewModel,
    onBack: () -> Unit
) {
    val logs by viewModel.allHistoryLogs.collectAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    val validLogs = remember(logs) { logs.filter { it.temperature > 0f } }

    val maxTemp = remember(validLogs) { validLogs.maxOfOrNull { it.temperature } ?: 0f }
    val minTemp = remember(validLogs) { validLogs.filter { it.temperature > 0f }.minOfOrNull { it.temperature } ?: 0f }
    val avgTemp = remember(validLogs) { if (validLogs.isNotEmpty()) validLogs.map { it.temperature }.average().toFloat() else 0f }
    val lastTemp = remember(validLogs) { validLogs.firstOrNull()?.temperature ?: 0f }

    val chargingTemps = remember(validLogs) { validLogs.filter { it.state == "charging" }.map { it.temperature } }
    val dischargingTemps = remember(validLogs) { validLogs.filter { it.state == "discharging" }.map { it.temperature } }

    val avgChargingTemp = remember(chargingTemps) { if (chargingTemps.isNotEmpty()) chargingTemps.average().toFloat() else 0f }
    val avgDischargingTemp = remember(dischargingTemps) { if (dischargingTemps.isNotEmpty()) dischargingTemps.average().toFloat() else 0f }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Toolbar header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Temperature History", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("Fluctuations, limits and charging thermals", fontSize = 11.sp, color = subTextColor)
                }
            }
        }

        // Live statistics metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCardSmall(label = "Latest", value = "${lastTemp}°C", color = Color(0xFF2196F3), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Maximum", value = "${maxTemp}°C", color = Color(0xFFFF5252), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Minimum", value = "${minTemp}°C", color = Color(0xFF00E676), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Average", value = String.format(Locale.getDefault(), "%.1f°C", avgTemp), color = Color(0xFFAB47BC), modifier = Modifier.weight(1f))
            }
        }

        // Beautiful Graphical Wave Trends
        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Thermal Telemetry Graphed", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(Modifier.height(12.dp))
                    TemperatureHistoryChart(
                        records = validLogs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Min: ${minTemp.toInt()}°C", fontSize = 9.sp, color = subTextColor)
                        Text("Fluctuation trend of last 20 logs", fontSize = 9.sp, color = subTextColor)
                        Text("Max: ${maxTemp.toInt()}°C", fontSize = 9.sp, color = subTextColor)
                    }
                }
            }
        }

        // Thermal Behavior assessment card
        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Thermal Profile Analysis", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Avg Charging Temp:", fontSize = 11.sp, color = subTextColor)
                        Text(if (avgChargingTemp > 0) String.format(Locale.getDefault(), "%.1f°C", avgChargingTemp) else "N/A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Avg Discharging Temp:", fontSize = 11.sp, color = subTextColor)
                        Text(if (avgDischargingTemp > 0) String.format(Locale.getDefault(), "%.1f°C", avgDischargingTemp) else "N/A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Thermal Delta Impact:", fontSize = 11.sp, color = subTextColor)
                        val delta = abs(avgChargingTemp - avgDischargingTemp)
                        val deltaLabel = when {
                            delta == 0f -> "N/A (No data)"
                            delta > 8.0f -> "Extreme (Review charger wattage)"
                            delta > 5.0f -> "Elevated (Normal fast charging)"
                            else -> "Excellent Control"
                        }
                        Text(deltaLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (delta > 8.0f) Color(0xFFFF5252) else Color(0xFF00E676))
                    }
                }
            }
        }

        // Log list entries
        item {
            Text("Historical Telemetry Logs", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
        }

        if (validLogs.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    Text("No records recorded. Monitoring in background...", fontSize = 12.sp, color = subTextColor)
                }
            }
        } else {
            items(validLogs.sortedByDescending { it.timestamp }.take(15)) { log ->
                val date = remember(log.timestamp) {
                    val sdf = java.text.SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
                    sdf.format(java.util.Date(log.timestamp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(cardBg)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(date, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        Text("State: ${log.state.uppercase()}", fontSize = 9.sp, color = subTextColor)
                    }
                    Text("${log.temperature}°C", fontSize = 14.sp, fontWeight = FontWeight.Black, color = if (log.temperature >= 39.0f) Color(0xFFFF5252) else MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun TemperatureHistoryChart(
    records: List<BatteryRecord>,
    modifier: Modifier = Modifier
) {
    val animateFactor = remember { Animatable(0f) }
    LaunchedEffect(records.size) {
        animateFactor.snapTo(0f)
        animateFactor.animateTo(1f, animationSpec = tween(700))
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gridColor = if (isDark) Color(0xFF222831) else Color(0xFFE2E4EB)

    val sorted = records.sortedBy { it.timestamp }.takeLast(20)
    if (sorted.size < 2) {
        Box(
            modifier = modifier.fillMaxWidth().height(150.dp).background(if (isDark) Color(0xFF13151A) else Color(0xFFF5F5F7)),
            contentAlignment = Alignment.Center
        ) {
            Text("Collecting telemetry data...", fontSize = 11.sp, color = Color.Gray)
        }
        return
    }

    val maxVal = (sorted.maxOfOrNull { it.temperature } ?: 40f).plus(2f).coerceAtLeast(35f)
    val minVal = (sorted.minOfOrNull { it.temperature } ?: 20f).minus(2f).coerceAtMost(25f)
    val range = if (maxVal - minVal > 0f) maxVal - minVal else 1f

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val lines = 3
        for (i in 0..lines) {
            val y = height * i / lines
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val xSpan = width / (sorted.size - 1)
        val strokePath = Path()
        val fillPath = Path()

        sorted.forEachIndexed { index, record ->
            val x = index * xSpan
            val temp = record.temperature
            val norm = (temp - minVal) / range
            val y = height - (norm * height * animateFactor.value)

            if (index == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (index == sorted.size - 1) {
                fillPath.lineTo(x, height)
            }
        }

        val brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFE2C55).copy(alpha = 0.25f), Color(0xFFFE2C55).copy(alpha = 0.0f))
        )
        drawPath(fillPath, brush)
        drawPath(strokePath, Color(0xFFFE2C55), style = Stroke(width = 2.5.dp.toPx()))

        sorted.forEachIndexed { index, record ->
            val x = index * xSpan
            val temp = record.temperature
            val norm = (temp - minVal) / range
            val y = height - (norm * height * animateFactor.value)

            drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
            drawCircle(Color(0xFFFE2C55), radius = 1.2.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
fun StatCardSmall(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(label, fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Black, color = color)
        }
    }
}

// ---------------------- SUB-SCREEN 2: VOLTAGE HISTORY ----------------------
@Composable
fun VoltageHistoryScreen(
    viewModel: BatteryViewModel,
    onBack: () -> Unit
) {
    val logs by viewModel.allHistoryLogs.collectAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    val validLogs = remember(logs) { logs.filter { it.voltage > 1000 } }

    val maxVolt = remember(validLogs) { (validLogs.maxOfOrNull { it.voltage } ?: 0L).toFloat() / 1000f }
    val minVolt = remember(validLogs) { (validLogs.minOfOrNull { it.voltage } ?: 0L).toFloat() / 1000f }
    val avgVolt = remember(validLogs) { if (validLogs.isNotEmpty()) validLogs.map { it.voltage }.average().toFloat() / 1000f else 0f }
    val lastVolt = remember(validLogs) { (validLogs.firstOrNull()?.voltage ?: 0).toFloat() / 1000f }

    // Fluctuations stability check (calculates difference delta limits)
    val voltageVariability = remember(validLogs) {
        if (validLogs.size < 3) "Insufficent Logs"
        else {
            val voltages = validLogs.map { it.voltage.toFloat() / 1000f }
            val mean = voltages.average()
            val variance = voltages.map { volt -> Math.pow((volt - mean).toDouble(), 2.0) }.sum() / voltages.size
            val stdDev = Math.sqrt(variance)
            when {
                stdDev < 0.05 -> "Ideal (Highly Stable)"
                stdDev < 0.15 -> "Nominal (Stable)"
                else -> "Turbulent (Review power source!)"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Voltage Diagnostics", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("Electrolyte pressure grids and safety indexes", fontSize = 11.sp, color = subTextColor)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCardSmall(label = "Latest", value = "${NumberFormatter.formatVoltageFloat(lastVolt)} V", color = Color(0xFF2196F3), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Peak High", value = "${NumberFormatter.formatVoltageFloat(maxVolt)} V", color = Color(0xFFFF5252), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Drop Low", value = "${NumberFormatter.formatVoltageFloat(minVolt)} V", color = Color(0xFF00E676), modifier = Modifier.weight(1f))
                StatCardSmall(label = "Average", value = "${NumberFormatter.formatVoltageFloat(avgVolt)} V", color = Color(0xFFAB47BC), modifier = Modifier.weight(1f))
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Electric Tension Waveform", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Spacer(Modifier.height(12.dp))
                    VoltageHistoryChart(
                        records = validLogs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Min: " + String.format(Locale.getDefault(), "%.2fV", minVolt), fontSize = 9.sp, color = subTextColor)
                        Text("Grid voltage changes (last 20 logs)", fontSize = 9.sp, color = subTextColor)
                        Text("Max: " + String.format(Locale.getDefault(), "%.2fV", maxVolt), fontSize = 9.sp, color = subTextColor)
                    }
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Tension Grid Profiler", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fluctuation Wave Stability:", fontSize = 11.sp, color = subTextColor)
                        Text(voltageVariability, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (voltageVariability.contains("Stable")) Color(0xFF00E676) else Color(0xFFFFB300))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voltage Compression Ratio:", fontSize = 11.sp, color = subTextColor)
                        val delta = maxVolt - minVolt
                        val assessment = if (delta < 0.4f) "Nominal (Low Drop)" else "Critical Wave Gaps"
                        Text(assessment, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (delta < 0.4f) Color(0xFF2196F3) else Color(0xFFFF5252))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pressure Limits Guard:", fontSize = 11.sp, color = subTextColor)
                        val limitStr = if (maxVolt > 4.45f) "Over-Volt Hazard" else "Safe Grid"
                        Text(limitStr, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (maxVolt > 4.45f) Color(0xFFFF5252) else Color(0xFF00E676))
                    }
                }
            }
        }

        item {
            Text("Power Log Entries", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
        }

        if (validLogs.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    Text("No records recorded.", fontSize = 12.sp, color = subTextColor)
                }
            }
        } else {
            items(validLogs.sortedByDescending { it.timestamp }.take(15)) { log ->
                val date = remember(log.timestamp) {
                    val sdf = java.text.SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
                    sdf.format(java.util.Date(log.timestamp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(cardBg)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(date, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        Text("State: ${log.state.uppercase()}", fontSize = 9.sp, color = subTextColor)
                    }
                    Text("${NumberFormatter.formatVoltage(log.voltage)} V", fontSize = 14.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun VoltageHistoryChart(
    records: List<BatteryRecord>,
    modifier: Modifier = Modifier
) {
    val animateFactor = remember { Animatable(0f) }
    LaunchedEffect(records.size) {
        animateFactor.snapTo(0f)
        animateFactor.animateTo(1f, animationSpec = tween(700))
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gridColor = if (isDark) Color(0xFF222831) else Color(0xFFE2E4EB)

    val sorted = records.sortedBy { it.timestamp }.takeLast(20)
    if (sorted.size < 2) {
        Box(
            modifier = modifier.fillMaxWidth().height(150.dp).background(if (isDark) Color(0xFF13151A) else Color(0xFFF5F5F7)),
            contentAlignment = Alignment.Center
        ) {
            Text("Collecting telemetry data...", fontSize = 11.sp, color = Color.Gray)
        }
        return
    }

    val maxVal = (sorted.maxOfOrNull { it.voltage.toFloat() / 1000f } ?: 4.4f).plus(0.1f)
    val minVal = (sorted.minOfOrNull { it.voltage.toFloat() / 1000f } ?: 3.5f).minus(0.1f)
    val range = if (maxVal - minVal > 0f) maxVal - minVal else 1f

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val lines = 3
        for (i in 0..lines) {
            val y = height * i / lines
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val xSpan = width / (sorted.size - 1)
        val strokePath = Path()
        val fillPath = Path()

        sorted.forEachIndexed { index, record ->
            val x = index * xSpan
            val volt = record.voltage.toFloat() / 1000f
            val norm = (volt - minVal) / range
            val y = height - (norm * height * animateFactor.value)

            if (index == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (index == sorted.size - 1) {
                fillPath.lineTo(x, height)
            }
        }

        val brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF2196F3).copy(alpha = 0.25f), Color(0xFF2196F3).copy(alpha = 0.0f))
        )
        drawPath(fillPath, brush)
        drawPath(strokePath, Color(0xFF2196F3), style = Stroke(width = 2.5.dp.toPx()))

        sorted.forEachIndexed { index, record ->
            val x = index * xSpan
            val volt = record.voltage.toFloat() / 1000f
            val norm = (volt - minVal) / range
            val y = height - (norm * height * animateFactor.value)

            drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y))
            drawCircle(Color(0xFF2196F3), radius = 1.2.dp.toPx(), center = Offset(x, y))
        }
    }
}

// ---------------------- SUB-SCREEN 3: CHARGING ANALYTICS & SESSIONS ----------------------
data class ChargingSession(
    val startTime: Long,
    val endTime: Long,
    val durationMs: Long,
    val startLevel: Int,
    val endLevel: Int,
    val levelGained: Int,
    val avgTemp: Float,
    val maxTemp: Float,
    val avgVoltage: Float,
    val maxVoltage: Float,
    val isOngoing: Boolean = false
)

fun extractChargingSessions(records: List<BatteryRecord>): List<ChargingSession> {
    if (records.isEmpty()) return emptyList()
    val chronRecords = records.sortedBy { it.timestamp }
    val sessions = mutableListOf<ChargingSession>()
    var currentChargingList = mutableListOf<BatteryRecord>()

    for (record in chronRecords) {
        val isChargingState = record.state == "charging"
        if (isChargingState) {
            currentChargingList.add(record)
        } else {
            if (currentChargingList.isNotEmpty()) {
                sessions.add(createSessionFromRecords(currentChargingList, isOngoing = false))
                currentChargingList = mutableListOf()
            }
        }
    }
    if (currentChargingList.isNotEmpty()) {
        sessions.add(createSessionFromRecords(currentChargingList, isOngoing = true))
    }
    return sessions.sortedByDescending { it.startTime }
}

private fun createSessionFromRecords(records: List<BatteryRecord>, isOngoing: Boolean): ChargingSession {
    val first = records.first()
    val last = records.last()
    val startTime = first.timestamp
    val endTime = last.timestamp
    val durationMs = if (records.size == 1) 60000L else (endTime - startTime)
    val startLevel = first.level
    val endLevel = last.level
    val levelGained = (endLevel - startLevel).coerceAtLeast(0)
    val avgTemp = records.map { it.temperature }.average().toFloat()
    val maxTemp = records.maxOfOrNull { it.temperature } ?: first.temperature
    val avgVoltage = records.map { it.voltage.toFloat() }.average().toFloat()
    val maxVoltage = (records.maxOfOrNull { it.voltage } ?: first.voltage).toFloat()
    return ChargingSession(
        startTime = startTime,
        endTime = endTime,
        durationMs = durationMs,
        startLevel = startLevel,
        endLevel = endLevel,
        levelGained = levelGained,
        avgTemp = avgTemp,
        maxTemp = maxTemp,
        avgVoltage = avgVoltage,
        maxVoltage = maxVoltage,
        isOngoing = isOngoing
    )
}

@Composable
fun ChargingAnalyticsScreen(
    viewModel: BatteryViewModel,
    onBack: () -> Unit
) {
    val logs by viewModel.allHistoryLogs.collectAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    val sessions = remember(logs) { extractChargingSessions(logs) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Charging Analytics", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("Chronicle lists of current absorption blocks", fontSize = 11.sp, color = subTextColor)
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Charging Telemetry Summary", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Logged Sessions:", fontSize = 11.sp, color = subTextColor)
                        Text("${sessions.size} connections", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                    val avgGain = remember(sessions) {
                        if (sessions.isNotEmpty()) sessions.map { it.levelGained }.average().toInt() else 0
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Average Power Gained:", fontSize = 11.sp, color = subTextColor)
                        Text("+$avgGain% level", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E676))
                    }
                    val avgDuration = remember(sessions) {
                        if (sessions.isNotEmpty()) sessions.map { it.durationMs }.average().toLong() / 60000 else 0L
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Average Connect Duration:", fontSize = 11.sp, color = subTextColor)
                        Text("$avgDuration min", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }
                }
            }
        }

        item {
            Text("Logged Charging Sessions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
        }

        if (sessions.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Power, contentDescription = null, modifier = Modifier.size(32.dp), tint = subTextColor)
                        Spacer(Modifier.height(8.dp))
                        Text("No charging telemetry stored yet.", fontSize = 12.sp, color = subTextColor)
                        Text("Plug in the charger to log data.", fontSize = 10.sp, color = subTextColor)
                    }
                }
            }
        } else {
            items(sessions) { session ->
                val startDate = remember(session.startTime) {
                    val sdf = java.text.SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
                    sdf.format(java.util.Date(session.startTime))
                }
                val durationMin = session.durationMs / 60000

                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (session.isOngoing) Icons.Default.Bolt else Icons.Default.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (session.isOngoing) Color(0xFF00E676) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(startDate, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (session.isOngoing) Color(0xFF00C853).copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (session.isOngoing) "ONGOING" else "COMPLETE",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (session.isOngoing) (if (isDark) Color(0xFF22FF88) else Color(0xFF1B5E20)) else subTextColor
                                )
                            }
                        }

                        HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Gained Level", fontSize = 8.sp, color = subTextColor)
                                Text("+${session.levelGained}% (${session.startLevel}% → ${session.endLevel}%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                            }
                            Column {
                                Text("Duration", fontSize = 8.sp, color = subTextColor)
                                Text("${durationMin} minutes", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                            }
                            Column {
                                Text("Avg Temperature", fontSize = 8.sp, color = subTextColor)
                                Text("${NumberFormatter.formatTemperature(session.avgTemp)}°C", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                            }
                            Column {
                                Text("Avg Voltage", fontSize = 8.sp, color = subTextColor)
                                Text("${NumberFormatter.formatVoltageFloat(session.avgVoltage / 1000f)} V", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------- SUB-SCREEN 4: BATTERY HEALTH ANALYTICS DETAIL ----------------------
@Composable
fun BatteryHealthAnalyticsScreen(
    viewModel: BatteryViewModel,
    onBack: () -> Unit
) {
    val healthPct by viewModel.healthPercentage.collectAsState()
    val wearLevelPct by viewModel.wearLevelPercentage.collectAsState()
    val healthStatusStr by viewModel.healthStatus.collectAsState()
    val drainSummary by viewModel.drainTrendSummary.collectAsState()
    val drainRateNormal by viewModel.drainRateNormal.collectAsState()
    val drainRateHigh by viewModel.drainRateHigh.collectAsState()
    val drainRateIdle by viewModel.drainRateIdle.collectAsState()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Health Analytics", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("Chemical composition integrity metrics", fontSize = 11.sp, color = subTextColor)
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Electrochemical Retention", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF00C853).copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(healthStatusStr.uppercase(), fontSize = 8.sp, fontWeight = FontWeight.Black, color = if (isDark) Color(0xFF22FF88) else Color(0xFF1B5E20))
                        }
                    }

                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Chemical Integrity Scale:", fontSize = 11.sp, color = subTextColor)
                        Text("$healthPct %", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cumulative Wear Factor:", fontSize = 11.sp, color = subTextColor)
                        Text("$wearLevelPct % Wear State", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF5252))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Degradation Assessment:", fontSize = 11.sp, color = subTextColor)
                        val wearDesc = when {
                            wearLevelPct <= 10 -> "Optimal (Minimal chemical gaps)"
                            wearLevelPct <= 20 -> "Nominal (Standard resistance)"
                            else -> "Degraded (Requires inspection)"
                        }
                        Text(wearDesc, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (wearLevelPct > 20) Color(0xFFFF5252) else Color(0xFF00E676))
                    }
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Telemetry Discharge Profiler", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text(
                        text = "Real-time battery drain speeds analyzed relative to different system workloads and states.",
                        fontSize = 10.sp,
                        color = subTextColor,
                        lineHeight = 14.sp
                    )
                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Standby / Idle Drain:", fontSize = 11.sp, color = subTextColor)
                        Text(String.format(Locale.getDefault(), "%.1f %%/hour", drainRateIdle), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Standard Active Drain:", fontSize = 11.sp, color = subTextColor)
                        Text(String.format(Locale.getDefault(), "%.1f %%/hour", drainRateNormal), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Gaming / High Heat Drain:", fontSize = 11.sp, color = subTextColor)
                        Text(String.format(Locale.getDefault(), "%.1f %%/hour", drainRateHigh), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))

                    Text("Trend Profile Summary:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text(
                        text = drainSummary,
                        fontSize = 11.sp,
                        color = subTextColor,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        item {
            Button(
                onClick = { viewModel.refreshBatteryHealth() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Recalculate Calibration", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ---------------------- SUB-SCREEN 5: DEDICATED BATTERY SECTION ----------------------
@Composable
fun BatterySectionScreen(
    viewModel: BatteryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiBatteryState.collectAsState()
    val healthPct by viewModel.healthPercentage.collectAsState()
    val isBaselineComplete by viewModel.isBaselineComplete.collectAsState()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top app header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Battery Status Screen", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Text("Calculated limits, capacities, and runtimes", fontSize = 11.sp, color = subTextColor)
                }
            }
        }

        // Relocated Remaining capacity estimator card in full glory
        item {
            RemainingCapacityCard(
                viewModel = viewModel,
                state = state,
                healthPct = healthPct,
                isBaselineComplete = isBaselineComplete
            )
        }

        // Power stabilization guide
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Lithium Stabilization Guideline", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))
                    Text(
                        text = "To guarantee the maximum lifespan from your Lithium-Ion battery system:\n\n" +
                                "• Avoid Deep Cycles: Complete discharge (0%) and full float charges (100%) represent high physical tension on cells. Keeping the battery between 20% and 80% can triple total cycle counts.\n\n" +
                                "• Manage Heat: Charging in high temperature environments is highly harmful. Do not log intense user actions during charging.\n\n" +
                                "• Power Sentinel automatically tracks telemetry in the background continuously of your battery state.",
                        fontSize = 11.sp,
                        color = subTextColor,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

// Relocated Card from Main Dashboard
@Composable
fun RemainingCapacityCard(
    viewModel: BatteryViewModel,
    state: BatteryState,
    healthPct: Int,
    isBaselineComplete: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    val approxCapacity by viewModel.approximateCapacity.collectAsState()

    val context = LocalContext.current

    // Determine total capacity based on baseline tracking status
    val totalCapacity = if (isBaselineComplete) {
        approxCapacity
    } else {
        BatteryHealthCalculator.getDesignCapacity(context).toInt()
    }

    val remainingCapacity = (state.level * totalCapacity) / 100

    val progress = state.level / 100f
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progress,
        animationSpec = androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
        label = "BatteryCapacityProgress"
    )

    val progressBarColor = if (state.level <= 20) {
        Color(0xFFFF5252)
    } else {
        Color(0xFF00E676)
    }

    val screenOnMinutes = ((remainingCapacity.toFloat() / 450f) * 60).toInt()
    val sotHours = screenOnMinutes / 60
    val sotMins = screenOnMinutes % 60
    val sotStr = "${sotHours}h ${sotMins}m"

    val standbyMinutes = ((remainingCapacity.toFloat() / 90f) * 60).toInt()
    val standbyHoursTotal = standbyMinutes / 60
    val standbyDays = standbyHoursTotal / 24
    val standbyHours = standbyHoursTotal % 24
    val standbyStr = if (standbyDays > 0) "${standbyDays}d ${standbyHours}h" else "${standbyHours}h"

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("remaining_capacity_card"),
        colors = CardDefaults.elevatedCardColors(
            containerColor = cardBg
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(progressBarColor.copy(alpha = 0.12f))
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BatteryChargingFull,
                        contentDescription = null,
                        tint = progressBarColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column {
                    Text(
                        text = "Remaining Battery Capacity",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = "Power Sentinel Active Estimate",
                        fontSize = 10.sp,
                        color = subTextColor
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "${remainingCapacity} mAh Remaining",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = textColor,
                    letterSpacing = (-0.5).sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = animatedProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = progressBarColor,
                    trackColor = if (isDark) Color(0xFF262C38) else Color(0xFFE2E4EB)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.level}% Charged",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = progressBarColor
                    )
                    
                    if (isBaselineComplete) {
                        Text(
                            text = "Calibrated Real Capacity",
                            fontSize = 11.sp,
                            color = Color(0xFF22EEFF),
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Text(
                            text = "Standard Hardcoded Specs",
                            fontSize = 10.sp,
                            color = subTextColor
                        )
                    }
                }
            }

            if (!isBaselineComplete) {
                Text(
                    text = "Capacity estimate will improve after battery analysis is completed.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 14.sp
                )
            }

            HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Capacity",
                        fontSize = 9.sp,
                        color = subTextColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${totalCapacity} mAh",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f))
                )

                Column {
                    Text(
                        text = "Battery Level",
                        fontSize = 9.sp,
                        color = subTextColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${state.level}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f))
                )

                Column {
                    Text(
                        text = "Battery Health",
                        fontSize = 9.sp,
                        color = subTextColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isBaselineComplete) "${healthPct}%" else "Pending (72h)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isBaselineComplete) Color(0xFF00E676) else subTextColor
                    )
                }
            }

            HorizontalDivider(color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isDark) Color(0xFF1B2230) else Color(0xFFECEFF6))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.StayCurrentPortrait,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = "Est. Screen-On",
                            fontSize = 9.sp,
                            color = subTextColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = sotStr,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isDark) Color(0xFF1B2230) else Color(0xFFECEFF6))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ModeNight,
                        contentDescription = null,
                        tint = Color(0xFFAB47BC),
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = "Est. Standby",
                            fontSize = 9.sp,
                            color = subTextColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = standbyStr,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}
