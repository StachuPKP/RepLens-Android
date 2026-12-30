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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.Meal
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.MealSource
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
import java.time.LocalDate
import kotlin.math.roundToInt

data class ManualMealInitial(
    val meal: Meal? = null,
    val prefillName: String? = null,
    val prefillBarcode: String? = null,
    val prefillSource: MealSource? = null,
)

private val MANUAL_MULTIPLIERS = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0)

@Composable
fun ManualMealSheet(
    visible: Boolean,
    userId: String?,
    targetDate: LocalDate,
    initial: ManualMealInitial?,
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
        val editingMeal = initial?.meal

        var name by remember(editingMeal?.id, initial?.prefillName) {
            mutableStateOf(editingMeal?.name ?: initial?.prefillName.orEmpty())
        }
        var kcal by remember(editingMeal?.id) {
            mutableStateOf(editingMeal?.let { Formatters.toEditableInput(AnalyticsEngine.roundMacro(it.kcal)) }.orEmpty())
        }
        var protein by remember(editingMeal?.id) {
            mutableStateOf(editingMeal?.let { Formatters.toEditableInput(AnalyticsEngine.roundMacro(it.protein)) }.orEmpty())
        }
        var carbs by remember(editingMeal?.id) {
            mutableStateOf(editingMeal?.let { Formatters.toEditableInput(AnalyticsEngine.roundMacro(it.carbs)) }.orEmpty())
        }
        var fat by remember(editingMeal?.id) {
            mutableStateOf(editingMeal?.let { Formatters.toEditableInput(AnalyticsEngine.roundMacro(it.fat)) }.orEmpty())
        }
        var multiplier by remember { mutableDoubleStateOf(1.0) }
        var saveAsFavorite by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        fun applyMultiplier(factor: Double) {
            haptics?.selection()
            multiplier = factor
            val base = editingMeal ?: return
            kcal = Formatters.toEditableInput(AnalyticsEngine.roundMacro(base.kcal * factor))
            protein = Formatters.toEditableInput(AnalyticsEngine.roundMacro(base.protein * factor))
            carbs = Formatters.toEditableInput(AnalyticsEngine.roundMacro(base.carbs * factor))
            fat = Formatters.toEditableInput(AnalyticsEngine.roundMacro(base.fat * factor))
        }

        fun autoCalcKcal() {
            val p = Formatters.parseDecimal(protein) ?: 0.0
            val c = Formatters.parseDecimal(carbs) ?: 0.0
            val f = Formatters.parseDecimal(fat) ?: 0.0
            haptics?.selection()
            kcal = (p * 4.0 + c * 4.0 + f * 9.0).roundToInt().toString()
        }

        fun handleSave() {
            errorMessage = null
            val uid = userId ?: return
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                haptics?.warning()
                errorMessage = "Podaj nazwę posiłku."
                return
            }

            val kcalNum = Formatters.parseDecimal(kcal)
            val pNum = Formatters.parseDecimal(protein) ?: 0.0
            val cNum = Formatters.parseDecimal(carbs) ?: 0.0
            val fNum = Formatters.parseDecimal(fat) ?: 0.0
            val finalKcal = AnalyticsEngine.roundMacro(kcalNum ?: (pNum * 4.0 + cNum * 4.0 + fNum * 9.0))

            if (finalKcal <= 0.0 && pNum <= 0.0 && cNum <= 0.0 && fNum <= 0.0) {
                haptics?.warning()
                errorMessage = "Wpisz kalorie lub makroskładniki posiłku."
                return
            }

            saving = true
            scope.launch {
                try {
                    if (editingMeal != null) {
                        RepLensRepository.updateMeal(
                            mealId = editingMeal.id,
                            name = trimmed,
                            kcal = finalKcal,
                            protein = AnalyticsEngine.roundMacro(pNum),
                            carbs = AnalyticsEngine.roundMacro(cNum),
                            fat = AnalyticsEngine.roundMacro(fNum),
                        )
                    } else {
                        RepLensRepository.insertMeal(
                            MealInsertDto(
                                userId = uid,
                                eatenAt = Formatters.buildEatenAtForDate(targetDate),
                                name = trimmed,
                                source = initial?.prefillSource ?: MealSource.MANUAL,
                                kcal = finalKcal,
                                protein = AnalyticsEngine.roundMacro(pNum),
                                carbs = AnalyticsEngine.roundMacro(cNum),
                                fat = AnalyticsEngine.roundMacro(fNum),
                                barcode = initial?.prefillBarcode,
                            ),
                        )
                    }

                    if (saveAsFavorite) {
                        runCatching {
                            RepLensRepository.insertFavoriteMeal(
                                FavoriteMealInsertDto(
                                    userId = uid,
                                    name = trimmed,
                                    kcal = finalKcal,
                                    protein = AnalyticsEngine.roundMacro(pNum),
                                    carbs = AnalyticsEngine.roundMacro(cNum),
                                    fat = AnalyticsEngine.roundMacro(fNum),
                                ),
                            )
                        }
                    }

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
                    Text(
                        text = if (editingMeal != null) "Edytuj posiłek" else "Dodaj posiłek ręcznie",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                    Text(
                        text = if (!initial?.prefillBarcode.isNullOrBlank()) {
                            "Kod kreskowy: ${initial?.prefillBarcode}"
                        } else {
                            "Wpisz kalorie oraz makroskładniki"
                        },
                        fontSize = 12.sp,
                        color = RepLensColors.TextDim,
                    )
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
                RepLensInput(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nazwa posiłku",
                    placeholder = "np. Skyr waniliowy + banan",
                )

                if (editingMeal != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Przelicz wielkość porcji", fontSize = 12.sp, color = RepLensColors.TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (m in MANUAL_MULTIPLIERS) {
                                val selected = multiplier == m
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) RepLensColors.Accent else RepLensColors.Surface)
                                        .border(
                                            1.dp,
                                            if (selected) RepLensColors.Accent else RepLensColors.Line,
                                            RoundedCornerShape(11.dp),
                                        )
                                        .clickable { applyMultiplier(m) },
                                ) {
                                    Text(
                                        text = "${Formatters.formatNumber(m)}x",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) Color.Black else RepLensColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Wartości odżywcze",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                .clickable { autoCalcKcal() }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "Przelicz kcal z B/W/T",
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
                        onValueChange = { kcal = Formatters.sanitizeDecimalInput(it) },
                        label = "Kalorie (kcal)",
                        placeholder = "0",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("Białko (g)", protein) { v: String -> protein = Formatters.sanitizeDecimalInput(v) },
                            Triple("Węgle (g)", carbs) { v: String -> carbs = Formatters.sanitizeDecimalInput(v) },
                            Triple("Tłuszcze (g)", fat) { v: String -> fat = Formatters.sanitizeDecimalInput(v) },
                        ).forEach { (lbl, cur, setter) ->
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
                                        value = cur,
                                        onValueChange = setter,
                                        placeholder = "0",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Save to favorites toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(RepLensColors.Surface)
                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                        .clickable {
                            haptics?.selection()
                            saveAsFavorite = !saveAsFavorite
                        }
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (saveAsFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (saveAsFavorite) RepLensColors.Accent else RepLensColors.TextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Zapisz też w Ulubionych", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                            Text("Dodasz następnym razem jednym kliknięciem", fontSize = 12.sp, color = RepLensColors.TextDim)
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (saveAsFavorite) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                            .border(
                                1.dp,
                                if (saveAsFavorite) RepLensColors.Accent else RepLensColors.Line,
                                RoundedCornerShape(8.dp),
                            ),
                    ) {
                        if (saveAsFavorite) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                errorMessage?.let { ErrorBanner(it) }

                RepLensButton(
                    title = if (editingMeal != null) "Zapisz zmiany" else "Dodaj posiłek",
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
