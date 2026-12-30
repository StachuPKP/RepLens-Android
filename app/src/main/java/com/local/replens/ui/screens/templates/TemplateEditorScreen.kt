package com.local.replens.ui.screens.templates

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
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.local.replens.data.local.TemplateDraft
import com.local.replens.data.local.TemplateDraftItem
import com.local.replens.data.local.TemplateDraftStore
import kotlinx.coroutines.delay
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.local.ActiveWorkoutStore
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.TemplateExerciseInsertDto
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.ExercisePickerSheet
import com.local.replens.ui.components.LoadingScreen
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.components.RepLensStepper
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import com.local.replens.ui.viewmodel.StartExerciseSeed
import kotlinx.coroutines.launch

private typealias DraftTemplateItem = TemplateDraftItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateEditorScreen(
    userId: String?,
    templateId: String?,
    activeWorkout: ActiveWorkout?,
    onBack: () -> Unit,
    onStartWorkoutFromTemplate: (name: String, templateId: String, seeds: List<StartExerciseSeed>) -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val draftStore = remember { TemplateDraftStore(context) }

    var loading by remember(templateId) { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<DraftTemplateItem>>(emptyList()) }
    var pickerOpen by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }
    var pendingLaunch by remember { mutableStateOf<(() -> Unit)?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var baseline by remember { mutableStateOf(TemplateDraft()) }
    var restoredDraft by remember { mutableStateOf(false) }
    var confirmDiscardOpen by remember { mutableStateOf(false) }

    val isNewTemplate = templateId.isNullOrBlank()
    val current = TemplateDraft(name = name, notes = notes, items = items)
    val dirty = !loading && current != baseline

    fun applyDraft(draft: TemplateDraft) {
        name = draft.name
        notes = draft.notes
        items = draft.items
    }

    suspend fun persistDraft(snapshot: TemplateDraft, reference: TemplateDraft) {
        val uid = userId ?: return
        if (snapshot != reference && !(isNewTemplate && snapshot.isEmpty)) {
            draftStore.save(uid, templateId, snapshot)
        } else {
            draftStore.clear(uid, templateId)
        }
    }

    // Auto-save the unsaved draft to disk (debounced) so app switching / process death never loses work.
    LaunchedEffect(current, baseline, loading) {
        if (loading) return@LaunchedEffect
        delay(350)
        persistDraft(current, baseline)
    }

    // Flush immediately when the app goes to background.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!loading) {
            val snapshot = current
            val reference = baseline
            scope.launch { persistDraft(snapshot, reference) }
        }
    }

    LaunchedEffect(templateId, userId) {
        var remote = TemplateDraft()
        try {
            val tpl = if (templateId.isNullOrBlank()) null else RepLensRepository.getTemplateById(templateId)
            if (tpl != null) {
                remote = TemplateDraft(
                    name = tpl.name,
                    notes = tpl.notes.orEmpty(),
                    items = tpl.templateExercises
                    .sortedBy { it.position }
                    .mapNotNull { row ->
                        val ex = row.exercise ?: return@mapNotNull null
                        DraftTemplateItem(
                            key = row.id.ifBlank { Formatters.generateKey() },
                            exercise = ex,
                            targetSets = row.targetSets,
                            repsMin = row.targetRepsMin?.toString() ?: "8",
                            repsMax = row.targetRepsMax?.toString() ?: "12",
                            restSeconds = row.restSeconds,
                        )
                    },
                )
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        }
        baseline = remote
        val saved = userId?.let { draftStore.load(it, templateId) }
        if (saved != null && saved != remote && !(isNewTemplate && saved.isEmpty)) {
            applyDraft(saved)
            restoredDraft = true
        } else {
            applyDraft(remote)
        }
        loading = false
    }

    fun requestBack() {
        if (dirty && !saving) {
            confirmDiscardOpen = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !loading && dirty && !saving) {
        confirmDiscardOpen = true
    }

    if (loading) {
        LoadingScreen("Wczytywanie szablonu…")
        return
    }

    fun moveItem(index: Int, delta: Int) {
        val target = index + delta
        if (index !in items.indices || target !in items.indices) return
        haptics?.selection()
        val copy = items.toMutableList()
        val tmp = copy[index]
        copy[index] = copy[target]
        copy[target] = tmp
        items = copy
    }

    fun saveTemplate(andStart: Boolean) {
        errorMessage = null
        if (userId.isNullOrBlank()) return
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            haptics?.warning()
            errorMessage = "Podaj nazwę planu treningowego (np. Upper A, Lower A, FBW)."
            return
        }
        if (items.isEmpty()) {
            haptics?.warning()
            errorMessage = "Dodaj co najmniej jedno ćwiczenie do planu."
            return
        }
        for (it in items) {
            val min = Formatters.parseInteger(it.repsMin)
            val max = Formatters.parseInteger(it.repsMax)
            if (min != null && max != null && min > max) {
                haptics?.warning()
                errorMessage = "W ćwiczeniu „${it.exercise.name}” dolny zakres powtórzeń jest większy od górnego."
                return
            }
        }

        saving = true
        scope.launch {
            try {
                val savedId = RepLensRepository.saveTemplate(
                    userId = userId,
                    existingId = templateId,
                    name = trimmedName,
                    notes = notes.trim().ifEmpty { null },
                    items = items.mapIndexed { idx, it ->
                        TemplateExerciseInsertDto(
                            userId = userId,
                            templateId = templateId.orEmpty(),
                            exerciseId = it.exercise.id,
                            position = idx,
                            targetSets = it.targetSets,
                            targetRepsMin = Formatters.parseInteger(it.repsMin),
                            targetRepsMax = Formatters.parseInteger(it.repsMax),
                            restSeconds = it.restSeconds,
                        )
                    },
                )
                haptics?.success()
                baseline = current
                restoredDraft = false
                draftStore.clear(userId, templateId)

                if (andStart) {
                    val launchAction = {
                        onStartWorkoutFromTemplate(
                            trimmedName,
                            savedId,
                            items.map {
                                StartExerciseSeed(
                                    exercise = it.exercise,
                                    sets = it.targetSets,
                                    targetRepsMin = Formatters.parseInteger(it.repsMin),
                                    targetRepsMax = Formatters.parseInteger(it.repsMax),
                                    restSeconds = it.restSeconds,
                                )
                            },
                        )
                    }
                    if (activeWorkout != null) {
                        pendingLaunch = launchAction
                    } else {
                        launchAction()
                    }
                } else {
                    onBack()
                }
            } catch (e: Exception) {
                haptics?.warning()
                errorMessage = SupabaseModule.describeError(e)
            } finally {
                saving = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeNavigationBarsPadding()
            .imePadding(),
    ) {
        ScreenHeader(
            title = if (!templateId.isNullOrBlank()) "Edytuj szablon" else "Nowy szablon",
            subtitle = "Ustaw kolejność ćwiczeń, serie i zakres powtórzeń",
            onBack = ::requestBack,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            if (restoredDraft) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RepLensColors.Accent.copy(alpha = 0.12f))
                        .border(1.dp, RepLensColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Text(
                        text = "Przywrócono niezapisane zmiany",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RepLensColors.AccentBright,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            haptics?.selection()
                            applyDraft(baseline)
                            restoredDraft = false
                        },
                    ) {
                        Text("Odrzuć", color = RepLensColors.TextMuted, fontWeight = FontWeight.Bold)
                    }
                }
            }

            RepLensInput(
                value = name,
                onValueChange = { name = it },
                label = "Nazwa planu",
                placeholder = "np. Upper A, Lower A, Push, FBW",
            )

            RepLensInput(
                value = notes,
                onValueChange = { notes = it },
                label = "Notatka do planu (opcjonalnie)",
                placeholder = "np. Skupienie na klatce i najszerszych, RIR 1–2",
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "ĆWICZENIA W PLANIE (${items.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = RepLensColors.TextDim,
                )
                RepLensButton(
                    title = "Dodaj ćwiczenia",
                    size = ButtonSize.SM,
                    icon = Icons.Default.Add,
                    onClick = { pickerOpen = true },
                )
            }

            if (items.isEmpty()) {
                RepLensCard {
                    EmptyStateView(
                        icon = Icons.Default.FitnessCenter,
                        title = "Plan jest pusty",
                        description = "Dodaj ćwiczenia ze słownika, ustaw docelową liczbę serii oraz przedział powtórzeń.",
                        action = {
                            RepLensButton(
                                title = "Wybierz ćwiczenia",
                                icon = Icons.Default.Add,
                                onClick = { pickerOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                }
            } else {
                items.forEachIndexed { index, item ->
                    RepLensCard {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "#${index + 1}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RepLensColors.Accent,
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = item.exercise.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    RepLensBadge(Formatters.unitShort(item.exercise.loadUnit))
                                    if (!item.exercise.equipmentNote.isNullOrBlank()) {
                                        Text(
                                            text = item.exercise.equipmentNote,
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextMuted,
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Surface2)
                                        .clickable(enabled = index > 0) { moveItem(index, -1) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Wyżej",
                                        tint = if (index > 0) RepLensColors.Text else RepLensColors.TextDim,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Surface2)
                                        .clickable(enabled = index < items.lastIndex) { moveItem(index, 1) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Niżej",
                                        tint = if (index < items.lastIndex) RepLensColors.Text else RepLensColors.TextDim,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                        .clickable {
                                            haptics?.selection()
                                            items = items.filterNot { it.key == item.key }
                                        },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Usuń",
                                        tint = RepLensColors.Danger,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Serie robocze", fontSize = 11.sp, color = RepLensColors.TextMuted)
                                RepLensStepper(
                                    value = item.targetSets,
                                    min = 1,
                                    max = 15,
                                    onChange = { next ->
                                        items = items.map { if (it.key == item.key) it.copy(targetSets = next) else it }
                                    },
                                )
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Zakres powtórzeń (od – do)", fontSize = 11.sp, color = RepLensColors.TextMuted)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp)),
                                    ) {
                                        RepLensBareInput(
                                            value = item.repsMin,
                                            onValueChange = { t ->
                                                val clean = Formatters.sanitizeIntegerInput(t, 2)
                                                items = items.map { if (it.key == item.key) it.copy(repsMin = clean) else it }
                                            },
                                            placeholder = "8",
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Text("–", fontWeight = FontWeight.Bold, color = RepLensColors.TextDim)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(RepLensColors.SurfaceDeep)
                                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp)),
                                    ) {
                                        RepLensBareInput(
                                            value = item.repsMax,
                                            onValueChange = { t ->
                                                val clean = Formatters.sanitizeIntegerInput(t, 2)
                                                items = items.map { if (it.key == item.key) it.copy(repsMax = clean) else it }
                                            },
                                            placeholder = "12",
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text("Przerwa po serii", fontSize = 11.sp, color = RepLensColors.TextDim)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val restOptions: List<Int?> = listOf(null) + ActiveWorkoutStore.REST_PRESETS
                            for (sec in restOptions) {
                                val selected = item.restSeconds == sec
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                        .clickable {
                                            haptics?.selection()
                                            items = items.map { if (it.key == item.key) it.copy(restSeconds = sec) else it }
                                        }
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (sec == null) "Domyślna" else "${sec}s",
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selected) Color.Black else RepLensColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            errorMessage?.let { ErrorBanner(it) }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RepLensButton(
                    title = "Zapisz plan",
                    size = ButtonSize.LG,
                    loading = saving,
                    onClick = { saveTemplate(andStart = false) },
                    modifier = Modifier.fillMaxWidth(),
                )
                RepLensButton(
                    title = "Zapisz i rozpocznij trening",
                    variant = ButtonVariant.SECONDARY,
                    size = ButtonSize.LG,
                    icon = Icons.Default.PlayArrow,
                    enabled = !saving,
                    onClick = { saveTemplate(andStart = true) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!templateId.isNullOrBlank()) {
                    RepLensButton(
                        title = "Usuń szablon",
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
    }

    ExercisePickerSheet(
        visible = pickerOpen,
        userId = userId,
        title = "Dodaj do planu",
        onClose = { pickerOpen = false },
        onConfirm = { picked ->
            items = items + picked.map { ex ->
                DraftTemplateItem(
                    key = Formatters.generateKey(),
                    exercise = ex,
                )
            }
        },
    )

    if (pendingLaunch != null && activeWorkout != null) {
        AlertDialog(
            onDismissRequest = {
                pendingLaunch = null
                onBack()
            },
            containerColor = RepLensColors.Surface,
            title = { Text("Zastąpić aktywny trening?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Trwa już trening „${activeWorkout.name}”. Rozpoczęcie nowego planu zastąpi bieżącą sesję.",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val run = pendingLaunch
                        pendingLaunch = null
                        run?.invoke()
                    },
                ) {
                    Text("Zastąp i rozpocznij", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingLaunch = null
                        onBack()
                    },
                ) {
                    Text("Tylko zapisz", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    if (confirmDiscardOpen) {
        AlertDialog(
            onDismissRequest = { confirmDiscardOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Odrzucić zmiany?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Plan ma niezapisane zmiany. Jeśli wyjdziesz, zostaną utracone.",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscardOpen = false
                        scope.launch {
                            userId?.let { draftStore.clear(it, templateId) }
                            onBack()
                        }
                    },
                ) {
                    Text("Odrzuć i wyjdź", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscardOpen = false }) {
                    Text("Kontynuuj edycję", color = RepLensColors.TextMuted)
                }
            },
        )
    }

    if (confirmDeleteOpen && !templateId.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć szablon?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Plan zostanie usunięty, ale wykonane wcześniej treningi pozostaną w historii.",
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
                                RepLensRepository.deleteTemplate(templateId)
                                haptics?.success()
                                userId?.let { draftStore.clear(it, templateId) }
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
                    Text("Usuń plan", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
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
