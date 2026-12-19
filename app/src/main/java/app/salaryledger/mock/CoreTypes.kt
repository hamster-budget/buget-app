package app.salaryledger.mock

// Task 8에서 Rust 연결이 끝나면 이 파일을 지우고 import를 uniffi.ledger_core로 바꾼다.

enum class Category {
    FOOD, CAFE_SNACK, CONVENIENCE_MART, SHOPPING, TRANSPORT, SUBSCRIPTION,
    HOUSING_TELECOM, HOBBY_LEISURE, BEAUTY, HEALTH, ETC, UNCATEGORIZED,
}

/** [category]가 null이면 남은 돈이다. */
data class BarSegment(val category: Category?, val fraction: Double)

data class BarLayout(val segments: List<BarSegment>, val budgetMarker: Double?)
