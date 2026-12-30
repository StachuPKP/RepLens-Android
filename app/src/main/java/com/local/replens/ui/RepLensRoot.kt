package com.local.replens.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.local.replens.R
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import com.local.replens.ui.components.LocalActivityNavBarInsetPx
import com.local.replens.ui.components.LocalActivityStatusBarInsetPx
import com.local.replens.ui.components.ActiveBanner
import com.local.replens.ui.components.LoadingScreen
import com.local.replens.ui.screens.auth.AuthScreen
import com.local.replens.ui.screens.body.BodyMetricsScreen
import com.local.replens.ui.screens.diet.DietDashboardScreen
import com.local.replens.ui.screens.exercises.ExerciseEditorScreen
import com.local.replens.ui.screens.exercises.ExercisesLibraryScreen
import com.local.replens.ui.screens.stats.StatsScreen
import com.local.replens.ui.screens.templates.TemplateEditorScreen
import com.local.replens.ui.screens.workout.ActiveWorkoutScreen
import com.local.replens.ui.screens.workout.TrainingHubScreen
import com.local.replens.ui.screens.workout.WorkoutDetailScreen
import com.local.replens.ui.screens.workout.WorkoutHistoryScreen
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.ActiveWorkoutViewModel
import com.local.replens.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val TAB_TRAINING = "tab_training"
    const val TAB_DIET = "tab_diet"
    const val TAB_BODY = "tab_body"
    const val TAB_STATS = "tab_stats"

    const val WORKOUT_ACTIVE = "workout_active"
    const val WORKOUT_HISTORY = "workout_history"
    const val WORKOUT_DETAIL = "workout_detail/{workoutId}"
    const val EXERCISES_LIST = "exercises_list"
    const val EXERCISE_EDITOR = "exercise_editor?id={id}"
    const val TEMPLATE_EDITOR = "template_editor?id={id}"

    fun workoutDetail(id: String) = "workout_detail/$id"
    fun exerciseEditor(id: String? = null) = if (id.isNullOrBlank()) "exercise_editor" else "exercise_editor?id=$id"
    fun templateEditor(id: String? = null) = if (id.isNullOrBlank()) "template_editor" else "template_editor?id=$id"
}

private data class BottomTabItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val BOTTOM_TABS = listOf(
    BottomTabItem(Routes.TAB_TRAINING, R.string.tab_training, Icons.Default.FitnessCenter),
    BottomTabItem(Routes.TAB_DIET, R.string.tab_diet, Icons.Default.Restaurant),
    BottomTabItem(Routes.TAB_BODY, R.string.tab_body, Icons.Default.MonitorWeight),
    BottomTabItem(Routes.TAB_STATS, R.string.tab_stats, Icons.Default.BarChart),
)

private val TAB_ROUTES = BOTTOM_TABS.map { it.route }.toSet()

