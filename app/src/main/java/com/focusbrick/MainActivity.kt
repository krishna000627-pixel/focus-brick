package com.focusbrick

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.apps.AppsScreen
import com.focusbrick.ui.focus.FocusScreen
import com.focusbrick.ui.habits.HabitsScreen
import com.focusbrick.ui.home.HomeScreen
import com.focusbrick.ui.onboarding.SettingsScreen
import com.focusbrick.ui.theme.FocusBrickTheme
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
        EnforcementService.ensureRunning(this)
        setContent {
            FocusBrickTheme(darkTheme = true) {
                val nav = rememberNavController()
                val tabs = listOf(Tab.Home, Tab.Focus, Tab.Habits, Tab.Wallet, Tab.Apps, Tab.Settings)
                val backStack by nav.currentBackStackEntryAsState()
                val current = backStack?.destination?.route

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = current == tab.route,
                                    onClick = {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                ) { inner ->
                    NavHost(navController = nav, startDestination = Tab.Home.route, modifier = Modifier.padding(inner)) {
                        composable(Tab.Home.route) { HomeScreen(onNavigate = { nav.navigate(it) }) }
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
