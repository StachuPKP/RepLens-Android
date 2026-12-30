package com.local.replens.ui.components

import android.graphics.Matrix
import android.graphics.Region
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.core.Muscles
import com.local.replens.domain.BadgeTone
import com.local.replens.domain.MuscleVolumeStat
import com.local.replens.ui.theme.LocalHaptics
import com.local.replens.ui.theme.RepLensColors
import kotlin.math.min

private data class RegionShapeSpec(
    val muscleId: String,
    val svgPaths: List<String>,
)

private data class ParsedMuscleRegion(
    val muscleId: String,
    val composePaths: List<Path>,
    val hitRegions10x: List<Region>,
)

private const val VIEW_W = 160f
private const val VIEW_H = 336f

private val FRONT_SPECS = listOf(
    RegionShapeSpec(
        "traps",
        listOf(
            "M 68 48 L 51 57 L 64 62 L 73 53 Z",
            "M 92 48 L 109 57 L 96 62 L 87 53 Z",
        ),
    ),
    RegionShapeSpec(
        "side_delts",
        listOf(
            "M 41 60 C 32 65 30 77 33 88 L 39 84 L 39 70 Z",
            "M 119 60 C 128 65 130 77 127 88 L 121 84 L 121 70 Z",
        ),
    ),
    RegionShapeSpec(
        "front_delts",
        listOf(
            "M 50 58 C 42 60 39 69 40 79 L 50 78 L 54 64 Z",
            "M 110 58 C 118 60 121 69 120 79 L 110 78 L 106 64 Z",
        ),
    ),
    RegionShapeSpec(
        "chest",
        listOf(
            "M 55 62 L 78.5 62 L 78.5 93 C 68 96 55 92 51 81 Z",
            "M 105 62 L 81.5 62 L 81.5 93 C 92 96 105 92 109 81 Z",
        ),
    ),
    RegionShapeSpec(
        "biceps",
        listOf(
            "M 35 89 L 48 82 L 45 117 L 32 115 Z",
            "M 125 89 L 112 82 L 115 117 L 128 115 Z",
        ),
    ),
    RegionShapeSpec(
        "forearms",
        listOf(
            "M 31 120 L 44 121 L 38 158 L 26 155 Z",
            "M 129 120 L 116 121 L 122 158 L 134 155 Z",
        ),
    ),
    RegionShapeSpec(
        "abs",
        listOf("M 66 96 L 94 96 L 91 154 L 80 161 L 69 154 Z"),
    ),
    RegionShapeSpec(
        "obliques",
        listOf(
            "M 53 88 L 64 96 L 67 152 L 56 144 C 52 126 51 106 53 88 Z",
            "M 107 88 L 96 96 L 93 152 L 104 144 C 108 126 109 106 107 88 Z",
        ),
    ),
    RegionShapeSpec(
        "adductors",
        listOf(
            "M 69 163 L 78.5 166 L 74 222 L 67 212 Z",
            "M 91 163 L 81.5 166 L 86 222 L 93 212 Z",
        ),
    ),
    RegionShapeSpec(
        "quads",
        listOf(
            "M 55 149 L 67 161 L 66 232 L 50 232 C 46 204 48 173 55 149 Z",
            "M 105 149 L 93 161 L 94 232 L 110 232 C 114 204 112 173 105 149 Z",
        ),
    ),
    RegionShapeSpec(
        "calves",
        listOf(
            "M 50 248 L 66 248 L 63 312 L 53 312 C 48 290 47 266 50 248 Z",
            "M 110 248 L 94 248 L 97 312 L 107 312 C 112 290 113 266 110 248 Z",
        ),
    ),
)

