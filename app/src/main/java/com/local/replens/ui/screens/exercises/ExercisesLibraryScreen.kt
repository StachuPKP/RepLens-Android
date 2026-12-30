package com.local.replens.ui.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.local.replens.core.Muscles
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensChip
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExercisesLibraryScreen(
    onBack: () -> Unit,
    onCreateExercise: () -> Unit,
    onEditExercise: (String) -> Unit,
) {
    val haptics = LocalHaptics.current
    var exercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var groupFilter by remember { mutableStateOf("all") }
    var unitFilter by remember { mutableStateOf<LoadUnit?>(null) }

    LaunchedEffect(Unit) {
        runCatching { RepLensRepository.getExercises() }
            .onSuccess { exercises = it }
        loading = false
    }

    val filtered = remember(exercises, query, groupFilter, unitFilter) {
        val q = query.trim().lowercase()
        val group = Muscles.MUSCLE_GROUPS.firstOrNull { it.id == groupFilter }
        exercises.filter { ex ->
            if (groupFilter == "custom" && !ex.isCustom) return@filter false
            if (group != null && ex.primaryMuscles.none { it in group.muscles }) return@filter false
            if (unitFilter != null && ex.loadUnit != unitFilter) return@filter false
            if (q.isEmpty()) return@filter true
            ex.name.lowercase().contains(q) ||
                (ex.equipmentNote?.lowercase()?.contains(q) == true) ||
                ex.primaryMuscles.any { Muscles.muscleLabel(it).lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeNavigationBarsPadding(),
    ) {
        ScreenHeader(
            title = "Słownik ćwiczeń",
            subtitle = "${Formatters.pluralizeExercises(filtered.size)} w bazie",
            onBack = onBack,
            right = {
                RepLensButton(
                    title = "Dodaj",
                    size = ButtonSize.SM,
                    icon = Icons.Default.Add,
                    onClick = onCreateExercise,
                )
            },
        )

        // Search
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RepLensColors.Surface)
                .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = RepLensColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            RepLensBareInput(
                value = query,
                onValueChange = { query = it },
                placeholder = "Szukaj po nazwie, mięśniu lub maszynie…",
                modifier = Modifier.weight(1f),
            )
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Wyczyść",
                    tint = RepLensColors.TextMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" },
                )
            }
        }

        // Muscle filters
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 3.dp),
        ) {
            RepLensChip("Wszystkie", selected = groupFilter == "all", onClick = { groupFilter = "all" })
            RepLensChip("Własne", selected = groupFilter == "custom", onClick = { groupFilter = "custom" })
            for (g in Muscles.MUSCLE_GROUPS) {
                RepLensChip(g.label, selected = groupFilter == g.id, onClick = { groupFilter = g.id })
            }
        }

        // Unit filters
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            val units: List<Pair<LoadUnit?, String>> = listOf(
                null to "Każda jednostka",
                LoadUnit.KG to "Wolne ciężary (kg)",
                LoadUnit.PLATES to "Sztabki (szt.)",
                LoadUnit.BW_PLUS to "Masa ciała (BW + kg)",
            )
            for ((u, label) in units) {
                RepLensChip(
                    label = label,
                    selected = unitFilter == u,
                    neutralSelected = true,
                    onClick = { unitFilter = u },
                )
            }
        }

        if (loading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = RepLensColors.Accent)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.FitnessCenter,
                            title = "Nie znaleziono ćwiczeń",
                            description = if (exercises.isEmpty()) {
                                "Baza ćwiczeń jest pusta. Uruchom migrację 001_initial_schema.sql lub dodaj własne ćwiczenie."
                            } else {
                                "Zmień kryteria wyszukiwania albo dodaj własne ćwiczenie."
                            },
                            action = {
                                RepLensButton(
                                    title = "Dodaj własne ćwiczenie",
                                    icon = Icons.Default.Add,
                                    onClick = onCreateExercise,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(RepLensColors.Surface)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                                .clickable(enabled = item.isCustom) {
                                    haptics?.selection()
                                    onEditExercise(item.id)
                                }
                                .padding(15.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                    )
                                    if (item.isCustom) {
                                        Spacer(Modifier.width(7.dp))
                                        RepLensBadge("Własne", tone = BadgeTone.ACCENT)
                                    }
                                }
                                if (!item.equipmentNote.isNullOrBlank()) {
                                    Text(
                                        text = item.equipmentNote,
                                        fontSize = 12.sp,
                                        color = RepLensColors.TextMuted,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    RepLensBadge(
                                        label = Formatters.unitShort(item.loadUnit),
                                        tone = if (item.loadUnit == LoadUnit.PLATES) BadgeTone.WARNING else BadgeTone.NEUTRAL,
                                    )
                                    for (m in item.primaryMuscles) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(RepLensColors.SurfaceDeep)
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = Muscles.muscleLabel(m),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = RepLensColors.TextSecondary,
                                            )
                                        }
                                    }
                                    for (m in item.secondaryMuscles) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(RepLensColors.Bg)
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = Muscles.muscleLabel(m),
                                                fontSize = 11.sp,
                                                color = RepLensColors.TextDim,
                                            )
                                        }
                                    }
                                }
                            }

                            if (item.isCustom) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Edytuj",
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
