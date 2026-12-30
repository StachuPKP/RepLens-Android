package com.local.replens.ui.screens.body

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.UserProfile
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.domain.BodyMetricsCalculator
import com.local.replens.domain.NavyBfCalculation
import com.local.replens.ui.components.ButtonSize
import com.local.replens.ui.components.ButtonVariant
import com.local.replens.ui.components.EmptyStateView
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensBareInput
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.components.ScreenHeader
import com.local.replens.ui.components.SectionTitle
import com.local.replens.ui.components.WeightTrendChart
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToLong

private enum class WeightRangeKey(val label: String, val days: Int?) {
    DAYS_30("30 dni", 30),
    DAYS_90("90 dni", 90),
    ALL("Wszystko", null),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyMetricsScreen(
    userId: String?,
    userEmail: String?,
    activeWorkout: ActiveWorkout?,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var entries by remember { mutableStateOf<List<BodyMetric>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    var quickWeight by remember { mutableStateOf("") }
    var savingQuick by remember { mutableStateOf(false) }
    var quickSavedFlash by remember { mutableStateOf(false) }

    var range by remember { mutableStateOf(WeightRangeKey.DAYS_30) }
    var profileOpen by remember { mutableStateOf(false) }
    var measureOpen by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<BodyMetric?>(null) }
    var deleteCandidate by remember { mutableStateOf<BodyMetric?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadBodyData() {
        val uid = userId ?: return
        errorMessage = null
        try {
            coroutineScope {
                val pDef = async { RepLensRepository.getUserProfile(uid) }
                val mDef = async { RepLensRepository.getBodyMetrics(400) }
                profile = pDef.await()
                entries = mDef.await()
            }
        } catch (e: Exception) {
            errorMessage = SupabaseModule.describeError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId) {
        loadBodyData()
    }

    val sex = remember(profile) { BodyMetricsCalculator.resolveProfileSex(profile) }
    val heightCm = remember(profile) { BodyMetricsCalculator.resolveProfileHeightCm(profile) }
    val snapshot = remember(entries) { BodyMetricsCalculator.extractLatestBodySnapshot(entries) }
    val weightTrend = remember(entries) { BodyMetricsCalculator.computeWeightTrend(entries) }

    val filteredSeries = remember(weightTrend.series, range) {
        val days = range.days ?: return@remember weightTrend.series
        val cutoff = AnalyticsEngine.getPeriodStartEpochMillis(days)
        weightTrend.series.filter { it.timestamp >= cutoff }
    }

    val whtr = remember(snapshot.waistCm, heightCm) {
        BodyMetricsCalculator.calculateWhtr(snapshot.waistCm, heightCm)
    }
    val navyBf = remember(sex, heightCm, snapshot.waistCm, snapshot.neckCm, snapshot.hipsCm) {
        BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = sex,
            heightCm = heightCm,
            waistCm = snapshot.waistCm,
            neckCm = snapshot.neckCm,
            hipsCm = snapshot.hipsCm,
        )
    }
    val ffmi = remember(snapshot.weightKg, heightCm, navyBf, sex) {
        val bf = (navyBf as? NavyBfCalculation.Success)?.bodyFatPct
        BodyMetricsCalculator.calculateLbmAndFfmi(
            weightKg = snapshot.weightKg,
            heightCm = heightCm,
            bodyFatPct = bf,
            sex = sex,
        )
    }

    fun handleQuickWeightSave() {
        val uid = userId ?: return
        val parsed = Formatters.parseDecimal(quickWeight)
        if (parsed == null || parsed !in 20.0..400.0) {
            haptics?.warning()
            errorMessage = "Podaj masę ciała w kilogramach (20–400 kg)."
            return
        }
        val rounded = (parsed * 100.0).roundToLong() / 100.0
        val today = LocalDate.now().toString()
        val existingToday = entries.firstOrNull { it.effectiveDate == today }

        savingQuick = true
        errorMessage = null
        scope.launch {
            try {
                RepLensRepository.saveQuickWeight(
                    userId = uid,
                    todayDate = today,
                    existingTodayId = existingToday?.id,
                    weightKg = rounded,
                )
                haptics?.success()
                quickWeight = ""
                quickSavedFlash = true
                loadBodyData()
                delay(2200)
                quickSavedFlash = false
            } catch (e: Exception) {
                haptics?.warning()
                errorMessage = SupabaseModule.describeError(e)
            } finally {
                savingQuick = false
            }
        }
    }

    fun handleExportJson() {
        if (userId == null || exporting) return
        exporting = true
        haptics?.selection()
        scope.launch {
            try {
                val jsonText = RepLensRepository.buildFullJsonBackup(
                    userEmail = userEmail,
                    profile = profile,
                    bodyMetrics = entries,
                )
                val fileName = "RepLens-eksport-${LocalDate.now()}.json"
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(exportDir, fileName).apply { writeText(jsonText, Charsets.UTF_8) }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, jsonText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Eksportuj kopię JSON RepLens"))
            } catch (e: Exception) {
                haptics?.warning()
                errorMessage = SupabaseModule.describeError(e)
            } finally {
                exporting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RepLensColors.Bg),
    ) {
        ScreenHeader(
            title = "Ciało",
            subtitle = if (heightCm != null) {
                "Profil: ${Formatters.formatNumber(heightCm, 0)} cm · ${if (sex == BiologicalSex.FEMALE) "Kobieta" else "Mężczyzna"}"
            } else {
                "Waga, obwody i skład sylwetki"
            },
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
                            profileOpen = true
                        }
                        .padding(horizontal = 13.dp),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Profil", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                }
                RepLensIconButton(
                    icon = Icons.Default.Share,
                    contentDescription = "Eksportuj dane JSON",
                    onClick = ::handleExportJson,
                )
            },
        )

        if (loading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(color = RepLensColors.Accent)
            }
        } else {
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

                // 1. Quick Today's Weight
                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Szybki wpis dzisiejszej wagi",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        when {
                            quickSavedFlash -> RepLensBadge("Zapisano ✓", tone = BadgeTone.ACCENT)
                            snapshot.weightKg != null -> Text(
                                text = "Ostatnio: ${Formatters.formatNumber(snapshot.weightKg, 1)} kg",
                                fontSize = 12.sp,
                                color = RepLensColors.TextDim,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(RepLensColors.SurfaceDeep)
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(15.dp))
                                .padding(horizontal = 14.dp),
                        ) {
                            RepLensBareInput(
                                value = quickWeight,
                                onValueChange = { quickWeight = Formatters.sanitizeDecimalInput(it) },
                                placeholder = snapshot.weightKg?.let { "${Formatters.formatNumber(it, 1)} kg" } ?: "np. 82,4",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { handleQuickWeightSave() }),
                                modifier = Modifier.weight(1f),
                            )
                            Text("kg", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextDim)
                        }