private val BACK_SPECS = listOf(
    RegionShapeSpec(
        "traps",
        listOf("M 73 46 L 87 46 L 106 58 L 88 93 L 80 101 L 72 93 L 54 58 Z"),
    ),
    RegionShapeSpec(
        "side_delts",
        listOf(
            "M 40 61 C 32 66 30 78 33 88 L 38 83 L 38 70 Z",
            "M 120 61 C 128 66 130 78 127 88 L 122 83 L 122 70 Z",
        ),
    ),
    RegionShapeSpec(
        "rear_delts",
        listOf(
            "M 52 59 C 42 61 39 70 40 80 L 51 79 L 55 66 Z",
            "M 108 59 C 118 61 121 70 120 80 L 109 79 L 105 66 Z",
        ),
    ),
    RegionShapeSpec(
        "upper_back",
        listOf(
            "M 56 67 L 70 89 L 54 96 L 51 80 Z",
            "M 104 67 L 90 89 L 106 96 L 109 80 Z",
        ),
    ),
    RegionShapeSpec(
        "lats",
        listOf(
            "M 52 98 L 70 96 L 69 139 L 56 131 C 51 119 50 108 52 98 Z",
            "M 108 98 L 90 96 L 91 139 L 104 131 C 109 119 110 108 108 98 Z",
        ),
    ),
    RegionShapeSpec(
        "lower_back",
        listOf("M 71 103 L 89 103 L 88 144 L 72 144 Z"),
    ),
    RegionShapeSpec(
        "triceps",
        listOf(
            "M 35 89 L 48 82 L 45 118 L 32 116 Z",
            "M 125 89 L 112 82 L 115 118 L 128 116 Z",
        ),
    ),
    RegionShapeSpec(
        "forearms",
        listOf(
            "M 31 121 L 44 122 L 38 158 L 26 155 Z",
            "M 129 121 L 116 122 L 122 158 L 134 155 Z",
        ),
    ),
    RegionShapeSpec(
        "glutes",
        listOf(
            "M 55 146 L 79 147 L 79 182 C 65 185 53 177 52 163 Z",
            "M 105 146 L 81 147 L 81 182 C 95 185 107 177 108 163 Z",
        ),
    ),
    RegionShapeSpec(
        "hamstrings",
        listOf(
            "M 52 185 L 76 185 L 71 235 L 51 235 C 48 216 49 199 52 185 Z",
            "M 108 185 L 84 185 L 89 235 L 109 235 C 112 216 111 199 108 185 Z",
        ),
    ),
    RegionShapeSpec(
        "calves",
        listOf(
            "M 50 247 L 69 247 L 64 312 L 53 312 C 47 290 46 267 50 247 Z",
            "M 110 247 L 91 247 L 96 312 L 107 312 C 113 290 114 267 110 247 Z",
        ),
    ),
)

private val BASE_NON_INTERACTIVE_SVG = listOf(
    "M 74 39 L 86 39 L 87 48 L 73 48 Z",
    "M 51 234 L 66 234 L 66 245 L 51 245 Z",
    "M 94 234 L 109 234 L 109 245 L 94 245 Z",
    "M 51 315 L 64 315 L 66 327 L 48 327 Z",
    "M 96 315 L 109 315 L 112 327 L 94 327 Z",
)

private fun levelColor(level: Int): Color = when (level) {
    1 -> RepLensColors.Heatmap1
    2 -> RepLensColors.Heatmap2
    3 -> RepLensColors.Heatmap3
    4 -> RepLensColors.Heatmap4
    else -> RepLensColors.Heatmap0
}

private val LEVEL_LABELS = listOf(
    0 to "0",
    1 to "Niska",
    2 to "Średnia",
    3 to "Optymalna",
    4 to "Wysoka",
)

private fun parseRegions(specs: List<RegionShapeSpec>): List<ParsedMuscleRegion> {
    val clip = Region(0, 0, 1600, 3360)
    val scaleMatrix = Matrix().apply { setScale(10f, 10f) }

    return specs.map { spec ->
        val cPaths = spec.svgPaths.map { PathParser().parsePathString(it).toPath() }
        val hRegions = cPaths.map { cp ->
            val scaledAndroid = android.graphics.Path(cp.asAndroidPath()).apply {
                transform(scaleMatrix)
            }
            Region().apply { setPath(scaledAndroid, clip) }
        }
        ParsedMuscleRegion(
            muscleId = spec.muscleId,
            composePaths = cPaths,
            hitRegions10x = hRegions,
        )
    }
}

