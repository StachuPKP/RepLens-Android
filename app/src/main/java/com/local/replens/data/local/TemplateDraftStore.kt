package com.local.replens.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.local.replens.data.model.Exercise
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.templateDraftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "replens_template_drafts",
)

@Serializable
data class TemplateDraftItem(
    val key: String,
    val exercise: Exercise,
    val targetSets: Int = 3,
    val repsMin: String = "8",
    val repsMax: String = "12",
    val restSeconds: Int? = null,
)

@Serializable
data class TemplateDraft(
    val name: String = "",
    val notes: String = "",
    val items: List<TemplateDraftItem> = emptyList(),
) {
    val isEmpty: Boolean get() = name.isBlank() && notes.isBlank() && items.isEmpty()
}

/**
 * Persists unsaved template editor drafts on disk so that switching apps, the system
 * killing the process in background, or a transient auth refresh never loses user work.
 * Drafts are keyed per user and per template (`new` for a not-yet-saved plan).
 */
class TemplateDraftStore(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun key(userId: String, templateId: String?) =
        stringPreferencesKey("draft.v1.$userId.${templateId?.ifBlank { null } ?: "new"}")

    suspend fun load(userId: String, templateId: String?): TemplateDraft? {
        val raw = runCatching { appContext.templateDraftDataStore.data.first()[key(userId, templateId)] }
            .getOrNull() ?: return null
        return runCatching { json.decodeFromString(TemplateDraft.serializer(), raw) }.getOrNull()
    }

    suspend fun save(userId: String, templateId: String?, draft: TemplateDraft) {
        runCatching {
            appContext.templateDraftDataStore.edit { prefs ->
                prefs[key(userId, templateId)] = json.encodeToString(TemplateDraft.serializer(), draft)
            }
        }
    }

    suspend fun clear(userId: String, templateId: String?) {
        runCatching {
            appContext.templateDraftDataStore.edit { prefs -> prefs.remove(key(userId, templateId)) }
        }
    }
}
