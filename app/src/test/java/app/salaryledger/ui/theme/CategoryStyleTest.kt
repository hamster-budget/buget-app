package app.salaryledger.ui.theme

import androidx.compose.ui.graphics.Color
import app.salaryledger.mock.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryStyleTest {
    @Test
    fun labelsAndClientColors() {
        assertEquals("음식", Category.FOOD.label())
        assertEquals("카페·간식", Category.CAFE_SNACK.label())
        assertEquals("미분류", Category.UNCATEGORIZED.label())
        assertEquals(Color(0xFF2FA56B), Category.FOOD.color())
        assertEquals(Color(0xFFE86AA6), Category.TRANSPORT.color())
        assertEquals(Color(0xFFE6B422), Category.SUBSCRIPTION.color())
        // 색이 겹치지 않는다.
        assertEquals(Category.entries.size, Category.entries.map { it.color() }.toSet().size)
    }
}
