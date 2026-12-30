package com.local.replens.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.RestTimerState
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.workoutDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "replens_active_workout_store",
)

data class HydratedWorkoutState(
    val workout: ActiveWorkout?,
    val restTimer: RestTimerState?,
    val restPresetSeconds: Int,
)

class ActiveWorkoutStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun hydrate(): HydratedWorkoutState {
        val prefs = runCatching { context.workoutDataStore.data.first() }.getOrNull()
        val workout = prefs?.get(KEY_WORKOUT)?.let { raw ->
            runCatching { json.decodeFromString(ActiveWorkout.serializer(), raw) }.getOrNull()
        }
        val timer = prefs?.get(KEY_TIMER)?.let { raw ->
            runCatching { json.decodeFromString(RestTimerState.serializer(), raw) }.getOrNull()
        }?.takeIf { it.endsAt > System.currentTimeMillis() }

        val preset = (prefs?.get(KEY_PRESET) ?: DEFAULT_REST_SECONDS).takeIf { it > 0 }
            ?: DEFAULT_REST_SECONDS

        return HydratedWorkoutState(
            workout = workout,
            restTimer = timer,
            restPresetSeconds = preset,
        )
    }

    suspend fun saveWorkout(workout: ActiveWorkout?) {
        runCatching {
            context.workoutDataStore.edit { prefs ->
                if (workout == null) {
                    prefs.remove(KEY_WORKOUT)
                } else {
                    prefs[KEY_WORKOUT] = json.encodeToString(ActiveWorkout.serializer(), workout)
                }
            }
        }
    }

    suspend fun saveRestTimer(timer: RestTimerState?) {
        runCatching {
            context.workoutDataStore.edit { prefs ->
                if (timer == null) {
                    prefs.remove(KEY_TIMER)
                } else {
                    prefs[KEY_TIMER] = json.encodeToString(RestTimerState.serializer(), timer)
                }
            }
        }
    }

    suspend fun saveRestPreset(seconds: Int) {
        runCatching {
            context.workoutDataStore.edit { prefs ->
                prefs[KEY_PRESET] = seconds
            }
        }
    }

    companion object {
        const val DEFAULT_REST_SECONDS = 90
        val REST_PRESETS = listOf(60, 90, 120, 180)

        private val KEY_WORKOUT = stringPreferencesKey("replens.activeWorkout.v1")
        private val KEY_TIMER = stringPreferencesKey("replens.restTimer.v1")
        private val KEY_PRESET = intPreferencesKey("replens.restPreset.v1")
    }
}
