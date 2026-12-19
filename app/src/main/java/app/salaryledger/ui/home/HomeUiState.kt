package app.salaryledger.ui.home

import app.salaryledger.mock.BarLayout
import app.salaryledger.mock.Category

data class CategoryRow(val category: Category, val amountText: String)

data class FixedRow(
    val fixedId: String,
    val name: String,
    val dueText: String,
    val done: Boolean,
    val amountText: String,
)

data class HomeUiState(
    val periodLabel: String,
    val incomeLine: String,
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
