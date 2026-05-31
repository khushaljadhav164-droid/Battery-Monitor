package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BatteryHealthCalculator
import com.example.viewmodel.BatteryViewModel
import java.util.Locale

@Composable
fun BatteryHealthScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val healthPct by viewModel.healthPercentage.collectAsState()
    val approxCap by viewModel.approximateCapacity.collectAsState()
    val wearPct by viewModel.wearLevelPercentage.collectAsState()
    val healthStatusStr by viewModel.healthStatus.collectAsState()
    val summaryText by viewModel.drainTrendSummary.collectAsState()
    val rateNormal by viewModel.drainRateNormal.collectAsState()
    val rateHigh by viewModel.drainRateHigh.collectAsState()
    val rateIdle by viewModel.drainRateIdle.collectAsState()
    val isBaselineComplete by viewModel.isBaselineComplete.collectAsState()
    val baselineProgressPercent by viewModel.baselineProgressPercent.collectAsState()

    val designCapacity = remember { BatteryHealthCalculator.getDesignCapacity(context).toInt() }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bgGradient = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Aesthetic Header Section
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    text = "Battery Health Heuristics",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Behavior-based analytical estimation & diagnostic wear patterns",
                    fontSize = 12.sp,
                    color = subTextColor
                )
            }
        }

        // Expanded Advanced Battery Health Analytics & Estimation Card as full screen content
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = bgGradient),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Diagnostic Status",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Aggregates thermals & capacity drain profiles",
                                    fontSize = 11.sp,
                                    color = subTextColor
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                viewModel.refreshBatteryHealth()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Recalculate Diagnostics",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!isBaselineComplete) {
                        // PROGRESS STATE UI: Show beautiful progress bar & description
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Collecting baseline data",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "$baselineProgressPercent% COMPLETE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { baselineProgressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = if (isDark) Color(0xFF28303F) else Color(0xFFE2E4EB)
                            )

                            Text(
                                text = "To ensure high precision, behavioral battery diagnostics are suspended. The heuristic engine requires a minimum of 72 hours of continuous background usage tracking before final calculations are computed.",
                                fontSize = 11.sp,
                                color = subTextColor,
                                lineHeight = 15.sp
                            )
                        }
                    } else {
                        // NORMAL GAUGE CARD: Show beautiful health percentage dial once 72 hours complete
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$healthPct",
                                        fontSize = 54.sp,
                                        fontWeight = FontWeight.Black,
                                        color = when {
                                            healthPct >= 80 -> if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32)
                                            healthPct >= 50 -> Color(0xFFFFB300)
                                            else -> Color(0xFFFF5252)
                                        },
                                        letterSpacing = (-1).sp,
                                        lineHeight = 54.sp
                                    )
                                    Text(
                                        text = "%",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = subTextColor,
                                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Learned Battery Health",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color.LightGray else Color.DarkGray
                                )
                            }

                            // Health status badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            healthPct >= 80 -> if (isDark) Color(0xFF22FF88).copy(alpha = 0.15f) else Color(0xFFE8F5E9)
                                            healthPct >= 50 -> if (isDark) Color(0xFFFFB300).copy(alpha = 0.15f) else Color(0xFFFFF8E1)
                                            else -> if (isDark) Color(0xFFFF5252).copy(alpha = 0.15f) else Color(0xFFFFEBEE)
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = healthStatusStr.uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        healthPct >= 80 -> if (isDark) Color(0xFF22FF88) else Color(0xFF1B5E20)
                                        healthPct >= 50 -> if (isDark) Color(0xFFFFD54F) else Color(0xFFE65100)
                                        else -> if (isDark) Color(0xFFFF5252) else Color(0xFFC62828)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Subtitle Disclaimer
                    Text(
                        text = "Disclaimer: Health estimates are formulated offline purely on behavior indicators (drains, thermals, capacity duration).",
                        fontSize = 10.sp,
                        color = subTextColor,
                        lineHeight = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isDark) Color.Black.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.04f))
                            .padding(8.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Details Lists
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Approximate Capacity",
                            fontSize = 12.sp,
                            color = if (isDark) Color.LightGray else Color.DarkGray,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isBaselineComplete) "$approxCap mAh / $designCapacity mAh" else "Calibrating baseline...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBaselineComplete) textColor else subTextColor
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = dividerColor)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Predicted Wear Level",
                            fontSize = 12.sp,
                            color = if (isDark) Color.LightGray else Color.DarkGray,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isBaselineComplete) "$wearPct% capacity wear" else "Awaiting baseline...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBaselineComplete) {
                                when {
                                    wearPct < 15 -> if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32)
                                    wearPct < 35 -> Color(0xFFFFB300)
                                    else -> Color(0xFFFF5252)
                                }
                            } else subTextColor
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Drain Rate Trends Segment
                    Text(
                        text = "Drain Rate Dynamics",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.03f))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "%.1f%%/h".format(Locale.US, rateNormal),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor
                            )
                            Text(
                                text = "Normal Use",
                                fontSize = 9.sp,
                                color = subTextColor
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.03f))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "%.1f%%/h".format(Locale.US, rateHigh),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFF5252)
                            )
                            Text(
                                text = "High Load",
                                fontSize = 9.sp,
                                color = subTextColor
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isDark) Color.Black.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.03f))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "%.1f%%/h".format(Locale.US, rateIdle),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) Color(0xFF64B5F6) else Color(0xFF1E88E5)
                            )
                            Text(
                                text = "Standby Idle",
                                fontSize = 9.sp,
                                color = subTextColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bottom drain trend summary description text
                    Text(
                        text = "Drain Trend Summary",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.LightGray else Color.DarkGray
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = summaryText,
                        fontSize = 11.sp,
                        color = subTextColor,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}
