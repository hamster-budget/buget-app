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

    @Test
    fun shortFormRoundsToATenthOfTenThousand() {
        assertEquals("60만", formatManWon(600_000))
        assertEquals("60.7만", formatManWon(606_900))
        assertEquals("119.3만", formatManWon(1_193_100))
        assertEquals("0만", formatManWon(0))
        assertEquals("0.5만", formatManWon(5_000))
        // 반올림해서 올라가면 소수 자리가 없어진다.
        assertEquals("100만", formatManWon(999_950))
        assertEquals("1,234.5만", formatManWon(12_345_000))
        assertEquals("−20.7만", formatManWon(-206_900))
    }
}
