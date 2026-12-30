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
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.Workout
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.MonthlyCalendar
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import java.time.LocalDate

@Composable
fun WorkoutHistoryScreen(
    onBack: () -> Unit,
    onOpenWorkoutDetail: (String) -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = remember { LocalDate.now() }

    var year by remember { mutableIntStateOf(today.year) }
    var month by remember { mutableIntStateOf(today.monthValue - 1) }
    var selectedDay by remember { mutableStateOf<String?>(null) }
    var workouts by remember { mutableStateOf<List<Workout>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        runCatching { RepLensRepository.getRecentWorkoutsSummary(250) }
            .onSuccess { workouts = it }
        loading = false
    }

    val workoutCountsByDay = remember(workouts) {
        val counts = HashMap<String, Int>()
        for (w in workouts) {
            val k = Formatters.dayKeyFromIso(w.startedAt)
            counts[k] = (counts[k] ?: 0) + 1
        }
        counts
    }

    val visibleWorkouts = remember(workouts, selectedDay, year, month) {
        if (selectedDay != null) {
            workouts.filter { Formatters.dayKeyFromIso(it.startedAt) == selectedDay }
        } else {
            workouts.filter { w ->
                val zdt = Formatters.parseIsoToZoned(w.startedAt) ?: return@filter false
                zdt.year == year && zdt.monthValue - 1 == month
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeNavigationBarsPadding(),
    ) {
        ScreenHeader(
            title = "Historia i Kalendarz",
            subtitle = "Dotknij dnia, aby filtrować wykonane treningi",
            onBack = onBack,
        )

        if (loading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = RepLensColors.Accent)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                MonthlyCalendar(
                    year = year,
                    monthIndex0 = month,
                    workoutCountsByDay = workoutCountsByDay,
                    selectedDay = selectedDay,
                    onSelectDay = { selectedDay = it },
                    onChangeMonth = { y, m ->
                        year = y
                        month = m
                    },
                )

                Text(
                    text = if (selectedDay != null) {
                        "SESJE Z WYBRANEGO DNIA (${visibleWorkouts.size})"
                    } else {
                        "SESJE — ${Formatters.MONTHS[month].uppercase()} $year (${visibleWorkouts.size})"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = RepLensColors.TextDim,
                )

                if (visibleWorkouts.isEmpty()) {
                    RepLensCard {
                        EmptyStateView(
                            icon = Icons.Default.CalendarMonth,
                            title = if (selectedDay != null) "Brak treningu w tym dniu" else "Brak treningów w tym miesiącu",
                            description = "Każda zakończona sesja automatycznie zaznaczy dzień w kalendarzu.",
                        )
                    }
                } else {
                    for (w in visibleWorkouts) {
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
                                .clip(RoundedCornerShape(20.dp))
                                .background(RepLensColors.Surface)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(20.dp))
                                .clickable {
                                    haptics?.selection()
                                    onOpenWorkoutDetail(w.id)
                                }
                                .padding(16.dp),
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
                                    fontSize = 17.sp,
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
