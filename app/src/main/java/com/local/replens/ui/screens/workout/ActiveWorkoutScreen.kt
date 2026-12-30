package com.local.replens.ui.screens.workout

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveExercise
import com.local.replens.data.model.ActiveSet
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.PreviousSet
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ExercisePickerSheet
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RestTimerBar
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.ActiveWorkoutViewModel
import com.local.replens.ui.viewmodel.ToggleSetResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveWorkoutScreen(
    workoutViewModel: ActiveWorkoutViewModel,
    onMinimize: () -> Unit,
    onWorkoutFinished: (workoutId: String?) -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val uiState by workoutViewModel.state.collectAsState()
    val workout = uiState.workout

    BackHandler {
        haptics?.selection()
        onMinimize()
    }

    LaunchedEffect(workout == null) {
        if (workout == null) onMinimize()
    }
    if (workout == null) return

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(workout.startedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    var pickerOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var bannerError by remember { mutableStateOf<String?>(null) }
    var finishConfirmOpen by remember { mutableStateOf(false) }
    var discardConfirmOpen by remember { mutableStateOf(false) }
    var removeExCandidate by remember { mutableStateOf<ActiveExercise?>(null) }

    val elapsedMs = (now - Formatters.parseIsoMillis(workout.startedAt)).coerceAtLeast(0L)
    val completedCount = workout.exercises.sumOf { ex -> ex.sets.count { it.isCompleted } }
    val uncompletedCount = workout.exercises.sumOf { ex -> ex.sets.count { !it.isCompleted } }

    fun requestFinish() {
        bannerError = null
        if (completedCount == 0) {
            haptics?.warning()
            bannerError = "Odhacz (✓) co najmniej jedną wykonaną serię przed zakończeniem treningu."
            return
        }
        finishConfirmOpen = true
    }

    fun handleToggleSet(ex: ActiveExercise, set: ActiveSet) {
        bannerError = null
        when (workoutViewModel.toggleSetCompleted(ex.key, set.key)) {
            ToggleSetResult.COMPLETED -> haptics?.setCompleted()
            ToggleSetResult.UNCOMPLETED -> haptics?.selection()
            ToggleSetResult.MISSING_LOAD -> {
                haptics?.warning()
                bannerError = "Wpisz obciążenie (${Formatters.unitShort(ex.exercise.loadUnit)}) w ćwiczeniu „${ex.exercise.name}”."
            }
            ToggleSetResult.MISSING_REPS -> {
                haptics?.warning()
                bannerError = "Wpisz liczbę powtórzeń w ćwiczeniu „${ex.exercise.name}”."
            }
        }
    }

    fun applyGhostToSet(ex: ActiveExercise, set: ActiveSet, prev: PreviousSet) {
        if (set.isCompleted) return
        haptics?.selection()
        workoutViewModel.updateSet(
            exerciseKey = ex.key,
            setKey = set.key,
            load = prev.loadValue?.let { Formatters.toEditableInput(it) } ?: set.load,
            reps = prev.reps?.toString() ?: set.reps,
            rir = prev.rir?.toString() ?: set.rir,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .imePadding(),
    ) {
        // Sticky top bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(RepLensColors.Bg)
                .safeStatusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RepLensIconButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Minimalizuj trening",
                    onClick = onMinimize,
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(RepLensColors.Accent),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Formatters.formatClock(elapsedMs),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.Text,
                        )
                    }
                    Text(
                        text = "Zaliczono: $completedCount serii · zapis offline aktywny",
                        fontSize = 11.sp,
                        color = RepLensColors.TextDim,
                    )
                }

                RepLensButton(
                    title = "Zakończ",
                    size = ButtonSize.SM,
                    loading = saving,
                    onClick = ::requestFinish,
                )
            }

            Spacer(Modifier.height(8.dp))

            RepLensBareInput(
                value = workout.name,
                onValueChange = { workoutViewModel.renameWorkout(it) },
                placeholder = "Nazwa treningu",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        HorizontalDivider(color = RepLensColors.LineSubtle)

        if (bannerError != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RepLensColors.Warmup.copy(alpha = 0.14f))
                    .border(1.dp, RepLensColors.Warmup.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = bannerError.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RepLensColors.Warmup,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Zamknij komunikat",
                    tint = RepLensColors.Warmup,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { bannerError = null },
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            if (workout.exercises.isEmpty()) {
                RepLensCard {
                    EmptyStateView(
                        icon = Icons.Default.FitnessCenter,
                        title = "Dodaj pierwsze ćwiczenie",
                        description = "Wybierz ćwiczenie z bazy lub utwórz własne z notatką o maszynie.",
                        action = {
                            RepLensButton(
                                title = "Dodaj ćwiczenie",
                                size = ButtonSize.LG,
                                icon = Icons.Default.Add,
                                onClick = { pickerOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                }
            } else {
                workout.exercises.forEachIndexed { exIndex, ex ->
                    val unit = ex.exercise.loadUnit
                    val prevList = uiState.ghost[ex.exercise.id].orEmpty()
                    val repTargetLabel = Formatters.formatRepRange(ex.targetRepsMin, ex.targetRepsMax)
                    var workingCounter = 0

                    RepLensCard(padding = 14.dp) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = ex.exercise.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                                if (!ex.exercise.equipmentNote.isNullOrBlank()) {
                                    Text(
                                        text = ex.exercise.equipmentNote,
                                        fontSize = 12.sp,
                                        color = RepLensColors.TextMuted,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    RepLensBadge(
                                        label = "Jednostka: ${Formatters.unitShort(unit)}",
                                        tone = if (unit == LoadUnit.PLATES) BadgeTone.WARNING else BadgeTone.ACCENT,
                                    )
                                    if (repTargetLabel.isNotEmpty()) {
                                        RepLensBadge("Cel: $repTargetLabel powt.")
                                    }
                                    if (ex.restSeconds != null) {
                                        RepLensBadge("Przerwa: ${ex.restSeconds}s")
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(35.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Surface2)
                                        .clickable(enabled = exIndex > 0) {
                                            haptics?.selection()
                                            workoutViewModel.moveExercise(ex.key, -1)
                                        },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Wyżej",
                                        tint = if (exIndex > 0) RepLensColors.Text else RepLensColors.TextDim,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(35.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Surface2)
                                        .clickable(enabled = exIndex < workout.exercises.lastIndex) {
                                            haptics?.selection()
                                            workoutViewModel.moveExercise(ex.key, 1)
                                        },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Niżej",
                                        tint = if (exIndex < workout.exercises.lastIndex) RepLensColors.Text else RepLensColors.TextDim,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(35.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                        .clickable { removeExCandidate = ex },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Usuń ćwiczenie",
                                        tint = RepLensColors.Danger,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Column headers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "SERIA",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(42.dp),
                            )
                            Text(
                                text = Formatters.unitInputLabel(unit).uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "POWT.",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "RIR",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(52.dp),
                            )
                            Text(
                                text = "OK",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(46.dp),
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ex.sets.forEachIndexed { setIdx, set ->
                                if (!set.isWarmup) workingCounter += 1
                                val setLabel = if (set.isWarmup) "W" else workingCounter.toString()
                                val prev = prevList.firstOrNull { it.setOrder == setIdx + 1 }
                                    ?: prevList.getOrNull(setIdx)

                                val ghostText = if (prev != null) {
                                    val rirPart = if (prev.rir != null) " · RIR ${prev.rir}" else ""
                                    val wPart = if (prev.isWarmup) " (W)" else ""
                                    "Poprz.: ${Formatters.formatGhost(unit, prev.loadValue, prev.reps)}$rirPart$wPart"
                                } else {
                                    "Poprz.: brak zapisu"
                                }

                                val loadPlaceholder = prev?.loadValue?.let { Formatters.formatNumber(it) } ?: "0"
                                val repsPlaceholder = prev?.reps?.toString()
                                    ?: ex.targetRepsMin?.toString()
                                    ?: "0"

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(
                                            if (set.isCompleted) RepLensColors.Accent.copy(alpha = 0.11f)
                                            else RepLensColors.SurfaceDeep,
                                        )
                                        .border(
                                            1.dp,
                                            if (set.isCompleted) RepLensColors.Accent.copy(alpha = 0.45f)
                                            else RepLensColors.Line,
                                            RoundedCornerShape(15.dp),
                                        )
                                        .padding(9.dp),
                                ) {
                                    // Ghost Data row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable(enabled = prev != null && !set.isCompleted) {
                                                    if (prev != null) applyGhostToSet(ex, set, prev)
                                                },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = RepLensColors.TextDim,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = ghostText,
                                                fontSize = 11.sp,
                                                color = RepLensColors.TextDim,
                                            )
                                            if (prev != null && !set.isCompleted && set.load.isEmpty() && set.reps.isEmpty()) {
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "(dotknij)",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RepLensColors.TextMuted,
                                                )
                                            }
                                        }

                                        if (ex.sets.size > 1) {
                                            Text(
                                                text = "Usuń",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = RepLensColors.TextDim,
                                                modifier = Modifier
                                                    .clickable {
                                                        haptics?.selection()
                                                        workoutViewModel.removeSet(ex.key, set.key)
                                                    }
                                                    .padding(horizontal = 4.dp),
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        // Warmup toggle / Set number
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 42.dp, height = 46.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (set.isWarmup) RepLensColors.Warmup.copy(alpha = 0.16f)
                                                    else RepLensColors.Surface2,
                                                )
                                                .border(
                                                    1.dp,
                                                    if (set.isWarmup) RepLensColors.Warmup.copy(alpha = 0.5f)
                                                    else Color.Transparent,
                                                    RoundedCornerShape(11.dp),
                                                )
                                                .clickable {
                                                    haptics?.selection()
                                                    workoutViewModel.updateSet(
                                                        exerciseKey = ex.key,
                                                        setKey = set.key,
                                                        isWarmup = !set.isWarmup,
                                                    )
                                                },
                                        ) {
                                            Text(
                                                text = setLabel,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (set.isWarmup) RepLensColors.Warmup else RepLensColors.Text,
                                            )
                                        }

                                        // Load input
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Surface)
                                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                                .padding(horizontal = 6.dp),
                                        ) {
                                            RepLensBareInput(
                                                value = set.load,
                                                onValueChange = { t ->
                                                    workoutViewModel.updateSet(
                                                        exerciseKey = ex.key,
                                                        setKey = set.key,
                                                        load = Formatters.sanitizeDecimalInput(t),
                                                    )
                                                },
                                                placeholder = loadPlaceholder,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.Center,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }

                                        // Reps input
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Surface)
                                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                                .padding(horizontal = 6.dp),
                                        ) {
                                            RepLensBareInput(
                                                value = set.reps,
                                                onValueChange = { t ->
                                                    workoutViewModel.updateSet(
                                                        exerciseKey = ex.key,
                                                        setKey = set.key,
                                                        reps = Formatters.sanitizeIntegerInput(t, 3),
                                                    )
                                                },
                                                placeholder = repsPlaceholder,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.Center,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }

                                        // RIR input
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 52.dp, height = 46.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Surface)
                                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                                .padding(horizontal = 4.dp),
                                        ) {
                                            RepLensBareInput(
                                                value = set.rir,
                                                onValueChange = { t ->
                                                    workoutViewModel.updateSet(
                                                        exerciseKey = ex.key,
                                                        setKey = set.key,
                                                        rir = Formatters.sanitizeIntegerInput(t, 2),
                                                    )
                                                },
                                                placeholder = "–",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }

                                        // Complete set button
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 46.dp, height = 46.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (set.isCompleted) RepLensColors.Accent else RepLensColors.Surface2,
                                                )
                                                .border(
                                                    1.dp,
                                                    if (set.isCompleted) RepLensColors.Accent else RepLensColors.Line,
                                                    RoundedCornerShape(11.dp),
                                                )
                                                .clickable { handleToggleSet(ex, set) },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Zalicz serię",
                                                tint = if (set.isCompleted) Color.Black else RepLensColors.TextMuted,
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Dotknij numeru serii, by przełączyć rozgrzewkę (W)",
                                fontSize = 11.sp,
                                color = RepLensColors.TextDim,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(RepLensColors.Surface2)
                                    .clickable {
                                        haptics?.selection()
                                        workoutViewModel.addSet(ex.key)
                                    }
                                    .padding(horizontal = 12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = RepLensColors.Accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Dodaj serię",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepLensColors.Text,
                                )
                            }
                        }
                    }
                }
            }

            RepLensButton(
                title = "Dodaj ćwiczenie",
                variant = ButtonVariant.SECONDARY,
                size = ButtonSize.LG,
                icon = Icons.Default.Add,
                onClick = { pickerOpen = true },
                modifier = Modifier.fillMaxWidth(),
            )

            RepLensCard {
                Text(
                    text = "NOTATKA Z TRENINGU",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = RepLensColors.TextDim,
                )
                Spacer(Modifier.height(6.dp))
                RepLensBareInput(
                    value = workout.notes,
                    onValueChange = { workoutViewModel.setNotes(it) },
                    placeholder = "Samopoczucie, ustawienia ławek, uwagi na kolejny raz…",
                    singleLine = false,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RepLensButton(
                    title = "Zakończ i zapisz trening",
                    size = ButtonSize.LG,
                    loading = saving,
                    onClick = ::requestFinish,
                    modifier = Modifier.fillMaxWidth(),
                )
                RepLensButton(
                    title = "Anuluj trening",
                    variant = ButtonVariant.DANGER,
                    onClick = { discardConfirmOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
        }

        // Sticky auto-rest timer bar
        RestTimerBar(
            restTimer = uiState.restTimer,
            restPreset = uiState.restPreset,
            restJustFinished = uiState.restJustFinished,
            onStartRest = { workoutViewModel.startRest(it) },
            onAdjustRest = { workoutViewModel.adjustRest(it) },
            onSkipRest = { workoutViewModel.skipRest() },
            onSetPreset = { workoutViewModel.setRestPreset(it) },
        )
    }

    ExercisePickerSheet(
        visible = pickerOpen,
        userId = uiState.currentUserId,
        title = "Dodaj ćwiczenie do sesji",
        onClose = { pickerOpen = false },
        onConfirm = { workoutViewModel.addExercises(it) },
    )

    if (finishConfirmOpen) {
        AlertDialog(
            onDismissRequest = { finishConfirmOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Zakończyć trening?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = if (uncompletedCount > 0) {
                        "Zapisanych zostanie $completedCount zaliczonych serii ($uncompletedCount nieodhaczonych zostanie pominiętych)."
                    } else {
                        "Zapisanych zostanie $completedCount zaliczonych serii."
                    },
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        finishConfirmOpen = false
                        saving = true
                        scope.launch {
                            val res = workoutViewModel.finishWorkout()
                            saving = false
                            if (res.error != null) {
                                haptics?.warning()
                                bannerError = res.error
                            } else {
                                haptics?.success()
                                onWorkoutFinished(res.workoutId)
                            }
                        }
                    },
                ) {
                    Text("Zakończ i zapisz", color = RepLensColors.Accent, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { finishConfirmOpen = false }) {
                    Text("Wróć do treningu", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    if (discardConfirmOpen) {
        AlertDialog(
            onDismissRequest = { discardConfirmOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Anulować trwający trening?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Wszystkie wpisane w tej sesji serie zostaną bezpowrotnie usunięte.",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        discardConfirmOpen = false
                        haptics?.warning()
                        workoutViewModel.discardWorkout()
                        onMinimize()
                    },
                ) {
                    Text("Anuluj trening", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { discardConfirmOpen = false }) {
                    Text("Nie, trenuję dalej", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    removeExCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { removeExCandidate = null },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć ćwiczenie z treningu?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text(candidate.exercise.name, color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeExCandidate = null
                        workoutViewModel.removeExercise(candidate.key)
                    },
                ) {
                    Text("Usuń", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeExCandidate = null }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }
}
