package app.salaryledger.mock

import app.salaryledger.ui.format.formatManWon
import app.salaryledger.ui.format.formatWon
import app.salaryledger.ui.home.CategoryRow
import app.salaryledger.ui.home.FixedRow
import app.salaryledger.ui.home.HomeUiState
import app.salaryledger.ui.home.OverBudget
import app.salaryledger.ui.home.RecentRow
import app.salaryledger.ui.theme.label
import uniffi.ledger_core.BarLayout
import uniffi.ledger_core.BarSegment
import uniffi.ledger_core.Category
import java.util.Locale

// Task 13에서 HomeViewModel이 실제 값을 만들면 이 파일을 지운다.

// 파일에 적힌 순서대로 만들어지므로 homeMocks보다 위에 둔다. 이름, 나가는 날, 나갔는지, 금액.
private data class MockFixed(val name: String, val day: String, val done: Boolean, val amount: Long)

private val fixedItems = listOf(
    MockFixed("월세", "25일", true, 450_000),
    MockFixed("관리비", "말일", true, 70_000),
    MockFixed("음악 구독", "3일", true, 14_900),
    MockFixed("통신비", "10일", false, 55_000),
    MockFixed("넷플릭스", "15일", false, 17_000),
)

// 홈에는 두 건만 보인다. 어느 두 건을 보일지는 Task 13에서 정한다. 지금은 Figma의 예시와 같다.
private val fixedShown = listOf("월세", "통신비")

private val recentItems = listOf(
    RecentRow("r1", "배달의민족", "12:24 · 음식", Category.FOOD, formatWon(-18_900)),
    RecentRow("r2", "지하철", "08:41 · 교통", Category.TRANSPORT, formatWon(-1_550)),
)

/** 기간을 골라 넘겨 보는 예시 화면. */
val homeMocks: List<HomeUiState> = listOf(
    // 저축과 고정지출이 월급보다 많다.
    mockHome("10/25 ~ 11/24", savings = 2_000_000, spent = listOf(Category.FOOD to 30_000L)),
    // 초과. 모든 카테고리 색을 볼 수 있다.
    mockHome(
        "11/25 ~ 12/24",
        spent = listOf(
            Category.FOOD to 382_000L, Category.SHOPPING to 255_700L, Category.CAFE_SNACK to 130_550L,
            Category.HOBBY_LEISURE to 99_000L, Category.TRANSPORT to 88_580L, Category.CONVENIENCE_MART to 76_400L,
            Category.BEAUTY to 65_000L, Category.HEALTH to 52_300L, Category.HOUSING_TELECOM to 42_000L,
            Category.SUBSCRIPTION to 30_900L, Category.ETC to 21_334L, Category.UNCATEGORIZED to 17_336L,
        ),
    ),
    // Figma와 같은 기본 화면. 지금 기간이다.
    mockHome("12/25 ~ 1/24", paydayText = "월급일까지 17일"),
    // 추가 수입, 확인 필요, 알림 권한 꺼짐.
    mockHome(
        "1/25 ~ 2/24",
        extraIncome = 1_000_000,
        extraToSavings = 700_000,
        spent = listOf(
            Category.FOOD to 248_300L, Category.SHOPPING to 189_000L, Category.HOBBY_LEISURE to 120_000L,
            Category.CAFE_SNACK to 64_200L, Category.TRANSPORT to 52_750L, Category.CONVENIENCE_MART to 31_480L,
        ),
        needsReviewCount = 2,
        accessMissing = true,
    ),
)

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
    paydayText: String? = null,
    needsReviewCount: Int = 0,
    accessMissing: Boolean = false,
): HomeUiState {
    val salary = 2_400_000L
    val income = salary + extraIncome
    val savingsTotal = savings + extraToSavings
    val fixedTotal = fixedItems.sumOf { it.amount }
    val spendable = income - savingsTotal - fixedTotal
    val spentTotal = spent.sumOf { it.second }
    val remaining = spendable - spentTotal
    val over = spendable > 0 && remaining < 0
    val barTotal = if (remaining < 0) spentTotal else spendable
    val segments = spent.map { (category, amount) -> BarSegment(category, amount.toDouble() / barTotal) }
    val allocated = savingsTotal + fixedTotal + maxOf(spendable, 0)
    return HomeUiState(
        periodLabel = periodLabel,
        headline = if (over) "초과 금액" else "남은 돈",
        headlineAmount = formatWon(if (over) -remaining else maxOf(remaining, 0)),
        usedLine = when {
            spendable <= 0 -> "저축과 고정지출이 수입보다\n${formatWon(-spendable)} 많아요"
            over -> "이번 기간 지출 ${formatWon(spentTotal)}"
            else -> "쓸 수 있는 돈 ${formatWon(spendable)} 중\n${formatWon(spentTotal)} 사용"
        },
        paydayText = paydayText,
        over = if (over) OverBudget(String.format(Locale.KOREA, "%.1f%% 사용", spentTotal * 100.0 / spendable), "${formatWon(-remaining)} 초과") else null,
        incomeLabel = if (extraIncome > 0) "이번 달 수입" else "이번 달 월급",
        incomeText = formatWon(income),
        incomeNote = if (extraIncome > 0) "월급 + 설 상여금" else null,
        allocation = listOf(savingsTotal, fixedTotal, maxOf(spendable, 0)).map { it.toFloat() / allocated },
        savingsShort = formatManWon(savingsTotal),
        fixedShort = formatManWon(fixedTotal),
        spendableShort = formatManWon(spendable),
        spendableText = formatWon(spendable),
        bar = BarLayout(
            segments = if (remaining < 0) segments else segments + BarSegment(null, remaining.toDouble() / barTotal),
            budgetMarker = if (remaining < 0) maxOf(spendable, 0).toDouble() / spentTotal else null,
        ),
        barDescription = "쓸 수 있는 돈 ${formatWon(spendable)} 중 " +
            spent.joinToString { (category, amount) -> "${category.label()} ${formatWon(amount)}" } +
            if (remaining < 0) ", ${formatWon(-remaining)} 초과" else ", 남은 돈 ${formatWon(remaining)}",
        categories = spent.map { (category, amount) -> CategoryRow(category, formatWon(amount)) },
        fixedRows = fixedItems.filter { it.name in fixedShown }.map { FixedRow(it.name, it.name, it.day, it.done, formatWon(it.amount)) },
        fixedCount = fixedItems.size,
        recent = recentItems,
        needsReviewCount = needsReviewCount,
        notificationAccessMissing = accessMissing,
    )
}
