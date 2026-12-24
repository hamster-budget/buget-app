package app.salaryledger.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import app.salaryledger.R
import uniffi.ledger_core.Category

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

/** Figma 버전 B의 B/cat/… 변수 값이다. */
fun Category.color(): Color = when (this) {
    Category.FOOD -> Color(0xFF80B77C)
    Category.CAFE_SNACK -> Color(0xFFC98A5A)
    Category.CONVENIENCE_MART -> Color(0xFF4B9378)
    Category.SHOPPING -> Color(0xFFF59951)
    Category.TRANSPORT -> Color(0xFFE58A9B)
    Category.SUBSCRIPTION -> Color(0xFFE3B43E)
    Category.HOUSING_TELECOM -> Color(0xFF74516B)
    Category.HOBBY_LEISURE -> Color(0xFFED582D)
    Category.BEAUTY -> Color(0xFFC77BA8)
    Category.HEALTH -> Color(0xFF6E9BC5)
    Category.ETC -> Color(0xFFA39A96)
    Category.UNCATEGORIZED -> Color(0xFFD9D2CD)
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
