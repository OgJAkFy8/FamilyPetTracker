@file:OptIn(ExperimentalMaterial3Api::class)

package com.knarrstudio.familypettracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.ui.screens.calendarBadgeColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.knarrstudio.familypettracker.ui.screens.CalendarScreen
import com.knarrstudio.familypettracker.ui.screens.SettingsScreen
import com.knarrstudio.familypettracker.ui.screens.HomeScreen
import com.knarrstudio.familypettracker.ui.screens.LogHealthScreen
import com.knarrstudio.familypettracker.ui.screens.LogMealScreen
import com.knarrstudio.familypettracker.ui.screens.PetDetailScreen
import com.knarrstudio.familypettracker.ui.screens.PetEditScreen
import com.knarrstudio.familypettracker.ui.screens.ReminderEditScreen
import com.knarrstudio.familypettracker.ui.screens.StationEditScreen
import com.knarrstudio.familypettracker.ui.screens.StationFillScreen
import com.knarrstudio.familypettracker.ui.screens.StationScreen

object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val SETTINGS = "settings"
    const val PET = "pet/{petId}"
    const val PET_EDIT = "pet_edit?petId={petId}"
    const val MEAL = "meal/{petId}"
    const val HEALTH = "health/{petId}"
    const val STATION = "station/{stationId}"
    const val STATION_EDIT = "station_edit?stationId={stationId}"
    const val STATION_FILL = "station_fill/{stationId}"
    const val REMINDER_EDIT = "reminder_edit?reminderId={reminderId}&epochDay={epochDay}&petId={petId}"

    fun pet(id: String) = "pet/$id"
    fun station(id: String) = "station/$id"
    fun stationEdit(id: String? = null) = if (id == null) "station_edit" else "station_edit?stationId=$id"
    fun stationFill(id: String) = "station_fill/$id"
    fun petEdit(id: String? = null) = if (id == null) "pet_edit" else "pet_edit?petId=$id"
    fun meal(petId: String) = "meal/$petId"
    fun health(petId: String) = "health/$petId"
    fun reminderEdit(id: String? = null, epochDay: Long? = null, petId: String? = null): String {
        val params = buildList {
            id?.let { add("reminderId=$it") }
            epochDay?.let { add("epochDay=$it") }
            petId?.let { add("petId=$it") }
        }
        return if (params.isEmpty()) "reminder_edit" else "reminder_edit?" + params.joinToString("&")
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Pets", Icons.Filled.Pets),
    Tab(Routes.CALENDAR, "Calendar", Icons.Filled.CalendarMonth),
    Tab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

private fun NavHostController.goToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun PetTrackerNavHost(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val calendarDot = calendarBadgeColor(reminders)

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.goToTab(tab.route) },
                            icon = {
                                if (tab.route == Routes.CALENDAR && calendarDot != null) {
                                    BadgedBox(badge = { Badge(containerColor = calendarDot) }) {
                                        Icon(tab.icon, contentDescription = null)
                                    }
                                } else {
                                    Icon(tab.icon, contentDescription = null)
                                }
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
            composable(Routes.HOME) {
                HomeScreen(
                    vm = vm,
                    onOpenPet = { nav.navigate(Routes.pet(it)) },
                    onOpenReminder = { nav.navigate(Routes.reminderEdit(id = it)) },
                    onOpenStation = { nav.navigate(Routes.station(it)) },
                    onOpenSettings = { nav.goToTab(Routes.SETTINGS) },
                )
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(
                    vm = vm,
                    onAdd = { day -> nav.navigate(Routes.reminderEdit(epochDay = day)) },
                    onEdit = { id -> nav.navigate(Routes.reminderEdit(id = id)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm = vm,
                    onAddPet = { nav.navigate(Routes.petEdit()) },
                    onEditPet = { nav.navigate(Routes.petEdit(it)) },
                    onAddStation = { nav.navigate(Routes.stationEdit()) },
                    onEditStation = { nav.navigate(Routes.stationEdit(it)) },
                )
            }
            composable(
                Routes.STATION,
                arguments = listOf(navArgument("stationId") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("stationId").orEmpty()
                StationScreen(
                    vm = vm,
                    stationId = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.stationEdit(id)) },
                    onFill = { nav.navigate(Routes.stationFill(id)) },
                )
            }
            composable(
                Routes.STATION_EDIT,
                arguments = listOf(navArgument("stationId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }),
            ) { entry ->
                StationEditScreen(
                    vm = vm,
                    stationId = entry.arguments?.getString("stationId"),
                    onDone = { nav.popBackStack() },
                    onDeleted = { nav.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
            composable(
                Routes.STATION_FILL,
                arguments = listOf(navArgument("stationId") { type = NavType.StringType }),
            ) { entry ->
                StationFillScreen(vm, entry.arguments?.getString("stationId").orEmpty(), onDone = { nav.popBackStack() })
            }
            composable(
                Routes.PET,
                arguments = listOf(navArgument("petId") { type = NavType.StringType }),
            ) { entry ->
                val petId = entry.arguments?.getString("petId").orEmpty()
                PetDetailScreen(
                    vm = vm,
                    petId = petId,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.petEdit(petId)) },
                    onFeed = { nav.navigate(Routes.meal(petId)) },
                    onHealth = { nav.navigate(Routes.health(petId)) },
                    onAddReminder = { nav.navigate(Routes.reminderEdit(petId = petId)) },
                    onOpenReminder = { nav.navigate(Routes.reminderEdit(id = it)) },
                )
            }
            composable(
                Routes.PET_EDIT,
                arguments = listOf(navArgument("petId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }),
            ) { entry ->
                PetEditScreen(
                    vm = vm,
                    petId = entry.arguments?.getString("petId"),
                    onDone = { nav.popBackStack() },
                    onDeleted = { nav.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
            composable(
                Routes.MEAL,
                arguments = listOf(navArgument("petId") { type = NavType.StringType }),
            ) { entry ->
                LogMealScreen(vm, entry.arguments?.getString("petId").orEmpty(), onDone = { nav.popBackStack() })
            }
            composable(
                Routes.HEALTH,
                arguments = listOf(navArgument("petId") { type = NavType.StringType }),
            ) { entry ->
                LogHealthScreen(vm, entry.arguments?.getString("petId").orEmpty(), onDone = { nav.popBackStack() })
            }
            composable(
                Routes.REMINDER_EDIT,
                arguments = listOf(
                    navArgument("reminderId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("epochDay") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("petId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val day = entry.arguments?.getLong("epochDay") ?: -1L
                ReminderEditScreen(
                    vm = vm,
                    reminderId = entry.arguments?.getString("reminderId"),
                    epochDay = day.takeIf { it >= 0 },
                    initialPetId = entry.arguments?.getString("petId"),
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }
}
