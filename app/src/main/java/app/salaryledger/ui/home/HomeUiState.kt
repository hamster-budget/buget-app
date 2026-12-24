package app.salaryledger.ui.home

import uniffi.ledger_core.BarLayout
import uniffi.ledger_core.Category

data class CategoryRow(val category: Category, val amountText: String)

/** [dayText]는 "25일"이나 "말일"이다. */
data class FixedRow(val fixedId: String, val name: String, val dayText: String, val done: Boolean, val amountText: String)

/** [caption]은 "12:24 · 음식"처럼 시각과 카테고리다. */
data class RecentRow(val id: String, val merchant: String, val caption: String, val category: Category, val amountText: String)

/** 쓸 수 있는 돈을 넘겼을 때만 있다. 예: "104.9% 사용", "58,300원 초과" */
data class OverBudget(val usedPercentText: String, val overText: String)

data class HomeUiState(
    /** 예: "12/25 ~ 1/24" */
    val periodLabel: String,
    /** "남은 돈" 또는 넘겼으면 "초과 금액" */
    val headline: String,
    val headlineAmount: String,
    /** 그림을 가리지 않게 두 줄로 나눠 쓴다. */
    val usedLine: String,
    /** 예: "월급일까지 17일". 지금 기간이 아니면 null이다. */
    val paydayText: String?,
    val over: OverBudget?,
    /** "이번 달 월급" 또는 추가 수입이 있으면 "이번 달 수입" */
    val incomeLabel: String,
    val incomeText: String,
    /** 추가 수입이 있을 때 수입을 이루는 항목. 예: "월급 + 설 상여금" */
    val incomeNote: String?,
    /** 저축, 고정지출, 쓸 수 있는 돈의 비율. 수입이 0 이하면 비어 있다. */
    val allocation: List<Float>,
    /** 범례에 쓰는 짧은 금액. 예: "60만" */
    val savingsShort: String,
    val fixedShort: String,
    val spendableShort: String,
    val spendableText: String,
    val bar: BarLayout,
    val barDescription: String,
    val categories: List<CategoryRow>,
    /** 홈에 보여 줄 고정지출 몇 건. 전체 건수는 [fixedCount]다. */
    val fixedRows: List<FixedRow>,
    val fixedCount: Int,
    val recent: List<RecentRow>,
    val needsReviewCount: Int,
    val notificationAccessMissing: Boolean,
)
