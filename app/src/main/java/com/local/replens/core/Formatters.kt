package com.local.replens.core

import com.local.replens.data.model.LoadUnit
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong

data class UnitOption(
    val value: LoadUnit,
    val label: String,
    val description: String,
)

object Formatters {

    val UNIT_OPTIONS = listOf(
        UnitOption(LoadUnit.KG, "Kilogramy", "Wolne ciężary: sztanga, hantle, suwnica"),
        UnitOption(LoadUnit.PLATES, "Sztabki", "Brama i maszyny bez podziałki — np. 6,5 szt."),
        UnitOption(LoadUnit.BW_PLUS, "Ciężar ciała", "Podciąganie, dipy — wpisujesz dociążenie w kg"),
    )

    val MONTHS = listOf(
        "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
        "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień",
    )

    private val MONTHS_GENITIVE = listOf(
        "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia",
    )

    val SHORT_MONTHS = listOf(
        "Sty", "Lut", "Mar", "Kwi", "Maj", "Cze",
        "Lip", "Sie", "Wrz", "Paź", "Lis", "Gru",
    )

    val WEEKDAYS_SHORT = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")

    private val WEEKDAYS_LONG = mapOf(
        DayOfWeek.MONDAY to "poniedziałek",
        DayOfWeek.TUESDAY to "wtorek",
        DayOfWeek.WEDNESDAY to "środa",
        DayOfWeek.THURSDAY to "czwartek",
        DayOfWeek.FRIDAY to "piątek",
        DayOfWeek.SATURDAY to "sobota",
        DayOfWeek.SUNDAY to "niedziela",
    )

    fun unitShort(unit: LoadUnit): String = when (unit) {
        LoadUnit.KG -> "kg"
        LoadUnit.PLATES -> "szt."
        LoadUnit.BW_PLUS -> "BW + kg"
    }

    fun unitInputLabel(unit: LoadUnit): String = when (unit) {
        LoadUnit.KG -> "kg"
        LoadUnit.PLATES -> "szt."
        LoadUnit.BW_PLUS -> "+kg"
    }

    /** Formats 12.5 -> "12,5", 6.0 -> "6", null/NaN -> "–". */
    fun formatNumber(value: Double?, maxFractionDigits: Int = 2): String {
        if (value == null || !value.isFinite()) return "–"
        if (maxFractionDigits <= 0) {
            return value.roundToLong().toString()
        }
        val factor = 10.0.pow(maxFractionDigits)
        val rounded = (value * factor).roundToLong().toDouble() / factor
        val asLong = rounded.toLong()
        return if (abs(rounded - asLong.toDouble()) < 1e-9) {
            asLong.toString()
        } else {
            val formatted = "%.${maxFractionDigits}f".format(java.util.Locale.US, rounded)
                .trimEnd('0')
                .trimEnd('.')
            formatted.replace('.', ',')
        }
    }

    fun toEditableInput(value: Double?): String {
        if (value == null || !value.isFinite()) return ""
        return formatNumber(value, 2).takeIf { it != "–" } ?: ""
    }

    fun formatLoad(unit: LoadUnit, value: Double?): String {
        if (unit == LoadUnit.BW_PLUS) {
            return if (value != null && value > 0.0) "BW + ${formatNumber(value)} kg" else "BW"
        }
        if (value == null) return "–"
        return if (unit == LoadUnit.KG) "${formatNumber(value)} kg" else "${formatNumber(value)} szt."
    }

    fun formatGhost(unit: LoadUnit, load: Double?, reps: Int?): String {
        val loadPart = when (unit) {
            LoadUnit.KG -> if (load == null) "–" else "${formatNumber(load)}kg"
            LoadUnit.PLATES -> if (load == null) "–" else "${formatNumber(load)} szt."
            LoadUnit.BW_PLUS -> if (load != null && load > 0.0) "BW+${formatNumber(load)}kg" else "BW"
        }
        return "$loadPart × ${reps ?: "–"}"
    }

    fun parseDecimal(text: String): Double? {
        val normalized = text.trim().replace(',', '.')
        if (normalized.isEmpty() || normalized == ".") return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        return parsed.takeIf { it.isFinite() }
    }

    fun parseInteger(text: String): Int? {
        val normalized = text.trim()
        if (normalized.isEmpty()) return null
        return normalized.toIntOrNull()
    }

    fun sanitizeDecimalInput(text: String): String {
        val allowed = buildString {
            var seenSep = false
            for (ch in text) {
                if (ch in '0'..'9') {
                    append(ch)
                } else if ((ch == ',' || ch == '.') && !seenSep) {
                    append(ch)
                    seenSep = true
                }
            }
        }
        return allowed.take(7)
    }

    fun sanitizeIntegerInput(text: String, maxLength: Int = 3): String =
        text.filter { it in '0'..'9' }.take(maxLength)

