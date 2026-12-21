package app.salaryledger.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    @Test
    fun formatsWon() {
        assertEquals("1,193,100원", formatWon(1_193_100))
        assertEquals("0원", formatWon(0))
        assertEquals("−68,000원", formatWon(-68_000))
    }
}
