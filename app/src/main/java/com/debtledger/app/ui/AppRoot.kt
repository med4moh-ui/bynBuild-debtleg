package com.debtledger.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.debtledger.app.R
import com.debtledger.app.ui.dashboard.DashboardScreen
import com.debtledger.app.ui.ledger.LedgerScreen
import com.debtledger.app.ui.parties.PartiesScreen
import com.debtledger.app.ui.settings.SettingsScreen
import com.debtledger.app.ui.stats.StatsScreen
import com.debtledger.app.ui.theme.Motion

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", R.string.tab_home, Icons.Rounded.Home),
    Tab("accounts", R.string.tab_accounts, Icons.Rounded.Groups),
    Tab("stats", R.string.tab_stats, Icons.Rounded.BarChart),
    Tab("settings", R.string.tab_settings, Icons.Rounded.Settings),
)

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == current }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(Motion.Short)) },
            exitTransition = { fadeOut(tween(Motion.Short)) },
            popEnterTransition = { fadeIn(tween(Motion.Short)) },
            popExitTransition = { fadeOut(tween(Motion.Short)) },
        ) {
            composable("home") { DashboardScreen(onOpenLedger = { nav.navigate("ledger/$it") }) }
            composable("accounts") { PartiesScreen(onOpenLedger = { nav.navigate("ledger/$it") }) }
            composable("stats") { StatsScreen() }
            composable("settings") { SettingsScreen() }
            composable(
                "ledger/{partyId}",
                arguments = listOf(navArgument("partyId") { type = NavType.StringType }),
            ) { LedgerScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