@Composable
fun MuscleHeatmapCanvas(
    statsByMuscle: Map<String, MuscleVolumeStat>,
    selectedMuscleId: String?,
    onSelectMuscle: (String?) -> Unit,
) {
    val haptics = LocalHaptics.current
    val frontRegions = remember { parseRegions(FRONT_SPECS) }
    val backRegions = remember { parseRegions(BACK_SPECS) }
    val basePaths = remember { BASE_NON_INTERACTIVE_SVG.map { PathParser().parsePathString(it).toPath() } }

    fun toggleMuscle(id: String) {
        haptics?.selection()
        onSelectMuscle(if (selectedMuscleId == id) null else id)
    }

    val sortedMuscles = remember(statsByMuscle) {
        Muscles.ALL_MUSCLES.map { id ->
            statsByMuscle[id] ?: MuscleVolumeStat(
                muscleId = id,
                label = Muscles.muscleLabel(id),
                primarySets = 0,
                secondarySets = 0,
                effectiveSets = 0.0,
                tonnageKg = 0,
                intensityLevel = 0,
                exercises = emptyList(),
            )
        }.sortedWith(
            compareByDescending<MuscleVolumeStat> { it.effectiveSets }
                .thenBy { it.label },
        )
    }

    val selectedStat = selectedMuscleId?.let { statsByMuscle[it] }

    RepLensCard {
        Text(
            text = "Heatmapa Mięśni (Przód + Tył)",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = RepLensColors.Text,
        )
        Text(
            text = "Dotknij sylwetki lub partii poniżej (główny ×1.0, pomocniczy ×0.5)",
            fontSize = 12.sp,
            color = RepLensColors.TextDim,
        )

        Spacer(Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SilhouetteBox(
                title = "PRZÓD",
                regions = frontRegions,
                basePaths = basePaths,
                isFront = true,
                statsByMuscle = statsByMuscle,
                selectedMuscleId = selectedMuscleId,
                onTapMuscle = ::toggleMuscle,
                modifier = Modifier.weight(1f),
            )
            SilhouetteBox(
                title = "TYŁ",
                regions = backRegions,
                basePaths = basePaths,
                isFront = false,
                statsByMuscle = statsByMuscle,
                selectedMuscleId = selectedMuscleId,
                onTapMuscle = ::toggleMuscle,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(12.dp))

        // 5-level legend
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RepLensColors.SurfaceDeep)
                .padding(horizontal = 11.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Objętość:",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = RepLensColors.TextDim,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((lvl, label) in LEVEL_LABELS) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(levelColor(lvl))
                                .border(1.dp, RepLensColors.Line, RoundedCornerShape(3.dp)),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RepLensColors.TextMuted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Horizontal muscle chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            for (m in sortedMuscles) {
                val selected = m.muscleId == selectedMuscleId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) RepLensColors.Accent else RepLensColors.SurfaceDeep)
                        .border(
                            1.dp,
                            if (selected) RepLensColors.Accent else RepLensColors.Line,
                            CircleShape,
                        )
                        .clickable { toggleMuscle(m.muscleId) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(levelColor(m.intensityLevel)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${m.label} (${Formatters.formatNumber(m.effectiveSets, 1)})",
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) Color.Black else RepLensColors.TextSecondary,
                    )
                }
            }
        }

        // Selected Muscle Breakdown Panel
        if (selectedStat != null) {
            Spacer(Modifier.height(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(RepLensColors.Accent.copy(alpha = 0.11f))
                    .border(1.dp, RepLensColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = selectedStat.label,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RepLensColors.Text,
                    )
                    RepLensBadge(
                        label = "${Formatters.formatNumber(selectedStat.effectiveSets, 1)} serii efekt.",
                        tone = BadgeTone.ACCENT,
                    )
                }

                val tonnagePart = if (selectedStat.tonnageKg > 0) {
                    " · Tonaż: ${Formatters.formatNumber(selectedStat.tonnageKg.toDouble(), 0)} kg"
                } else {
                    ""
                }
                Text(
                    text = "Bezpośrednie: ${Formatters.pluralizeSets(selectedStat.primarySets)} · " +
                        "Pomocnicze: ${Formatters.pluralizeSets(selectedStat.secondarySets)}$tonnagePart",
                    fontSize = 12.sp,
                    color = RepLensColors.TextSecondary,
                )

                if (selectedStat.exercises.isEmpty()) {
                    Text(
                        text = "Brak zaliczonych serii roboczych na tę partię w wybranym okresie.",
                        fontSize = 12.sp,
                        color = RepLensColors.TextMuted,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (ex in selectedStat.exercises) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(RepLensColors.SurfaceDeep)
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepLensColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Najlepsza seria: ${ex.bestSetLabel} (${Formatters.unitShort(ex.loadUnit)})",
                                        fontSize = 11.sp,
                                        color = RepLensColors.TextDim,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${Formatters.formatNumber(ex.effectiveSets, 1)} ser.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = RepLensColors.Accent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SilhouetteBox(
    title: String,
    regions: List<ParsedMuscleRegion>,
    basePaths: List<Path>,
    isFront: Boolean,
    statsByMuscle: Map<String, MuscleVolumeStat>,
    selectedMuscleId: String?,
    onTapMuscle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RepLensColors.SurfaceDeep)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = RepLensColors.TextMuted,
        )
        Spacer(Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(275.dp)
                .pointerInput(regions) {
                    detectTapGestures { tap ->
                        val scale = min(size.width / VIEW_W, size.height / VIEW_H)
                        val offsetX = (size.width - VIEW_W * scale) / 2f
                        val offsetY = (size.height - VIEW_H * scale) / 2f
                        val vx = (tap.x - offsetX) / scale
                        val vy = (tap.y - offsetY) / scale
                        if (vx in 0f..VIEW_W && vy in 0f..VIEW_H) {
                            val ix = (vx * 10f).toInt()
                            val iy = (vy * 10f).toInt()
                            val hit = regions.lastOrNull { reg ->
                                reg.hitRegions10x.any { it.contains(ix, iy) }
                            }
                            if (hit != null) {
                                onTapMuscle(hit.muscleId)
                            }
                        }
                    }
                },
        ) {
            val scale = min(size.width / VIEW_W, size.height / VIEW_H)
            val offsetX = (size.width - VIEW_W * scale) / 2f
            val offsetY = (size.height - VIEW_H * scale) / 2f

            withTransform({
                translate(offsetX, offsetY)
                scale(scale, scale, Offset.Zero)
            }) {
                // Head & hands
                drawCircle(color = Color(0xFF18181D), radius = 14f, center = Offset(80f, 25f))
                drawCircle(
                    color = Color(0xFF2C2C34),
                    radius = 14f,
                    center = Offset(80f, 25f),
                    style = Stroke(width = 1.2f),
                )
                drawCircle(color = Color(0xFF18181D), radius = 6f, center = Offset(30f, 165f))
                drawCircle(color = Color(0xFF18181D), radius = 6f, center = Offset(130f, 165f))

                // Neck, knees, feet
                for (bp in basePaths) {
                    drawPath(path = bp, color = Color(0xFF18181D))
                }

                // Muscle regions
                for (region in regions) {
                    val level = statsByMuscle[region.muscleId]?.intensityLevel ?: 0
                    val fill = levelColor(level)
                    val isSelected = selectedMuscleId == region.muscleId
                    for (path in region.composePaths) {
                        drawPath(path = path, color = fill)
                        drawPath(
                            path = path,
                            color = if (isSelected) RepLensColors.Text else RepLensColors.Bg,
                            style = Stroke(width = if (isSelected) 2f else 1.1f),
                        )
                    }
                }

                if (isFront) {
                    drawLine(
                        color = RepLensColors.Bg,
                        start = Offset(80f, 98f),
                        end = Offset(80f, 155f),
                        strokeWidth = 1f,
                    )
                    drawLine(
                        color = RepLensColors.Bg,
                        start = Offset(68f, 114f),
                        end = Offset(92f, 114f),
                        strokeWidth = 1f,
                    )
                    drawLine(
                        color = RepLensColors.Bg,
                        start = Offset(68f, 131f),
                        end = Offset(92f, 131f),
                        strokeWidth = 1f,
                    )
                }
            }
        }
    }
}
