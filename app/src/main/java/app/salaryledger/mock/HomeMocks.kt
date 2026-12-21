package app.salaryledger.mock

import app.salaryledger.ui.format.formatWon
import app.salaryledger.ui.home.CategoryRow
import app.salaryledger.ui.home.FixedRow
import app.salaryledger.ui.home.HomeUiState
import app.salaryledger.ui.home.sharePercents
import app.salaryledger.ui.theme.label
import uniffi.ledger_core.BarLayout
import uniffi.ledger_core.BarSegment
import uniffi.ledger_core.Category

// Task 13에서 HomeViewModel이 실제 값을 만들면 이 파일을 지운다.

// 파일에 적힌 순서대로 만들어지므로 homeMocks보다 위에 둔다.
private val fixedItems = listOf(
    Triple("월세", "25일 · 완료", 450_000L),
    Triple("관리비", "말일 · 완료", 70_000L),
    Triple("유튜브 프리미엄", "5일 · 완료", 14_900L),
    Triple("넷플릭스", "17일 · 예정", 17_000L),
    Triple("통신비", "20일 · 예정", 55_000L),
)

/** ◀ ▶로 넘겨 보는 예시 화면. */
val homeMocks: List<HomeUiState> = listOf(
    // 저축과 고정지출이 월급보다 많다.
    mockHome("10.25 ~ 11.24", savings = 2_000_000, spent = listOf(Category.FOOD to 30_000L)),
    // 초과. 모든 카테고리 색을 볼 수 있다.
    mockHome(
        "11.25 ~ 12.24",
        spent = listOf(
            Category.FOOD to 382_000L, Category.SHOPPING to 255_700L, Category.CAFE_SNACK to 130_550L,
            Category.HOBBY_LEISURE to 99_000L, Category.TRANSPORT to 88_580L, Category.CONVENIENCE_MART to 76_400L,
            Category.BEAUTY to 65_000L, Category.HEALTH to 52_300L, Category.HOUSING_TELECOM to 42_000L,
            Category.SUBSCRIPTION to 30_900L, Category.ETC to 21_334L, Category.UNCATEGORIZED to 17_336L,
        ),
    ),
    // 목업과 같은 기본 화면.
    mockHome("12.25 ~ 1.24"),
    // 추가 수입, 확인 필요, 알림 권한 꺼짐.
    mockHome(
        "1.25 ~ 2.24",
        extraIncome = 1_000_000,
        extraToSavings = 700_000,
        spent = listOf(
            Category.FOOD to 248_300L, Category.SHOPPING to 189_000L, Category.HOBBY_LEISURE to 120_000L,
            Category.CAFE_SNACK to 64_200L, Category.TRANSPORT to 52_750L, Category.CONVENIENCE_MART to 31_480L,
        ),
        needsReviewCount = 2,
        accessMissing = true,
    ),
).let { list ->
    list.mapIndexed { i, state -> state.copy(canGoPrev = i > 0, canGoNext = i < list.lastIndex) }
}

const val HOME_MOCK_START = 2

private fun mockHome(
    periodLabel: String,
    savings: Long = 600_000,
    extraIncome: Long = 0,
    extraToSavings: Long = 0,
    spent: List<Pair<Category, Long>> = listOf(
        Category.FOOD to 212_000L, Category.SHOPPING to 155_700L, Category.CAFE_SNACK to 50_550L,
        Category.TRANSPORT to 48_580L, Category.ETC to 21_334L,
    ),
    needsReviewCount: Int = 0,
    accessMissing: Boolean = false,
): HomeUiState {
    val salary = 2_400_000L
    val income = salary + extraIncome
    val savingsTotal = savings + extraToSavings
    val fixedTotal = fixedItems.sumOf { it.third }
    val spendable = income - savingsTotal - fixedTotal
    val spentTotal = spent.sumOf { it.second }
    val remaining = spendable - spentTotal
    val over = remaining < 0
    val barTotal = if (over) spentTotal else spendable
    val segments = spent.map { (category, amount) -> BarSegment(category, amount.toDouble() / barTotal) }
    val (headline, headlineAmount) = when {
        spendable <= 0 -> "쓸 수 있는 돈이 없어요" to "0원"
        over -> "쓸 수 있는 돈을 넘겼어요" to "${formatWon(-remaining)} 초과"
        else -> "남은 돈" to formatWon(remaining)
    }
    val allocated = savingsTotal + fixedTotal + maxOf(spendable, 0)
    return HomeUiState(
        periodLabel = periodLabel,
        incomeLabel = if (extraIncome > 0) "이번 달 수입" else "이번 달 월급",
        incomeText = formatWon(income),
        incomeNote = if (extraIncome > 0) "월급 + 설 상여금" else null,
        savingsText = formatWon(savingsTotal),
        fixedText = formatWon(fixedTotal),
        spendableText = formatWon(spendable),
        allocation = listOf(savingsTotal, fixedTotal, maxOf(spendable, 0)).map { it.toFloat() / allocated },
        headline = headline,
        headlineAmount = headlineAmount,
        usedLine = if (spendable < 0) "저축과 고정지출이 수입보다 ${formatWon(-spendable)} 많아요"
        else "쓸 수 있는 돈 ${formatWon(spendable)} 중 ${formatWon(spentTotal)} 사용",
        bar = BarLayout(
            segments = if (over) segments else segments + BarSegment(null, remaining.toDouble() / barTotal),
            budgetMarker = if (over) maxOf(spendable, 0).toDouble() / spentTotal else null,
        ),
        barDescription = "쓸 수 있는 돈 ${formatWon(spendable)} 중 " +
            spent.joinToString { (category, amount) -> "${category.label()} ${formatWon(amount)}" } +
            if (over) ", ${formatWon(-remaining)} 초과" else ", 남은 돈 ${formatWon(remaining)}",
        categories = spent.zip(sharePercents(spent.map { it.second })) { (category, amount), percent ->
            CategoryRow(category, formatWon(amount), "$percent%")
        },
        fixedRows = fixedItems.map { (name, due, amount) -> FixedRow(name, name, due, due.endsWith("완료"), formatWon(amount)) },
        needsReviewCount = needsReviewCount,
        notificationAccessMissing = accessMissing,
        canGoPrev = false,
        canGoNext = false,
    )
}
