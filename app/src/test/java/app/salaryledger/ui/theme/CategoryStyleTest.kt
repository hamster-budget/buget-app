package app.salaryledger.ui.theme

import androidx.compose.ui.graphics.Color
import uniffi.ledger_core.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryStyleTest {
    @Test
    fun labelsAndClientColors() {
        assertEquals("음식", Category.FOOD.label())
        assertEquals("카페·간식", Category.CAFE_SNACK.label())
        assertEquals("미분류", Category.UNCATEGORIZED.label())
        // Figma 버전 B의 B/cat/… 변수 값이다.
        assertEquals(Color(0xFF80B77C), Category.FOOD.color())
        assertEquals(Color(0xFFE58A9B), Category.TRANSPORT.color())
        assertEquals(Color(0xFFE3B43E), Category.SUBSCRIPTION.color())
        assertEquals(Color(0xFFD9D2CD), Category.UNCATEGORIZED.color())
        // 색이 겹치지 않는다.
        assertEquals(Category.entries.size, Category.entries.map { it.color() }.toSet().size)
    }
}
