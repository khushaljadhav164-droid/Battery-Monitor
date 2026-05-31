package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BatteryRecord
import com.example.util.NumberFormatter
import com.example.ui.components.BatteryAnalyticsChart
import com.example.viewmodel.BatteryViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AnalyticsScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val logs by viewModel.allHistoryLogs.collectAsState()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    // Process statistics summary
    val avgTemp = if (logs.isNotEmpty()) {
        "${NumberFormatter.formatTemperature(logs.map { it.temperature }.average().toFloat())}°C"
    } else {
        "--"
    }

    val maxTemp = if (logs.isNotEmpty()) {
        "${NumberFormatter.formatTemperature(logs.maxOf { it.temperature })}°C"
    } else {
        "--"
    }

    val avgWattage = if (logs.isNotEmpty() && logs.any { it.state == "charging" }) {
        "${NumberFormatter.formatPower(logs.filter { it.state == "charging" }.map { it.wattage }.average().toFloat())} W"
    } else {
        "--"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Upper Title block
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    text = "Power & Analytics",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Historical trends recorded locally from device",
                    fontSize = 12.sp,
                    color = subTextColor
                )
            }
        }

        // Custom Analytics Plot Visualizer Card - Merged directly
        item {
            BatteryAnalyticsChart(
                records = logs,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )
        }

        // Hardware averages panel cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatInsightMiniCard(
                    title = "Average Temp",
                    value = avgTemp,
                    color = if (isDark) Color(0xFF64B5F6) else Color(0xFF1E88E5),
                    modifier = Modifier.weight(1f)
                )
                StatInsightMiniCard(
                    title = "Peak Temperature",
                    value = maxTemp,
                    color = Color(0xFFFF5252),
                    modifier = Modifier.weight(1f)
                )
                StatInsightMiniCard(
                    title = "Avg. Charge Rate",
                    value = avgWattage,
                    color = if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Render the list of database logs
        if (logs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "not enough data to display this feature",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                }
            }
        } else {
            items(
                items = logs.take(30),
                key = { it.timestamp }
            ) { record -> // render 30 latest logs directly for ultra-performance list scrolling with key indexing
                HistoryLogItem(record = record)
            }
        }
    }
}

@Composable
fun StatInsightMiniCard(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF13151A) else Color(0xFFF5F5F7)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                title,
                fontSize = 9.sp,
                color = subTextColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = color
            )
        }
    }
}

@Composable
fun HistoryLogItem(record: BatteryRecord) {
    val formatter = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }
    val timeStr = formatter.format(Date(record.timestamp))

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (record.state == "charging") Color(0xFF00E676).copy(alpha = 0.15f)
                            else Color(0xFF2196F3).copy(alpha = 0.15f)
                        )
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = if (record.state == "charging") Icons.Default.ElectricBolt else Icons.Default.Science,
                        contentDescription = null,
                        tint = if (record.state == "charging") Color(0xFF00C853) else Color(0xFF2196F3),
                        modifier = Modifier.size(14.dp)
                    )
                }

                Column {
                    Text(
                        text = "Battery Level: ${record.level}%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = "Time: $timeStr | Type: ${record.state.uppercase()}",
                        fontSize = 10.sp,
                        color = subTextColor
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${record.temperature}°C",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (record.temperature >= 39.0f) Color(0xFFFFB300) else (if (isDark) Color.LightGray else Color(0xFF4A4A4A))
                )
                Text(
                    text = "${NumberFormatter.formatVoltage(record.voltage)}V | ${NumberFormatter.formatPower(record.wattage)}W",
                    fontSize = 10.sp,
                    color = if (isDark) Color.DarkGray else Color.Gray
                )
            }
        }
    }
}
