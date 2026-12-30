package com.local.replens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.core.Muscles
import com.local.replens.data.model.Exercise
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors

@Composable
fun ExercisePickerSheet(
    visible: Boolean,
    userId: String?,
    title: String = "Wybierz ćwiczenia",
    onClose: () -> Unit,
    onConfirm: (List<Exercise>) -> Unit,
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val haptics = LocalHaptics.current
        var exercises by remember { mutableStateOf<List<Exercise>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var query by remember { mutableStateOf("") }
        var groupFilter by remember { mutableStateOf("all") }
        var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }
        var creatingCustom by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            runCatching { RepLensRepository.getExercises() }
                .onSuccess { exercises = it }
            loading = false
        }

        val filtered = remember(exercises, query, groupFilter) {
            val q = query.trim().lowercase()
            val group = Muscles.MUSCLE_GROUPS.firstOrNull { it.id == groupFilter }
            exercises.filter { ex ->
                if (groupFilter == "custom" && !ex.isCustom) return@filter false
                if (group != null && ex.primaryMuscles.none { it in group.muscles }) return@filter false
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
                .safeStatusBarsPadding()
                .safeNavigationBarsPadding(),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (creatingCustom) "Nowe własne ćwiczenie" else title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                    if (!creatingCustom) {
                        Text(
                            text = "Dotknij ćwiczeń, aby dodać je w wybranej kolejności",
                            fontSize = 12.sp,
                            color = RepLensColors.TextDim,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!creatingCustom) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                .clickable {
                                    haptics?.selection()
                                    creatingCustom = true
                                }
                                .padding(horizontal = 13.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = RepLensColors.Accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Własne",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                        }
                    }
                    RepLensIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Zamknij",
                        onClick = {
                            if (creatingCustom) creatingCustom = false else onClose()
                        },
                    )
                }
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            if (creatingCustom) {
                ExerciseFormContent(
                    userId = userId,
                    onCancel = { creatingCustom = false },
                    onSaved = { created ->
                        exercises = listOf(created) + exercises
                        selectedIds = selectedIds + created.id
                        creatingCustom = false
                    },
                )
            } else {
                // Search bar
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
                        placeholder = "Szukaj ćwiczenia lub maszyny…",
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

                // Muscle chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    RepLensChip(
                        label = "Wszystkie",
                        selected = groupFilter == "all",
                        onClick = { groupFilter = "all" },
                    )
                    RepLensChip(
                        label = "Własne",
                        selected = groupFilter == "custom",
                        onClick = { groupFilter = "custom" },
                    )
                    for (g in Muscles.MUSCLE_GROUPS) {
                        RepLensChip(
                            label = g.label,
                            selected = groupFilter == g.id,
                            onClick = { groupFilter = g.id },
                        )
                    }
                }

                if (loading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                        CircularProgressIndicator(color = RepLensColors.Accent)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Default.FitnessCenter,
                                    title = "Brak pasujących ćwiczeń",
                                    description = "Zmień filtr lub dodaj własne ćwiczenie z notatką o maszynie.",
                                    action = {
                                        RepLensButton(
                                            title = "Dodaj własne ćwiczenie",
                                            variant = ButtonVariant.SECONDARY,
                                            icon = Icons.Default.Add,
                                            onClick = { creatingCustom = true },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                val orderIndex = selectedIds.indexOf(item.id)
                                val isSelected = orderIndex != -1

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) RepLensColors.Accent.copy(alpha = 0.11f)
                                            else RepLensColors.Surface,
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) RepLensColors.Accent else RepLensColors.Line,
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable {
                                            haptics?.selection()
                                            selectedIds = if (isSelected) {
                                                selectedIds - item.id
                                            } else {
                                                selectedIds + item.id
                                            }
                                        }
                                        .padding(14.dp),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = RepLensColors.Text,
                                            )
                                            if (item.isCustom) {
                                                Spacer(Modifier.width(6.dp))
                                                RepLensBadge("Własne", tone = BadgeTone.ACCENT)
                                            }
                                        }
                                        if (!item.equipmentNote.isNullOrBlank()) {
                                            Text(
                                                text = item.equipmentNote,
                                                fontSize = 12.sp,
                                                color = RepLensColors.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            RepLensBadge(Formatters.unitShort(item.loadUnit))
                                            for (m in item.primaryMuscles.take(3)) {
                                                Text(
                                                    text = "• ${Muscles.muscleLabel(m)}",
                                                    fontSize = 11.sp,
                                                    color = RepLensColors.TextDim,
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.width(10.dp))

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                            .border(
                                                1.dp,
                                                if (isSelected) RepLensColors.Accent else RepLensColors.Line,
                                                CircleShape,
                                            ),
                                    ) {
                                        if (isSelected) {
                                            if (selectedIds.size > 1) {
                                                Text(
                                                    text = "${orderIndex + 1}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.Black,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = RepLensColors.LineSubtle)
                Box(modifier = Modifier.padding(16.dp)) {
                    RepLensButton(
                        title = if (selectedIds.isNotEmpty()) {
                            "Dodaj wybrane (${selectedIds.size})"
                        } else {
                            "Wybierz ćwiczenia z listy"
                        },
                        size = ButtonSize.LG,
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            val byId = exercises.associateBy { it.id }
                            val picked = selectedIds.mapNotNull { byId[it] }
                            onConfirm(picked)
                            onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
