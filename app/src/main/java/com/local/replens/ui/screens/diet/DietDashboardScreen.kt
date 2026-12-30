package com.local.replens.ui.screens.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.DietaryPreferences
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.MacroTotals
import com.local.replens.data.model.Meal
import com.local.replens.data.model.MealSource
import com.local.replens.data.model.UserProfile
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.components.SectionTitle
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun mealSourceBadge(source: MealSource): Pair<String, BadgeTone> = when (source) {
    MealSource.AI_PHOTO -> "AI Foto" to BadgeTone.ACCENT
    MealSource.AI_SUGGESTION -> "AI Sugestia" to BadgeTone.ACCENT
    MealSource.BARCODE -> "Kod" to BadgeTone.WARNING
    MealSource.FAVORITE -> "Ulubione" to BadgeTone.NEUTRAL
    MealSource.MANUAL -> "Ręcznie" to BadgeTone.NEUTRAL
}

@Composable
fun DietDashboardScreen(
    userId: String?,
    activeWorkout: ActiveWorkout?,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var meals by remember { mutableStateOf<List<Meal>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var savedFavMealIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Modals
    var goalsOpen by remember { mutableStateOf(false) }
    var aiAnalyzerOpen by remember { mutableStateOf(false) }
    var aiAdvisorOpen by remember { mutableStateOf(false) }
    var barcodeOpen by remember { mutableStateOf(false) }
    var favoritesOpen by remember { mutableStateOf(false) }
    var manualInitial by remember { mutableStateOf<ManualMealInitial?>(null) }
    var manualOpen by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Meal?>(null) }

    suspend fun loadDayData() {
        val uid = userId ?: return
        errorMessage = null
        try {
            coroutineScope {
                val pDef = async { RepLensRepository.getUserProfile(uid) }
                val mDef = async { RepLensRepository.getMealsForDate(selectedDate) }
                profile = pDef.await()
                meals = mDef.await()
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId, selectedDate) {
        loading = true
        loadDayData()
    }

    val isToday = selectedDate == LocalDate.now()
    val targets = remember(profile) { AnalyticsEngine.resolveMacroTargets(profile) }
    val dietaryPrefs = remember(profile) { profile?.dietaryPreferences ?: DietaryPreferences() }

    val eaten = remember(meals) {
        MacroTotals(
            kcal = AnalyticsEngine.roundMacro(meals.sumOf { it.kcal }),
            protein = AnalyticsEngine.roundMacro(meals.sumOf { it.protein }),
            carbs = AnalyticsEngine.roundMacro(meals.sumOf { it.carbs }),
            fat = AnalyticsEngine.roundMacro(meals.sumOf { it.fat }),
        )
    }

    val remaining = remember(targets, eaten) {
        MacroTotals(
            kcal = max(0.0, (targets.kcal - eaten.kcal).roundToInt().toDouble()),
            protein = max(0.0, (targets.protein - eaten.protein).roundToInt().toDouble()),
            carbs = max(0.0, (targets.carbs - eaten.carbs).roundToInt().toDouble()),
            fat = max(0.0, (targets.fat - eaten.fat).roundToInt().toDouble()),
        )
    }

    val kcalOver = if (eaten.kcal > targets.kcal) (eaten.kcal - targets.kcal).roundToInt() else 0
    val kcalRatio = if (targets.kcal > 0) min(1f, (eaten.kcal / targets.kcal).toFloat()) else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg),
    ) {
        ScreenHeader(
            title = "Dieta",
            subtitle = "Bilans kalorii, skaner EAN i asystent Gemini AI",
            large = true,
            right = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(RepLensColors.Surface)
                        .border(1.dp, RepLensColors.Line, CircleShape)
                        .clickable {
                            haptics?.selection()
                            goalsOpen = true
                        }
                        .padding(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = RepLensColors.Accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cele i AI",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepLensColors.Text,
                    )
                }
            },
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = if (activeWorkout != null) 110.dp else 32.dp,
                ),
        ) {
            errorMessage?.let { ErrorBanner(it) }

            // Date navigator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(RepLensColors.Surface)
                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                    .padding(8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface2)
                        .clickable {
                            haptics?.selection()
                            selectedDate = selectedDate.minusDays(1)
                        },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Poprzedni dzień",
                        tint = RepLensColors.Text,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isToday) "Dzisiaj" else Formatters.formatDayHeading(selectedDate),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.Text,
                        )
                        if (!isToday) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RepLensColors.Accent)
                                    .clickable {
                                        haptics?.selection()
                                        selectedDate = LocalDate.now()
                                    }
                                    .padding(horizontal = 9.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "Dzisiaj",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.Black,
                                )
                            }
                        }
                    }
                    if (isToday) {
                        Text(
                            text = Formatters.formatDayHeading(selectedDate),
                            fontSize = 12.sp,
                            color = RepLensColors.TextDim,
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface2)
                        .clickable {
                            haptics?.selection()
                            selectedDate = selectedDate.plusDays(1)
                        },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Następny dzień",
                        tint = RepLensColors.Text,
                    )
                }
            }

            // Daily Calories & Macros Summary Card
            RepLensCard(padding = 18.dp) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = "ZJEDZONE / CEL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.TextDim,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = Formatters.formatNumber(eaten.kcal, 0),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.Text,
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "/ ${targets.kcal.roundToInt()} kcal",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepLensColors.TextDim,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (kcalOver > 0) "PRZEKROCZONO" else "POZOSTAŁO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.TextDim,
                        )
                        Text(
                            text = if (kcalOver > 0) "+$kcalOver kcal" else "${remaining.kcal.roundToInt()} kcal",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (kcalOver > 0) RepLensColors.Warmup else RepLensColors.Accent,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(CircleShape)
                        .background(RepLensColors.SurfaceDeep),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(kcalRatio)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (kcalOver > 0) RepLensColors.Warmup else RepLensColors.Accent),
                    )
                }

                Spacer(Modifier.height(14.dp))

                // 3 Macro progress bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val macros = listOf(
                        Triple("Białko", eaten.protein to targets.protein, RepLensColors.Accent),
                        Triple("Węgle", eaten.carbs to targets.carbs, RepLensColors.SkyMacro),
                        Triple("Tłuszcze", eaten.fat to targets.fat, RepLensColors.Warmup),
                    )
                    for ((label, pair, color) in macros) {
                        val (eVal, tVal) = pair
                        val ratio = if (tVal > 0.0) min(1f, (eVal / tVal).toFloat()) else 0f
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RepLensColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${eVal.roundToInt()}/${tVal.roundToInt()}g",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = color,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(RepLensColors.SurfaceDeep),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(color),
                                )
                            }
                        }
                    }
                }

                if (profile?.kcalTarget == null) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RepLensColors.SurfaceDeep)
                            .clickable {
                                haptics?.selection()
                                goalsOpen = true
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Używasz domyślnych celów (${targets.kcal.roundToInt()} kcal). Dopasuj je!",
                            fontSize = 12.sp,
                            color = RepLensColors.TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Ustaw →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Accent,
                        )
                    }
                }
            }

            // Quick Action Tiles
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(RepLensColors.Accent.copy(alpha = 0.15f))
                            .border(1.dp, RepLensColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            .clickable {
                                haptics?.selection()
                                aiAnalyzerOpen = true
                            }
                            .padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RepLensColors.Accent),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Spacer(Modifier.height(10.dp))
                            Text("Analiza AI", fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                            Text("Zdjęcie + opis tekstowy", fontSize = 11.sp, lineHeight = 14.sp, color = RepLensColors.AccentBright)
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(RepLensColors.Surface)
                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(22.dp))
                            .clickable {
                                haptics?.selection()
                                aiAdvisorOpen = true
                            }
                            .padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RepLensColors.Accent.copy(alpha = 0.16f)),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = RepLensColors.Accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Spacer(Modifier.height(10.dp))
                            Text("Na co masz ochotę?", fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                            Text("3 przepisy pod Twoje makro", fontSize = 11.sp, lineHeight = 14.sp, color = RepLensColors.TextMuted)
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 74.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(RepLensColors.Surface)
                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                            .clickable {
                                haptics?.selection()
                                barcodeOpen = true
                            },
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Skanuj kod", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text, textAlign = TextAlign.Center)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 74.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(RepLensColors.Surface)
                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                            .clickable {
                                haptics?.selection()
                                favoritesOpen = true
                            },
                    ) {
                        Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Ulubione", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text, textAlign = TextAlign.Center)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 74.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(RepLensColors.Surface)
                            .border(1.dp, RepLensColors.Line, RoundedCornerShape(18.dp))
                            .clickable {
                                haptics?.selection()
                                manualInitial = null
                                manualOpen = true
                            },
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.height(4.dp))
                        Text("Ręcznie", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text, textAlign = TextAlign.Center)
                    }
                }
            }

            // Chronological Meals Timeline
            Column {
                SectionTitle(
                    title = "Posiłki dnia (${meals.size})",
                    action = if (meals.isNotEmpty()) {
                        {
                            Text(
                                text = "${eaten.protein.roundToInt()}g B · ${eaten.carbs.roundToInt()}g W · ${eaten.fat.roundToInt()}g T",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepLensColors.TextDim,
                            )
                        }
                    } else {
                        null
                    },
                )

                if (loading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                    ) {
                        CircularProgressIndicator(color = RepLensColors.Accent)
                    }
                } else if (meals.isEmpty()) {
                    RepLensCard {
                        EmptyStateView(
                            icon = Icons.Default.Restaurant,
                            title = "Brak zapisanych posiłków",
                            description = "Zrób zdjęcie talerza, zeskanuj kod EAN albo zapytaj doradcę AI, co zjeść w ramach dzisiejszego budżetu.",
                            action = {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    RepLensButton(
                                        title = "Analiza AI",
                                        icon = Icons.Default.CameraAlt,
                                        onClick = { aiAnalyzerOpen = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                    RepLensButton(
                                        title = "Skanuj EAN",
                                        variant = ButtonVariant.SECONDARY,
                                        icon = Icons.Default.QrCodeScanner,
                                        onClick = { barcodeOpen = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            },
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (meal in meals) {
                            val (sourceLabel, sourceTone) = mealSourceBadge(meal.source)
                            val isFavSaved = meal.id in savedFavMealIds

                            RepLensCard(padding = 15.dp) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = Formatters.formatTimeIso(meal.eatenAt),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = RepLensColors.TextMuted,
                                            )
                                            Spacer(Modifier.width(7.dp))
                                            RepLensBadge(sourceLabel, tone = sourceTone)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = meal.name,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RepLensColors.Text,
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${Formatters.formatNumber(meal.kcal, 0)} kcal",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RepLensColors.Accent,
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            text = "B: ${Formatters.formatNumber(meal.protein, 1)}g",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RepLensColors.Text,
                                        )
                                        Text(
                                            text = "W: ${Formatters.formatNumber(meal.carbs, 1)}g",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RepLensColors.TextSecondary,
                                        )
                                        Text(
                                            text = "T: ${Formatters.formatNumber(meal.fat, 1)}g",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RepLensColors.TextMuted,
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(RepLensColors.Surface2)
                                                .clickable(enabled = !isFavSaved && userId != null) {
                                                    val uid = userId ?: return@clickable
                                                    scope.launch {
                                                        try {
                                                            RepLensRepository.insertFavoriteMeal(
                                                                FavoriteMealInsertDto(
                                                                    userId = uid,
                                                                    name = meal.name,
                                                                    kcal = meal.kcal,
                                                                    protein = meal.protein,
                                                                    carbs = meal.carbs,
                                                                    fat = meal.fat,
                                                                    items = meal.items,
                                                                    rawInput = meal.rawInput,
                                                                    aiNotes = meal.aiNotes,
                                                                ),
                                                            )
                                                            haptics?.success()
                                                            savedFavMealIds = savedFavMealIds + meal.id
                                                        } catch (e: Exception) {
                                                            haptics?.warning()
                                                            errorMessage = SupabaseModule.describeError(e)
                                                        }
                                                    }
                                                },
                                        ) {
                                            Icon(
                                                imageVector = if (isFavSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                contentDescription = "Zapisz w ulubionych",
                                                tint = if (isFavSaved) RepLensColors.Accent else RepLensColors.TextMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(RepLensColors.Surface2)
                                                .clickable {
                                                    haptics?.selection()
                                                    manualInitial = ManualMealInitial(meal = meal)
                                                    manualOpen = true
                                                },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edytuj posiłek",
                                                tint = RepLensColors.TextMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                                .clickable { deleteCandidate = meal },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Usuń posiłek",
                                                tint = RepLensColors.Danger,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }

                                if (!meal.aiNotes.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = meal.aiNotes,
                                        fontSize = 12.sp,
                                        color = RepLensColors.TextDim,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    DietGoalsSheet(
        visible = goalsOpen,
        userId = userId,
        profile = profile,
        onClose = { goalsOpen = false },
        onSaved = { scope.launch { loadDayData() } },
    )

    AiMealAnalyzerSheet(
        visible = aiAnalyzerOpen,
        userId = userId,
        targetDate = selectedDate,
        onClose = { aiAnalyzerOpen = false },
        onSaved = { scope.launch { loadDayData() } },
    )

    AiMealAdvisorSheet(
        visible = aiAdvisorOpen,
        userId = userId,
        targetDate = selectedDate,
        remaining = remaining,
        dietaryPreferences = dietaryPrefs,
        onClose = { aiAdvisorOpen = false },
        onMealLogged = { scope.launch { loadDayData() } },
    )

    BarcodeScannerSheet(
        visible = barcodeOpen,
        userId = userId,
        targetDate = selectedDate,
        onClose = { barcodeOpen = false },
        onSaved = { scope.launch { loadDayData() } },
        onFallbackToManual = { code ->
            manualInitial = ManualMealInitial(
                prefillBarcode = code,
                prefillSource = MealSource.BARCODE,
            )
            manualOpen = true
        },
    )

    FavoritesYesterdaySheet(
        visible = favoritesOpen,
        userId = userId,
        targetDate = selectedDate,
        onClose = { favoritesOpen = false },
        onChanged = { scope.launch { loadDayData() } },
    )

    ManualMealSheet(
        visible = manualOpen,
        userId = userId,
        targetDate = selectedDate,
        initial = manualInitial,
        onClose = {
            manualOpen = false
            manualInitial = null
        },
        onSaved = { scope.launch { loadDayData() } },
    )

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć posiłek?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text(candidate.name, color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        scope.launch {
                            try {
                                RepLensRepository.deleteMeal(candidate.id)
                                haptics?.success()
                                meals = meals.filterNot { it.id == candidate.id }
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
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Anuluj", color = RepLensColors.TextMuted)
                }
            },
        )
    }
}
