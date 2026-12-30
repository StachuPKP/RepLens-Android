package com.local.replens.ui.screens.diet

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
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.AiMealSuggestion
import com.local.replens.data.model.DietaryPreferences
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.MacroTotals
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.MealSource
import com.local.replens.data.network.AiNutritionApi
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

private val ADVISOR_CHIPS = listOf(
    "Na szybko (<15 min)",
    "Wysokobiałkowe",
    "Na słodko",
    "Na słono",
    "Air Fryer",
    "Bez gotowania",
    "Obiad",
    "Przekąska",
)

private val TIME_LIMITS: List<Pair<String, Int?>> = listOf(
    "Do 10 min" to 10,
    "Do 15 min" to 15,
    "Do 30 min" to 30,
    "Dowolny czas" to null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMealAdvisorSheet(
    visible: Boolean,
    userId: String?,
    targetDate: LocalDate,
    remaining: MacroTotals,
    dietaryPreferences: DietaryPreferences,
    onClose: () -> Unit,
    onMealLogged: () -> Unit,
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
        val scope = rememberCoroutineScope()

        var overrideOpen by remember { mutableStateOf(false) }
        var customKcal by remember { mutableStateOf(max(150, remaining.kcal.roundToInt()).toString()) }
        var customProtein by remember { mutableStateOf(max(0, remaining.protein.roundToInt()).toString()) }

        var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
        var maxMinutes by remember { mutableStateOf<Int?>(null) }
        var cravingText by remember { mutableStateOf("") }

        var loading by remember { mutableStateOf(false) }
        var suggestions by remember { mutableStateOf<List<AiMealSuggestion>>(emptyList()) }
        var expandedIndex by remember { mutableStateOf<Int?>(0) }
        var loggedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var favoritedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
        var busyIndex by remember { mutableStateOf<Int?>(null) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val effectiveRemaining = if (overrideOpen) {
            MacroTotals(
                kcal = (Formatters.parseInteger(customKcal) ?: max(150, remaining.kcal.roundToInt())).toDouble(),
                protein = (Formatters.parseInteger(customProtein) ?: max(0, remaining.protein.roundToInt())).toDouble(),
                carbs = max(0.0, remaining.carbs),
                fat = max(0.0, remaining.fat),
            )
        } else {
            remaining
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RepLensColors.Bg)
                .safeStatusBarsPadding()
                .safeNavigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Na co masz dziś ochotę?", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                    Text("3 propozycje Gemini AI dopasowane do Twoich makro", fontSize = 12.sp, color = RepLensColors.TextDim)
                }
                RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = onClose)
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                // Remaining macro budget card
                RepLensCard(
                    containerColor = RepLensColors.Accent.copy(alpha = 0.11f),
                    borderColor = RepLensColors.Accent.copy(alpha = 0.35f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (overrideOpen) "RĘCZNY BUDŻET POSIŁKU" else "POZOSTAŁO NA DZIŚ",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                            Text(
                                text = "${effectiveRemaining.kcal.roundToInt()} kcal · " +
                                    "B: ${effectiveRemaining.protein.roundToInt()}g · " +
                                    "W: ${effectiveRemaining.carbs.roundToInt()}g · " +
                                    "T: ${effectiveRemaining.fat.roundToInt()}g",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .clickable {
                                    haptics?.selection()
                                    overrideOpen = !overrideOpen
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (overrideOpen) "Auto" else "Nadpisz",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                        }
                    }

                    if (overrideOpen) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("Limit kcal posiłku", fontSize = 11.sp, color = RepLensColors.TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                        .padding(horizontal = 12.dp),
                                ) {
                                    RepLensBareInput(
                                        value = customKcal,
                                        onValueChange = { customKcal = Formatters.sanitizeIntegerInput(it, 4) },
                                        placeholder = "600",
                                        fontWeight = FontWeight.ExtraBold,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Cel białka (g)", fontSize = 11.sp, color = RepLensColors.TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp))
                                        .padding(horizontal = 12.dp),
                                ) {
                                    RepLensBareInput(
                                        value = customProtein,
                                        onValueChange = { customProtein = Formatters.sanitizeIntegerInput(it, 3) },
                                        placeholder = "45",
                                        fontWeight = FontWeight.ExtraBold,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    val exclusions = dietaryPreferences.allergies + dietaryPreferences.dislikedFoods
                    if (exclusions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Aktywne wykluczenia AI: ${exclusions.joinToString(", ")}",
                            fontSize = 12.sp,
                            color = RepLensColors.TextSecondary,
                        )
                    }
                }

                // Quick filter chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SZYBKIE FILTRY", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.TextDim)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (chip in ADVISOR_CHIPS) {
                            val selected = chip in selectedTags
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) RepLensColors.Accent else RepLensColors.Surface)
                                    .border(
                                        1.dp,
                                        if (selected) RepLensColors.Accent else RepLensColors.Line,
                                        CircleShape,
                                    )
                                    .clickable {
                                        haptics?.selection()
                                        selectedTags = if (selected) selectedTags - chip else selectedTags + chip
                                        if (!selected && chip == "Na szybko (<15 min)" && maxMinutes == null) {
                                            maxMinutes = 15
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = chip,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) Color.Black else RepLensColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                // Prep time filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MAKSYMALNY CZAS PRZYGOTOWANIA", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.TextDim)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((label, mins) in TIME_LIMITS) {
                            val active = maxMinutes == mins
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (active) RepLensColors.TextSecondary else RepLensColors.Surface)
                                    .border(
                                        1.dp,
                                        if (active) RepLensColors.TextSecondary else RepLensColors.Line,
                                        RoundedCornerShape(11.dp),
                                    )
                                    .clickable {
                                        haptics?.selection()
                                        maxMinutes = mins
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (active) Color.Black else RepLensColors.TextMuted,
                                )
                            }
                        }
                    }
                }

                RepLensInput(
                    value = cravingText,
                    onValueChange = { cravingText = it },
                    label = "Twoja zachcianka lub składniki z lodówki (opcjonalnie)",
                    placeholder = "np. coś z tortillą i kurczakiem, albo: mam skyr, jajka i borówki",
                )

                errorMessage?.let { ErrorBanner(it) }

                RepLensButton(
                    title = when {
                        loading -> "Układam 3 propozycje…"
                        suggestions.isNotEmpty() -> "Wygeneruj nowe 3 propozycje"
                        else -> "Zaproponuj 3 posiłki"
                    },
                    size = ButtonSize.LG,
                    icon = Icons.Default.AutoAwesome,
                    loading = loading,
                    onClick = {
                        errorMessage = null
                        haptics?.impactLight()
                        loading = true
                        scope.launch {
                            try {
                                val effectiveMax = maxMinutes
                                    ?: if ("Na szybko (<15 min)" in selectedTags) 15 else null
                                val res = AiNutritionApi.suggestMeals(
                                    remaining = effectiveRemaining,
                                    cravingText = cravingText.trim().ifEmpty { null },
                                    tags = selectedTags,
                                    maxMinutes = effectiveMax,
                                    dietaryPreferences = dietaryPreferences,
                                )
                                suggestions = res
                                expandedIndex = 0
                                loggedIndices = emptySet()
                                favoritedIndices = emptySet()
                                haptics?.success()
                            } catch (e: Exception) {
                                haptics?.warning()
                                errorMessage = SupabaseModule.describeError(e)
                            } finally {
                                loading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // 3 Suggestion Cards
                suggestions.forEachIndexed { idx, item ->
                    val expanded = expandedIndex == idx
                    val isLogged = idx in loggedIndices
                    val isFavorited = idx in favoritedIndices

                    RepLensCard {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RepLensBadge("Opcja ${idx + 1}", tone = BadgeTone.ACCENT)
                                    Spacer(Modifier.width(7.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(RepLensColors.Surface2)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = RepLensColors.TextMuted, modifier = Modifier.size(11.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("${item.prepTimeMin} min", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextSecondary)
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(item.name, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(RepLensColors.Surface2)
                                    .clickable(enabled = !isFavorited && userId != null) {
                                        val uid = userId ?: return@clickable
                                        scope.launch {
                                            try {
                                                RepLensRepository.insertFavoriteMeal(
                                                    FavoriteMealInsertDto(
                                                        userId = uid,
                                                        name = item.name,
                                                        source = MealSource.AI_SUGGESTION,
                                                        kcal = AnalyticsEngine.roundMacro(item.kcal),
                                                        protein = AnalyticsEngine.roundMacro(item.protein),
                                                        carbs = AnalyticsEngine.roundMacro(item.carbs),
                                                        fat = AnalyticsEngine.roundMacro(item.fat),
                                                        aiNotes = "Składniki: ${item.ingredients.joinToString(", ")}\nPrzepis: ${item.steps.joinToString(" ")}",
                                                    ),
                                                )
                                                haptics?.success()
                                                favoritedIndices = favoritedIndices + idx
                                            } catch (e: Exception) {
                                                haptics?.warning()
                                                errorMessage = SupabaseModule.describeError(e)
                                            }
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Zapisz w ulubionych",
                                    tint = if (isFavorited) RepLensColors.Accent else RepLensColors.TextMuted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "${item.kcal.roundToInt()} kcal",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                Text("B: ${Formatters.formatNumber(item.protein, 1)}g", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                Text("W: ${Formatters.formatNumber(item.carbs, 1)}g", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextSecondary)
                                Text("T: ${Formatters.formatNumber(item.fat, 1)}g", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextMuted)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(item.whyItFits, fontSize = 12.sp, color = RepLensColors.TextSecondary)

                        Spacer(Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RepLensColors.Surface2)
                                .clickable {
                                    haptics?.selection()
                                    expandedIndex = if (expanded) null else idx
                                }
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "Składniki (${item.ingredients.size}) i przepis (${item.steps.size} kroki)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepLensColors.Text,
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = if (expanded) RepLensColors.Accent else RepLensColors.TextMuted,
                            )
                        }

                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(13.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("SKŁADNIKI", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                                    for (ing in item.ingredients) {
                                        Text("• $ing", fontSize = 12.sp, color = RepLensColors.Text)
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("PRZYGOTOWANIE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                                    item.steps.forEachIndexed { sIdx, step ->
                                        Text("${sIdx + 1}. $step", fontSize = 12.sp, color = RepLensColors.TextSecondary)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        RepLensButton(
                            title = if (isLogged) "Dodano do dziennika ✓" else "Zjadłem to (+ Dodaj na dziś)",
                            variant = if (isLogged) ButtonVariant.SECONDARY else ButtonVariant.PRIMARY,
                            icon = if (isLogged) Icons.Default.Check else Icons.Default.Add,
                            enabled = !isLogged,
                            loading = busyIndex == idx,
                            onClick = {
                                val uid = userId ?: return@RepLensButton
                                busyIndex = idx
                                scope.launch {
                                    try {
                                        RepLensRepository.insertMeal(
                                            MealInsertDto(
                                                userId = uid,
                                                eatenAt = Formatters.buildEatenAtForDate(targetDate),
                                                name = item.name,
                                                source = MealSource.AI_SUGGESTION,
                                                kcal = AnalyticsEngine.roundMacro(item.kcal),
                                                protein = AnalyticsEngine.roundMacro(item.protein),
                                                carbs = AnalyticsEngine.roundMacro(item.carbs),
                                                fat = AnalyticsEngine.roundMacro(item.fat),
                                                rawInput = cravingText.trim().ifEmpty { selectedTags.joinToString(", ").ifEmpty { null } },
                                                aiNotes = "${item.whyItFits}\nSkładniki: ${item.ingredients.joinToString(", ")}",
                                            ),
                                        )
                                        haptics?.success()
                                        loggedIndices = loggedIndices + idx
                                        onMealLogged()
                                    } catch (e: Exception) {
                                        haptics?.warning()
                                        errorMessage = SupabaseModule.describeError(e)
                                    } finally {
                                        busyIndex = null
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
