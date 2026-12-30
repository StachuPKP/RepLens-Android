package com.local.replens.ui.screens.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.FavoriteMeal
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.Meal
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.MealSource
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun FavoritesYesterdaySheet(
    visible: Boolean,
    userId: String?,
    targetDate: LocalDate,
    onClose: () -> Unit,
    onChanged: () -> Unit,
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

        var isFavoritesTab by remember { mutableStateOf(true) }
        var favorites by remember { mutableStateOf<List<FavoriteMeal>>(emptyList()) }
        var yesterdayMeals by remember { mutableStateOf<List<Meal>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }

        var addedFavIds by remember { mutableStateOf<Set<String>>(emptySet()) }
        var copiedMealIds by remember { mutableStateOf<Set<String>>(emptySet()) }
        var copyingAll by remember { mutableStateOf(false) }
        var copiedAllDone by remember { mutableStateOf(false) }

        var creatingFav by remember { mutableStateOf(false) }
        var newName by remember { mutableStateOf("") }
        var newKcal by remember { mutableStateOf("") }
        var newProtein by remember { mutableStateOf("") }
        var newCarbs by remember { mutableStateOf("") }
        var newFat by remember { mutableStateOf("") }
        var savingFav by remember { mutableStateOf(false) }

        var deleteFavCandidate by remember { mutableStateOf<FavoriteMeal?>(null) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val yesterdayDate = remember(targetDate) { targetDate.minusDays(1) }

        LaunchedEffect(targetDate) {
            try {
                coroutineScope {
                    val fDef = async { RepLensRepository.getFavoriteMeals() }
                    val yDef = async { RepLensRepository.getMealsForDate(yesterdayDate) }
                    favorites = fDef.await()
                    yesterdayMeals = yDef.await()
                }
            } catch (e: Exception) {
                errorMessage = SupabaseModule.describeError(e)
            } finally {
                loading = false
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
                    Text("Ulubione i Wczoraj", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                    Text("Błyskawiczne logowanie powtarzalnych posiłków", fontSize = 12.sp, color = RepLensColors.TextDim)
                }
                RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = onClose)
            }
            HorizontalDivider(color = RepLensColors.LineSubtle)

            // Segmented switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RepLensColors.Surface)
                    .padding(4.dp),
            ) {
                listOf(
                    true to "Ulubione (${favorites.size})",
                    false to "Wczoraj (${yesterdayMeals.size})",
                ).forEach { (favMode, label) ->
                    val active = isFavoritesTab == favMode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) RepLensColors.Accent else Color.Transparent)
                            .clickable {
                                haptics?.selection()
                                isFavoritesTab = favMode
                            },
                    ) {
                        Icon(
                            imageVector = if (favMode) Icons.Default.FavoriteBorder else Icons.Default.History,
                            contentDescription = null,
                            tint = if (active) Color.Black else RepLensColors.TextMuted,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) Color.Black else RepLensColors.TextMuted,
                        )
                    }
                }
            }

            errorMessage?.let {
                Box(Modifier.padding(horizontal = 16.dp)) { ErrorBanner(it) }
            }

            if (loading) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(color = RepLensColors.Accent)
                }
            } else if (isFavoritesTab) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    if (!creatingFav) {
                        RepLensButton(
                            title = "Utwórz nowy ulubiony posiłek",
                            variant = ButtonVariant.SECONDARY,
                            icon = Icons.Default.Add,
                            onClick = { creatingFav = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        RepLensCard(borderColor = RepLensColors.Accent.copy(alpha = 0.45f)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Nowy szablon 1-Click", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                Text(
                                    text = "Anuluj",
                                    fontSize = 12.sp,
                                    color = RepLensColors.TextMuted,
                                    modifier = Modifier.clickable { creatingFav = false },
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            RepLensInput(
                                value = newName,
                                onValueChange = { newName = it },
                                label = "Nazwa posiłku",
                                placeholder = "np. Owsianka białkowa ze skyrem",
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple("kcal", newKcal) { v: String -> newKcal = Formatters.sanitizeDecimalInput(v) },
                                    Triple("B (g)", newProtein) { v: String -> newProtein = Formatters.sanitizeDecimalInput(v) },
                                    Triple("W (g)", newCarbs) { v: String -> newCarbs = Formatters.sanitizeDecimalInput(v) },
                                    Triple("T (g)", newFat) { v: String -> newFat = Formatters.sanitizeDecimalInput(v) },
                                ).forEach { (lbl, cur, setter) ->
                                    Column(Modifier.weight(1f)) {
                                        Text(lbl, fontSize = 11.sp, color = RepLensColors.TextMuted)
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.SurfaceDeep)
                                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(11.dp)),
                                        ) {
                                            RepLensBareInput(
                                                value = cur,
                                                onValueChange = setter,
                                                placeholder = "0",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            RepLensButton(
                                title = "Zapisz w ulubionych",
                                loading = savingFav,
                                onClick = {
                                    val uid = userId ?: return@RepLensButton
                                    val trimmed = newName.trim()
                                    if (trimmed.isEmpty()) {
                                        haptics?.warning()
                                        errorMessage = "Podaj nazwę ulubionego posiłku."
                                        return@RepLensButton
                                    }
                                    val p = Formatters.parseDecimal(newProtein) ?: 0.0
                                    val c = Formatters.parseDecimal(newCarbs) ?: 0.0
                                    val f = Formatters.parseDecimal(newFat) ?: 0.0
                                    val k = Formatters.parseDecimal(newKcal) ?: (p * 4.0 + c * 4.0 + f * 9.0)
                                    if (k <= 0.0 && p <= 0.0 && c <= 0.0 && f <= 0.0) {
                                        haptics?.warning()
                                        errorMessage = "Wpisz kalorie lub makroskładniki."
                                        return@RepLensButton
                                    }
                                    savingFav = true
                                    scope.launch {
                                        try {
                                            val created = RepLensRepository.insertFavoriteMeal(
                                                FavoriteMealInsertDto(
                                                    userId = uid,
                                                    name = trimmed,
                                                    kcal = AnalyticsEngine.roundMacro(k),
                                                    protein = AnalyticsEngine.roundMacro(p),
                                                    carbs = AnalyticsEngine.roundMacro(c),
                                                    fat = AnalyticsEngine.roundMacro(f),
                                                ),
                                            )
                                            haptics?.success()
                                            favorites = listOf(created) + favorites
                                            creatingFav = false
                                            newName = ""
                                            newKcal = ""
                                            newProtein = ""
                                            newCarbs = ""
                                            newFat = ""
                                        } catch (e: Exception) {
                                            haptics?.warning()
                                            errorMessage = SupabaseModule.describeError(e)
                                        } finally {
                                            savingFav = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (favorites.isEmpty()) {
                        RepLensCard {
                            EmptyStateView(
                                icon = Icons.Default.FavoriteBorder,
                                title = "Brak ulubionych posiłków",
                                description = "Zapisz ulubione śniadanie lub szejka — następnym razem dodasz go jednym dotknięciem.",
                            )
                        }
                    } else {
                        for (fav in favorites) {
                            val justAdded = fav.id in addedFavIds
                            RepLensCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(fav.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "${Formatters.formatNumber(fav.kcal, 0)} kcal · " +
                                                "B: ${Formatters.formatNumber(fav.protein, 1)}g · " +
                                                "W: ${Formatters.formatNumber(fav.carbs, 1)}g · " +
                                                "T: ${Formatters.formatNumber(fav.fat, 1)}g",
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextMuted,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                                .clickable { deleteFavCandidate = fav },
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Usuń", tint = RepLensColors.Danger, modifier = Modifier.size(16.dp))
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(RepLensColors.Accent)
                                                .clickable {
                                                    val uid = userId ?: return@clickable
                                                    scope.launch {
                                                        try {
                                                            RepLensRepository.insertMeal(
                                                                MealInsertDto(
                                                                    userId = uid,
                                                                    eatenAt = Formatters.buildEatenAtForDate(targetDate),
                                                                    name = fav.name,
                                                                    source = MealSource.FAVORITE,
                                                                    kcal = fav.kcal,
                                                                    protein = fav.protein,
                                                                    carbs = fav.carbs,
                                                                    fat = fav.fat,
                                                                    items = fav.items,
                                                                    rawInput = fav.rawInput,
                                                                    aiNotes = fav.aiNotes,
                                                                ),
                                                            )
                                                            runCatching { RepLensRepository.incrementFavoriteUseCount(fav) }
                                                            haptics?.success()
                                                            addedFavIds = addedFavIds + fav.id
                                                            onChanged()
                                                        } catch (e: Exception) {
                                                            haptics?.warning()
                                                            errorMessage = SupabaseModule.describeError(e)
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 12.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (justAdded) Icons.Default.Check else Icons.Default.Add,
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (justAdded) "Dodano" else "Dodaj",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.Black,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // YESTERDAY TAB
                val yesterdayKcal = yesterdayMeals.sumOf { it.kcal }
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    RepLensCard(
                        containerColor = RepLensColors.Accent.copy(alpha = 0.11f),
                        borderColor = RepLensColors.Accent.copy(alpha = 0.35f),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Text("DZIEŃ POPRZEDNI", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                                Text(Formatters.formatDayHeading(yesterdayDate), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                            }
                            Text(
                                text = "${Formatters.formatNumber(yesterdayKcal, 0)} kcal",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Accent,
                            )
                        }

                        if (yesterdayMeals.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            RepLensButton(
                                title = if (copiedAllDone) {
                                    "Skopiowano cały dzień ✓"
                                } else {
                                    "Skopiuj cały wczorajszy dzień (+${yesterdayMeals.size})"
                                },
                                variant = if (copiedAllDone) ButtonVariant.SECONDARY else ButtonVariant.PRIMARY,
                                icon = if (copiedAllDone) Icons.Default.Check else Icons.Default.ContentCopy,
                                enabled = !copiedAllDone,
                                loading = copyingAll,
                                onClick = {
                                    val uid = userId ?: return@RepLensButton
                                    copyingAll = true
                                    scope.launch {
                                        try {
                                            RepLensRepository.insertMealsBatch(
                                                yesterdayMeals.map { meal ->
                                                    MealInsertDto(
                                                        userId = uid,
                                                        eatenAt = Formatters.copyTimestampToTargetDate(meal.eatenAt, targetDate),
                                                        name = meal.name,
                                                        source = meal.source,
                                                        kcal = meal.kcal,
                                                        protein = meal.protein,
                                                        carbs = meal.carbs,
                                                        fat = meal.fat,
                                                        items = meal.items,
                                                        rawInput = meal.rawInput,
                                                        aiNotes = meal.aiNotes,
                                                        confidence = meal.confidence,
                                                        barcode = meal.barcode,
                                                    )
                                                },
                                            )
                                            haptics?.success()
                                            copiedAllDone = true
                                            copiedMealIds = yesterdayMeals.map { it.id }.toSet()
                                            onChanged()
                                        } catch (e: Exception) {
                                            haptics?.warning()
                                            errorMessage = SupabaseModule.describeError(e)
                                        } finally {
                                            copyingAll = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (yesterdayMeals.isEmpty()) {
                        RepLensCard {
                            EmptyStateView(
                                icon = Icons.Default.History,
                                title = "Brak posiłków z dnia poprzedniego",
                                description = "Gdy zalogujesz posiłki dnia poprzedniego, skopiujesz je tutaj jednym kliknięciem.",
                            )
                        }
                    } else {
                        for (meal in yesterdayMeals) {
                            val copied = meal.id in copiedMealIds
                            RepLensCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(Formatters.formatTimeIso(meal.eatenAt), fontSize = 11.sp, color = RepLensColors.TextDim)
                                        Text(meal.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                        Text(
                                            text = "${Formatters.formatNumber(meal.kcal, 0)} kcal · " +
                                                "B: ${Formatters.formatNumber(meal.protein, 1)}g · " +
                                                "W: ${Formatters.formatNumber(meal.carbs, 1)}g · " +
                                                "T: ${Formatters.formatNumber(meal.fat, 1)}g",
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextMuted,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (copied) RepLensColors.Surface2 else RepLensColors.Accent)
                                            .clickable {
                                                val uid = userId ?: return@clickable
                                                scope.launch {
                                                    try {
                                                        RepLensRepository.insertMeal(
                                                            MealInsertDto(
                                                                userId = uid,
                                                                eatenAt = Formatters.copyTimestampToTargetDate(meal.eatenAt, targetDate),
                                                                name = meal.name,
                                                                source = meal.source,
                                                                kcal = meal.kcal,
                                                                protein = meal.protein,
                                                                carbs = meal.carbs,
                                                                fat = meal.fat,
                                                                items = meal.items,
                                                                rawInput = meal.rawInput,
                                                                aiNotes = meal.aiNotes,
                                                                confidence = meal.confidence,
                                                                barcode = meal.barcode,
                                                            ),
                                                        )
                                                        haptics?.success()
                                                        copiedMealIds = copiedMealIds + meal.id
                                                        onChanged()
                                                    } catch (e: Exception) {
                                                        haptics?.warning()
                                                        errorMessage = SupabaseModule.describeError(e)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            tint = if (copied) RepLensColors.Accent else Color.Black,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (copied) "Dodano" else "Kopiuj",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (copied) RepLensColors.Accent else Color.Black,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        deleteFavCandidate?.let { candidate ->
            AlertDialog(
                onDismissRequest = { deleteFavCandidate = null },
                containerColor = RepLensColors.Surface,
                title = { Text("Usunąć z ulubionych?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
                text = { Text("Posiłek „${candidate.name}” zostanie usunięty z szablonów 1-Click.", color = RepLensColors.TextSecondary) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deleteFavCandidate = null
                            scope.launch {
                                try {
                                    RepLensRepository.deleteFavoriteMeal(candidate.id)
                                    haptics?.success()
                                    favorites = favorites.filterNot { it.id == candidate.id }
                                } catch (e: Exception) {
                                    haptics?.warning()
                                    errorMessage = SupabaseModule.describeError(e)
                                }
                            }
                        },
                    ) {
                        Text("Usuń", color = RepLensColors.Danger, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteFavCandidate = null }) {
                        Text("Anuluj", color = RepLensColors.TextMuted)
                    }
                },
            )
        }
    }
}
