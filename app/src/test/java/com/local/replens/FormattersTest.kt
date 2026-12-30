package com.local.replens

import com.local.replens.core.Formatters
import com.local.replens.data.model.LoadUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    @Test
    fun `formatNumber formats Polish decimal comma and strips trailing zeros`() {
        assertEquals("12,5", Formatters.formatNumber(12.5))
        assertEquals("6", Formatters.formatNumber(6.0))
        assertEquals("82,45", Formatters.formatNumber(82.454, 2))
        assertEquals("–", Formatters.formatNumber(null))
        assertEquals("–", Formatters.formatNumber(Double.NaN))
    }

    @Test
    fun `parseDecimal accepts both Polish comma and dot separators`() {
        assertEquals(6.5, Formatters.parseDecimal("6,5") ?: -1.0, 1e-6)
        assertEquals(102.25, Formatters.parseDecimal(" 102.25 ") ?: -1.0, 1e-6)
        assertNull(Formatters.parseDecimal(""))
        assertNull(Formatters.parseDecimal("."))
        assertNull(Formatters.parseDecimal("abc"))
    }

    @Test
    fun `formatLoad and formatGhost support kg, plates and bw_plus`() {
        assertEquals("100 kg", Formatters.formatLoad(LoadUnit.KG, 100.0))
        assertEquals("6,5 szt.", Formatters.formatLoad(LoadUnit.PLATES, 6.5))
        assertEquals("BW", Formatters.formatLoad(LoadUnit.BW_PLUS, 0.0))
        assertEquals("BW + 15 kg", Formatters.formatLoad(LoadUnit.BW_PLUS, 15.0))

        assertEquals("80kg × 8", Formatters.formatGhost(LoadUnit.KG, 80.0, 8))
        assertEquals("7,5 szt. × 12", Formatters.formatGhost(LoadUnit.PLATES, 7.5, 12))
        assertEquals("BW+10kg × 6", Formatters.formatGhost(LoadUnit.BW_PLUS, 10.0, 6))
        assertEquals("BW × 10", Formatters.formatGhost(LoadUnit.BW_PLUS, 0.0, 10))
    }

    @Test
    fun `Polish pluralization handles 1, 2-4, 5+ and teen exceptions`() {
        assertEquals("1 seria", Formatters.pluralizeSets(1))
        assertEquals("3 serie", Formatters.pluralizeSets(3))
        assertEquals("5 serii", Formatters.pluralizeSets(5))
        assertEquals("12 serii", Formatters.pluralizeSets(12))
        assertEquals("22 serie", Formatters.pluralizeSets(22))

        assertEquals("1 trening", Formatters.pluralizeWorkouts(1))
        assertEquals("4 treningi", Formatters.pluralizeWorkouts(4))
        assertEquals("14 treningów", Formatters.pluralizeWorkouts(14))
    }
}
