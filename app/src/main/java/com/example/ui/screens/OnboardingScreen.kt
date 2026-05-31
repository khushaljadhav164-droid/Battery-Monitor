package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.BatteryViewModel

@Composable
fun OnboardingScreen(
    viewModel: BatteryViewModel,
    onSetupFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(0) }
    val totalPages = 3

    val isDarkTheme by viewModel.darkModeEnabled.collectAsState()
    
    // Aesthetic Color Palette suited for a deep electric premium vibe
    val backgroundBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF06070B), Color(0xFF101420))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFF7F8FC), Color(0xFFE8ECF5))
        )
    }

    val textColor = if (isDarkTheme) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDarkTheme) Color(0xFFB0B7C6) else Color(0xFF5E6573)
    val cardBg = if (isDarkTheme) Color(0xFF161B29) else Color(0xFFFFFFFF)
    val accentColor = Color(0xFF00E676) // Electric Green
    val secondaryAccent = Color(0xFF22EEFF) // Neon Cyan

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Screen Header & App Logo/Name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Power Sentinel",
                    color = textColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif
                )
            }

            // Central Pager/Navigation content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                when (currentPage) {
                    0 -> OnboardingWelcomePage(
                        cardBg = cardBg,
                        textColor = textColor,
                        subTextColor = subTextColor,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent
                    )
                    1 -> OnboardingIntelligencePage(
                        cardBg = cardBg,
                        textColor = textColor,
                        subTextColor = subTextColor,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent
                    )
                    2 -> OnboardingExemptionPage(
                        viewModel = viewModel,
                        context = context,
                        cardBg = cardBg,
                        textColor = textColor,
                        subTextColor = subTextColor,
                        accentColor = accentColor,
                        onSetupFinished = onSetupFinished
                    )
                }
            }

            // Bottom Navigation Indicators & Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Page Dots Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalPages) { index ->
                        val isSelected = currentPage == index
                        val width = if (isSelected) 24.dp else 8.dp
                        val color = if (isSelected) accentColor else subTextColor.copy(alpha = 0.3f)
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color)
                        )
                    }
                }

                // Primary Actions Row
                if (currentPage < 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Skip text
                        TextButton(
                            onClick = { currentPage = 2 }
                        ) {
                            Text(
                                "Skip Info",
                                color = subTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        // Next button
                        Button(
                            onClick = { currentPage++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            Text(
                                "Next",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Next"
                            )
                        }
                    }
                } else {
                    // On the Exemption/Final page, buttons are shown inside OnboardingExemptionPage
                }
            }
        }
    }
}

@Composable
fun OnboardingWelcomePage(
    cardBg: Color,
    textColor: Color,
    subTextColor: Color,
    accentColor: Color,
    secondaryAccent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // High fidelity central shield/battery visual block
        Box(
            modifier = Modifier
                .size(130.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.12f),
                            secondaryAccent.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(72.dp)
            )
            Icon(
                imageVector = Icons.Default.ElectricBolt,
                contentDescription = null,
                tint = secondaryAccent,
                modifier = Modifier.size(36.dp)
            )
        }

        Text(
            text = "Welcome to Battery Monitor",
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            color = textColor,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Your elite device safety sentinel designed to maximize battery longevity, estimate real-time health metrics, and configure diagnostic safeguards.",
            fontSize = 14.sp,
            color = subTextColor,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        // Privacy spotlight card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(secondaryAccent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Safe",
                        tint = secondaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "100% Local & Private",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = "Battery Monitor performs all analysis locally on-device. No telemetry or battery logs are uploaded to external servers.",
                        fontSize = 11.sp,
                        color = subTextColor,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
fun OnboardingIntelligencePage(
    cardBg: Color,
    textColor: Color,
    subTextColor: Color,
    accentColor: Color,
    secondaryAccent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Smart Core Features",
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            color = textColor,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Understand how Battery Monitor analyzes telemetry to maximize the battery lifecycle.",
            fontSize = 13.sp,
            color = subTextColor,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Intelligence Item 1: Calibration
        OnboardingFeatureRow(
            icon = Icons.Default.Timeline,
            iconColor = secondaryAccent,
            title = "72-Hour Calibration Period",
            desc = "A 72-hour mathematical analysis benchmark is performed on background records to estimate real maximum capacity and precise health wear ratios.",
            cardBg = cardBg,
            textColor = textColor,
            subTextColor = subTextColor
        )

        // Intelligence Item 2: Alerts
        OnboardingFeatureRow(
            icon = Icons.Default.NotificationsActive,
            iconColor = accentColor,
            title = "20% & 80% Smart Reminders",
            desc = "To guarantee minimum wear, localized alerts remind you to charge below 20% and disconnect at 80% using customizable speech synthesis notifications.",
            cardBg = cardBg,
            textColor = textColor,
            subTextColor = subTextColor
        )
    }
}

@Composable
fun OnboardingFeatureRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    desc: String,
    cardBg: Color,
    textColor: Color,
    subTextColor: Color
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    fontSize = 11.sp,
                    color = subTextColor,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
fun OnboardingExemptionPage(
    viewModel: BatteryViewModel,
    context: Context,
    cardBg: Color,
    textColor: Color,
    subTextColor: Color,
    accentColor: Color,
    onSetupFinished: () -> Unit
) {
    val isAlreadyExempted = viewModel.isIgnoringBatteryOptimizations(context)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(
                    if (isAlreadyExempted) accentColor.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isAlreadyExempted) Icons.Default.TaskAlt else Icons.Default.BatteryAlert,
                contentDescription = null,
                tint = if (isAlreadyExempted) accentColor else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(54.dp)
            )
        }

        Text(
            text = "Background Reliability",
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            color = textColor,
            textAlign = TextAlign.Center
        )

        Text(
            text = "To monitor charging thresholds, synthesize acoustic notifications, as well as compile the background calibration baseline, Power Sentinel needs background run clearances.",
            fontSize = 13.sp,
            color = subTextColor,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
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
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Core Request Message",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
                
                Text(
                    text = "Battery Monitor requires battery optimization exemption to reliably monitor battery status, deliver charging alerts, and perform long-term battery health analysis.",
                    fontSize = 12.sp,
                    color = textColor,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Exemption Controls Grid / Options
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isAlreadyExempted) {
                // Allow / Exemption Request Button
                Button(
                    onClick = {
                        viewModel.requestIgnoreBatteryOptimizations(context)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.HealthAndSafety,
                        contentDescription = "Allow"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Allow Optimization Exemption",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Skip button to move forward normally
                    TextButton(
                        onClick = {
                            viewModel.completeSetup()
                            onSetupFinished()
                        }
                    ) {
                        Text(
                            "Skip Exemption & Finish",
                            color = subTextColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    
                    Text("|", color = subTextColor.copy(alpha = 0.4f))

                    // Final Check button if they allowed inside system prompt, to trigger complete
                    TextButton(
                        onClick = {
                            viewModel.completeSetup()
                            onSetupFinished()
                        }
                    ) {
                        Text(
                            "Done / Skip",
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                Text(
                    text = "Battery Optimization Exemption Granted!",
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        viewModel.completeSetup()
                        onSetupFinished()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Enter Dashboard",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Submit"
                    )
                }
            }
        }
    }
}
