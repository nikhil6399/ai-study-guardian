package com.studyguardian.ai.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.studyguardian.ai.studytube.StudyTubeShortcutHelper
import com.studyguardian.ai.ui.screens.AdminRouteScreen
import com.studyguardian.ai.ui.screens.AiMockTestScreen
import com.studyguardian.ai.ui.screens.AiScheduleGeneratorScreen
import com.studyguardian.ai.ui.screens.AiTeacherScreen
import com.studyguardian.ai.ui.screens.AnalyticsScreen
import com.studyguardian.ai.ui.screens.ExamCountdownScreen
import com.studyguardian.ai.ui.screens.FirebaseAccountScreen
import com.studyguardian.ai.ui.screens.FocusTimerScreen
import com.studyguardian.ai.ui.screens.GeminiApiSetupScreen
import com.studyguardian.ai.ui.screens.HomeDashboardScreen
import com.studyguardian.ai.ui.screens.PermissionsGuideScreen
import com.studyguardian.ai.ui.screens.PrivacyScreen
import com.studyguardian.ai.ui.screens.ProfileScreen
import com.studyguardian.ai.ui.screens.ScheduleManagerScreen
import com.studyguardian.ai.ui.screens.SettingsScreen
import com.studyguardian.ai.ui.screens.SmartProtectionScreen
import com.studyguardian.ai.ui.screens.StudyAlarmsScreen
import com.studyguardian.ai.ui.screens.StudyMusicScreen
import com.studyguardian.ai.ui.screens.StudyPlannerScreen
import com.studyguardian.ai.ui.screens.StudyTubeScreen
import com.studyguardian.ai.ui.screens.SubjectManagerScreen
import com.studyguardian.ai.viewmodel.AiSettingsViewModel
import com.studyguardian.ai.viewmodel.AiTeacherViewModel
import com.studyguardian.ai.viewmodel.AlarmViewModel
import com.studyguardian.ai.viewmodel.AnalyticsViewModel
import com.studyguardian.ai.viewmodel.BlockerViewModel
import com.studyguardian.ai.viewmodel.DashboardViewModel
import com.studyguardian.ai.viewmodel.ExamViewModel
import com.studyguardian.ai.viewmodel.FocusViewModel
import com.studyguardian.ai.viewmodel.GuardianViewModelFactory
import com.studyguardian.ai.viewmodel.MockTestViewModel
import com.studyguardian.ai.viewmodel.PlannerViewModel
import com.studyguardian.ai.viewmodel.ProfileSettingsViewModel
import com.studyguardian.ai.viewmodel.ScheduleViewModel
import com.studyguardian.ai.viewmodel.SessionGateState
import com.studyguardian.ai.viewmodel.StudyMusicViewModel

