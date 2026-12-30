package com.local.replens.ui.screens.stats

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
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.local.replens.ui.components.safeStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.replens.core.Formatters
import com.local.replens.data.model.AiWeeklyReportRow
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.Meal
import com.local.replens.data.model.UserProfile
import com.local.replens.data.model.Workout
import com.local.replens.data.network.AiNutritionApi
import com.local.replens.data.network.SupabaseModule
import com.local.replens.data.repository.RepLensRepository
import com.local.replens.domain.AnalyticsEngine
import com.local.replens.domain.BadgeTone
import com.local.replens.ui.components.ErrorBanner
import com.local.replens.ui.components.RepLensBadge
import com.local.replens.ui.components.RepLensButton
import com.local.replens.ui.components.RepLensCard
import com.local.replens.ui.components.RepLensIconButton
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.launch

@Composable
fun WeeklyCoachCard(
    userId: String?,
    workouts: List<Workout>,
    meals: List<Meal>,
    bodyMetrics: List<BodyMetric>,
    profile: UserProfile?,
    savedReports: List<AiWeeklyReportRow>,
    onReportsChanged: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()

    var selectedReportId by remember { mutableStateOf<String?>(null) }
    var generating by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<AiWeeklyReportRow?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activeReport = remember(selectedReportId, savedReports) {
        savedReports.firstOrNull { it.id == selectedReportId } ?: savedReports.firstOrNull()
    }

    RepLensCard(borderColor = RepLensColors.Accent.copy(alpha = 0.35f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Tygodniowy Raport Trenera AI", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Analiza objętości mięśni, bilansu makro i trendu wagi z ostatnich 7 dni",
                    fontSize = 12.sp,
                    color = RepLensColors.TextMuted,
                )
            }

            if (savedReports.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(RepLensColors.Surface2)
                        .clickable {
                            haptics?.selection()
                            historyOpen = true
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Historia (${savedReports.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                }
            }
        }

        if (activeReport != null) {
            val reportData = activeReport.reportJson
            Spacer(Modifier.height(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(RepLensColors.SurfaceDeep)
                    .border(1.dp, RepLensColors.Line, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RepLensBadge("${activeReport.weekStart} → ${activeReport.weekEnd}")
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(RepLensColors.Accent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Ocena: ${reportData.overallScore}/10",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black,
                        )
                    }
                }

                Text(
                    text = reportData.headline,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = RepLensColors.Text,
                )

                // Training review
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface)
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("TRENING I PARTIE MIĘŚNIOWE", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                    }
                    Text(reportData.trainingReview, fontSize = 12.sp, color = RepLensColors.TextSecondary, lineHeight = 18.sp)
                }

                // Nutrition & body review
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface)
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Restaurant, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("DIETA I MASA CIAŁA", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Accent)
                    }
                    Text(reportData.nutritionAndBodyReview, fontSize = 12.sp, color = RepLensColors.TextSecondary, lineHeight = 18.sp)
                }

                // 3 Action items
                if (reportData.actionItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("3 PRIORYTETY NA KOLEJNY TYDZIEŃ", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.TextMuted)
                        for (item in reportData.actionItems) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(RepLensColors.Accent.copy(alpha = 0.11f))
                                    .border(1.dp, RepLensColors.Accent.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = RepLensColors.Accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(item, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RepLensColors.Text)
                            }
                        }
                    }
                }

                if (reportData.motivationNote.isNotBlank()) {
                    Text(
                        text = "„${reportData.motivationNote}”",
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        color = RepLensColors.TextMuted,
                    )
                }
            }
        }

        errorMessage?.let {
            Spacer(Modifier.height(10.dp))
            ErrorBanner(it)
        }

        Spacer(Modifier.height(12.dp))

        RepLensButton(
            title = when {
                generating -> "Analizuję ostatnie 7 dni…"
                savedReports.isNotEmpty() -> "Wygeneruj nowy raport (ostatnie 7 dni)"
                else -> "Wygeneruj raport (ostatnie 7 dni)"
            },
            icon = Icons.Default.AutoAwesome,
            loading = generating,
            onClick = {
                val uid = userId ?: return@RepLensButton
                errorMessage = null
                haptics?.impactLight()
                generating = true
                scope.launch {
                    try {
                        val built = AnalyticsEngine.buildWeeklyCoachSummary(
                            workouts = workouts,
                            meals = meals,
                            bodyMetrics = bodyMetrics,
                            profile = profile,
                        )
                        val aiRes = AiNutritionApi.generateWeeklyReport(built.summary)
                        val inserted = RepLensRepository.insertWeeklyReport(
                            userId = uid,
                            weekStart = built.weekStart,
                            weekEnd = built.weekEnd,
                            model = aiRes.model,
                            report = aiRes.report,
                        )
                        selectedReportId = inserted.id
                        haptics?.success()
                        onReportsChanged()
                    } catch (e: Exception) {
                        haptics?.warning()
                        errorMessage = SupabaseModule.describeError(e)
                    } finally {
                        generating = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (historyOpen) {
        Dialog(
            onDismissRequest = { historyOpen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RepLensColors.Bg)
                    .safeStatusBarsPadding()
                    .safeNavigationBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Historia raportów AI", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = RepLensColors.Text)
                        Text("Zapisane analizy tygodniowe w bazie", fontSize = 12.sp, color = RepLensColors.TextDim)
                    }
                    RepLensIconButton(icon = Icons.Default.Close, contentDescription = "Zamknij", onClick = { historyOpen = false })
                }
                HorizontalDivider(color = RepLensColors.LineSubtle)

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    for (row in savedReports) {
                        val isCurrent = activeReport?.id == row.id
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isCurrent) RepLensColors.Accent.copy(alpha = 0.11f) else RepLensColors.Surface)
                                .border(
                                    1.dp,
                                    if (isCurrent) RepLensColors.Accent else RepLensColors.Line,
                                    RoundedCornerShape(18.dp),
                                )
                                .clickable {
                                    haptics?.selection()
                                    selectedReportId = row.id
                                    historyOpen = false
                                }
                                .padding(15.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RepLensBadge("Ocena ${row.reportJson.overallScore}/10", tone = BadgeTone.ACCENT)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatDateLong(Formatters.parseLocalDateSafe(row.weekEnd)),
                                        fontSize = 12.sp,
                                        color = RepLensColors.TextMuted,
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RepLensColors.Danger.copy(alpha = 0.14f))
                                        .clickable { deleteCandidate = row },
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Usuń", tint = RepLensColors.Danger, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(row.reportJson.headline, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = RepLensColors.Text)
                            Text("Zakres: ${row.weekStart} → ${row.weekEnd} · Model: ${row.model}", fontSize = 11.sp, color = RepLensColors.TextDim)
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = RepLensColors.Surface,
            title = { Text("Usunąć zapisany raport AI?", color = RepLensColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("${candidate.weekStart} – ${candidate.weekEnd}", color = RepLensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        scope.launch {
                            try {
                                RepLensRepository.deleteWeeklyReport(candidate.id)
                                haptics?.success()
                                if (selectedReportId == candidate.id) selectedReportId = null
                                onReportsChanged()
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
