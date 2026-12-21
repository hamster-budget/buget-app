package app.salaryledger.data

import uniffi.ledger_core.Category
import uniffi.ledger_core.ReviewReason
import uniffi.ledger_core.TxSource
import uniffi.ledger_core.TxStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class UserSettings(val salary: Long, val payday: Int, val savings: Long)

/** [merchantKey]는 카드로 결제되는 항목이 기억한 가맹점이다. 이체로 나가는 항목은 null이다. */
data class FixedExpense(val id: String, val name: String, val amount: Long, val dayOfMonth: Int, val merchantKey: String?, val active: Boolean)

/** 기간이 보관하는 고정지출. 설정을 바꿔도 지난 기간의 값은 변하지 않는다. */
data class PeriodFixedItem(val fixedId: String, val name: String, val amount: Long, val dayOfMonth: Int)

data class ExtraIncomeEntry(val id: String, val name: String, val amount: Long, val toSavings: Long)

data class PeriodDoc(
    val start: LocalDate,
    val end: LocalDate,
    val salary: Long,
    val savings: Long,
    val fixedItems: List<PeriodFixedItem>,
    val extraIncomes: List<ExtraIncomeEntry>,
)

enum class PaymentMethod { CARD, CASH, TRANSFER }

/** 날짜와 시각은 기기 현지 시간이다. */
data class Transaction(
    val id: String,
    val amount: Long,
    val merchantRaw: String?,
    val merchantName: String?,
    val merchantKey: String?,
    val occurredAt: LocalDateTime,
    val category: Category,
    val source: TxSource,
    val sourcePackage: String?,
    val paymentMethod: PaymentMethod,
    val issuer: String?,
    val status: TxStatus,
    val reviewReason: ReviewReason?,
    val fixedId: String?,
    val memo: String?,
    val rawText: String?,
    val notifWhen: Long?,
    val cancelPackage: String?,
    val cancelWhen: Long?,
    val cancelledAt: LocalDateTime?,
)
