package com.local.replens.ui.screens.workout

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.Workout
import com.local.replens.data.model.WorkoutSet
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.domain.BodyMetricsCalculator
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.LoadingScreen
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.StartExerciseSeed
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class GroupedExerciseSets(
    val exercise: Exercise,
    val sets: MutableList<WorkoutSet>,
)

@Composable
fun WorkoutDetailScreen(
    workoutId: String,
    activeWorkout: ActiveWorkout?,
    onBack: () -> Unit,
    onRepeatWorkout: (name: String, templateId: String?, seeds: List<StartExerciseSeed>) -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var workout by remember { mutableStateOf<Workout?>(null) }
    var sets by remember { mutableStateOf<List<WorkoutSet>>(emptyList()) }
    var latestBodyWeightKg by remember { mutableStateOf<Double?>(null) }
    var loading by remember(workoutId) { mutableStateOf(true) }
    var deleting by remember { mutableStateOf(false) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }
    var confirmReplaceOpen by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(workoutId) {
        try {
            coroutineScope {
                val wDef = async { RepLensRepository.getWorkoutWithSets(workoutId) }
                val bwDef = async {
                    runCatching {
                        BodyMetricsCalculator.extractLatestBodySnapshot(
                            RepLensRepository.getBodyMetrics(30),
                        ).weightKg
                    }.getOrNull()
                }
                val (w, s) = wDef.await()
                workout = w
                sets = s
                latestBodyWeightKg = bwDef.await()
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        } finally {
            loading = false
        }
    }

    if (loading) {
        LoadingScreen("Wczytywanie sesji…")
        return
    }

    val currentWorkout = workout
    if (currentWorkout == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RepLensColors.Bg),
        ) {
            ScreenHeader(title = "Trening", onBack = onBack)
            EmptyStateView(
                icon = Icons.Default.FitnessCenter,
                title = "Nie znaleziono treningu",
                description = "Sesja mogła zostać usunięta.",
            )
        }
        return
    }

    val (groups, workingSetsCount, kgTonnage) = remember(sets, latestBodyWeightKg) {
        val ordered = ArrayList<GroupedExerciseSets>()
        var working = 0
        var tonnage = 0.0

        for (row in sets) {
            val ex = row.exercise ?: continue
            val last = ordered.lastOrNull()
            if (last != null && last.exercise.id == ex.id) {
                last.sets.add(row)
            } else {
                ordered.add(GroupedExerciseSets(ex, mutableListOf(row)))
            }

            if (!row.isWarmup && row.isCompleted) {
                working += 1
                tonnage += AnalyticsEngine.calculateSetTonnageKg(
                    loadUnit = ex.loadUnit,
                    loadValue = row.loadValue,
                    reps = row.reps,
                    latestBodyWeightKg = latestBodyWeightKg,
                )
            }
        }
        Triple(ordered, working, tonnage.roundToInt())
    }

    fun launchRepeat() {
        val seeds = groups.map { g ->
            val workingCount = g.sets.count { !it.isWarmup }
            StartExerciseSeed(
                exercise = g.exercise,
                sets = (if (workingCount > 0) workingCount else g.sets.size).coerceAtLeast(1),
            )
        }
        onRepeatWorkout(currentWorkout.name, currentWorkout.templateId, seeds)
    }

    val durationMs = if (!currentWorkout.finishedAt.isNullOrBlank()) {
        Formatters.parseIsoMillis(currentWorkout.finishedAt) - Formatters.parseIsoMillis(currentWorkout.startedAt)
    } else {
        0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeNavigationBarsPadding(),
    ) {
        ScreenHeader(
            title = currentWorkout.name,
            subtitle = "${Formatters.formatDateLongIso(currentWorkout.startedAt)} · ${Formatters.formatTimeIso(currentWorkout.startedAt)}",
            onBack = onBack,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            errorMessage?.let { ErrorBanner(it) }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RepLensCard(padding = 13.dp, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = RepLensColors.Accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Czas", fontSize = 11.sp, color = RepLensColors.TextMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (!currentWorkout.finishedAt.isNullOrBlank()) {
                            Formatters.formatDuration(durationMs)
                        } else {
                            "W trakcie"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                }

                RepLensCard(padding = 13.dp, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = RepLensColors.Accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Serie rob.", fontSize = 11.sp, color = RepLensColors.TextMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Formatters.pluralizeSets(workingSetsCount),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                }

                RepLensCard(padding = 13.dp, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = RepLensColors.Accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Tonaż (kg)", fontSize = 11.sp, color = RepLensColors.TextMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (kgTonnage > 0) "${Formatters.formatNumber(kgTonnage.toDouble(), 0)} kg" else "–",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                }
            }

            if (!currentWorkout.notes.isNullOrBlank()) {
                RepLensCard(containerColor = RepLensColors.SurfaceDeep) {
                    Text(
                        text = "NOTATKA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.TextDim,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = currentWorkout.notes,
                        fontSize = 14.sp,
                        color = RepLensColors.TextSecondary,
                    )
                }
            }

            for (group in groups) {
                var workingIdx = 0
                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = group.exercise.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        RepLensBadge(
                            label = Formatters.unitShort(group.exercise.loadUnit),
                            tone = if (group.exercise.loadUnit == LoadUnit.PLATES) BadgeTone.WARNING else BadgeTone.ACCENT,
                        )
                    }
                    if (!group.exercise.equipmentNote.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = group.exercise.equipmentNote,
                            fontSize = 12.sp,
                            color = RepLensColors.TextMuted,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (s in group.sets) {
                            if (!s.isWarmup) workingIdx += 1
                            val est1Rm = if (
                                !s.isWarmup &&
                                group.exercise.loadUnit == LoadUnit.KG &&
                                (s.loadValue ?: 0.0) > 0.0 &&
                                (s.reps ?: 0) > 1
                            ) {
                                AnalyticsEngine.calculateEpley1Rm(s.loadValue ?: 0.0, s.reps ?: 0)
                            } else {
                                null
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (s.isWarmup) RepLensColors.Warmup.copy(alpha = 0.16f)
                                                else RepLensColors.Surface2,
                                            ),
                                    ) {
                                        Text(
                                            text = if (s.isWarmup) "W" else workingIdx.toString(),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (s.isWarmup) RepLensColors.Warmup else RepLensColors.Text,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "${Formatters.formatLoad(group.exercise.loadUnit, s.loadValue)} × ${s.reps ?: 0}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (s.rir != null) {
                                        Text(
                                            text = "RIR ${s.rir}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RepLensColors.TextMuted,
                                        )
                                    }
                                    if (est1Rm != null) {
                                        Text(
                                            text = "~1RM ${Formatters.formatNumber(est1Rm, 1)} kg",
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextDim,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RepLensButton(
                    title = "Powtórz ten trening",
                    size = ButtonSize.LG,
                    icon = Icons.Default.PlayArrow,
                    enabled = groups.isNotEmpty(),
                    onClick = {
                        if (activeWorkout != null) {
                            confirmReplaceOpen = true
                        } else {
                            launchRepeat()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                RepLensButton(
                    title = "Usuń trening z historii",
                    variant = ButtonVariant.DANGER,
                    icon = Icons.Default.Delete,
                    loading = deleting,
                    onClick = { confirmDeleteOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmReplaceOpen && activeWorkout != null) {
        AlertDialog(
            onDismissRequest = { confirmReplaceOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Trwa inny trening", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("Zastąpić bieżącą sesję „${activeWorkout.name}”?", color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReplaceOpen = false
                        launchRepeat()
                    },
                ) {
                    Text("Zastąp i rozpocznij", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceOpen = false }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    if (confirmDeleteOpen) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć ten trening z historii?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("Operacji nie można cofnąć.", color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteOpen = false
                        deleting = true
                        scope.launch {
                            try {
                                RepLensRepository.deleteWorkout(currentWorkout.id)
                                haptics?.success()
                                onBack()
                            } catch (e: Exception) {
                                haptics?.warning()
                                errorMessage = SupabaseModule.describeError(e)
                            } finally {
                                deleting = false
                            }
                        }
                    },
                ) {
                    Text("Usuń trening", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOpen = false }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }
}
