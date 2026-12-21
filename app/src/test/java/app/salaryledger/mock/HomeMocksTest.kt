package app.salaryledger.mock

import app.salaryledger.ui.home.sharePercents
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMocksTest {
    @Test
    fun amountsMatchTheMockup() {
        val start = homeMocks[HOME_MOCK_START]
        assertEquals("704,936원", start.headlineAmount)
        assertEquals("쓸 수 있는 돈 1,193,100원 중 488,164원 사용", start.usedLine)
        assertEquals(
            listOf("0원", "68,000원 초과", "704,936원", "787,370원"),
            homeMocks.map { it.headlineAmount },
        )
    }

    @Test
    fun sharesAreOfTotalSpending() {
        // 43.4, 31.9, 10.4, 9.95, 4.4를 내림하면 합이 97이다. 버린 소수가 큰 교통, 쇼핑, 음식에 1씩 더한다.
        assertEquals(listOf("44%", "32%", "10%", "10%", "4%"), homeMocks[HOME_MOCK_START].categories.map { it.shareText })
        homeMocks.forEach { state ->
            assertEquals(state.periodLabel, 100, state.categories.sumOf { it.shareText.dropLast(1).toInt() })
        }
        assertEquals(listOf(0, 0), sharePercents(listOf(0L, 0L)))
        assertEquals(listOf(34, 33, 33), sharePercents(listOf(1L, 1L, 1L)))
        assertEquals(emptyList<Int>(), sharePercents(emptyList()))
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
