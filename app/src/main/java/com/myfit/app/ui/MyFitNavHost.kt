package com.myfit.app.ui

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.myfit.app.R
import com.myfit.app.ui.components.LivingBackground
import com.myfit.app.ui.components.MenuButton
import com.myfit.app.ui.components.MenuEntry
import com.myfit.app.ui.components.MenuOverlay
import com.myfit.app.ui.food.FoodScreen
import com.myfit.app.ui.plan.PlanScreen
import com.myfit.app.ui.profile.ProfileScreen
import com.myfit.app.ui.progress.ProgressScreen
import com.myfit.app.ui.today.TodayScreen
import com.myfit.app.ui.workout.WorkoutScreen
import kotlinx.coroutines.launch

private val menu = listOf(
    MenuEntry("today", "Today", "Your day at a glance") { rememberVectorPainter(Icons.Filled.Home) },
    MenuEntry("plan", "Plan", "Gym days and workouts") { painterResource(R.drawable.ic_dumbbell) },
    MenuEntry("food", "Food", "Log meals and macros") { painterResource(R.drawable.ic_food) },
    MenuEntry("progress", "Progress", "Lifts, body and trends") { painterResource(R.drawable.ic_trend) },
    MenuEntry("me", "Profile", "You, goals and settings") { rememberVectorPainter(Icons.Filled.Person) },
)

/** The five main screens, side by side in one pager. */
private const val TABS = "tabs"

private val EaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

// Tabs ⇄ workout: the new screen rises and sharpens into place while the old one recedes.
private val tabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    fadeIn(tween(380, delayMillis = 60)) +
        scaleIn(tween(520, easing = EaseOut), initialScale = 0.92f) +
        slideInVertically(tween(520, easing = EaseOut)) { it / 14 }
}
private val tabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    fadeOut(tween(220)) + scaleOut(tween(320), targetScale = 1.04f)
}

@Composable
fun MyFitNavHost() {
    // Before 3.5 every tab was its own destination. A new key drops navigation state saved by those versions,
    // which would name destinations that no longer exist.
    val nav = key("tabs-pager") { rememberNavController() }
    val pager = rememberPagerState { menu.size }
    val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val backStack by nav.currentBackStackEntryAsState()
    val onTab = backStack?.destination?.route == TABS

    val scope = rememberCoroutineScope()
    fun openTab(route: String, animate: Boolean = true) {
        val page = menu.indexOfFirst { it.route == route }
        if (page < 0) return
        scope.launch { if (animate) pager.animateScrollToPage(page) else pager.scrollToPage(page) }
    }
    // Don't leave the keyboard up over the next screen.
    val focus = LocalFocusManager.current
    LaunchedEffect(pager.currentPage) { focus.clearFocus() }

    val haptics = LocalHapticFeedback.current
    val menuP = remember { Animatable(0f) }
    var menuOpen by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }

    fun setMenu(open: Boolean) {
        if (open == menuOpen) return
        menuOpen = open
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            menuP.animateTo(
                if (open) 1f else 0f,
                tween(if (open) 900 else 480, easing = LinearEasing),
            )
        }
    }
    BackHandler(enabled = menuOpen) { setMenu(false) }

    // White status-bar icons while the coloured menu is up.
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    val lightIcons = menuP.value > 0.35f
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark && !lightIcons
    }

    Box(Modifier.fillMaxSize()) {
        LivingBackground()

        // The app recedes, rounds its corners and frosts over while the menu is open.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = menuP.value
                    val s = 1f - 0.08f * p
                    scaleX = s; scaleY = s
                    translationX = -24.dp.toPx() * p
                    clip = p > 0f
                    shape = RoundedCornerShape(36.dp * p)
                }
                .then(
                    if (Build.VERSION.SDK_INT >= 31 && menuP.value > 0f) Modifier.blur((18 * menuP.value).dp)
                    else Modifier,
                ),
        ) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = TABS,
                    modifier = Modifier.padding(padding),
                    enterTransition = tabEnter,
                    exitTransition = tabExit,
                    popEnterTransition = tabEnter,
                    popExitTransition = tabExit,
                ) {
                    composable(TABS) {
                        // Back goes to Today first, then leaves the app.
                        BackHandler(enabled = pager.currentPage != 0 && !menuOpen) { openTab("today") }
                        val openBody = {
                            vm.showBody(true)
                            openTab("progress")
                        }
                        HorizontalPager(pager, Modifier.fillMaxSize(), key = { menu[it].route }) { page ->
                            when (menu[page].route) {
                                "today" -> TodayScreen(
                                    vm,
                                    onStartWorkout = { nav.navigate("workout/$it") },
                                    onOpenTab = { tab -> if (tab == "body") openBody() else openTab(tab) },
                                )
                                "plan" -> PlanScreen(vm, onStartWorkout = { nav.navigate("workout/$it") })
                                "food" -> FoodScreen(vm, onOpenProfile = { openTab("me") })
                                "progress" -> ProgressScreen(vm, onOpenTab = { openTab(it) })
                                "me" -> ProfileScreen(vm, onOpenBody = openBody)
                            }
                        }
                    }
                    composable(
                        "workout/{day}",
                        arguments = listOf(navArgument("day") { type = NavType.IntType }),
                        enterTransition = {
                            slideInHorizontally(tween(480, easing = EaseOut)) { it } + fadeIn(tween(240))
                        },
                        popExitTransition = {
                            slideOutHorizontally(tween(380, easing = EaseOut)) { it } + fadeOut(tween(300))
                        },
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

        MenuOverlay(
            progress = menuP.value,
            origin = origin,
            entries = menu,
            current = menu[pager.currentPage].route,
            onPick = { r ->
                openTab(r, animate = false)
                setMenu(false)
            },
            onDismiss = { setMenu(false) },
        )

        if (onTab || menuOpen) {
            MenuButton(
                progress = { menuP.value },
                onClick = { setMenu(!menuOpen) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 10.dp, end = 16.dp)
                    .onGloballyPositioned { origin = it.boundsInRoot().center },
            )
        }
    }
}
