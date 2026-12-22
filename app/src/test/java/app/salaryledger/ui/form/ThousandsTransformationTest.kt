package app.salaryledger.ui.form

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class ThousandsTransformationTest {
    private fun shown(digits: String) = ThousandsTransformation.filter(AnnotatedString(digits))

    @Test
    fun insertsCommasEveryThreeDigits() {
        assertEquals("", shown("").text.text)
        assertEquals("7", shown("7").text.text)
        assertEquals("999", shown("999").text.text)
        assertEquals("1,000", shown("1000").text.text)
        assertEquals("2,400,000", shown("2400000").text.text)
        assertEquals("999,999,999", shown("999999999").text.text)
    }

    @Test
    fun cursorPositionsMapBothWays() {
        val map = shown("2400000").offsetMapping // 2,400,000
        assertEquals(listOf(0, 1, 3, 4, 5, 7, 8, 9), (0..7).map(map::originalToTransformed))
        assertEquals(listOf(0, 1, 1, 2, 3, 4, 4, 5, 6, 7), (0..9).map(map::transformedToOriginal))
        val short = shown("999").offsetMapping
        assertEquals(listOf(0, 1, 2, 3), (0..3).map(short::originalToTransformed))
        assertEquals(listOf(0, 1, 2, 3), (0..3).map(short::transformedToOriginal))
        val empty = shown("").offsetMapping
        assertEquals(0, empty.originalToTransformed(0))
        assertEquals(0, empty.transformedToOriginal(0))
    }

    @Test
    fun digitsOnlyKeepsAsciiDigitsUpToTheLimit() {
        assertEquals("2400000", digitsOnly("2,400,000원", 9))
        assertEquals("999999999", digitsOnly("9999999999", 9))
        assertEquals("", digitsOnly("이백만 ١٢٣ １２３", 9))
        assertEquals("25", digitsOnly("25일", 2))
    }

    @Test
    fun digitsOnlyDropsLeadingZeros() {
        // 앞에 0을 끼워 넣으면 "0,600,000"처럼 보인다.
        assertEquals("600000", digitsOnly("0600000", 9))
        assertEquals("5", digitsOnly("05", 2))
        assertEquals("", digitsOnly("000", 9))
        assertEquals("100", digitsOnly("100", 9))
    }
}
