package com.focusbrick

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.apps.AppsScreen
import com.focusbrick.ui.common.QuietBackground
import com.focusbrick.ui.focus.FocusScreen
import com.focusbrick.ui.habits.HabitsScreen
import com.focusbrick.ui.home.HomeScreen
import com.focusbrick.ui.onboarding.SettingsScreen
import com.focusbrick.ui.theme.*
import com.focusbrick.ui.wallet.WalletScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

sealed class Tab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : Tab("home", "Home", Icons.Filled.Home)
    data object Focus : Tab("focus", "Focus", Icons.Filled.Timer)
    data object Habits : Tab("habits", "Habits", Icons.Filled.CheckCircle)
    data object Wallet : Tab("wallet", "Wallet", Icons.Filled.AccountBalanceWallet)
    data object Apps : Tab("apps", "Apps", Icons.Filled.Apps)
    data object Settings : Tab("settings", "Settings", Icons.Filled.Settings)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsStore: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        EnforcementService.ensureRunning(this)
        setContent {
            FocusBrickTheme(darkTheme = true) {
                QuietBackground {
                    val nav = rememberNavController()
                    val tabs = listOf(Tab.Home, Tab.Focus, Tab.Habits, Tab.Wallet, Tab.Apps, Tab.Settings)
                    val backStack by nav.currentBackStackEntryAsState()
                    val current = backStack?.destination?.route

                    Scaffold(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        bottomBar = {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(bottom = 12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Frost.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, Hairline),
                                    shadowElevation = 16.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        tabs.forEach { tab ->
                                            val selected = current == tab.route
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 44.dp, height = 32.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(if (selected) GoldSoft else androidx.compose.ui.graphics.Color.Transparent),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        tab.icon,
                                                        contentDescription = tab.label,
                                                        tint = if (selected) Gold else Muted,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    tab.label.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                                                    color = if (selected) Cream else Dim,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    ) { inner ->
                        NavHost(
                            navController = nav,
                            startDestination = Tab.Home.route,
                            modifier = Modifier.padding(inner).windowInsetsPadding(WindowInsets.statusBars),
                        ) {
                            composable(Tab.Home.route) { HomeScreen(onNavigate = { route -> nav.navigate(route) }) }
                            composable(Tab.Focus.route) { FocusScreen() }
                            composable(Tab.Habits.route) { HabitsScreen() }
                            composable(Tab.Wallet.route) { WalletScreen() }
                            composable(Tab.Apps.route) { AppsScreen() }
                            composable(Tab.Settings.route) { SettingsScreen() }
                        }
                    }
                }
            }
        }
    }
}
