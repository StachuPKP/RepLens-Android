package com.local.replens.ui.screens.body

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.UserProfile
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.BodyMetricsCalculator
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.RepLensInput
import com.local.replens.ui.components.RepLensStepper
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToLong

@Composable
fun BodyProfileSheet(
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

        val initialHeight = remember(profile) { BodyMetricsCalculator.resolveProfileHeightCm(profile) }
        var heightCm by remember(profile) {
            mutableStateOf(initialHeight?.let { Formatters.toEditableInput(it) }.orEmpty())
        }
        var sex by remember(profile) {
            mutableStateOf(BodyMetricsCalculator.resolveProfileSex(profile))
        }
        var birthYear by remember(profile) {
            mutableStateOf(profile?.birthYear?.toString().orEmpty())
        }
        var weeklyGoal by remember(profile) {
            mutableIntStateOf((profile?.weeklyWorkoutGoal ?: 3).coerceIn(1, 14))
        }

        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        fun handleSave() {
            errorMessage = null
            val uid = userId ?: return
            val parsedHeight = Formatters.parseDecimal(heightCm)
            if (parsedHeight == null || parsedHeight !in 80.0..260.0) {
                haptics?.warning()
                errorMessage = "Podaj prawidłowy wzrost w centymetrach (80–260 cm)."
                return
            }

            val parsedYear = Formatters.parseInteger(birthYear)
            val currentYear = LocalDate.now().year
            if (birthYear.isNotBlank() && (parsedYear == null || parsedYear !in 1920..currentYear)) {
                haptics?.warning()
                errorMessage = "Podaj prawidłowy rok urodzenia (1920–$currentYear)."
                return
            }

            saving = true
            scope.launch {
                try {
                    RepLensRepository.saveBodyProfile(
                        userId = uid,
                        heightCm = (parsedHeight * 10.0).roundToLong() / 10.0,
                        sex = sex,
                        birthYear = parsedYear,
                        weeklyWorkoutGoal = weeklyGoal,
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
                    Text("Parametry profilu", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                    Text("Wzrost i płeć do kalkulatorów WHtR, US Navy BF% i FFMI", fontSize = 12.sp, color = RepLensColors.TextDim)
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
                    value = heightCm,
                    onValueChange = { heightCm = Formatters.sanitizeDecimalInput(it) },
                    label = "Wzrost (cm)",
                    placeholder = "np. 180 lub 178,5",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )

                RepLensCard {
                    Text(
                        text = "Płeć biologiczna (do wzoru US Navy BF%)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepLensColors.Text,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            BiologicalSex.MALE to "Mężczyzna",
                            BiologicalSex.FEMALE to "Kobieta",
                        ).forEach { (opt, label) ->
                            val active = sex == opt
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                                    .border(
                                        1.dp,
                                        if (active) RepLensColors.Accent else RepLensColors.Line,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        haptics?.selection()
                                        sex = opt
                                    },
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (active) Color.Black else RepLensColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                RepLensInput(
                    value = birthYear,
                    onValueChange = { birthYear = Formatters.sanitizeIntegerInput(it, 4) },
                    label = "Rok urodzenia (opcjonalnie)",
                    placeholder = "np. 1998",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Tygodniowy cel treningów", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                            Text("Wyświetlany na ekranie Trening oraz w raporcie AI", fontSize = 12.sp, color = RepLensColors.TextDim)
                        }
                        Spacer(Modifier.width(12.dp))
                        RepLensStepper(
                            value = weeklyGoal,
                            min = 1,
                            max = 14,
                            onChange = { weeklyGoal = it },
                        )
                    }
                }

                errorMessage?.let { ErrorBanner(it) }

                RepLensButton(
                    title = "Zapisz parametry profilu",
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
