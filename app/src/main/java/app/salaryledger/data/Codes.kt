package app.salaryledger.data

import uniffi.ledger_core.Category
import uniffi.ledger_core.ReviewReason
import uniffi.ledger_core.TxSource
import uniffi.ledger_core.TxStatus

// Firestore에 쓰는 코드 값이다. `firebase/firestore.rules`가 받는 값과 같아야 하고, CodesTest가 그 목록을 지킨다.
// 읽을 때 모르는 값은 가장 안전한 쪽으로 돌린다.
private fun Enum<*>.lower() = name.lowercase()

private inline fun <reified E : Enum<E>> byCode(code: String?): E? = enumValues<E>().firstOrNull { it.lower() == code }

fun Category.code(): String = lower()
fun categoryOf(code: String?): Category = byCode(code) ?: Category.UNCATEGORIZED

fun TxStatus.code(): String = lower()
fun txStatusOf(code: String?): TxStatus = byCode(code) ?: TxStatus.NEEDS_REVIEW

fun TxSource.code(): String = lower()
fun txSourceOf(code: String?): TxSource = byCode(code) ?: TxSource.MANUAL

fun PaymentMethod.code(): String = lower()
fun paymentMethodOf(code: String?): PaymentMethod = byCode(code) ?: PaymentMethod.CARD

fun ReviewReason.code(): String = lower()
fun reviewReasonOf(code: String?): ReviewReason? = byCode(code)
