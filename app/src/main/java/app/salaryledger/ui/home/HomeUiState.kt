package app.salaryledger.ui.home

import app.salaryledger.mock.BarLayout
import app.salaryledger.mock.Category

/** [shareText]는 전체 지출 중 이 카테고리의 비율이다. 예: "43%" */
data class CategoryRow(val category: Category, val amountText: String, val shareText: String)

data class FixedRow(
    val fixedId: String,
    val name: String,
    val dueText: String,
    val done: Boolean,
    val amountText: String,
)

data class HomeUiState(
    val periodLabel: String,
    /** "이번 달 월급" 또는 추가 수입이 있으면 "이번 달 수입" */
    val incomeLabel: String,
    val incomeText: String,
    /** 추가 수입이 있을 때 수입을 이루는 항목. 예: "월급 + 설 상여금" */
    val incomeNote: String?,
    val savingsText: String,
    val fixedText: String,
    val spendableText: String,
    /** 저축, 고정지출, 쓸 수 있는 돈의 비율. 수입이 0 이하면 비어 있다. */
    val allocation: List<Float>,
    val headline: String,
    val headlineAmount: String,
    val usedLine: String,
    val bar: BarLayout,
    val barDescription: String,
    val categories: List<CategoryRow>,
    val fixedRows: List<FixedRow>,
    val needsReviewCount: Int,
    val notificationAccessMissing: Boolean,
    val canGoPrev: Boolean,
    val canGoNext: Boolean,
)

/** 금액마다 전체에서 차지하는 비율(%)을 정수로 돌려준다. 반올림 때문에 합이 99나 101이 되지 않게, 버린 소수가 큰 순서로 1씩 더한다. */
fun sharePercents(amounts: List<Long>): List<Int> {
    val total = amounts.sum()
    if (total <= 0) return amounts.map { 0 }
    val floors = amounts.map { (it * 100 / total).toInt() }
    val bump = amounts.indices.sortedByDescending { amounts[it] * 100 % total }.take(100 - floors.sum()).toSet()
    return floors.mapIndexed { i, percent -> if (i in bump) percent + 1 else percent }
}
