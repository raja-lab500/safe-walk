package com.arpit.safewalk.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.arpit.safewalk.ui.screens.AboutScreen
import com.arpit.safewalk.ui.screens.ContactsScreen
import com.arpit.safewalk.ui.screens.HistoryScreen
import com.arpit.safewalk.ui.screens.HomeScreen
import com.arpit.safewalk.ui.screens.LiveWalkScreen
import com.arpit.safewalk.ui.screens.PermissionsScreen
import com.arpit.safewalk.ui.screens.SettingsScreen
import com.arpit.safewalk.ui.screens.SosDoneScreen
import com.arpit.safewalk.ui.screens.SosScreen
import com.arpit.safewalk.ui.screens.StartWalkScreen
import com.arpit.safewalk.ui.theme.Navy
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.vm.AppViewModel

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("contacts", "Contacts", Icons.Filled.Person),
    Tab("history", "History", Icons.Filled.DateRange),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

/** Single-screen root: a NavHost with a bottom bar shown on the four main tabs only. */
@Composable
fun SafeWalkRoot(initialRoute: String?) {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route

    LaunchedEffect(initialRoute) {
        if (initialRoute != null) {
            nav.navigate(initialRoute) { launchSingleTop = true }
        }
    }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            if (tabs.any { it.route == current }) {
                NavigationBar(containerColor = Navy) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = false }
                                    launchSingleTop = true
                                    restoreState = false
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = SurfaceVariant),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(nav, vm) }
            composable("contacts") { ContactsScreen(vm) }
            composable("history") { HistoryScreen(vm) }
            composable("settings") { SettingsScreen(nav, vm) }
            composable("start_walk") { StartWalkScreen(nav, vm) }
            composable("live_walk") { LiveWalkScreen(nav, vm) }
            composable("sos") { SosScreen(nav, vm) }
            composable("sos_done") { SosDoneScreen(nav, vm) }
            composable("permissions") { PermissionsScreen(nav) }
            composable("about") { AboutScreen(nav) }
        }
    }
}
