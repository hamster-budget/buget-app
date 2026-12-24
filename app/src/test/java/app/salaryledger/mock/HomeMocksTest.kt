package app.salaryledger.mock

import app.salaryledger.ui.home.OverBudget
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMocksTest {
    @Test
    fun amountsMatchTheMockup() {
        val start = homeMocks[HOME_MOCK_START]
        assertEquals("12/25 ~ 1/24", start.periodLabel)
        assertEquals("남은 돈", start.headline)
        assertEquals("704,936원", start.headlineAmount)
        assertEquals("쓸 수 있는 돈 1,193,100원 중\n488,164원 사용", start.usedLine)
        assertEquals("월급일까지 17일", start.paydayText)
        assertEquals(listOf("60만", "60.7만", "119.3만"), listOf(start.savingsShort, start.fixedShort, start.spendableShort))
        assertEquals(listOf("0원", "68,000원", "704,936원", "787,370원"), homeMocks.map { it.headlineAmount })
    }

    @Test
    fun overBudgetSaysHowFarOver() {
        val over = homeMocks[1]
        assertEquals("초과 금액", over.headline)
        assertEquals("이번 기간 지출 1,261,100원", over.usedLine)
        // 1,261,100 ÷ 1,193,100
        assertEquals(OverBudget("105.7% 사용", "68,000원 초과"), over.over)
        assertEquals(listOf(null, null), listOf(homeMocks[0].over, homeMocks[HOME_MOCK_START].over))
    }

    @Test
    fun onlyTheCurrentPeriodCountsDownToPayday() {
        assertEquals(listOf(null, null, "월급일까지 17일", null), homeMocks.map { it.paydayText })
    }

    @Test
    fun fixedShowsTwoOfFive() {
        val start = homeMocks[HOME_MOCK_START]
        assertEquals(5, start.fixedCount)
        assertEquals(listOf("월세" to true, "통신비" to false), start.fixedRows.map { it.name to it.done })
    }

    @Test
    fun incomeNoteOnlyWithExtraIncome() {
        assertEquals(listOf(null, null, null, "월급 + 설 상여금"), homeMocks.map { it.incomeNote })
        assertEquals("3,400,000원", homeMocks.last().incomeText)
    }

    @Test
    fun barsAreFilledExactly() {
        homeMocks.forEach { state ->
            assertEquals(state.periodLabel, 1.0, state.bar.segments.sumOf { it.fraction }, 1e-9)
            assertEquals(state.periodLabel, 1f, state.allocation.sum(), 1e-5f)
        }
    }
}
