package com.myfit.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.myfit.app.R
import com.myfit.app.ui.food.FoodScreen
import com.myfit.app.ui.plan.PlanScreen
import com.myfit.app.ui.profile.ProfileScreen
import com.myfit.app.ui.progress.ProgressScreen
import com.myfit.app.ui.today.TodayScreen
import com.myfit.app.ui.workout.WorkoutScreen

/** Labels are always shown, so the icons need no separate spoken name. */
private data class Tab(val route: String, val label: String, val icon: @Composable () -> Unit)

private val tabs = listOf(
    Tab("today", "Today") { Icon(Icons.Filled.Home, contentDescription = null) },
    Tab("plan", "Plan") { Icon(painterResource(R.drawable.ic_dumbbell), contentDescription = null) },
    Tab("food", "Food") { Icon(painterResource(R.drawable.ic_food), contentDescription = null) },
    Tab("progress", "Progress") { Icon(painterResource(R.drawable.ic_trend), contentDescription = null) },
    Tab("me", "Profile") { Icon(Icons.Filled.Person, contentDescription = null) },
)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun MyFitNavHost() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { nav.openTab(t.route) },
                            icon = t.icon,
                            label = { Text(t.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "today",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable("today") {
                TodayScreen(
                    vm,
                    onStartWorkout = { nav.navigate("workout/$it") },
                    onOpenTab = { tab ->
                        if (tab == "body") {
                            vm.showBody(true)
                            nav.openTab("progress")
                        } else nav.openTab(tab)
                    },
                )
            }
            composable("plan") { PlanScreen(vm, onStartWorkout = { nav.navigate("workout/$it") }) }
            composable("food") { FoodScreen(vm, onOpenProfile = { nav.openTab("me") }) }
            composable("progress") { ProgressScreen(vm, onOpenTab = { nav.openTab(it) }) }
            composable("me") {
                ProfileScreen(vm, onOpenBody = {
                    vm.showBody(true)
                    nav.openTab("progress")
                })
            }
            composable(
                "workout/{day}",
                arguments = listOf(navArgument("day") { type = NavType.IntType }),
            ) { entry ->
                val day = entry.arguments?.getInt("day") ?: 1
                WorkoutScreen(
                    dayOfWeek = day,
                    onDone = { message ->
                        nav.popBackStack()
                        vm.toast(message)
                    },
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}
