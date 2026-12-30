package com.local.replens.ui.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.local.replens.data.model.Exercise
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.ui.components.ExerciseFormContent
import com.local.replens.ui.components.LoadingScreen
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.theme.RepLensColors

@Composable
fun ExerciseEditorScreen(
    userId: String?,
    exerciseId: String?,
    onBack: () -> Unit,
) {
    var initialExercise by remember { mutableStateOf<Exercise?>(null) }
    var loading by remember(exerciseId) { mutableStateOf(!exerciseId.isNullOrBlank()) }

    LaunchedEffect(exerciseId) {
        if (exerciseId.isNullOrBlank()) return@LaunchedEffect
        runCatching { RepLensRepository.getExerciseById(exerciseId) }
            .onSuccess { initialExercise = it }
        loading = false
    }

    if (loading) {
        LoadingScreen("Wczytywanie ćwiczenia…")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg)
            .safeNavigationBarsPadding()
            .imePadding(),
    ) {
        ScreenHeader(
            title = if (initialExercise != null) "Edytuj ćwiczenie" else "Nowe ćwiczenie",
            subtitle = "Wybierz jednostkę (kg / sztabki / BW) i mięśnie",
            onBack = onBack,
        )
        ExerciseFormContent(
            userId = userId,
            initialExercise = initialExercise,
            onSaved = { onBack() },
            onDeleted = { onBack() },
        )
    }
}
