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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import java.time.LocalDate
import java.time.YearMonth

private data class CalendarCell(
    val day: Int,
    val key: String,
    val count: Int,
)

@Composable
fun MonthlyCalendar(
    year: Int,
    monthIndex0: Int, // 0 = January .. 11 = December
    workoutCountsByDay: Map<String, Int>,
    selectedDay: String?,
    onSelectDay: (String?) -> Unit,
    onChangeMonth: (year: Int, monthIndex0: Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val todayKey = remember { LocalDate.now().toString() }
    val ym = remember(year, monthIndex0) { YearMonth.of(year, (monthIndex0 + 1).coerceIn(1, 12)) }

    val (cells, monthWorkoutsTotal, activeDaysCount) = remember(ym, workoutCountsByDay) {
        val firstDay = ym.atDay(1)
        val leadingBlanks = firstDay.dayOfWeek.value - 1 // Monday=0..Sunday=6
        val list = ArrayList<CalendarCell?>()
        repeat(leadingBlanks) { list.add(null) }

        var total = 0
        var activeDays = 0
        for (d in 1..ym.lengthOfMonth()) {
            val key = ym.atDay(d).toString()
            val count = workoutCountsByDay[key] ?: 0
            total += count
            if (count > 0) activeDays += 1
            list.add(CalendarCell(day = d, key = key, count = count))
        }
        while (list.size % 7 != 0) list.add(null)
        Triple(list, total, activeDays)
    }

    fun stepMonth(delta: Long) {
        haptics?.selection()
        val next = ym.plusMonths(delta)
        onSelectDay(null)
        onChangeMonth(next.year, next.monthValue - 1)
    }

    RepLensCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RepLensColors.Surface2)
                    .clickable { stepMonth(-1) },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Poprzedni miesiąc",
                    tint = RepLensColors.Text,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${Formatters.MONTHS[ym.monthValue - 1]} ${ym.year}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = RepLensColors.Text,
                )
                Text(
                    text = "${Formatters.pluralizeWorkouts(monthWorkoutsTotal)} · $activeDaysCount dni aktywnych",
                    fontSize = 12.sp,
                    color = RepLensColors.TextDim,
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RepLensColors.Surface2)
                    .clickable { stepMonth(1) },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Następny miesiąc",
                    tint = RepLensColors.Text,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            for (wd in Formatters.WEEKDAYS_SHORT) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = wd,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepLensColors.TextDim,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val weeksCount = cells.size / 7
            for (w in 0 until weeksCount) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (col in 0 until 7) {
                        val cell = cells[w * 7 + col]
                        if (cell == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                            )
                        } else {
                            val isSelected = selectedDay == cell.key
                            val hasWorkout = cell.count > 0
                            val isToday = cell.key == todayKey

                            val bg = when {
                                isSelected -> RepLensColors.Accent
                                hasWorkout -> RepLensColors.Accent.copy(alpha = 0.2f)
                                isToday -> RepLensColors.Surface2
                                else -> RepLensColors.SurfaceDeep
                            }
                            val border = when {
                                isSelected -> RepLensColors.Accent
                                hasWorkout -> RepLensColors.Accent.copy(alpha = 0.5f)
                                isToday -> RepLensColors.TextDim
                                else -> Color.Transparent
                            }
                            val fg = when {
                                isSelected -> Color.Black
                                hasWorkout -> RepLensColors.Accent
                                isToday -> RepLensColors.Text
                                else -> RepLensColors.TextMuted
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(bg)
                                    .border(1.dp, border, RoundedCornerShape(11.dp))
                                    .clickable {
                                        haptics?.selection()
                                        onSelectDay(if (isSelected) null else cell.key)
                                    },
                            ) {
                                Text(
                                    text = cell.day.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || hasWorkout) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = fg,
                                )
                                if (hasWorkout) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.Black else RepLensColors.Accent),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedDay != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Pokaż wszystkie dni miesiąca",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = RepLensColors.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics?.selection()
                            onSelectDay(null)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