@Composable
fun RepLensRoot() {
    val authViewModel: AuthViewModel = viewModel()
    val workoutViewModel: ActiveWorkoutViewModel = viewModel()

    val authState by authViewModel.state.collectAsState()
    val workoutState by workoutViewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current

    LaunchedEffect(authState.userId) {
        workoutViewModel.bindCurrentUser(authState.userId)
    }

    // Hoisted above the auth/loading branches so the back stack (and every screen's saved
    // state) survives transient session refreshes when the app returns from background.
    val navController = rememberNavController()
    val density = LocalDensity.current
    val navBarInsetPx = maxOf(
        WindowInsets.navigationBars.getBottom(density),
        WindowInsets.systemBars.getBottom(density),
        WindowInsets.mandatorySystemGestures.getBottom(density),
        WindowInsets.tappableElement.getBottom(density),
    )
    val statusBarInsetPx = maxOf(
        WindowInsets.statusBars.getTop(density),
        WindowInsets.systemBars.getTop(density),
        WindowInsets.displayCutout.getTop(density),
    )

    if (!workoutState.hydrated || (authState.loading && !authState.isSignedIn)) {
        LoadingScreen(stringResource(R.string.loading_app))
        return
    }

    if (!authState.isSignedIn) {
        AuthScreen(authViewModel = authViewModel)
        return
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in TAB_ROUTES

    CompositionLocalProvider(
        LocalActivityNavBarInsetPx provides navBarInsetPx,
        LocalActivityStatusBarInsetPx provides statusBarInsetPx,
    ) {
    Scaffold(
        containerColor = RepLensColors.Bg,
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = Color(0xFF222227), thickness = 1.dp)
                    NavigationBar(
                        containerColor = RepLensColors.NavBg,
                        tonalElevation = 0.dp,
                    ) {
                        for (tab in BOTTOM_TABS) {
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        haptics?.selection()
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RepLensColors.Accent,
                                    selectedTextColor = RepLensColors.Accent,
                                    indicatorColor = RepLensColors.Accent.copy(alpha = 0.16f),
                                    unselectedIconColor = RepLensColors.TextDim,
                                    unselectedTextColor = RepLensColors.TextDim,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RepLensColors.Bg)
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp),
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.TAB_TRAINING,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(Routes.TAB_TRAINING) {
                    TrainingHubScreen(
                        userId = authState.userId,
                        userEmail = authState.userEmail,
                        activeWorkout = workoutState.workout,
                        onStartWorkout = { name, templateId, seeds ->
                            workoutViewModel.startWorkout(name, templateId, seeds)
                            navController.navigate(Routes.WORKOUT_ACTIVE) { launchSingleTop = true }
                        },
                        onOpenActiveWorkout = {
                            navController.navigate(Routes.WORKOUT_ACTIVE) { launchSingleTop = true }
                        },
                        onOpenExercises = { navController.navigate(Routes.EXERCISES_LIST) },
                        onOpenHistory = { navController.navigate(Routes.WORKOUT_HISTORY) },
                        onOpenWorkoutDetail = { id -> navController.navigate(Routes.workoutDetail(id)) },
                        onOpenTemplateEditor = { id -> navController.navigate(Routes.templateEditor(id)) },
                        onSignOut = { scope.launch { authViewModel.signOut() } },
                    )
                }

                composable(Routes.TAB_DIET) {
                    DietDashboardScreen(
                        userId = authState.userId,
                        activeWorkout = workoutState.workout,
                    )
                }

                composable(Routes.TAB_BODY) {
                    BodyMetricsScreen(
                        userId = authState.userId,
                        userEmail = authState.userEmail,
                        activeWorkout = workoutState.workout,
                    )
                }

                composable(Routes.TAB_STATS) {
                    StatsScreen(
                        userId = authState.userId,
                        activeWorkout = workoutState.workout,
                    )
                }

                composable(Routes.WORKOUT_ACTIVE) {
                    ActiveWorkoutScreen(
                        workoutViewModel = workoutViewModel,
                        onMinimize = {
                            if (!navController.popBackStack()) {
                                navController.navigate(Routes.TAB_TRAINING) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        },
                        onWorkoutFinished = { savedId ->
                            navController.popBackStack()
                            if (!savedId.isNullOrBlank()) {
                                navController.navigate(Routes.workoutDetail(savedId))
                            }
                        },
                    )
                }

                composable(Routes.WORKOUT_HISTORY) {
                    WorkoutHistoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpenWorkoutDetail = { id -> navController.navigate(Routes.workoutDetail(id)) },
                    )
                }

                composable(
                    route = Routes.WORKOUT_DETAIL,
                    arguments = listOf(navArgument("workoutId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("workoutId").orEmpty()
                    WorkoutDetailScreen(
                        workoutId = id,
                        activeWorkout = workoutState.workout,
                        onBack = { navController.popBackStack() },
                        onRepeatWorkout = { name, tplId, seeds ->
                            workoutViewModel.startWorkout(name, tplId, seeds)
                            navController.popBackStack()
                            navController.navigate(Routes.WORKOUT_ACTIVE) { launchSingleTop = true }
                        },
                    )
                }

                composable(Routes.EXERCISES_LIST) {
                    ExercisesLibraryScreen(
                        onBack = { navController.popBackStack() },
                        onCreateExercise = { navController.navigate(Routes.exerciseEditor(null)) },
                        onEditExercise = { id -> navController.navigate(Routes.exerciseEditor(id)) },
                    )
                }

                composable(
                    route = Routes.EXERCISE_EDITOR,
                    arguments = listOf(
                        navArgument("id") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    ExerciseEditorScreen(
                        userId = authState.userId,
                        exerciseId = entry.arguments?.getString("id"),
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.TEMPLATE_EDITOR,
                    arguments = listOf(
                        navArgument("id") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    TemplateEditorScreen(
                        userId = authState.userId,
                        templateId = entry.arguments?.getString("id"),
                        activeWorkout = workoutState.workout,
                        onBack = { navController.popBackStack() },
                        onStartWorkoutFromTemplate = { name, tplId, seeds ->
                            workoutViewModel.startWorkout(name, tplId, seeds)
                            navController.popBackStack()
                            navController.navigate(Routes.WORKOUT_ACTIVE) { launchSingleTop = true }
                        },
                    )
                }
            }

            if (showBottomBar && workoutState.workout != null) {
                ActiveBanner(
                    workout = workoutState.workout,
                    restTimer = workoutState.restTimer,
                    onOpenActiveWorkout = {
                        navController.navigate(Routes.WORKOUT_ACTIVE) { launchSingleTop = true }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
    }
}
