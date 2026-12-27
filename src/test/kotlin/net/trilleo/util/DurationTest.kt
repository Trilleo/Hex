package net.trilleo.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DurationTest {
    private fun ms(days: Long = 0, hours: Long = 0, minutes: Long = 0, seconds: Long = 0): Long =
        (((days * 24 + hours) * 60 + minutes) * 60 + seconds) * 1000

    @Test
    fun `a duration to edit is written the way one is typed`() {
        assertEquals("0s", Duration.exact(0))
        assertEquals("45s", Duration.exact(ms(seconds = 45)))
        assertEquals("1m", Duration.exact(ms(minutes = 1)))
        assertEquals("1m30s", Duration.exact(ms(seconds = 90)))
        assertEquals("20m", Duration.exact(ms(minutes = 20)))
        assertEquals("2h30m", Duration.exact(ms(hours = 2, minutes = 30)))
        assertEquals("1d3h20m", Duration.exact(ms(days = 1, hours = 3, minutes = 20)))
        assertEquals("10s", Duration.exact(ms(seconds = 10)))
        assertEquals("1.5s", Duration.exact(1500))
    }

    @Test
    fun `what is shown for editing is read back as the same duration`() {
        val seconds = (0..7200L) + (0..7 * 24 * 60L).map { it * 60 + it % 60 }
        val lengths = seconds.map { it * 1000 } + listOf(1L, 50, 999, 1001, 61_250, Duration.MAX_MS)
        assertEquals(emptyList<Long>(), lengths.filter { Duration.parse(Duration.exact(it)) != it })
    }

    @Test
    fun `what is typed is read in the unit it names`() {
        assertEquals(ms(days = 4), Duration.parse("4d"))
        assertEquals(ms(days = 1, hours = 12), Duration.parse("1d 12h"))
        assertEquals(ms(hours = 2, minutes = 30), Duration.parse("2h30m"))
        assertEquals(ms(seconds = 90), Duration.parse("1.5m"))
        assertEquals(ms(seconds = 90), Duration.parse("90"))
        assertEquals(0L, Duration.parse("0"))
        listOf("", "m", "4f", "1e3", "-5", "-5s", "1.2.3", "2h30", "1:00", "nan", "infinity", "soon").forEach {
            assertEquals(null, Duration.parse(it), it)
        }
    }

    @Test
    fun `a countdown is still written to be read`() {
        assertEquals("1:00", Duration.format(ms(minutes = 1)))
        assertEquals("2h 05m", Duration.format(ms(hours = 2, minutes = 5, seconds = 30)))
        assertEquals("1d 03h", Duration.format(ms(days = 1, hours = 3, minutes = 20)))
    }
}
