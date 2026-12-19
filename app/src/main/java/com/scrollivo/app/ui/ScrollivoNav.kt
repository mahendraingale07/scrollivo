package com.scrollivo.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

private object Route {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val INSIGHTS = "insights"
    const val BRAIN = "brain"
    const val GOALS = "goals"
    const val PROFILE = "profile"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
    const val LAB = "lab"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Route.HOME, "Home", Icons.Filled.Home),
    Tab(Route.INSIGHTS, "Insights", Icons.Filled.DateRange),
    Tab(Route.BRAIN, "Brain", Icons.Filled.Face),
    Tab(Route.GOALS, "Goals", Icons.Filled.Check),
    Tab(Route.PROFILE, "Profile", Icons.Filled.Person)
)

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun ScrollivoNav(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val start = remember { if (settings.onboardingDone) Route.HOME else Route.ONBOARDING } // must stay stable
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        containerColor = Sc.Black,
        bottomBar = {
            if (showBar) NavigationBar(containerColor = Sc.Black) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.goTab(t.route) },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Sc.Lime, selectedTextColor = Sc.Lime,
                            unselectedIconColor = Sc.TextSecondary, unselectedTextColor = Sc.TextSecondary,
                            indicatorColor = Color.Transparent
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(padding)) {
            composable(Route.ONBOARDING) {
                OnboardingScreen(vm) { nav.navigate(Route.HOME) { popUpTo(Route.ONBOARDING) { inclusive = true } } }
            }
            composable(Route.HOME) { HomeScreen(vm, { nav.goTab(Route.GOALS) }, { nav.goTab(Route.BRAIN) }, { nav.goTab(Route.PROFILE) }) }
            composable(Route.INSIGHTS) { InsightsScreen(vm) }
            composable(Route.BRAIN) { BrainScreen() }
            composable(Route.GOALS) { GoalsScreen(vm) }
            composable(Route.PROFILE) {
                ProfileScreen(
                    vm = vm,
                    onOpenLab = { nav.navigate(Route.LAB) },
                    onOpenPrivacy = { nav.navigate(Route.PRIVACY) },
                    onOpenAbout = { nav.navigate(Route.ABOUT) }
                )
            }
            composable(Route.PRIVACY) { PrivacyDetailsScreen { nav.popBackStack() } }
            composable(Route.ABOUT) { AboutDetailsScreen { nav.popBackStack() } }
            composable(Route.LAB) { LabScreen { nav.popBackStack() } }
        }
    }
}
