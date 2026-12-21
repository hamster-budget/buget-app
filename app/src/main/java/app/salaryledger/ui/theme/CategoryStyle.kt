package app.salaryledger.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import app.salaryledger.R
import app.salaryledger.mock.Category

fun Category.label(): String = when (this) {
    Category.FOOD -> "음식"
    Category.CAFE_SNACK -> "카페·간식"
    Category.CONVENIENCE_MART -> "편의점·마트"
    Category.SHOPPING -> "쇼핑"
    Category.TRANSPORT -> "교통"
    Category.SUBSCRIPTION -> "구독"
    Category.HOUSING_TELECOM -> "주거·통신"
    Category.HOBBY_LEISURE -> "취미·여가"
    Category.BEAUTY -> "미용"
    Category.HEALTH -> "의료·건강"
    Category.ETC -> "기타"
    Category.UNCATEGORIZED -> "미분류"
}

fun Category.color(): Color = when (this) {
    Category.FOOD -> Color(0xFF2FA56B)
    Category.CAFE_SNACK -> Color(0xFFF08A3C)
    Category.CONVENIENCE_MART -> Color(0xFF0E9384)
    Category.SHOPPING -> Color(0xFF3B82F6)
    Category.TRANSPORT -> Color(0xFFE86AA6)
    Category.SUBSCRIPTION -> Color(0xFFE6B422)
    Category.HOUSING_TELECOM -> Color(0xFF6B5BD6)
    Category.HOBBY_LEISURE -> Color(0xFF5CC8F5)
    Category.BEAUTY -> Color(0xFFB45309)
    Category.HEALTH -> Color(0xFFA3A635)
    Category.ETC -> Color(0xFF8E8E93)
    Category.UNCATEGORIZED -> Color(0xFFB0B0B5)
}

@DrawableRes
fun Category.icon(): Int = when (this) {
    Category.FOOD -> R.drawable.ic_cat_food
    Category.CAFE_SNACK -> R.drawable.ic_cat_cafe
    Category.CONVENIENCE_MART -> R.drawable.ic_cat_mart
    Category.SHOPPING -> R.drawable.ic_cat_shopping
    Category.TRANSPORT -> R.drawable.ic_cat_transport
    Category.SUBSCRIPTION -> R.drawable.ic_cat_subscription
    Category.HOUSING_TELECOM -> R.drawable.ic_cat_housing
    Category.HOBBY_LEISURE -> R.drawable.ic_cat_hobby
    Category.BEAUTY -> R.drawable.ic_cat_beauty
    Category.HEALTH -> R.drawable.ic_cat_health
    Category.ETC -> R.drawable.ic_cat_etc
    Category.UNCATEGORIZED -> R.drawable.ic_cat_uncategorized
}
