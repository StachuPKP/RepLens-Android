package com.local.replens.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.AiWeeklyReportRow
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.Meal
import com.local.replens.data.model.UserProfile
import com.local.replens.data.model.Workout
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.domain.BodyMetricsCalculator
import com.local.replens.domain.StatsPeriod
import com.local.replens.ui.components.BarSeriesChart
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.ExerciseProgressChart
import com.local.replens.ui.components.MuscleHeatmapCanvas
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.components.SectionTitle
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    userId: String?,
    activeWorkout: ActiveWorkout?,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var period by remember { mutableStateOf(StatsPeriod.WEEK_7D) }
    var selectedMuscleId by remember { mutableStateOf<String?>(null) }
    var selectedExerciseId by remember { mutableStateOf<String?>(null) }
    var exercisePickerOpen by remember { mutableStateOf(false) }

    var workouts by remember { mutableStateOf<List<Workout>>(emptyList()) }
    var meals by remember { mutableStateOf<List<Meal>>(emptyList()) }
    var bodyMetrics by remember { mutableStateOf<List<BodyMetric>>(emptyList()) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var savedReports by remember { mutableStateOf<List<AiWeeklyReportRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadAnalyticsData() {
        val uid = userId ?: return
        errorMessage = null
        val yearAgoIso = Instant.ofEpochMilli(AnalyticsEngine.getPeriodStartEpochMillis(400)).toString()
        try {
            coroutineScope {
                val wDef = async { RepLensRepository.getFullWorkoutsForStats(350) }
                val mDef = async { RepLensRepository.getMealsSince(yearAgoIso, 2500) }
                val bDef = async { RepLensRepository.getBodyMetrics(400) }
                val pDef = async { RepLensRepository.getUserProfile(uid) }
                val rDef = async { RepLensRepository.getWeeklyReports(30) }

                workouts = wDef.await()
                meals = mDef.await()
                bodyMetrics = bDef.await()
                profile = pDef.await()
                savedReports = rDef.await()
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId) {
        loadAnalyticsData()
    }

    val sinceTs = remember(period) { AnalyticsEngine.getPeriodStartEpochMillis(period.days) }
    val latestBodyWeightKg = remember(bodyMetrics) {
        BodyMetricsCalculator.extractLatestBodySnapshot(bodyMetrics).weightKg
    }

    val heatmapStats = remember(workouts, sinceTs, period, latestBodyWeightKg) {
        AnalyticsEngine.computeMuscleHeatmap(
            workouts = workouts,
            sinceTs = sinceTs,
            periodDays = period.days,
            latestBodyWeightKg = latestBodyWeightKg,
        )
    }

    val trainingKpis = remember(workouts, period, sinceTs, latestBodyWeightKg) {
        AnalyticsEngine.computeTrainingKpis(
            workouts = workouts,
            period = period,
            sinceTs = sinceTs,
            latestBodyWeightKg = latestBodyWeightKg,
        )
    }

    val performedExercises = remember(workouts) {
        AnalyticsEngine.listPerformedExercises(workouts)
    }

    val activeExercise = remember(performedExercises, selectedExerciseId) {
        if (performedExercises.isEmpty()) null
        else performedExercises.firstOrNull { it.exercise.id == selectedExerciseId }?.exercise
            ?: performedExercises.first().exercise
    }

    val exerciseProgression = remember(workouts, activeExercise, sinceTs, latestBodyWeightKg) {
        activeExercise?.let { ex ->
            AnalyticsEngine.computeExerciseProgression(
                workouts = workouts,
                exercise = ex,
                sinceTs = sinceTs,
                latestBodyWeightKg = latestBodyWeightKg,
            )
        }
    }

    val dietAnalytics = remember(meals, profile, bodyMetrics, period, sinceTs) {
        AnalyticsEngine.computeDietAnalytics(
            meals = meals,
            profile = profile,
            bodyMetrics = bodyMetrics,
            period = period,
            sinceTs = sinceTs,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg),
    ) {
        ScreenHeader(
            title = "Statystyki",
            subtitle = "Heatmapa mięśni, progres e1RM, dieta i Trener AI",
            large = true,
        )

        if (loading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = RepLensColors.Accent)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = if (activeWorkout != null) 110.dp else 32.dp,
                    ),
            ) {
                errorMessage?.let { ErrorBanner(it) }

                // 1. Global Period Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(RepLensColors.Surface)
                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                ) {
                    for (opt in StatsPeriod.entries) {
                        val active = period == opt
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) RepLensColors.Accent else Color.Transparent)
                                .clickable {
                                    haptics?.selection()
                                    period = opt
                                },
                        ) {
                            Text(
                                text = opt.shortLabel,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) Color.Black else RepLensColors.TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 2. Weekly AI Coach Card
                WeeklyCoachCard(
                    userId = userId,
                    workouts = workouts,
                    meals = meals,
                    bodyMetrics = bodyMetrics,
                    profile = profile,
                    savedReports = savedReports,
                    onReportsChanged = { scope.launch { loadAnalyticsData() } },
                )

                // 3. Interactive Anatomical Muscle Heatmap (Front + Back)
                MuscleHeatmapCanvas(
                    statsByMuscle = heatmapStats,
                    selectedMuscleId = selectedMuscleId,
                    onSelectMuscle = { selectedMuscleId = it },
                )

                // 4. Training KPIs & Volume Bar Chart
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(title = "Trening i objętość — ${period.label}")

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RepLensCard(padding = 14.dp, modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Treningi", fontSize = 12.sp, color = RepLensColors.TextMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = trainingKpis.workoutsCount.toString(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                        }

                        RepLensCard(padding = 14.dp, modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Tonaż (kg)", fontSize = 12.sp, color = RepLensColors.TextMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (trainingKpis.tonnageKg >= 10_000) {
                                    "${Formatters.formatNumber(trainingKpis.tonnageKg / 1000.0, 1)} t"
                                } else {
                                    "${Formatters.formatNumber(trainingKpis.tonnageKg.toDouble(), 0)} kg"
                                },
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RepLensCard(padding = 14.dp, modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Serie robocze", fontSize = 12.sp, color = RepLensColors.TextMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = trainingKpis.workingSetsCount.toString(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                        }

                        RepLensCard(padding = 14.dp, modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Śr. czas sesji", fontSize = 12.sp, color = RepLensColors.TextMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (trainingKpis.avgDurationMin > 0) "${trainingKpis.avgDurationMin} min" else "–",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                        }
                    }

                    RepLensCard {
                        Text("Rozkład serii roboczych w czasie", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                        Spacer(Modifier.height(10.dp))
                        BarSeriesChart(
                            bars = trainingKpis.volumeBars,
                            emptyText = "Brak zakończonych serii roboczych w wybranym okresie.",
                        )
                    }
                }

                // 5. Strength Progression (e1RM / Plates)
                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Progresja siły", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                        exerciseProgression?.allTimePrValue?.let { prVal ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "All-Time PR: ${Formatters.formatNumber(prVal, 1)} ${exerciseProgression.unitLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Accent,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (performedExercises.isEmpty() || activeExercise == null || exerciseProgression == null) {
                        EmptyStateView(
                            icon = Icons.Default.FitnessCenter,
                            title = "Brak historii ćwiczeń",
                            description = "Zakończ pierwszy trening z zaliczonymi seriami, aby śledzić wykres e1RM (Epley) oraz progres sztabek.",
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                                .clickable {
                                    haptics?.selection()
                                    exercisePickerOpen = true
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = activeExercise.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepLensColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val prDetailPart = exerciseProgression.allTimePrDetail?.let { " · Najlepsza: $it" }.orEmpty()
                                Text(
                                    text = "${exerciseProgression.metricTitle}$prDetailPart",
                                    fontSize = 11.sp,
                                    color = RepLensColors.TextDim,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RepLensBadge(
                                    label = Formatters.unitShort(activeExercise.loadUnit),
                                    tone = if (activeExercise.loadUnit == LoadUnit.PLATES) BadgeTone.WARNING else BadgeTone.ACCENT,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = RepLensColors.TextMuted)
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        ExerciseProgressChart(
                            points = exerciseProgression.points,
                            unitLabel = exerciseProgression.unitLabel,
                        )
                    }
                }

                // 6. Diet Analytics & Weight Correlation
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(title = "Dieta i korelacja z wagą — ${period.label}")

                    RepLensCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(11.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Restaurant, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Śr. kcal/d", fontSize = 11.sp, color = RepLensColors.TextMuted)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (dietAnalytics.avgDailyKcal > 0) "${dietAnalytics.avgDailyKcal}" else "–",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                                Text("Cel: ${dietAnalytics.targets.kcal.roundToInt()}", fontSize = 11.sp, color = RepLensColors.TextDim)
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(11.dp),
                            ) {
                                Text("Śr. białko", fontSize = 11.sp, color = RepLensColors.TextMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (dietAnalytics.avgDailyProtein > 0) "${dietAnalytics.avgDailyProtein} g" else "–",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Accent,
                                )
                                Text("Cel: ${dietAnalytics.targets.protein.roundToInt()} g", fontSize = 11.sp, color = RepLensColors.TextDim)
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(11.dp),
                            ) {
                                Text("Dni z wpisem", fontSize = 11.sp, color = RepLensColors.TextMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${dietAnalytics.loggedDaysPct}%",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                                Text("${dietAnalytics.loggedDaysCount} / ${period.days} dni", fontSize = 11.sp, color = RepLensColors.TextDim)
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        BarSeriesChart(
                            bars = dietAnalytics.calorieBars,
                            targetValue = dietAnalytics.targets.kcal,
                            targetLabel = "Cel ${dietAnalytics.targets.kcal.roundToInt()} kcal",
                            emptyText = "Brak zalogowanych posiłków w wybranym okresie.",
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(15.dp))
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.MonitorWeight, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(9.dp))
                                Column {
                                    Text(
                                        text = "Zmiana 7-dniowej średniej wagi",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                    )
                                    Text(
                                        text = "Korelacja spożytych kalorii z trendem masy ciała",
                                        fontSize = 11.sp,
                                        color = RepLensColors.TextDim,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            val delta = dietAnalytics.weightDeltaKg
                            Text(
                                text = if (delta != null) {
                                    val sign = if (delta > 0) "+" else ""
                                    "$sign${Formatters.formatNumber(delta, 2)} kg"
                                } else {
                                    "min. 2 pomiary"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                        }
                    }
                }
            }
        }
    }

    if (exercisePickerOpen) {
        Dialog(
            onDismissRequest = { exercisePickerOpen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RepLensColors.Bg)
                    .safeStatusBarsPadding()
                    .safeNavigationBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Wybierz ćwiczenie", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                        Text(
                            text = "Lista ćwiczeń z Twojej historii (${performedExercises.size})",
                            fontSize = 12.sp,
                            color = RepLensColors.TextDim,
                        )
                    }
                    RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = { exercisePickerOpen = false })
                }
                HorizontalDivider(color = RepLensColors.LineSubtle)

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    for (opt in performedExercises) {
                        val isSelected = activeExercise?.id == opt.exercise.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) RepLensColors.Accent.copy(alpha = 0.11f) else RepLensColors.Surface,
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) RepLensColors.Accent else RepLensColors.Line,
                                    RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    haptics?.selection()
                                    selectedExerciseId = opt.exercise.id
                                    exercisePickerOpen = false
                                }
                                .padding(15.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(opt.exercise.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                val notePart = opt.exercise.equipmentNote?.let { " · $it" }.orEmpty()
                                Text(
                                    text = "Łącznie: ${Formatters.pluralizeSets(opt.totalWorkingSets)} roboczych$notePart",
                                    fontSize = 12.sp,
                                    color = RepLensColors.TextMuted,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            RepLensBadge(
                                label = Formatters.unitShort(opt.exercise.loadUnit),
                                tone = if (opt.exercise.loadUnit == LoadUnit.PLATES) BadgeTone.WARNING else BadgeTone.ACCENT,
                            )
                        }
                    }
                }
            }
        }
    }
}
