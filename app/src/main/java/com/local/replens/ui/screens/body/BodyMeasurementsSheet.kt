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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.BodyMetricUpsertDto
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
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
import kotlin.math.roundToLong

@Composable
fun BodyMeasurementsSheet(
    visible: Boolean,
    userId: String?,
    sex: BiologicalSex,
    editingEntry: BodyMetric?,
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

        var measuredDate by remember(editingEntry?.id) {
            mutableStateOf(
                editingEntry?.effectiveDate?.takeIf { it.isNotBlank() }?.let { Formatters.parseLocalDateSafe(it) }
                    ?: LocalDate.now(),
            )
        }
        var weightKg by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.weightKg)) }
        var waistCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.waistCm)) }
        var neckCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.neckCm)) }
        var hipsCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.hipsCm)) }
        var chestCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.chestCm)) }
        var bicepCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.effectiveBicepCm)) }
        var thighCm by remember(editingEntry?.id) { mutableStateOf(Formatters.toEditableInput(editingEntry?.thighCm)) }
        var notes by remember(editingEntry?.id) { mutableStateOf(editingEntry?.notes.orEmpty()) }

        var saving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val isToday = measuredDate == LocalDate.now()

        fun handleSave() {
            errorMessage = null
            val uid = userId ?: return

            val w = Formatters.parseDecimal(weightKg)
            val waist = Formatters.parseDecimal(waistCm)
            val neck = Formatters.parseDecimal(neckCm)
            val hips = Formatters.parseDecimal(hipsCm)
            val chest = Formatters.parseDecimal(chestCm)
            val bicep = Formatters.parseDecimal(bicepCm)
            val thigh = Formatters.parseDecimal(thighCm)

            if (listOf(w, waist, neck, hips, chest, bicep, thigh).all { it == null }) {
                haptics?.warning()
                errorMessage = "Wpisz co najmniej wagę lub jeden obwód ciała."
                return
            }

            val checks = listOf(
                Triple(w, 20.0..400.0, "Waga musi mieścić się w zakresie 20–400 kg."),
                Triple(waist, 30.0..250.0, "Obwód talii musi mieścić się w zakresie 30–250 cm."),
                Triple(neck, 15.0..80.0, "Obwód szyi musi mieścić się w zakresie 15–80 cm."),
                Triple(hips, 40.0..250.0, "Obwód bioder musi mieścić się w zakresie 40–250 cm."),
                Triple(chest, 40.0..250.0, "Obwód klatki musi mieścić się w zakresie 40–250 cm."),
                Triple(bicep, 10.0..80.0, "Obwód bicepsa musi mieścić się w zakresie 10–80 cm."),
                Triple(thigh, 20.0..120.0, "Obwód uda musi mieścić się w zakresie 20–120 cm."),
            )
            for ((v, range, msg) in checks) {
                if (v != null && v !in range) {
                    haptics?.warning()
                    errorMessage = msg
                    return
                }
            }

            fun r1(v: Double?) = v?.let { (it * 10.0).roundToLong() / 10.0 }
            fun r2(v: Double?) = v?.let { (it * 100.0).roundToLong() / 100.0 }
            val dateStr = measuredDate.toString()

            saving = true
            scope.launch {
                try {
                    RepLensRepository.saveBodyMeasurement(
                        existingId = editingEntry?.id,
                        dto = BodyMetricUpsertDto(
                            userId = uid,
                            measuredDate = dateStr,
                            measuredAt = dateStr,
                            weightKg = r2(w),
                            waistCm = r1(waist),
                            neckCm = r1(neck),
                            hipsCm = r1(hips),
                            chestCm = r1(chest),
                            bicepCm = r1(bicep),
                            bicepsCm = r1(bicep),
                            thighCm = r1(thigh),
                            notes = notes.trim().ifEmpty { null },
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
                    Text(
                        text = if (editingEntry != null) "Edytuj pomiar ciała" else "Pełne pomiary ciała",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                    Text(
                        text = "Wpisz wagę lub wybrane obwody ciała",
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
                // Date picker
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RepLensColors.Surface2)
                            .clickable {
                                haptics?.selection()
                                measuredDate = measuredDate.minusDays(1)
                            },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Poprzedni", tint = RepLensColors.Text)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = Formatters.formatDateLong(measuredDate),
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
                                            measuredDate = LocalDate.now()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("Dziś", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                                }
                            }
                        }
                        Text(measuredDate.toString(), fontSize = 11.sp, color = RepLensColors.TextDim)
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RepLensColors.Surface2)
                            .clickable {
                                haptics?.selection()
                                measuredDate = measuredDate.plusDays(1)
                            },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Następny", tint = RepLensColors.Text)
                    }
                }

                RepLensInput(
                    value = weightKg,
                    onValueChange = { weightKg = Formatters.sanitizeDecimalInput(it) },
                    label = "Masa ciała (kg)",
                    placeholder = "np. 82,4",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )

                RepLensCard {
                    Text("Kluczowe obwody do WHtR i US Navy BF%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                    Text("Mierz rano na czczo, luźno bez wciągania brzucha (talia na wysokości pępka)", fontSize = 12.sp, color = RepLensColors.TextDim)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("Talia / pas (cm)", "83,0", waistCm to { v: String -> waistCm = Formatters.sanitizeDecimalInput(v) }),
                            Triple("Szyja (cm)", "39,5", neckCm to { v: String -> neckCm = Formatters.sanitizeDecimalInput(v) }),
                            Triple(
                                if (sex == BiologicalSex.FEMALE) "Biodra (wym.)" else "Biodra (cm)",
                                "98,0",
                                hipsCm to { v: String -> hipsCm = Formatters.sanitizeDecimalInput(v) },
                            ),
                        ).forEach { (lbl, ph, pair) ->
                            val (cur, setter) = pair
                            Column(Modifier.weight(1f)) {
                                Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextSecondary)
                                Spacer(Modifier.height(5.dp))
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
                                        placeholder = ph,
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

                RepLensCard {
                    Text("Obwody sylwetkowe (opcjonalne)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple("Klatka (cm)", "106", chestCm to { v: String -> chestCm = Formatters.sanitizeDecimalInput(v) }),
                            Triple("Biceps (cm)", "39,5", bicepCm to { v: String -> bicepCm = Formatters.sanitizeDecimalInput(v) }),
                            Triple("Udo (cm)", "60,0", thighCm to { v: String -> thighCm = Formatters.sanitizeDecimalInput(v) }),
                        ).forEach { (lbl, ph, pair) ->
                            val (cur, setter) = pair
                            Column(Modifier.weight(1f)) {
                                Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextMuted)
                                Spacer(Modifier.height(5.dp))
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
                                        placeholder = ph,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                RepLensInput(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notatka (opcjonalnie)",
                    placeholder = "np. Pomiar rano na czczo po dniu odpoczynku",
                    multiline = true,
                )

                errorMessage?.let { ErrorBanner(it) }

                RepLensButton(
                    title = if (editingEntry != null) "Zapisz zmiany" else "Zapisz pomiar",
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