private data class BottomNavTab(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomNavTab(AppRoute.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    BottomNavTab(AppRoute.Focus, "Focus", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_tab_focus"),
    BottomNavTab(AppRoute.Music, "Music", Icons.Filled.MusicNote, Icons.Outlined.MusicNote, "nav_tab_music"),
    BottomNavTab(AppRoute.AiTeacher, "AI Teacher", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_tab_ai_teacher"),
    BottomNavTab(AppRoute.Analytics, "Analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_tab_analytics"),
    BottomNavTab(AppRoute.Profile, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profile")
)

@Composable
fun StudyGuardianAppShell(
    sessionState: SessionGateState,
    launchDestination: String? = null,
    launchNonce: Int = 0,
    onLaunchDestinationHandled: () -> Unit = {},
    onRefreshSession: () -> Unit,
    onSignOut: () -> Unit,
    onSignInRequested: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = (context.applicationContext as? Application)
        ?: ((context as? android.app.Activity)?.application)
        ?: error("Application context unavailable")
    val factory = GuardianViewModelFactory(app)
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val uidKey = sessionState.firebaseUid ?: "guest"

    LaunchedEffect(launchDestination, launchNonce) {
        when (launchDestination) {
            StudyTubeShortcutHelper.DEST_STUDY_TUBE -> {
                navController.navigate(AppRoute.StudyTube) {
                    launchSingleTop = true
                }
                onLaunchDestinationHandled()
            }
            StudyTubeShortcutHelper.DEST_MOCK_TEST -> {
                navController.navigate(AppRoute.AiMockTest) {
                    launchSingleTop = true
                }
                onLaunchDestinationHandled()
            }
        }
    }

    val isTopLevelRoute = bottomTabs.any { tab -> currentDest?.hasRoute(tab.route::class) == true }

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (isTopLevelRoute && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 10.sp
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Home
                    ) {
                        composable<AppRoute.Home> {
                            val vm: DashboardViewModel = viewModel(key = "dash_$uidKey", factory = factory)
                            HomeDashboardScreen(
                                viewModel = vm,
                                onNavigate = { route ->
                                    if (bottomTabs.any { it.route == route }) navigateTopLevel(route)
                                    else navController.navigate(route)
                                }
                            )
                        }
                        composable<AppRoute.Focus> {
                            val vm: FocusViewModel = viewModel(key = "focus_$uidKey", factory = factory)
                            FocusTimerScreen(viewModel = vm)
                        }
                        composable<AppRoute.Music> {
                            val vm: StudyMusicViewModel = viewModel(key = "music_$uidKey", factory = factory)
                            StudyMusicScreen(viewModel = vm)
                        }
                        composable<AppRoute.AiTeacher> {
                            val vm: AiTeacherViewModel = viewModel(key = "teacher_$uidKey", factory = factory)
                            AiTeacherScreen(viewModel = vm)
                        }
                        composable<AppRoute.Analytics> {
                            val vm: AnalyticsViewModel = viewModel(key = "analytics_$uidKey", factory = factory)
                            AnalyticsScreen(viewModel = vm)
                        }
                        composable<AppRoute.Profile> {
                            val vm: ProfileSettingsViewModel = viewModel(key = "profile_$uidKey", factory = factory)
                            ProfileScreen(
                                viewModel = vm,
                                sessionState = sessionState,
                                onSignOut = onSignOut,
                                onNavigate = { navController.navigate(it) }
                            )
                        }
                        composable<AppRoute.AiSettings> {
                            val vm: AiSettingsViewModel = viewModel(key = "ai_settings_$uidKey", factory = factory)
                            GeminiApiSetupScreen(
                                viewModel = vm,
                                isFirstLaunchFlow = false,
                                onContinueOrSkip = { navController.popBackStack() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.FirebaseAccount> {
                            FirebaseAccountScreen(
                                sessionState = sessionState,
                                onRefreshStatus = onRefreshSession,
                                onSignOut = onSignOut,
                                onSignInRequested = onSignInRequested,
                                onOpenAdminDashboard = { navController.navigate(AppRoute.AdminDashboard) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.AdminDashboard> {
                            AdminRouteScreen(
                                sessionState = sessionState,
                                onRefreshStatus = onRefreshSession,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.SmartProtection> {
                            val vm: BlockerViewModel = viewModel(key = "blocker_$uidKey", factory = factory)
                            SmartProtectionScreen(
                                viewModel = vm,
                                onOpenPermissionsGuide = { navController.navigate(AppRoute.PermissionsGuide) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.ScheduleManager> {
                            val vm: ScheduleViewModel = viewModel(key = "schedule_$uidKey", factory = factory)
                            ScheduleManagerScreen(
                                viewModel = vm,
                                onOpenAiGenerator = { navController.navigate(AppRoute.AiScheduleGenerator) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.AiScheduleGenerator> {
                            val vm: ScheduleViewModel = viewModel(key = "schedule_$uidKey", factory = factory)
                            AiScheduleGeneratorScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.SubjectManager> {
                            val vm: ProfileSettingsViewModel = viewModel(key = "profile_$uidKey", factory = factory)
                            SubjectManagerScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.StudyPlanner> {
                            val vm: PlannerViewModel = viewModel(key = "planner_$uidKey", factory = factory)
                            StudyPlannerScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.ExamCountdown> {
                            val vm: ExamViewModel = viewModel(key = "exam_$uidKey", factory = factory)
                            ExamCountdownScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.Settings> {
                            val vm: ProfileSettingsViewModel = viewModel(key = "profile_$uidKey", factory = factory)
                            SettingsScreen(
                                viewModel = vm,
                                onOpenPermissions = { navController.navigate(AppRoute.PermissionsGuide) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.Privacy> {
                            val vm: ProfileSettingsViewModel = viewModel(key = "profile_$uidKey", factory = factory)
                            PrivacyScreen(
                                viewModel = vm,
                                onDataDeleted = {
                                    navController.popBackStack(AppRoute.Home, inclusive = false)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.PermissionsGuide> {
                            PermissionsGuideScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.StudyAlarms> {
                            val vm: AlarmViewModel = viewModel(key = "alarm_$uidKey", factory = factory)
                            StudyAlarmsScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.StudyTube> {
                            StudyTubeScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<AppRoute.AiMockTest> {
                            val vm: MockTestViewModel = viewModel(key = "mock_test_$uidKey", factory = factory)
                            AiMockTestScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
