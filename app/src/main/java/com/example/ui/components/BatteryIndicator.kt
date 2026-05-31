package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BatteryIndicator(
    level: Int,
    isCharging: Boolean,
    chargingSpeedType: String = "",
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    // Determine the color of battery states dynamically
    val batteryColor = when {
        level <= 15 -> Color(0xFFE53935) // Deep Crimson Alerts
        level <= 30 -> Color(0xFFFFB300) // Golden Canary Amber
        level >= 80 -> Color(0xFF00C853) // Safety Mint Green
        else -> if (isDark) Color(0xFF0D47A1) else Color(0xFF1E88E5) // Tech Indigo
    }
    
    // Charging indicator glowing brush pulse
    val infiniteTransition = rememberInfiniteTransition(label = "PulseEffect")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseAlpha"
    )

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Rotation"
    )

    // Animated Level reading to smooth jumpy level updates
    val animatedProgress by animateFloatAsState(
        targetValue = level / 100f,
        animationSpec = tween(1000, easing = FastOutSlowInEasing),
        label = "BatteryLevelProgress"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(190.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)

            // 1. Draw solid grey/neutral background tracking tray
            drawArc(
                color = if (isDark) Color(0xFF20232B) else Color(0xFFE2E4Eb),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth - 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // 2. Draw colorful progress track arc representing battery level
            val brush = Brush.linearGradient(
                colors = if (isCharging) {
                    listOf(batteryColor, Color(0xFF22FF88))
                } else {
                    listOf(batteryColor, batteryColor.copy(alpha = 0.5f))
                }
            )

            drawArc(
                brush = brush,
                startAngle = 135f,
                sweepAngle = animatedProgress * 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // 3. Draw charging custom accent flares (little rotating indicators) inside container
            if (isCharging) {
                val flareCount = 3
                for (i in 0 until flareCount) {
                    val angleOffset = i * (360f / flareCount) + rotationAngle
                    val radian = Math.toRadians(angleOffset.toDouble())
                    val radius = (diameter / 2f) - 16.dp.toPx()
                    val centerOffset = Offset(
                        size.width / 2f + (radius * cos(radian)).toFloat(),
                        size.height / 2f + (radius * sin(radian)).toFloat()
                    )
                    drawCircle(
                        color = Color(0xFF22FF88).copy(alpha = pulseAlpha),
                        radius = 4.dp.toPx(),
                        center = centerOffset
                    )
                }
            }
        }

        // Inner vertical state text summaries
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$level%",
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (level <= 15) Color(0xFFEF5350) else (if (isDark) Color.White else Color(0xFF1A1D24)),
                letterSpacing = (-1).sp
            )
            
            Text(
                text = if (isCharging) "CHARGING" else "BATTERY",
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isCharging) Color(0xFF00C853) else (if (isDark) Color(0xFF90A4AE) else Color(0xFF5A6B7C)),
                letterSpacing = 1.5.sp
            )

            if (isCharging) {
                Spacer(modifier = Modifier.height(3.dp))
                val displayedSpeed = when {
                    chargingSpeedType.contains("Slow", ignoreCase = true) -> "⚡ SLOW"
                    chargingSpeedType.contains("Super Fast", ignoreCase = true) -> "⚡ SUPER FAST"
                    chargingSpeedType.contains("Fast", ignoreCase = true) -> "⚡ FAST"
                    else -> "⚡ QUICK"
                }
                Text(
                    text = displayedSpeed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    color = when (displayedSpeed) {
                        "⚡ SLOW" -> Color(0xFFFFB300)
                        "⚡ SUPER FAST" -> Color(0xFF00C853)
                        else -> Color(0xFF00C853)
                    },
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}
