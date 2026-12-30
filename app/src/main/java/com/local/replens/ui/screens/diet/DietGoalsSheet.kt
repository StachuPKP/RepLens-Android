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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.DietaryPreferences
import com.local.replens.data.model.UserProfile
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val KITCHEN_EQUIPMENT_OPTIONS = listOf(
    "Air Fryer",
    "Piekarnik",
    "Blender",
    "Mikrofala",
    "Opiekacz / Toster",
    "Patelnia grillowa",
)

private val COMMON_ALLERGY_PRESETS = listOf(
    "Laktoza",
    "Gluten",
    "Orzechy",
    "Jajka",
    "Soja",
    "Ryby i owoce morza",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DietGoalsSheet(
    visible: Boolean,
    userId: String?,
    profile: UserProfile?,
    onClose: () -> Unit,
    onSaved: () -> Unit,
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

        val initialTargets = remember(profile) { AnalyticsEngine.resolveMacroTargets(profile) }
        val initialPrefs = remember(profile) { profile?.dietaryPreferences ?: DietaryPreferences() }

        var kcal by remember { mutableStateOf(initialTargets.kcal.roundToInt().toString()) }
        var protein by remember { mutableStateOf(initialTargets.protein.roundToInt().toString()) }
        var carbs by remember { mutableStateOf(initialTargets.carbs.roundToInt().toString()) }
        var fat by remember { mutableStateOf(initialTargets.fat.roundToInt().toString()) }

        var dislikedFoods by remember { mutableStateOf(initialPrefs.dislikedFoods) }
        var dislikedInput by remember { mutableStateOf("") }
        var allergies by remember { mutableStateOf(initialPrefs.allergies) }
        var allergyInput by remember { mutableStateOf("") }
        var equipment by remember { mutableStateOf(initialPrefs.kitchenEquipment) }
        var dietNotes by remember { mutableStateOf(initialPrefs.dietNotes) }

        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val computedKcal = (Formatters.parseInteger(protein) ?: 0) * 4 +
            (Formatters.parseInteger(carbs) ?: 0) * 4 +
            (Formatters.parseInteger(fat) ?: 0) * 9

        fun mergeTokens(raw: String, current: List<String>): List<String> {
            val parts = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) return current
            val lower = current.map { it.lowercase() }.toMutableSet()
            val out = current.toMutableList()
            for (p in parts) {
                if (lower.add(p.lowercase())) out.add(p)
            }
            return out
        }

        fun toggleCaseInsensitive(item: String, current: List<String>): List<String> {
            val exists = current.any { it.equals(item, ignoreCase = true) }
            return if (exists) current.filterNot { it.equals(item, ignoreCase = true) } else current + item
        }

        fun handleSave() {
            errorMessage = null
            val uid = userId ?: return
            val kcalVal = Formatters.parseInteger(kcal)
            if (kcalVal == null || kcalVal !in 500..10_000) {
                haptics?.warning()
                errorMessage = "Podaj realistyczny dzienny cel kalorii (500–10 000 kcal)."
                return
            }

            val finalDisliked = mergeTokens(dislikedInput, dislikedFoods)
            val finalAllergies = mergeTokens(allergyInput, allergies)

            saving = true
            scope.launch {
                try {
                    RepLensRepository.saveDietTargetsAndPreferences(
                        userId = uid,
                        kcalTarget = kcalVal,
                        proteinTarget = Formatters.parseInteger(protein) ?: 0,
                        carbsTarget = Formatters.parseInteger(carbs) ?: 0,
                        fatTarget = Formatters.parseInteger(fat) ?: 0,
                        preferences = DietaryPreferences(
                            dislikedFoods = finalDisliked,
                            allergies = finalAllergies,
                            kitchenEquipment = equipment,
                            dietNotes = dietNotes.trim(),
                        ),
                    )
                    haptics?.success()
                    onSaved()
                    onClose()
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
                    Text("Cele i Preferencje AI", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                    Text("Dzienne makro oraz wytyczne dla doradcy Gemini", fontSize = 12.sp, color = RepLensColors.TextDim)
                }
                Spacer(Modifier.width(12.dp))
                RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = onClose)
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                // Daily Macros
                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Dzienne cele makroskładników",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                .clickable {
                                    haptics?.selection()
                                    if (computedKcal > 0) kcal = computedKcal.toString()
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Z makro: $computedKcal kcal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    RepLensInput(
                        value = kcal,
                        onValueChange = { kcal = Formatters.sanitizeIntegerInput(it, 5) },
                        label = "Kalorie (kcal)",
                        placeholder = "2400",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("Białko (g)", protein) { v: String -> protein = Formatters.sanitizeIntegerInput(v, 3) },
                            Triple("Węgle (g)", carbs) { v: String -> carbs = Formatters.sanitizeIntegerInput(v, 4) },
                            Triple("Tłuszcze (g)", fat) { v: String -> fat = Formatters.sanitizeIntegerInput(v, 3) },
                        ).forEach { (lbl, curVal, setter) ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextMuted)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(14.dp)),
                                ) {
                                    RepLensBareInput(
                                        value = curVal,
                                        onValueChange = setter,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Kitchen equipment
                RepLensCard {
                    Text("Sprzęt kuchenny", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                    Text("AI dopasuje przepisy do urządzeń, które masz pod ręką", fontSize = 12.sp, color = RepLensColors.TextDim)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (eq in KITCHEN_EQUIPMENT_OPTIONS) {
                            val selected = equipment.any { it.equals(eq, ignoreCase = true) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                    .border(
                                        1.dp,
                                        if (selected) RepLensColors.Accent else RepLensColors.Line,
                                        RoundedCornerShape(11.dp),
                                    )
                                    .clickable {
                                        haptics?.selection()
                                        equipment = toggleCaseInsensitive(eq, equipment)
                                    }
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = eq,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) Color.Black else RepLensColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                // Allergies
                RepLensCard {
                    Text("Alergie i wykluczenia", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                    Text("Doradca AI bezwzględnie pominie wybrane składniki", fontSize = 12.sp, color = RepLensColors.TextDim)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (preset in COMMON_ALLERGY_PRESETS) {
                            val active = allergies.any { it.equals(preset, ignoreCase = true) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (active) RepLensColors.Danger.copy(alpha = 0.2f) else RepLensColors.SurfaceDeep,
                                    )
                                    .border(
                                        1.dp,
                                        if (active) RepLensColors.Danger else RepLensColors.Line,
                                        RoundedCornerShape(11.dp),
                                    )
                                    .clickable {
                                        haptics?.selection()
                                        allergies = toggleCaseInsensitive(preset, allergies)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color(0xFFFCA5A5) else RepLensColors.TextMuted,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp),
                        ) {
                            RepLensBareInput(
                                value = allergyInput,
                                onValueChange = { allergyInput = it },
                                placeholder = "Inna alergia (np. seler)…",
                                fontSize = 14.sp,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        haptics?.selection()
                                        allergies = mergeTokens(allergyInput, allergies)
                                        allergyInput = ""
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RepLensColors.Surface2)
                                .clickable {
                                    haptics?.selection()
                                    allergies = mergeTokens(allergyInput, allergies)
                                    allergyInput = ""
                                },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Dodaj", tint = RepLensColors.Accent)
                        }
                    }

                    if (allergies.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (item in allergies) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RepLensColors.Danger.copy(alpha = 0.16f))
                                        .clickable {
                                            haptics?.selection()
                                            allergies = toggleCaseInsensitive(item, allergies)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                ) {
                                    Text(item, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFCA5A5))
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.Close, contentDescription = null, tint = RepLensColors.Danger, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                // Disliked foods
                RepLensCard {
                    Text("Nielubiane produkty", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                    Text("Wpisz czego nie lubisz jeść (np. oliwki, wątróbka, rodzynki)", fontSize = 12.sp, color = RepLensColors.TextDim)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp),
                        ) {
                            RepLensBareInput(
                                value = dislikedInput,
                                onValueChange = { dislikedInput = it },
                                placeholder = "Dodaj produkt i kliknij +",
                                fontSize = 14.sp,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        haptics?.selection()
                                        dislikedFoods = mergeTokens(dislikedInput, dislikedFoods)
                                        dislikedInput = ""
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RepLensColors.Surface2)
                                .clickable {
                                    haptics?.selection()
                                    dislikedFoods = mergeTokens(dislikedInput, dislikedFoods)
                                    dislikedInput = ""
                                },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Dodaj", tint = RepLensColors.Accent)
                        }
                    }

                    if (dislikedFoods.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (item in dislikedFoods) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RepLensColors.Surface2)
                                        .clickable {
                                            haptics?.selection()
                                            dislikedFoods = toggleCaseInsensitive(item, dislikedFoods)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                ) {
                                    Text(item, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.Text)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.Close, contentDescription = null, tint = RepLensColors.TextMuted, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                RepLensInput(
                    value = dietNotes,
                    onValueChange = { dietNotes = it },
                    label = "Notatki żywieniowe dla AI (opcjonalnie)",
                    placeholder = "np. Lubię kuchnię włoską, kupuję głównie w Lidlu, jem 4 posiłki dziennie",
                    multiline = true,
                )

                errorMessage?.let { ErrorBanner(it) }

                RepLensButton(
                    title = "Zapisz cele i preferencje",
                    size = ButtonSize.LG,
                    loading = saving,
                    onClick = ::handleSave,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
