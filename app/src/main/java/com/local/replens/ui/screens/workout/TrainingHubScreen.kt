package com.local.replens.ui.screens.workout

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.Workout
import com.local.replens.data.model.WorkoutTemplate
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.MonthlyCalendar
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.components.SectionTitle
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.StartExerciseSeed
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TrainingHubScreen(
    userId: String?,
    userEmail: String?,
    activeWorkout: ActiveWorkout?,
    onStartWorkout: (name: String, templateId: String?, seeds: List<StartExerciseSeed>) -> Unit,
    onOpenActiveWorkout: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenWorkoutDetail: (String) -> Unit,
    onOpenTemplateEditor: (String?) -> Unit,
    onSignOut: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    var calYear by remember { mutableIntStateOf(today.year) }
    var calMonth by remember { mutableIntStateOf(today.monthValue - 1) }
    var selectedDay by remember { mutableStateOf<String?>(null) }

    var templates by remember { mutableStateOf<List<WorkoutTemplate>>(emptyList()) }
    var workouts by remember { mutableStateOf<List<Workout>>(emptyList()) }
    var weeklyGoal by remember { mutableIntStateOf(3) }
    var loading by remember { mutableStateOf(true) }
    var seedingTemplates by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var signOutConfirmOpen by remember { mutableStateOf(false) }
    var pendingSessionReplace by remember { mutableStateOf<(() -> Unit)?>(null) }

    suspend fun loadHub() {
        val uid = userId ?: return
        errorMessage = null
        try {
            coroutineScope {
                val tplDef = async { RepLensRepository.getTemplates() }
                val wDef = async { RepLensRepository.getRecentWorkoutsSummary(180) }
                val profDef = async { RepLensRepository.getUserProfile(uid) }
                templates = tplDef.await()
                workouts = wDef.await()
                profDef.await()?.weeklyWorkoutGoal?.takeIf { it > 0 }?.let { weeklyGoal = it }
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId) {
        loadHub()
    }

    val (thisWeekCount, workoutCountsByDay, filteredHistory) = remember(workouts, selectedDay) {
        val weekStartTs = Formatters.startOfWeekEpochMillis()
        var weekCount = 0
        val counts = HashMap<String, Int>()
        for (w in workouts) {
            val ts = Formatters.parseIsoMillis(w.startedAt)
            if (ts >= weekStartTs) weekCount += 1
            val k = Formatters.dayKeyFromIso(w.startedAt)
            counts[k] = (counts[k] ?: 0) + 1
        }
        val list = if (selectedDay != null) {
            workouts.filter { Formatters.dayKeyFromIso(it.startedAt) == selectedDay }
        } else {
            workouts.take(5)
        }
        Triple(weekCount, counts, list)
    }

    fun launchSession(action: () -> Unit) {
        if (activeWorkout != null) {
            pendingSessionReplace = action
        } else {
            action()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg),
    ) {
        ScreenHeader(
            title = "Trening",
            subtitle = userEmail ?: "RepLens Android",
            large = true,
            right = {
                RepLensIconButton(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = "Słownik ćwiczeń",
                    onClick = onOpenExercises,
                )
                RepLensIconButton(
                    icon = Icons.Default.CalendarMonth,
                    contentDescription = "Historia i kalendarz",
                    onClick = onOpenHistory,
                )
                RepLensIconButton(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Wyloguj się",
                    tint = RepLensColors.TextMuted,
                    onClick = { signOutConfirmOpen = true },
                )
            },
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

                // Weekly goal & Quick start card
                RepLensCard(padding = 18.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(RepLensColors.Accent.copy(alpha = 0.16f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = RepLensColors.Accent,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "TEN TYDZIEŃ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepLensColors.TextMuted,
                                )
                                Text(
                                    text = "$thisWeekCount / $weeklyGoal treningi",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                            }
                        }

                        RepLensBadge(
                            label = "Razem: ${Formatters.pluralizeWorkouts(workouts.size)}",
                            tone = BadgeTone.ACCENT,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    RepLensButton(
                        title = "Rozpocznij pusty trening",
                        size = ButtonSize.LG,
                        icon = Icons.Default.Add,
                        onClick = {
                            haptics?.impactLight()
                            launchSession {
                                onStartWorkout("Trening siłowy", null, emptyList())
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        RepLensButton(
                            title = "Słownik ćwiczeń",
                            variant = ButtonVariant.SECONDARY,
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            onClick = onOpenExercises,
                            modifier = Modifier.weight(1f),
                        )
                        RepLensButton(
                            title = "Pełna historia",
                            variant = ButtonVariant.SECONDARY,
                            icon = Icons.Default.CalendarMonth,
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Workout templates
                Column {
                    SectionTitle(
                        title = "Szablony treningowe",
                        action = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                    .clickable {
                                        haptics?.selection()
                                        onOpenTemplateEditor(null)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = RepLensColors.Accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Nowy plan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Accent,
                                )
                            }
                        },
                    )

                    if (templates.isEmpty()) {
                        RepLensCard {
                            EmptyStateView(
                                icon = Icons.Default.FitnessCenter,
                                title = "Brak zapisanych planów",
                                description = "Stwórz własny plan (np. Upper A, Lower A, FBW) albo wygeneruj gotowy zestaw startowy jednym dotknięciem.",
                                action = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        RepLensButton(
                                            title = "Utwórz własny plan",
                                            icon = Icons.Default.Add,
                                            onClick = { onOpenTemplateEditor(null) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        RepLensButton(
                                            title = "Wgraj gotowe: Upper A + Lower A + FBW",
                                            variant = ButtonVariant.SECONDARY,
                                            icon = Icons.Default.AutoAwesome,
                                            loading = seedingTemplates,
                                            onClick = {
                                                val uid = userId ?: return@RepLensButton
                                                seedingTemplates = true
                                                scope.launch {
                                                    try {
                                                        val ok = RepLensRepository.seedStarterPlans(uid)
                                                        if (!ok) {
                                                            haptics?.warning()
                                                            errorMessage = "Brak ćwiczeń w bazie — uruchom migrację SQL."
                                                        } else {
                                                            haptics?.success()
                                                            loadHub()
                                                        }
                                                    } catch (e: Exception) {
                                                        haptics?.warning()
                                                        errorMessage = SupabaseModule.describeError(e)
                                                    } finally {
                                                        seedingTemplates = false
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                },
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (tpl in templates) {
                                val sorted = tpl.templateExercises.sortedBy { it.position }
                                RepLensCard {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = tpl.name,
                                                fontSize = 19.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = RepLensColors.Text,
                                            )
                                            val notesPart = if (!tpl.notes.isNullOrBlank()) " · ${tpl.notes}" else ""
                                            Text(
                                                text = "${Formatters.pluralizeExercises(sorted.size)}$notesPart",
                                                fontSize = 12.sp,
                                                color = RepLensColors.TextMuted,
                                            )
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Surface2)
                                                .clickable {
                                                    haptics?.selection()
                                                    onOpenTemplateEditor(tpl.id)
                                                },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edytuj ${tpl.name}",
                                                tint = RepLensColors.TextMuted,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        for (row in sorted.take(4)) {
                                            val ex = row.exercise ?: continue
                                            val range = Formatters.formatRepRange(row.targetRepsMin, row.targetRepsMax)
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = "• ${ex.name}",
                                                    fontSize = 12.sp,
                                                    color = RepLensColors.TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "${row.targetSets} × ${range.ifEmpty { "–" }}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RepLensColors.TextDim,
                                                )
                                            }
                                        }
                                        if (sorted.size > 4) {
                                            Text(
                                                text = "+ jeszcze ${sorted.size - 4}…",
                                                fontSize = 12.sp,
                                                color = RepLensColors.TextDim,
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    RepLensButton(
                                        title = "Start: ${tpl.name}",
                                        icon = Icons.Default.PlayArrow,
                                        onClick = {
                                            haptics?.impactLight()
                                            val seeds = sorted.mapNotNull { item ->
                                                val ex = item.exercise ?: return@mapNotNull null
                                                StartExerciseSeed(
                                                    exercise = ex,
                                                    sets = item.targetSets,
                                                    targetRepsMin = item.targetRepsMin,
                                                    targetRepsMax = item.targetRepsMax,
                                                    restSeconds = item.restSeconds,
                                                )
                                            }
                                            launchSession {
                                                onStartWorkout(tpl.name, tpl.id, seeds)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Monthly Calendar & Recent Sessions
                Column {
                    SectionTitle(
                        title = "Kalendarz i ostatnie sesje",
                        action = {
                            Text(
                                text = "Wszystkie →",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                                modifier = Modifier.clickable {
                                    haptics?.selection()
                                    onOpenHistory()
                                },
                            )
                        },
                    )

                    MonthlyCalendar(
                        year = calYear,
                        monthIndex0 = calMonth,
                        workoutCountsByDay = workoutCountsByDay,
                        selectedDay = selectedDay,
                        onSelectDay = { selectedDay = it },
                        onChangeMonth = { y, m ->
                            calYear = y
                            calMonth = m
                        },
                    )

                    Spacer(Modifier.height(12.dp))

                    if (filteredHistory.isEmpty()) {
                        RepLensCard {
                            Text(
                                text = if (selectedDay != null) {
                                    "Brak zapisanego treningu w wybranym dniu."
                                } else {
                                    "Nie masz jeszcze zakończonych treningów. Rozpocznij pierwszą sesję powyżej!"
                                },
                                fontSize = 13.sp,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (w in filteredHistory) {
                                val workingSets = w.workoutSets.count { !it.isWarmup }
                                val durationMs = if (!w.finishedAt.isNullOrBlank()) {
                                    Formatters.parseIsoMillis(w.finishedAt) - Formatters.parseIsoMillis(w.startedAt)
                                } else {
                                    0L
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(RepLensColors.Surface)
                                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                                        .clickable {
                                            haptics?.selection()
                                            onOpenWorkoutDetail(w.id)
                                        }
                                        .padding(15.dp),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = "${Formatters.formatDayHeadingIso(w.startedAt)} · ${Formatters.formatTimeIso(w.startedAt)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RepLensColors.Accent,
                                        )
                                        Text(
                                            text = w.name,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RepLensColors.Text,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = RepLensColors.TextMuted,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = Formatters.formatDuration(durationMs),
                                                    fontSize = 12.sp,
                                                    color = RepLensColors.TextMuted,
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.FitnessCenter,
                                                    contentDescription = null,
                                                    tint = RepLensColors.TextMuted,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = Formatters.pluralizeSets(workingSets),
                                                    fontSize = 12.sp,
                                                    color = RepLensColors.TextMuted,
                                                )
                                            }
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = RepLensColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (signOutConfirmOpen) {
        AlertDialog(
            onDismissRequest = { signOutConfirmOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Wylogować się?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text(userEmail.orEmpty(), color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        signOutConfirmOpen = false
                        onSignOut()
                    },
                ) {
                    Text("Wyloguj", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { signOutConfirmOpen = false }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    if (pendingSessionReplace != null && activeWorkout != null) {
        AlertDialog(
            onDismissRequest = { pendingSessionReplace = null },
            containerColor = RepLensColors.Surface,
            title = { Text("Trwa aktywny trening", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Masz już rozpoczętą sesję „${activeWorkout.name}”. Co chcesz zrobić?",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            pendingSessionReplace = null
                            onOpenActiveWorkout()
                        },
                    ) {
                        Text("Wróć do trwającego", color = RepLensColors.Accent, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            val run = pendingSessionReplace
                            pendingSessionReplace = null
                            run?.invoke()
                        },
                    ) {
                        Text("Zastąp nowym", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSessionReplace = null }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }
}
