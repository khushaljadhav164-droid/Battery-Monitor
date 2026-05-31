package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import com.example.service.BatteryMonitorService
import com.example.ui.screens.PremiumSplashScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.BatteryHealthScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.BatteryViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BatteryViewModel by viewModels()

    // Request dynamic notification permission (Android 13+)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.i("MainActivity", "Notification permission granted.")
        } else {
            Log.w("MainActivity", "Notification permission denied. Alert cards will still fire.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Ensure the layout is not drawn inside high-risk cutout areas
        // Hides display-cutout/front camera interference by staying out of cutout space completely.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = 
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
        }

        // Optimize layout and preferred display modes to unlock 90Hz, 120Hz, or 144Hz refresh rates dynamically
        PerformanceOptimizer.optimizeForHighRefreshRate(this)

        // Automatically start the foreground monitor service on boot/app opening
        startBatteryMonitorService()

        // Trigger notification permissions checks
        checkAndRequestNotificationsPermission()

        setContent {
            val isDarkTheme by viewModel.darkModeEnabled.collectAsState()
            MyApplicationTheme(darkTheme = isDarkTheme, dynamicColor = false) {
                var showSplash by remember { mutableStateOf(true) }
                val isSetupCompleted by viewModel.isSetupCompleted.collectAsState()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSplash) {
                        PremiumSplashScreen(
                            onSplashFinished = { showSplash = false }
                        )
                    } else if (!isSetupCompleted) {
                        OnboardingScreen(
                            viewModel = viewModel,
                            onSetupFinished = { viewModel.completeSetup() }
                        )
                    } else {
                        val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
                        val coroutineScope = rememberCoroutineScope()

                        val navBarBg = if (isDarkTheme) Color(0xFF121418) else Color(0xFFF0F1F5)
                        val labelColor = if (isDarkTheme) Color.White else Color(0xFF1A1D24)

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = MaterialTheme.colorScheme.background,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = navBarBg,
                                    tonalElevation = 8.dp
                                ) {
                                    val items = listOf(
                                        NavigationItem("dashboard", "Dashboard", Icons.Default.Home),
                                        NavigationItem("analytics", "Analytics", Icons.Default.List),
                                        NavigationItem("health", "Health", Icons.Default.Favorite),
                                        NavigationItem("settings", "Settings", Icons.Default.Settings)
                                    )

                                    items.forEachIndexed { index, item ->
                                        val isSelected = pagerState.currentPage == index
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                if (pagerState.currentPage != index) {
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage(index)
                                                    }
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.label,
                                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) labelColor else Color.Gray
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                            )
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.padding(innerPadding)
                            ) { page ->
                                when (page) {
                                    0 -> DashboardScreen(viewModel = viewModel)
                                    1 -> AnalyticsScreen(viewModel = viewModel)
                                    2 -> BatteryHealthScreen(viewModel = viewModel)
                                    3 -> SettingsScreen(viewModel = viewModel)
                                }
                            }
                        }
                    }
                }
        }
    }
}

    private fun startBatteryMonitorService() {
        if (viewModel.preferences.isBaselineComplete) {
            Log.i("MainActivity", "Calibration baseline completed. Keeping app in sleep/receiver-only mode.")
            return
        }
        val serviceIntent = Intent(this, BatteryMonitorService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                startService(serviceIntent)
            }
            Log.i("MainActivity", "Successfully launched background battery sentinel tracking service.")
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed starting background service foreground: ", e)
        }
    }

    private fun checkAndRequestNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val status = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            )
            if (status != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

data class NavigationItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)
