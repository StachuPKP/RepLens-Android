package com.local.replens.core

data class MuscleGroup(
    val id: String,
    val label: String,
    val muscles: List<String>,
)

object Muscles {
    val MUSCLE_LABELS: LinkedHashMap<String, String> = linkedMapOf(
        "chest" to "Klatka",
        "front_delts" to "Przedni akton barków",
        "side_delts" to "Boczny akton barków",
        "rear_delts" to "Tylny akton barków",
        "lats" to "Najszersze grzbietu",
        "upper_back" to "Górne plecy",
        "traps" to "Czworoboczne (kaptury)",
        "lower_back" to "Prostowniki grzbietu",
        "biceps" to "Biceps",
        "triceps" to "Triceps",
        "forearms" to "Przedramiona",
        "quads" to "Czworogłowe ud",
        "hamstrings" to "Dwugłowe ud",
        "glutes" to "Pośladki",
        "calves" to "Łydki",
        "adductors" to "Przywodziciele",
        "abs" to "Brzuch",
        "obliques" to "Skośne brzucha",
    )

    val ALL_MUSCLES: List<String> = MUSCLE_LABELS.keys.toList()

    val MUSCLE_GROUPS: List<MuscleGroup> = listOf(
        MuscleGroup("chest", "Klatka", listOf("chest")),
        MuscleGroup("back", "Plecy", listOf("lats", "upper_back", "traps", "lower_back")),
        MuscleGroup("shoulders", "Barki", listOf("front_delts", "side_delts", "rear_delts")),
        MuscleGroup("biceps", "Biceps", listOf("biceps", "forearms")),
        MuscleGroup("triceps", "Triceps", listOf("triceps")),
        MuscleGroup("legs", "Nogi", listOf("quads", "hamstrings", "glutes", "calves", "adductors")),
        MuscleGroup("core", "Brzuch", listOf("abs", "obliques")),
    )

    fun muscleLabel(id: String): String = MUSCLE_LABELS[id] ?: id

    fun primaryGroupLabel(primary: List<String>): String {
        val first = primary.firstOrNull() ?: return "Inne"
        return MUSCLE_GROUPS.firstOrNull { first in it.muscles }?.label ?: "Inne"
    }
}
