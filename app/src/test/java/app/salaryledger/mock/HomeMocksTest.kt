package app.salaryledger.mock

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMocksTest {
    @Test
    fun amountsMatchTheMockup() {
        val start = homeMocks[HOME_MOCK_START]
        assertEquals("704,936원", start.headlineAmount)
        assertEquals("쓸 수 있는 돈 1,193,100원 중 488,164원 사용", start.usedLine)
        assertEquals(
            listOf("0원", "68,000원 초과", "704,936원", "1,004,936원"),
            homeMocks.map { it.headlineAmount },
        )
    }

    @Test
    fun barsAreFilledExactly() {
        homeMocks.forEach { state ->
            assertEquals(state.periodLabel, 1.0, state.bar.segments.sumOf { it.fraction }, 1e-9)
            assertEquals(state.periodLabel, 1f, state.allocation.sum(), 1e-5f)
        }
    }
}
