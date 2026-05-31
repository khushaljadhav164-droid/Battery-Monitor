package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.BatteryMonitorService
import com.example.viewmodel.BatteryViewModel
import com.example.PerformanceOptimizer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.widget.Toast

@Composable
fun SettingsScreen(
    viewModel: BatteryViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isServiceActiveState by remember { mutableStateOf(BatteryMonitorService.isServiceRunning) }
    
    // Periodically sync the local state of service running state
    LaunchedEffect(Unit) {
        isServiceActiveState = BatteryMonitorService.isServiceRunning
    }

    val lowPercent by viewModel.lowAlertPercent.collectAsState()
    val highPercent by viewModel.highAlertPercent.collectAsState()
    val vibrationEnabled by viewModel.vibrationEnabled.collectAsState()
    val soundAlertsEnabled by viewModel.soundAlertsEnabled.collectAsState()
    val lowAlertEnabled by viewModel.lowAlertEnabled.collectAsState()
    val highAlertEnabled by viewModel.highAlertEnabled.collectAsState()
    val isBaselineComplete by viewModel.isBaselineComplete.collectAsState()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF161A22) else Color(0xFFF5F5F7)
    val textColor = if (isDark) Color.White else Color(0xFF1A1D24)
    val subTextColor = if (isDark) Color.Gray else Color(0xFF5E6573)
    val sliderTrackColor = if (isDark) Color(0xFF28303F) else Color(0xFFE2E4EB)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // High impact header
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    text = "Controls & Guarding",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Verify background status protection and configure voice parameters",
                    fontSize = 12.sp,
                    color = subTextColor
                )
            }
        }

        // Section 1: Background Service & Optimization Controls
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Guards & Background Shields", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = subTextColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active Shield Protection",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                text = if (isServiceActiveState) "Running actively in background" else "Background triggers are inactive",
                                fontSize = 10.sp,
                                color = if (isServiceActiveState) (if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32)) else subTextColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Switch(
                            checked = isServiceActiveState,
                            onCheckedChange = { checked ->
                                val serviceIntent = Intent(context, BatteryMonitorService::class.java)
                                if (checked) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        context.startForegroundService(serviceIntent)
                                    } else {
                                        context.startService(serviceIntent)
                                    }
                                } else {
                                    context.stopService(serviceIntent)
                                }
                                isServiceActiveState = checked
                            }
                        )
                    }

                    HorizontalDivider(color = dividerColor)

                    // Battery optimization exemptions
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Background Restrictions exemption",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = "Android may terminate monitoring apps to save energy. Exempting Battery Monitor overrides restrictive sleeping limits.",
                            fontSize = 10.sp,
                            color = subTextColor,
                            lineHeight = 14.sp
                        )

                        val isExempted = viewModel.isIgnoringBatteryOptimizations(context)
                        val btnText = if (isExempted) "Exempted Successfully" else "Request Battery Exemption"

                        Button(
                            onClick = {
                                if (!isExempted) {
                                    viewModel.requestIgnoreBatteryOptimizations(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isExempted) Color(0xFF00C853).copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary,
                                contentColor = if (isExempted) (if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32)) else Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isExempted,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (isExempted) Icons.Default.Check else Icons.Default.HealthAndSafety,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(btnText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (!isBaselineComplete) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Optimization Alerts Locked",
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                        Text(
                            "Smart optimization recommendations, 20% low battery warnings, and 80% charging reminders will activate once the 72-hour battery health calibration analysis baseline is complete.",
                            fontSize = 11.sp,
                            color = subTextColor,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        } else {
            // Section 2: Low Battery Alert Customization
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFFFB300).copy(alpha = 0.12f))
                                        .padding(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BatteryAlert,
                                        contentDescription = null,
                                        tint = Color(0xFFFFB300),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column {
                                    Text("Low Battery Alert", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                    Text("Triggers when device discharges down to index", fontSize = 10.sp, color = subTextColor)
                                }
                            }
                            Text(
                                text = "$lowPercent%",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFFB300)
                            )
                        }

                        Slider(
                            value = lowPercent.toFloat(),
                            onValueChange = { viewModel.setLowAlertPercent(it.toInt()) },
                            valueRange = 10f..45f,
                            steps = 6,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFFFB300),
                                activeTrackColor = Color(0xFFFFB300),
                                inactiveTrackColor = sliderTrackColor
                            )
                        )

                        HorizontalDivider(color = dividerColor)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Enable 20% warning", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                                Text("Haptic beep when reaching 20% or lower", fontSize = 10.sp, color = subTextColor)
                            }
                            Switch(
                                checked = lowAlertEnabled,
                                onCheckedChange = { viewModel.setLowAlertEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // Section 3: Charge Limit Protection Alert Customization
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF00C853).copy(alpha = 0.12f))
                                        .padding(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BatteryChargingFull,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column {
                                    Text("Charge Limit Protection", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                                    Text("Protects li-ion lifespan from chemical swelling", fontSize = 10.sp, color = subTextColor)
                                }
                            }
                            Text(
                                text = "$highPercent%",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32)
                            )
                        }

                        @Suppress("KotlinConstantConditions")
                        Slider(
                            value = highPercent.toFloat(),
                            onValueChange = { viewModel.setHighAlertPercent(it.toInt()) },
                            valueRange = 60f..100f,
                            steps = 7,
                            colors = SliderDefaults.colors(
                                thumbColor = if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32),
                                activeTrackColor = if (isDark) Color(0xFF22FF88) else Color(0xFF2E7D32),
                                inactiveTrackColor = sliderTrackColor
                            )
                        )

                        HorizontalDivider(color = dividerColor)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Enable 80% reminder", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                                Text("Recommends charger removal at 80% charge", fontSize = 10.sp, color = subTextColor)
                            }
                            Switch(
                                checked = highAlertEnabled,
                                onCheckedChange = { viewModel.setHighAlertEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }

        // Section 4: Haptic Vibration Setup
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Alert Feedback Settings", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Haptic Vibration Alerts", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                            Text("Vibrate during critical thermal and levels", fontSize = 10.sp, color = subTextColor)
                        }
                        Switch(
                            checked = vibrationEnabled,
                            onCheckedChange = { viewModel.setVibrationEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }

                    HorizontalDivider(color = dividerColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Audio Sound Alerts", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                            Text("Play chime beep sequence on triggers", fontSize = 10.sp, color = subTextColor)
                        }
                        Switch(
                            checked = soundAlertsEnabled,
                            onCheckedChange = { viewModel.setSoundAlertsEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Section: Local Analytics Database Info
        item {
            val dbSize by viewModel.dbSize.collectAsState()
            val dbRecordCount by viewModel.dbRecordCount.collectAsState()
            val dbLastUpdate by viewModel.dbLastUpdateTime.collectAsState()

            LaunchedEffect(Unit) {
                viewModel.refreshDatabaseStats()
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier.fillMaxWidth().testTag("local_analytics_db_card")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Local Analytics Database",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor
                                )
                                Text(
                                    text = "Secure local persistence repository",
                                    fontSize = 10.sp,
                                    color = subTextColor
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF00C853).copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF22FF88) else Color(0xFF1B5E20)
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Database Metrics Details Grid
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Database Size:", fontSize = 11.sp, color = subTextColor)
                            val formattedSize = remember(dbSize) {
                                when {
                                    dbSize >= 1024 * 1024 -> String.format("%.2f MB", dbSize.toDouble() / (1024 * 1024))
                                    dbSize >= 1024 -> String.format("%.2f KB", dbSize.toDouble() / 1024)
                                    else -> "$dbSize Bytes"
                                }
                            }
                            Text(formattedSize, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Stored Entries:", fontSize = 11.sp, color = subTextColor)
                            Text("$dbRecordCount logs", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Last Synchronization:", fontSize = 11.sp, color = subTextColor)
                            val formattedTime = remember(dbLastUpdate) {
                                if (dbLastUpdate == null || dbLastUpdate == 0L) "Never"
                                else {
                                    val sdf = java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault())
                                    sdf.format(java.util.Date(dbLastUpdate!!))
                                }
                            }
                            Text(formattedTime, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Storage Architecture:", fontSize = 11.sp, color = subTextColor)
                            Text("SQLite (Room Offline)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                    }
                }
            }
        }

        // Section 5: About Developer
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text("About Developer", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                            Text("AutoPrime Studios", fontSize = 11.sp, color = subTextColor)
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    Text(
                        text = "Battery Monitor is designed to provide accurate battery analytics, health estimation, charging insights, and battery optimization recommendations while maintaining minimal battery usage.",
                        fontSize = 12.sp,
                        color = textColor,
                        lineHeight = 16.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Developer:", fontSize = 12.sp, color = subTextColor)
                        Text("AutoPrime Studios", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Contact Email:", fontSize = 12.sp, color = subTextColor)
                        Text("khushaljadhav164@gmail.com", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    HorizontalDivider(color = dividerColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("developer_email", "khushaljadhav164@gmail.com")
                                clipboard.setPrimaryClip(clip)
                                android.widget.Toast.makeText(context, "Email copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Email", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Email", fontSize = 10.sp, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = android.net.Uri.parse("mailto:khushaljadhav164@gmail.com?subject=Battery%20Monitor%20App%20Feedback")
                                }
                                try {
                                    context.startActivity(Intent.createChooser(emailIntent, "Send Email"))
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "No email client found.", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(Icons.Default.Email, contentDescription = "Send Email", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send Email", fontSize = 10.sp, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                android.widget.Toast.makeText(context, "Preparing Battery Monitor app file for sharing...", android.widget.Toast.LENGTH_SHORT).show()
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        val apkFile = java.io.File(context.applicationInfo.sourceDir)
                                        val sharedApkDir = java.io.File(context.cacheDir, "shared_apks")
                                        if (!sharedApkDir.exists()) {
                                            sharedApkDir.mkdirs()
                                        }
                                        val sharedApkFile = java.io.File(sharedApkDir, "BatteryMonitor.apk")
                                        
                                        // Copy Base APK to shared cache path
                                        apkFile.inputStream().use { input ->
                                            sharedApkFile.outputStream().use { output ->
                                                input.copyTo(output)
                                            }
                                        }

                                        // Resolve Content Uri with platform FileProvider
                                        val authorities = "${context.packageName}.fileprovider"
                                        val contentUri = androidx.core.content.FileProvider.getUriForFile(context, authorities, sharedApkFile)

                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/vnd.android.package-archive"
                                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                                putExtra(Intent.EXTRA_TEXT, "Check out Battery Monitor - designed for optimized battery life, analytics, health estimation, and alert safeguards! Get it or share feedback at khushaljadhav164@gmail.com.")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Battery Monitor App File"))
                                        }
                                    } catch (e: Exception) {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            android.widget.Toast.makeText(context, "Failed to compile share APK: ${e.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share App", fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
