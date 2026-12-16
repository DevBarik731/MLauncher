package dev.mlauncher.data.system

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class HomeDateFormatterTest {

    @Test
    fun `ordinalDay handles teens and standard suffixes`() {
        assertEquals("1st", HomeDateFormatter.ordinalDay(1))
        assertEquals("2nd", HomeDateFormatter.ordinalDay(2))
        assertEquals("3rd", HomeDateFormatter.ordinalDay(3))
        assertEquals("4th", HomeDateFormatter.ordinalDay(4))
        assertEquals("11th", HomeDateFormatter.ordinalDay(11))
        assertEquals("12th", HomeDateFormatter.ordinalDay(12))
        assertEquals("13th", HomeDateFormatter.ordinalDay(13))
        assertEquals("20th", HomeDateFormatter.ordinalDay(20))
        assertEquals("23rd", HomeDateFormatter.ordinalDay(23))
    }

    @Test
    fun `formatHeroDate produces lowercase weekday and ordinal date`() {
        val (weekday, formatted) = HomeDateFormatter.formatHeroDate(
            LocalDate.of(2024, 9, 20),
            Locale.US,
        )
        assertEquals("friday", weekday)
        assertEquals("20th september, 2024.", formatted)
    }
}
