package app.salaryledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.ledger_core.Category
import uniffi.ledger_core.ReviewReason
import uniffi.ledger_core.TxSource
import uniffi.ledger_core.TxStatus

/** 코드 값은 `firebase/firestore.rules`가 받는 값과 같아야 한다. 다르면 서버가 저장을 거부한다. */
class CodesTest {
    @Test
    fun everyCodeRoundTrips() {
        Category.entries.forEach { assertEquals(it, categoryOf(it.code())) }
        TxStatus.entries.forEach { assertEquals(it, txStatusOf(it.code())) }
        TxSource.entries.forEach { assertEquals(it, txSourceOf(it.code())) }
        PaymentMethod.entries.forEach { assertEquals(it, paymentMethodOf(it.code())) }
        ReviewReason.entries.forEach { assertEquals(it, reviewReasonOf(it.code())) }
    }

    @Test
    fun categoryCodesMatchRules() {
        assertEquals(
            setOf(
                "food", "cafe_snack", "convenience_mart", "shopping", "transport", "subscription",
                "housing_telecom", "hobby_leisure", "beauty", "health", "etc", "uncategorized",
            ),
            Category.entries.map { it.code() }.toSet(),
        )
    }

    @Test
    fun reviewReasonCodesMatchRules() {
        assertEquals(
            setOf(
                "amount_missing", "ambiguous_amount", "foreign_currency", "cancel_without_original",
                "fixed_amount_mismatch", "fixed_already_linked", "transit_billing_overlap",
            ),
            ReviewReason.entries.map { it.code() }.toSet(),
        )
    }

    @Test
    fun otherCodesMatchRules() {
        assertEquals(setOf("normal", "cancelled", "needs_review"), TxStatus.entries.map { it.code() }.toSet())
        assertEquals(setOf("card", "manual", "receipt"), TxSource.entries.map { it.code() }.toSet())
        assertEquals(setOf("card", "cash", "transfer"), PaymentMethod.entries.map { it.code() }.toSet())
    }

    @Test
    fun unknownCodesFallBackSafely() {
        assertEquals(Category.UNCATEGORIZED, categoryOf("hack"))
        assertEquals(Category.UNCATEGORIZED, categoryOf(null))
        assertEquals(TxStatus.NEEDS_REVIEW, txStatusOf(null))
        assertEquals(TxStatus.NEEDS_REVIEW, txStatusOf("NORMAL"))
        assertEquals(TxSource.MANUAL, txSourceOf("x"))
        assertEquals(PaymentMethod.CARD, paymentMethodOf(""))
        assertNull(reviewReasonOf("x"))
        assertNull(reviewReasonOf(null))
    }
}