    fun formatRepRange(min: Int?, max: Int?): String = when {
        min != null && min > 0 && max != null && max > 0 -> if (min == max) "$min" else "$min–$max"
        min != null && min > 0 -> "$min+"
        max != null && max > 0 -> "≤$max"
        else -> ""
    }

    /* ---------------------------- Dates & Times ---------------------------- */

    fun parseIsoToZoned(iso: String, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime? =
        runCatching { Instant.parse(iso).atZone(zone) }
            .recoverCatching { OffsetDateTime.parse(iso).atZoneSameInstant(zone) }
            .recoverCatching { LocalDate.parse(iso.take(10)).atStartOfDay(zone) }
            .getOrNull()

    fun parseIsoMillis(iso: String): Long =
        parseIsoToZoned(iso)?.toInstant()?.toEpochMilli() ?: 0L

    fun parseLocalDateSafe(yyyyMmDd: String): LocalDate =
        runCatching { LocalDate.parse(yyyyMmDd.take(10)) }.getOrElse { LocalDate.now() }

    fun dayKey(date: LocalDate = LocalDate.now()): String = date.toString()

    fun dayKeyFromIso(iso: String, zone: ZoneId = ZoneId.systemDefault()): String =
        parseIsoToZoned(iso, zone)?.toLocalDate()?.toString() ?: iso.take(10)

    fun formatDateLong(date: LocalDate): String =
        "${date.dayOfMonth} ${MONTHS_GENITIVE[date.monthValue - 1]} ${date.year}"

    fun formatDateLongIso(iso: String): String {
        val date = parseIsoToZoned(iso)?.toLocalDate() ?: return iso.take(10)
        return formatDateLong(date)
    }

    fun formatDayHeading(date: LocalDate): String {
        val wd = WEEKDAYS_LONG[date.dayOfWeek] ?: ""
        return "$wd, ${date.dayOfMonth} ${MONTHS_GENITIVE[date.monthValue - 1]}"
    }

    fun formatDayHeadingIso(iso: String): String {
        val date = parseIsoToZoned(iso)?.toLocalDate() ?: return iso.take(10)
        return formatDayHeading(date)
    }

    fun formatTimeIso(iso: String): String {
        val zdt = parseIsoToZoned(iso) ?: return ""
        return "%02d:%02d".format(zdt.hour, zdt.minute)
    }

    fun formatDuration(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000.0).roundToLong()
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "%d h %02d min".format(h, m) else "%d min".format(m)
    }

    fun formatClock(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun formatCountdown(ms: Long): String {
        val totalSeconds = ceil(ms.coerceAtLeast(0L) / 1000.0).toLong()
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%d:%02d".format(m, s)
    }

    fun startOfWeekEpochMillis(
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun getLocalDayBounds(
        date: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<String, String> {
        val start = date.atStartOfDay(zone).toInstant().toString()
        val end = date.atTime(23, 59, 59, 999_000_000).atZone(zone).toInstant().toString()
        return start to end
    }

    fun buildEatenAtForDate(
        targetDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val now = ZonedDateTime.now(zone)
        if (targetDate == now.toLocalDate()) {
            return now.toInstant().toString()
        }
        val combined = ZonedDateTime.of(
            targetDate,
            LocalTime.of(now.hour, now.minute, now.second),
            zone,
        )
        return combined.toInstant().toString()
    }

    fun copyTimestampToTargetDate(
        originalIso: String,
        targetDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val src = parseIsoToZoned(originalIso, zone) ?: ZonedDateTime.now(zone)
        return ZonedDateTime.of(
            targetDate,
            LocalTime.of(src.hour, src.minute, src.second),
            zone,
        ).toInstant().toString()
    }

    /* ---------------------------- Polish Plurals --------------------------- */

    fun pluralizeSets(n: Int): String {
        if (n == 1) return "1 seria"
        val lastDigit = abs(n) % 10
        val lastTwo = abs(n) % 100
        return if (lastDigit in 2..4 && lastTwo !in 12..14) "$n serie" else "$n serii"
    }

    fun pluralizeExercises(n: Int): String {
        if (n == 1) return "1 ćwiczenie"
        val lastDigit = abs(n) % 10
        val lastTwo = abs(n) % 100
        return if (lastDigit in 2..4 && lastTwo !in 12..14) "$n ćwiczenia" else "$n ćwiczeń"
    }

    fun pluralizeWorkouts(n: Int): String {
        if (n == 1) return "1 trening"
        val lastDigit = abs(n) % 10
        val lastTwo = abs(n) % 100
        return if (lastDigit in 2..4 && lastTwo !in 12..14) "$n treningi" else "$n treningów"
    }

    fun generateKey(): String = UUID.randomUUID().toString()
}
