package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BatteryRecord

@Composable
fun BatteryAnalyticsChart(
    records: List<BatteryRecord>,
    chartType: String = "merged", // main parameters preserved, merged is default
    modifier: Modifier = Modifier
) {
    val animateFactor = remember { Animatable(0f) }
    
    LaunchedEffect(records.size) {
        animateFactor.snapTo(0f)
        animateFactor.animateTo(1f, animationSpec = tween(800))
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF13151A) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color(0xFFAABBDD) else Color(0xFF1A1D24)
    val gridColor = if (isDark) Color(0xFF222831) else Color(0xFFE2E4EB)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)

    if (records.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "not enough data to display this feature",
                fontSize = 12.sp,
                color = subTextColor
            )
        }
        return
    }

    // Sort to ensure time chronology and take recent 20 points
    val sortedRecords = records.sortedBy { it.timestamp }.takeLast(15) 

    // Calculate dynamic temperature range bounds
    val tempMaxVal = (sortedRecords.maxOfOrNull { it.temperature } ?: 45f).plus(3f).coerceAtLeast(45f)
    val tempMinVal = (sortedRecords.minOfOrNull { it.temperature } ?: 15f).minus(3f).coerceAtLeast(15f)
    val tempValueRange = if (tempMaxVal - tempMinVal > 0) tempMaxVal - tempMinVal else 1f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .padding(14.dp)
    ) {
        // High polish dual-axis legend header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Correlation Chart",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Battery Level Legend Block
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF2196F3))
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Level (%)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = subTextColor
                    )
                }
                // Temperature Legend Block
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFFF4D4D))
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Temp (°C)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = subTextColor
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height

                // Draw horizontal background grids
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

                if (sortedRecords.size > 1) {
                    val xSpan = width / (sortedRecords.size - 1)

                    // Paths for Battery Level
                    val levelStrokePath = Path()
                    val levelFillPath = Path()

                    // Paths for Temperature
                    val tempStrokePath = Path()
                    val tempFillPath = Path()

                    var started = false
                    sortedRecords.forEachIndexed { index, record ->
                        val x = index * xSpan

                        // Battery Level calculations (0% to 100%)
                        val levelVal = record.level.toFloat()
                        val levelY = height - ((levelVal / 100f) * height * animateFactor.value)

                        // Temperature calculations (tempMinVal to tempMaxVal)
                        val tempVal = record.temperature
                        val normalizedTemp = (tempVal - tempMinVal) / tempValueRange
                        val tempY = height - (normalizedTemp * height * animateFactor.value)

                        if (!started) {
                            levelStrokePath.moveTo(x, levelY)
                            levelFillPath.moveTo(x, height)
                            levelFillPath.lineTo(x, levelY)

                            tempStrokePath.moveTo(x, tempY)
                            tempFillPath.moveTo(x, height)
                            tempFillPath.lineTo(x, tempY)
                            started = true
                        } else {
                            levelStrokePath.lineTo(x, levelY)
                            levelFillPath.lineTo(x, levelY)

                            tempStrokePath.lineTo(x, tempY)
                            tempFillPath.lineTo(x, tempY)
                        }

                        if (index == sortedRecords.size - 1) {
                            levelFillPath.lineTo(x, height)
                            tempFillPath.lineTo(x, height)
                        }
                    }

                    // Draw gradients fill areas under the curves
                    val levelAreaBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2196F3).copy(alpha = 0.20f), Color(0xFF2196F3).copy(alpha = 0.0f))
                    )
                    drawPath(path = levelFillPath, brush = levelAreaBrush)

                    val tempAreaBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF5252).copy(alpha = 0.20f), Color(0xFFFF5252).copy(alpha = 0.0f))
                    )
                    drawPath(path = tempFillPath, brush = tempAreaBrush)

                    // Draw curves core lines
                    drawPath(
                        path = levelStrokePath,
                        color = Color(0xFF2196F3),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawPath(
                        path = tempStrokePath,
                        color = Color(0xFFFF4D4D),
                        style = Stroke(width = 2.5.dp.toPx())
                    )

                    // Draw data indicator vertices
                    sortedRecords.forEachIndexed { index, record ->
                        val x = index * xSpan

                        // Level Node
                        val levelVal = record.level.toFloat()
                        val levelY = height - ((levelVal / 100f) * height * animateFactor.value)

                        drawCircle(
                            color = Color.White,
                            radius = 2.5.dp.toPx(),
                            center = Offset(x, levelY)
                        )
                        drawCircle(
                            color = Color(0xFF2196F3),
                            radius = 1.5.dp.toPx(),
                            center = Offset(x, levelY)
                        )

                        // Temp Node
                        val tempVal = record.temperature
                        val normalizedTemp = (tempVal - tempMinVal) / tempValueRange
                        val tempY = height - (normalizedTemp * height * animateFactor.value)

                        drawCircle(
                            color = Color.White,
                            radius = 2.5.dp.toPx(),
                            center = Offset(x, tempY)
                        )
                        drawCircle(
                            color = Color(0xFFFF4D4D),
                            radius = 1.5.dp.toPx(),
                            center = Offset(x, tempY)
                        )
                    }
                }
            }
        }

        // Horizontal axes dual values ranges labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Min: 0% / ${tempMinVal.toInt()}°C",
                fontSize = 10.sp,
                color = subTextColor,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Time Correlated logs",
                fontSize = 9.sp,
                color = subTextColor.copy(alpha = 0.8f)
            )
            Text(
                text = "Max: 100% / ${tempMaxVal.toInt()}°C",
                fontSize = 10.sp,
                color = subTextColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
