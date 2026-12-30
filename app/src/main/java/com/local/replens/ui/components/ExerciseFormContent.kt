package com.local.replens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.core.Muscles
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.ExerciseUpsertDto
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseFormContent(
    userId: String?,
    initialExercise: Exercise? = null,
    onSaved: (Exercise) -> Unit,
    onDeleted: ((String) -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var name by remember(initialExercise?.id) { mutableStateOf(initialExercise?.name.orEmpty()) }
    var loadUnit by remember(initialExercise?.id) { mutableStateOf(initialExercise?.loadUnit ?: LoadUnit.KG) }
    var equipmentNote by remember(initialExercise?.id) { mutableStateOf(initialExercise?.equipmentNote.orEmpty()) }
    var primaryMuscles by remember(initialExercise?.id) {
        mutableStateOf(initialExercise?.primaryMuscles?.ifEmpty { listOf("chest") } ?: listOf("chest"))
    }
    var secondaryMuscles by remember(initialExercise?.id) {
        mutableStateOf(initialExercise?.secondaryMuscles.orEmpty())
    }
    var showSecondary by remember(initialExercise?.id) {
        mutableStateOf((initialExercise?.secondaryMuscles?.size ?: 0) > 0)
    }

    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun togglePrimary(muscle: String) {
        haptics?.selection()
        primaryMuscles = if (muscle in primaryMuscles) {
            primaryMuscles - muscle
        } else {
            primaryMuscles + muscle
        }
        secondaryMuscles = secondaryMuscles - muscle
    }

    fun toggleSecondary(muscle: String) {
        if (muscle in primaryMuscles) return
        haptics?.selection()
        secondaryMuscles = if (muscle in secondaryMuscles) {
            secondaryMuscles - muscle
        } else {
            secondaryMuscles + muscle
        }
    }

    fun handleSave() {
        errorMessage = null
        if (userId.isNullOrBlank()) {
            errorMessage = "Musisz być zalogowany."
            return
        }
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            haptics?.warning()
            errorMessage = "Podaj nazwę ćwiczenia (minimum 2 znaki)."
            return
        }
        if (primaryMuscles.isEmpty()) {
            haptics?.warning()
            errorMessage = "Wybierz co najmniej jedną główną partię mięśniową."
            return
        }

        saving = true
        scope.launch {
            try {
                val saved = RepLensRepository.saveCustomExercise(
                    existingId = initialExercise?.id,
                    dto = ExerciseUpsertDto(
                        userId = userId,
                        name = trimmed,
                        loadUnit = loadUnit,
                        primaryMuscles = primaryMuscles,
                        secondaryMuscles = secondaryMuscles.filter { it !in primaryMuscles },
                        equipmentNote = equipmentNote.trim().ifEmpty { null },
                        isCustom = true,
                    ),
                )
                haptics?.success()
                onSaved(saved)
            } catch (e: Exception) {
                haptics?.warning()
                errorMessage = SupabaseModule.describeError(e)
            } finally {
                saving = false
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        RepLensInput(
            value = name,
            onValueChange = { name = it },
            label = "Nazwa ćwiczenia",
            placeholder = "np. Rozpiętki z dołu na bramie",
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Typ obciążenia (jednostka)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = RepLensColors.TextMuted,
            )
            for (opt in Formatters.UNIT_OPTIONS) {
                val selected = loadUnit == opt.value
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) RepLensColors.Accent.copy(alpha = 0.14f) else RepLensColors.Surface)
                        .border(
                            1.dp,
                            if (selected) RepLensColors.Accent else RepLensColors.Line,
                            RoundedCornerShape(16.dp),
                        )
                        .clickable {
                            haptics?.selection()
                            loadUnit = opt.value
                        }
                        .padding(14.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = opt.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepLensColors.Text,
                            )
                            Spacer(Modifier.width(8.dp))
                            RepLensBadge(
                                label = Formatters.unitShort(opt.value),
                                tone = BadgeTone.ACCENT,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = opt.description,
                            fontSize = 12.sp,
                            color = RepLensColors.TextMuted,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (selected) RepLensColors.Accent else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) RepLensColors.Accent else RepLensColors.TextDim,
                                CircleShape,
                            ),
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        RepLensInput(
            value = equipmentNote,
            onValueChange = { equipmentNote = it },
            label = "Notatka o maszynie / ustawieniu (opcjonalnie)",
            placeholder = "np. Brama prawa 2:1, uchwyt sznur, pin 4",
            hint = "Wyświetlana pod nazwą ćwiczenia podczas aktywnego treningu.",
        )

        RepLensCard {
            Text(
                text = "Mięśnie główne (waga 1.0)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = RepLensColors.Text,
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (group in Muscles.MUSCLE_GROUPS) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = group.label.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.TextDim,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (muscle in group.muscles) {
                                val active = muscle in primaryMuscles
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (active) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                        .border(
                                            1.dp,
                                            if (active) RepLensColors.Accent else RepLensColors.Line,
                                            RoundedCornerShape(11.dp),
                                        )
                                        .clickable { togglePrimary(muscle) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = Muscles.muscleLabel(muscle),
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (active) Color.Black else RepLensColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        RepLensCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics?.selection()
                        showSecondary = !showSecondary
                    },
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Mięśnie pomocnicze (opcjonalnie)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepLensColors.Text,
                    )
                    Text(
                        text = if (secondaryMuscles.isNotEmpty()) {
                            secondaryMuscles.joinToString(", ") { Muscles.muscleLabel(it) }
                        } else {
                            "Dotknij, aby przypisać mięśnie asystujące (waga 0.5)"
                        },
                        fontSize = 12.sp,
                        color = RepLensColors.TextDim,
                    )
                }
                Text(
                    text = if (showSecondary) "Ukryj" else "Wybierz",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = RepLensColors.Accent,
                )
            }

            if (showSecondary) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (muscle in Muscles.ALL_MUSCLES.filter { it !in primaryMuscles }) {
                        val active = muscle in secondaryMuscles
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (active) RepLensColors.Accent.copy(alpha = 0.18f) else RepLensColors.SurfaceDeep,
                                )
                                .border(
                                    1.dp,
                                    if (active) RepLensColors.Accent else RepLensColors.Line,
                                    RoundedCornerShape(11.dp),
                                )
                                .clickable { toggleSecondary(muscle) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = Muscles.muscleLabel(muscle),
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) RepLensColors.Accent else RepLensColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }

        errorMessage?.let { ErrorBanner(it) }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RepLensButton(
                title = if (initialExercise != null) "Zapisz zmiany" else "Dodaj ćwiczenie",
                size = ButtonSize.LG,
                loading = saving,
                onClick = ::handleSave,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onCancel != null) {
                RepLensButton(
                    title = "Anuluj",
                    variant = ButtonVariant.GHOST,
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (initialExercise != null && onDeleted != null) {
                RepLensButton(
                    title = "Usuń własne ćwiczenie",
                    variant = ButtonVariant.DANGER,
                    icon = Icons.Default.Delete,
                    loading = deleting,
                    onClick = { confirmDeleteOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (confirmDeleteOpen && initialExercise != null && onDeleted != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć ćwiczenie?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Czy na pewno chcesz usunąć „${initialExercise.name}”?",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteOpen = false
                        deleting = true
                        scope.launch {
                            try {
                                RepLensRepository.deleteCustomExercise(initialExercise.id)
                                haptics?.success()
                                onDeleted(initialExercise.id)
                            } catch (e: Exception) {
                                haptics?.warning()
                                errorMessage = SupabaseModule.describeError(e)
                            } finally {
                                deleting = false
                            }
                        }
                    },
                ) {
                    Text("Usuń", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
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
