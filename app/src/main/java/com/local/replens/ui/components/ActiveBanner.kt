package com.local.replens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.model.ActiveWorkout
import com.local.replens.data.model.RestTimerState
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.delay

@Composable
fun ActiveBanner(
    workout: ActiveWorkout?,
    restTimer: RestTimerState?,
    onOpenActiveWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (workout == null) return
    val haptics = LocalHaptics.current

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(workout.startedAt, restTimer?.endsAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }

    val elapsedMs = (now - Formatters.parseIsoMillis(workout.startedAt)).coerceAtLeast(0L)
    val restRemainingMs = restTimer?.let { (it.endsAt - now).coerceAtLeast(0L) } ?: 0L
    val completedSets = workout.exercises.sumOf { ex -> ex.sets.count { it.isCompleted } }
    val totalSets = workout.exercises.sumOf { it.sets.size }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF151519))
            .border(1.dp, RepLensColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable {
                haptics?.selection()
                onOpenActiveWorkout()
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RepLensColors.Accent),
            ) {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(RepLensColors.Accent),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = workout.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${Formatters.formatClock(elapsedMs)} · $completedSets/$totalSets serii",
                    fontSize = 12.sp,
                    color = RepLensColors.TextMuted,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (restRemainingMs > 0L) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(RepLensColors.Accent.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = RepLensColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = Formatters.formatCountdown(restRemainingMs),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Accent,
                    )
                }
            } else {
                Text(
                    text = "Kontynuuj",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = RepLensColors.Accent,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = RepLensColors.Accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