                        RepLensButton(
                            title = "Zapisz",
                            icon = if (quickSavedFlash) Icons.Default.Check else Icons.Default.MonitorWeight,
                            loading = savingQuick,
                            onClick = ::handleQuickWeightSave,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    RepLensButton(
                        title = "+ Pełne pomiary obwodów",
                        variant = ButtonVariant.SECONDARY,
                        icon = Icons.Default.Straighten,
                        onClick = {
                            editingEntry = null
                            measureOpen = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 2. Weight + 7d Moving Average Chart
                RepLensCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text(
                                text = "MASA CIAŁA I 7-DNIOWA ŚREDNIA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = RepLensColors.TextDim,
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = weightTrend.latestWeightKg?.let { "${Formatters.formatNumber(it, 1)} kg" } ?: "–",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                                weightTrend.currentAvg7d?.let { avg ->
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "śr. 7d: ${Formatters.formatNumber(avg, 2)} kg",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Accent,
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    )
                                }
                            }
                        }

                        weightTrend.weeklyDeltaKg?.let { delta ->
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Text("TREND / TYDZ.", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextDim)
                                val sign = if (delta > 0) "+" else ""
                                Text(
                                    text = "$sign${Formatters.formatNumber(delta, 2)} kg",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Text,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RepLensColors.SurfaceDeep)
                            .padding(4.dp),
                    ) {
                        for (item in WeightRangeKey.entries) {
                            val selected = range == item
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) RepLensColors.Accent else Color.Transparent)
                                    .clickable {
                                        haptics?.selection()
                                        range = item
                                    },
                            ) {
                                Text(
                                    text = item.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) Color.Black else RepLensColors.TextMuted,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    WeightTrendChart(points = filteredSeries)

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(RepLensColors.TextDim),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Pomiar dzienny", fontSize = 11.sp, color = RepLensColors.TextDim)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 16.dp, height = 2.5.dp)
                                    .background(RepLensColors.Accent),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "7-dniowa średnia krocząca",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RepLensColors.Accent,
                            )
                        }
                    }
                }

                // 3. Body Composition Calculators
                Column {
                    SectionTitle(title = "Wskaźniki składu ciała (zamiast BMI)")

                    if (heightCm == null) {
                        RepLensCard(
                            containerColor = RepLensColors.Accent.copy(alpha = 0.11f),
                            borderColor = RepLensColors.Accent.copy(alpha = 0.35f),
                        ) {
                            Text(
                                text = "Uzupełnij wzrost, aby włączyć kalkulatory WHtR, BF% i FFMI",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = RepLensColors.Text,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Wzrost podajesz tylko raz — aplikacja wyliczy na żywo proporcję talii do wzrostu, % tkanki tłuszczowej US Navy oraz indeks masy beztłuszczowej FFMI.",
                                fontSize = 12.sp,
                                color = RepLensColors.TextSecondary,
                            )
                            Spacer(Modifier.height(12.dp))
                            RepLensButton(
                                title = "Ustaw wzrost i płeć w profilu",
                                icon = Icons.Default.Tune,
                                onClick = { profileOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // WHtR
                            RepLensCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Straighten, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("WHtR (Talia ÷ Wzrost)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                    }
                                    whtr?.let { RepLensBadge(it.zoneLabel, tone = it.tone) }
                                }

                                Spacer(Modifier.height(8.dp))

                                if (whtr != null) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = Formatters.formatNumber(whtr.value, 2),
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RepLensColors.Text,
                                        )
                                        Text(
                                            text = "Talia ${Formatters.formatNumber(snapshot.waistCm, 1)} cm ÷ ${Formatters.formatNumber(heightCm, 0)} cm",
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextDim,
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Dodaj pomiar obwodu talii, aby obliczyć WHtR.",
                                            fontSize = 12.sp,
                                            color = RepLensColors.TextMuted,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        RepLensButton(
                                            title = "Dodaj talię",
                                            size = ButtonSize.SM,
                                            variant = ButtonVariant.SECONDARY,
                                            onClick = {
                                                editingEntry = null
                                                measureOpen = true
                                            },
                                        )
                                    }
                                }
                            }

                            when (val bfRes = navyBf) {
                                is NavyBfCalculation.Success -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        RepLensCard(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Percent, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("US Navy BF%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextSecondary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "${Formatters.formatNumber(bfRes.bodyFatPct, 1)}%",
                                                fontSize = 28.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = RepLensColors.Accent,
                                            )
                                            Text(
                                                text = "Szacowany poziom tkanki tłuszczowej",
                                                fontSize = 11.sp,
                                                color = RepLensColors.TextDim,
                                            )
                                        }

                                        RepLensCard(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.MonitorHeart, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Znorm. FFMI", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RepLensColors.TextSecondary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            if (ffmi != null) {
                                                Text(
                                                    text = Formatters.formatNumber(ffmi.normalizedFfmi, 1),
                                                    fontSize = 28.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = RepLensColors.Text,
                                                )
                                                Text(
                                                    text = "LBM: ${Formatters.formatNumber(ffmi.lbmKg, 1)} kg",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RepLensColors.TextSecondary,
                                                )
                                            } else {
                                                Text(
                                                    text = "Dodaj aktualną wagę, aby wyliczyć LBM i FFMI.",
                                                    fontSize = 12.sp,
                                                    color = RepLensColors.TextMuted,
                                                )
                                            }
                                        }
                                    }
                                }

                                is NavyBfCalculation.Missing -> {
                                    RepLensCard {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Percent, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("US Navy BF%, LBM oraz FFMI", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(bfRes.hint, fontSize = 12.sp, color = RepLensColors.TextMuted)
                                        Spacer(Modifier.height(10.dp))
                                        RepLensButton(
                                            title = if (bfRes.reason == NavyBfCalculation.MissingReason.PROFILE_HEIGHT) {
                                                "Uzupełnij wzrost w profilu"
                                            } else {
                                                "Dodaj obwody (talia / szyja)"
                                            },
                                            size = ButtonSize.SM,
                                            variant = ButtonVariant.SECONDARY,
                                            onClick = {
                                                if (bfRes.reason == NavyBfCalculation.MissingReason.PROFILE_HEIGHT) {
                                                    profileOpen = true
                                                } else {
                                                    editingEntry = null
                                                    measureOpen = true
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            if (ffmi != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(RepLensColors.SurfaceDeep)
                                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(15.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = "Interpretacja FFMI: ${ffmi.categoryLabel} (surowe FFMI: ${Formatters.formatNumber(ffmi.ffmi, 1)})",
                                        fontSize = 12.sp,
                                        color = RepLensColors.Accent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Chronological History
                Column {
                    SectionTitle(
                        title = "Historia pomiarów (${entries.size})",
                        action = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RepLensColors.Accent.copy(alpha = 0.16f))
                                    .clickable {
                                        haptics?.selection()
                                        editingEntry = null
                                        measureOpen = true
                                    }
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Nowy wpis", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                            }
                        },
                    )

                    if (entries.isEmpty()) {
                        RepLensCard {
                            EmptyStateView(
                                icon = Icons.Default.MonitorWeight,
                                title = "Brak zapisanych pomiarów",
                                description = "Wpisz dzisiejszą wagę na górze ekranu lub dodaj pełny pomiar obwodów.",
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (entry in entries) {
                                val circumferences = listOfNotNull(
                                    entry.waistCm?.let { "Talia: ${Formatters.formatNumber(it, 1)} cm" },
                                    entry.neckCm?.let { "Szyja: ${Formatters.formatNumber(it, 1)} cm" },
                                    entry.hipsCm?.let { "Biodra: ${Formatters.formatNumber(it, 1)} cm" },
                                    entry.chestCm?.let { "Klatka: ${Formatters.formatNumber(it, 1)} cm" },
                                    entry.effectiveBicepCm?.let { "Biceps: ${Formatters.formatNumber(it, 1)} cm" },
                                    entry.thighCm?.let { "Udo: ${Formatters.formatNumber(it, 1)} cm" },
                                )

                                RepLensCard(padding = 14.dp) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column {
                                            Text(
                                                text = Formatters.formatDateLong(Formatters.parseLocalDateSafe(entry.effectiveDate)),
                                                fontSize = 12.sp,
                                                color = RepLensColors.TextMuted,
                                            )
                                            Text(
                                                text = entry.weightKg?.let { "${Formatters.formatNumber(it, 2)} kg" }
                                                    ?: "Pomiar obwodów",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = RepLensColors.Text,
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(RepLensColors.Surface2)
                                                    .clickable {
                                                        haptics?.selection()
                                                        editingEntry = entry
                                                        measureOpen = true
                                                    },
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edytuj", tint = RepLensColors.TextMuted, modifier = Modifier.size(15.dp))
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                                    .clickable { deleteCandidate = entry },
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Usuń", tint = RepLensColors.Danger, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }

                                    if (circumferences.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            for (chip in circumferences) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(RepLensColors.SurfaceDeep)
                                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                                ) {
                                                    Text(chip, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.TextSecondary)
                                                }
                                            }
                                        }
                                    }

                                    if (!entry.notes.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(entry.notes, fontSize = 12.sp, color = RepLensColors.TextDim)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BodyProfileSheet(
        visible = profileOpen,
        userId = userId,
        profile = profile,
        onClose = { profileOpen = false },
        onSaved = { scope.launch { loadBodyData() } },
    )

    BodyMeasurementsSheet(
        visible = measureOpen,
        userId = userId,
        sex = sex,
        editingEntry = editingEntry,
        onClose = {
            measureOpen = false
            editingEntry = null
        },
        onSaved = { scope.launch { loadBodyData() } },
    )

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć pomiar?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Wpis z dnia ${Formatters.formatDateLong(Formatters.parseLocalDateSafe(candidate.effectiveDate))} zostanie usunięty.",
                    color = RepLensColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        scope.launch {
                            try {
                                RepLensRepository.deleteBodyMetric(candidate.id)
                                haptics?.success()
                                entries = entries.filterNot { it.id == candidate.id }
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
