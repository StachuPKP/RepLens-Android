package com.local.replens.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.local.replens.ui.components.safeNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.data.local.ActiveWorkoutStore
import com.local.replens.data.model.RestTimerState
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlinx.coroutines.delay

@Composable
fun RestTimerBar(
    restTimer: RestTimerState?,
    restPreset: Int,
    restJustFinished: Boolean,
    onStartRest: (Int?) -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit,
    onSetPreset: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPresets by remember { mutableStateOf(false) }

    LaunchedEffect(restTimer?.endsAt) {
        if (restTimer == null) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            delay(150)
        }
    }

    if (restTimer == null && restJustFinished) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(RepLensColors.Bg)
                .safeNavigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(RepLensColors.Accent.copy(alpha = 0.16f))
                    .border(1.dp, RepLensColors.Accent, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = RepLensColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Przerwa zakończona — kolejna seria!",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Accent,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(RepLensColors.Accent)
                        .clickable {
                            haptics?.selection()
                            onStartRest(restPreset)
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "+ ${restPreset}s",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        return
    }

    if (restTimer == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(RepLensColors.Bg)
                .safeNavigationBarsPadding(),
        ) {
            HorizontalDivider(color = RepLensColors.LineSubtle)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface)
                        .border(1.dp, RepLensColors.Line, RoundedCornerShape(12.dp))
                        .clickable {
                            haptics?.impactLight()
                            onStartRest(restPreset)
                        }
                        .padding(horizontal = 11.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = RepLensColors.Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Stoper (${restPreset}s)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepLensColors.Text,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Spacer(Modifier.width(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (preset in ActiveWorkoutStore.REST_PRESETS) {
                        val active = preset == restPreset
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) RepLensColors.Accent else RepLensColors.Surface)
                                .border(
                                    1.dp,
                                    if (active) RepLensColors.Accent else RepLensColors.Line,
                                    RoundedCornerShape(9.dp),
                                )
                                .clickable {
                                    haptics?.selection()
                                    onSetPreset(preset)
                                }
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = "${preset}s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (active) Color.Black else RepLensColors.TextMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val totalMs = (restTimer.duration * 1000L).coerceAtLeast(1000L)
    val remainingMs = (restTimer.endsAt - now).coerceIn(0L, totalMs)
    val progress = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RepLensColors.SurfaceDeep)
            .safeNavigationBarsPadding(),
    ) {
        HorizontalDivider(color = RepLensColors.Line)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(RepLensColors.Surface2),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(RepLensColors.Accent),
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RepLensColors.Accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = RepLensColors.Accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "PRZERWA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.TextMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = Formatters.formatCountdown(remainingMs),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = RepLensColors.Text,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RepLensColors.Surface2)
                            .clickable {
                                haptics?.selection()
                                onAdjustRest(-15)
                            }
                            .padding(horizontal = 9.dp),
                    ) {
                        Text(
                            text = "−15s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RepLensColors.Surface2)
                            .clickable {
                                haptics?.selection()
                                onAdjustRest(15)
                            }
                            .padding(horizontal = 9.dp),
                    ) {
                        Text(
                            text = "+15s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RepLensColors.Text,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (showPresets) RepLensColors.Accent.copy(alpha = 0.2f) else RepLensColors.Surface2,
                            )
                            .clickable {
                                haptics?.selection()
                                showPresets = !showPresets
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Preset przerwy",
                            tint = if (showPresets) RepLensColors.Accent else RepLensColors.TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RepLensColors.Accent)
                            .clickable {
                                haptics?.impactLight()
                                onSkipRest()
                            }
                            .padding(horizontal = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "Pomiń",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.Black,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (showPresets) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RepLensColors.Surface)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "Preset przerwy:",
                        fontSize = 12.sp,
                        color = RepLensColors.TextMuted,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(start = 6.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (preset in ActiveWorkoutStore.REST_PRESETS) {
                            val active = preset == restPreset
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) RepLensColors.Accent else RepLensColors.Surface2)
                                    .clickable {
                                        haptics?.selection()
                                        onSetPreset(preset)
                                    }
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = "${preset}s",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (active) Color.Black else RepLensColors.Text,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
