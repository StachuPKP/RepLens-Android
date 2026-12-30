package com.local.replens.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.local.replens.RepLensApp
import com.local.replens.core.Formatters
import com.local.replens.data.local.ActiveWorkoutStore
import com.local.replens.data.model.ActiveExercise
import com.local.replens.data.model.ActiveSet
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.PreviousSet
import com.local.replens.data.model.RestTimerState
import com.local.replens.data.model.WorkoutInsertDto
import com.local.replens.data.model.WorkoutSetInsertDto
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class StartExerciseSeed(
    val exercise: Exercise,
    val sets: Int = 3,
    val targetRepsMin: Int? = null,
    val targetRepsMax: Int? = null,
    val restSeconds: Int? = null,
)

enum class ToggleSetResult {
    COMPLETED,
    UNCOMPLETED,
    MISSING_LOAD,
    MISSING_REPS,
}

data class FinishWorkoutResult(
    val workoutId: String? = null,
    val error: String? = null,
)

data class ActiveWorkoutUiState(
    val hydrated: Boolean = false,
    val storedWorkout: ActiveWorkout? = null,
    val currentUserId: String? = null,
    val ghost: Map<String, List<PreviousSet>> = emptyMap(),
    val restTimer: RestTimerState? = null,
    val restPreset: Int = ActiveWorkoutStore.DEFAULT_REST_SECONDS,
    val restJustFinished: Boolean = false,
) {
    val workout: ActiveWorkout?
        get() = storedWorkout?.takeIf { !currentUserId.isNullOrBlank() && it.userId == currentUserId }
}

class ActiveWorkoutViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RepLensApp
    private val store get() = app.workoutStore
    private val haptics get() = app.haptics

    private val _state = MutableStateFlow(ActiveWorkoutUiState())
    val state: StateFlow<ActiveWorkoutUiState> = _state.asStateFlow()

    private val requestedGhostIds = HashSet<String>()
    private var restTimerJob: Job? = null
    private var restFlashJob: Job? = null

    init {
        viewModelScope.launch {
            val hydrated = store.hydrate()
            _state.update {
                it.copy(
                    hydrated = true,
                    storedWorkout = hydrated.workout,
                    restTimer = hydrated.restTimer,
                    restPreset = hydrated.restPresetSeconds,
                )
            }
            scheduleRestTimerExpiration(hydrated.restTimer)
            fetchMissingGhostData()
        }
    }

    fun bindCurrentUser(userId: String?) {
        if (_state.value.currentUserId == userId) return
        _state.update { it.copy(currentUserId = userId) }
        fetchMissingGhostData()
    }

    private fun emptySet(load: String = "") = ActiveSet(
        key = Formatters.generateKey(),
        load = load,
        reps = "",
        rir = "",
        isWarmup = false,
        isCompleted = false,
    )

    private fun persistWorkout(next: ActiveWorkout?) {
        _state.update { it.copy(storedWorkout = next) }
        viewModelScope.launch { store.saveWorkout(next) }
        if (next != null) fetchMissingGhostData()
    }

    private fun persistRestTimer(next: RestTimerState?) {
        _state.update { it.copy(restTimer = next) }
        viewModelScope.launch { store.saveRestTimer(next) }
        scheduleRestTimerExpiration(next)
    }

    private fun scheduleRestTimerExpiration(timer: RestTimerState?) {
        restTimerJob?.cancel()
        if (timer == null) return
        restTimerJob = viewModelScope.launch {
            val remaining = timer.endsAt - System.currentTimeMillis()
            if (remaining > 0) delay(remaining)
            _state.update { it.copy(restTimer = null, restJustFinished = true) }
            store.saveRestTimer(null)
            haptics.restFinished()

            restFlashJob?.cancel()
            restFlashJob = viewModelScope.launch {
                delay(3_500)
                _state.update { it.copy(restJustFinished = false) }
            }
        }
    }

    private fun fetchMissingGhostData() {
        val current = _state.value.workout ?: return
        val ids = current.exercises.map { it.exercise.id }.distinct()
        val missing = ids.filter { it.isNotBlank() && it !in requestedGhostIds }
        if (missing.isEmpty()) return
        requestedGhostIds.addAll(missing)

        viewModelScope.launch {
            try {
                val rows = RepLensRepository.getPreviousSets(missing)
                val grouped = HashMap<String, MutableList<PreviousSet>>()
                for (id in missing) grouped[id] = mutableListOf()
                for (row in rows) {
                    grouped.getOrPut(row.exerciseId) { mutableListOf() }.add(row)
                }
                _state.update { prev ->
                    prev.copy(ghost = prev.ghost + grouped)
                }
            } catch (_: Exception) {
                requestedGhostIds.removeAll(missing.toSet())
            }
        }
    }

    /* ---------------------------- Workout Actions ------------------------- */

    fun startWorkout(name: String, templateId: String? = null, seeds: List<StartExerciseSeed>) {
        val userId = _state.value.currentUserId ?: return
        val next = ActiveWorkout(
            version = 1,
            userId = userId,
            name = name,
            templateId = templateId,
            startedAt = Instant.now().toString(),
            notes = "",
            exercises = seeds.map { seed ->
                ActiveExercise(
                    key = Formatters.generateKey(),
                    exercise = seed.exercise,
                    sets = List(seed.sets.coerceAtLeast(1)) { emptySet() },
                    targetRepsMin = seed.targetRepsMin,
                    targetRepsMax = seed.targetRepsMax,
                    restSeconds = seed.restSeconds,
                )
            },
        )
        _state.update { it.copy(restJustFinished = false) }
        persistRestTimer(null)
        persistWorkout(next)
    }

    fun discardWorkout() {
        _state.update { it.copy(restJustFinished = false) }
        persistRestTimer(null)
        persistWorkout(null)
    }

    fun renameWorkout(name: String) {
        val current = _state.value.workout ?: return
        persistWorkout(current.copy(name = name))
    }

    fun setNotes(notes: String) {
        val current = _state.value.workout ?: return
        persistWorkout(current.copy(notes = notes))
    }

    fun addExercises(picked: List<Exercise>) {
        val current = _state.value.workout ?: return
        val ghostMap = _state.value.ghost
        val appended = picked.map { ex ->
            val prevCount = ghostMap[ex.id]?.size ?: 0
            ActiveExercise(
                key = Formatters.generateKey(),
                exercise = ex,
                sets = List(if (prevCount > 0) prevCount else 3) { emptySet() },
            )
        }
        persistWorkout(current.copy(exercises = current.exercises + appended))
    }

    fun removeExercise(exerciseKey: String) {
        val current = _state.value.workout ?: return
        persistWorkout(current.copy(exercises = current.exercises.filterNot { it.key == exerciseKey }))
    }

    fun moveExercise(exerciseKey: String, direction: Int) {
        val current = _state.value.workout ?: return
        val idx = current.exercises.indexOfFirst { it.key == exerciseKey }
        val target = idx + direction
        if (idx !in current.exercises.indices || target !in current.exercises.indices) return
        val list = current.exercises.toMutableList()
        val tmp = list[idx]
        list[idx] = list[target]
        list[target] = tmp
        persistWorkout(current.copy(exercises = list))
    }

    fun addSet(exerciseKey: String) {
        val current = _state.value.workout ?: return
        persistWorkout(
            current.copy(
                exercises = current.exercises.map { ex ->
                    if (ex.key != exerciseKey) return@map ex
                    val last = ex.sets.lastOrNull()
                    val carryLoad = if (last != null && !last.isWarmup) last.load else ""
                    ex.copy(sets = ex.sets + emptySet(carryLoad))
                },
            ),
        )
    }

    fun removeSet(exerciseKey: String, setKey: String) {
        val current = _state.value.workout ?: return
        persistWorkout(
            current.copy(
                exercises = current.exercises.map { ex ->
                    if (ex.key != exerciseKey) ex else ex.copy(sets = ex.sets.filterNot { it.key == setKey })
                },
            ),
        )
    }

    fun updateSet(
        exerciseKey: String,
        setKey: String,
        load: String? = null,
        reps: String? = null,
        rir: String? = null,
        isWarmup: Boolean? = null,
        isCompleted: Boolean? = null,
    ) {
        val current = _state.value.workout ?: return
        persistWorkout(
            current.copy(
                exercises = current.exercises.map { ex ->
                    if (ex.key != exerciseKey) return@map ex
                    ex.copy(
                        sets = ex.sets.map { s ->
                            if (s.key != setKey) return@map s
                            s.copy(
                                load = load ?: s.load,
                                reps = reps ?: s.reps,
                                rir = rir ?: s.rir,
                                isWarmup = isWarmup ?: s.isWarmup,
                                isCompleted = isCompleted ?: s.isCompleted,
                            )
                        },
                    )
                },
            ),
        )
    }

    fun toggleSetCompleted(exerciseKey: String, setKey: String): ToggleSetResult {
        val current = _state.value.workout ?: return ToggleSetResult.UNCOMPLETED
        val ex = current.exercises.firstOrNull { it.key == exerciseKey } ?: return ToggleSetResult.UNCOMPLETED
        val setIdx = ex.sets.indexOfFirst { it.key == setKey }
        if (setIdx < 0) return ToggleSetResult.UNCOMPLETED
        val set = ex.sets[setIdx]

        if (set.isCompleted) {
            updateSet(exerciseKey, setKey, isCompleted = false)
            return ToggleSetResult.UNCOMPLETED
        }

        val prevList = _state.value.ghost[ex.exercise.id].orEmpty()
        val prev = prevList.firstOrNull { it.setOrder == setIdx + 1 } ?: prevList.getOrNull(setIdx)

        var loadText = set.load
        var repsText = set.reps
        if (loadText.isBlank() && prev?.loadValue != null) {
            loadText = Formatters.toEditableInput(prev.loadValue)
        }
        if (repsText.isBlank()) {
            if (prev?.reps != null) {
                repsText = prev.reps.toString()
            } else if (ex.targetRepsMin != null) {
                repsText = ex.targetRepsMin.toString()
            }
        }

        if (ex.exercise.loadUnit != LoadUnit.BW_PLUS && Formatters.parseDecimal(loadText) == null) {
            return ToggleSetResult.MISSING_LOAD
        }
        if (Formatters.parseInteger(repsText) == null) {
            return ToggleSetResult.MISSING_REPS
        }

        updateSet(
            exerciseKey = exerciseKey,
            setKey = setKey,
            load = loadText,
            reps = repsText,
            isCompleted = true,
        )
        startRest(ex.restSeconds)
        return ToggleSetResult.COMPLETED
    }

    suspend fun finishWorkout(): FinishWorkoutResult {
        val current = _state.value.workout
            ?: return FinishWorkoutResult(error = "Brak aktywnego treningu.")

        val pendingRows = ArrayList<WorkoutSetInsertDto>()
        current.exercises.forEachIndexed { exIdx, ex ->
            var setOrder = 0
            for (set in ex.sets) {
                if (!set.isCompleted) continue
                setOrder += 1
                val parsedLoad = Formatters.parseDecimal(set.load)
                pendingRows += WorkoutSetInsertDto(
                    userId = current.userId,
                    workoutId = "",
                    exerciseId = ex.exercise.id,
                    exerciseOrder = exIdx,
                    setOrder = setOrder,
                    loadValue = parsedLoad ?: if (ex.exercise.loadUnit == LoadUnit.BW_PLUS) 0.0 else null,
                    reps = Formatters.parseInteger(set.reps),
                    rir = Formatters.parseInteger(set.rir),
                    isWarmup = set.isWarmup,
                    isCompleted = true,
                )
            }
        }

        if (pendingRows.isEmpty()) {
            return FinishWorkoutResult(error = "Odhacz co najmniej jedną serię, aby zapisać trening.")
        }

        val workoutDto = WorkoutInsertDto(
            userId = current.userId,
            templateId = current.templateId,
            name = current.name.trim().ifEmpty { "Trening" },
            startedAt = current.startedAt,
            finishedAt = Instant.now().toString(),
            notes = current.notes.trim().ifEmpty { null },
        )

        return try {
            val savedId = RepLensRepository.insertCompletedWorkout(workoutDto) { workoutId ->
                pendingRows.map { it.copy(workoutId = workoutId) }
            }
            requestedGhostIds.clear()
            _state.update { it.copy(ghost = emptyMap(), restJustFinished = false) }
            persistRestTimer(null)
            persistWorkout(null)
            FinishWorkoutResult(workoutId = savedId)
        } catch (e: Exception) {
            FinishWorkoutResult(error = SupabaseModule.describeError(e))
        }
    }

    /* ----------------------------- Rest Timer ----------------------------- */

    fun startRest(seconds: Int? = null) {
        val duration = (seconds ?: _state.value.restPreset).coerceAtLeast(5)
        restFlashJob?.cancel()
        _state.update { it.copy(restJustFinished = false) }
        persistRestTimer(
            RestTimerState(
                endsAt = System.currentTimeMillis() + duration * 1000L,
                duration = duration,
            ),
        )
    }

    fun adjustRest(deltaSeconds: Int) {
        val cur = _state.value.restTimer ?: return
        val nextEndsAt = cur.endsAt + deltaSeconds * 1000L
        if (nextEndsAt <= System.currentTimeMillis() + 1000L) {
            skipRest()
            return
        }
        persistRestTimer(
            RestTimerState(
                endsAt = nextEndsAt,
                duration = (cur.duration + deltaSeconds).coerceAtLeast(1),
            ),
        )
    }

    fun skipRest() {
        restFlashJob?.cancel()
        _state.update { it.copy(restJustFinished = false) }
        persistRestTimer(null)
    }

    fun setRestPreset(seconds: Int) {
        _state.update { it.copy(restPreset = seconds) }
        viewModelScope.launch { store.saveRestPreset(seconds) }
        if (_state.value.restTimer != null) {
            persistRestTimer(
                RestTimerState(
                    endsAt = System.currentTimeMillis() + seconds * 1000L,
                    duration = seconds,
                ),
            )
        }
    }
}
