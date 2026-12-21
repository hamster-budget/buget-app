package app.salaryledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.ledger_core.Category
import uniffi.ledger_core.ReviewReason
import uniffi.ledger_core.TxSource
import uniffi.ledger_core.TxStatus
import java.time.LocalDate
import java.time.LocalDateTime

class MappersTest {
    private val full = Transaction(
        id = "t1", amount = 41_000, merchantRaw = "(주)우아한형제들", merchantName = "배달의민족", merchantKey = "우아한형제들",
        occurredAt = LocalDateTime.of(2026, 12, 16, 19, 32, 5), category = Category.FOOD, source = TxSource.CARD,
        sourcePackage = "com.shcard.smartpay", paymentMethod = PaymentMethod.CARD, issuer = "신한카드",
        status = TxStatus.CANCELLED, reviewReason = ReviewReason.FIXED_AMOUNT_MISMATCH, fixedId = "netflix", memo = "야식",
        rawText = "[Web발신] 신한카드 승인 41,000원 😀", notifWhen = 1_797_417_125_000,
        cancelPackage = "com.shcard.smartpay", cancelWhen = 1_797_420_000_000, cancelledAt = LocalDateTime.of(2026, 12, 16, 20, 15),
    )

    @Test
    fun transactionRoundTrips() {
        assertEquals(full, transactionOf(full.id, full.toMap()))
    }

    @Test
    fun transactionMapHasExactlyTheFieldsTheRulesRequire() {
        assertEquals(
            setOf(
                "amount", "merchantRaw", "merchantName", "merchantKey", "occurredAt", "category", "source", "sourcePackage",
                "paymentMethod", "issuer", "status", "reviewReason", "fixedId", "memo", "rawText", "notifWhen", "updatedAt",
                "cancelPackage", "cancelWhen", "cancelledAt",
            ),
            full.toMap().keys,
        )
    }

    @Test
    fun transactionWithOnlyNullsRoundTrips() {
        val bare = full.copy(
            merchantRaw = null, merchantName = null, merchantKey = null, sourcePackage = null, issuer = null, reviewReason = null,
            fixedId = null, memo = null, rawText = null, notifWhen = null, cancelPackage = null, cancelWhen = null, cancelledAt = null,
        )
        assertEquals(bare, transactionOf(bare.id, bare.toMap()))
    }

    @Test
    fun transactionOfToleratesMissingFields() {
        val tx = transactionOf("x", mapOf("amount" to 5_000L))
        assertEquals(5_000L, tx.amount)
        assertEquals(TxStatus.NEEDS_REVIEW, tx.status)
        assertEquals(Category.UNCATEGORIZED, tx.category)
        assertNull(tx.merchantName)
    }

    @Test
    fun transactionOfToleratesWrongTypes() {
        val tx = transactionOf(
            "x",
            mapOf("amount" to "많이", "occurredAt" to "어제", "category" to 3, "status" to listOf(1), "memo" to 12, "notifWhen" to "x", "cancelledAt" to 0),
        )
        assertEquals(0L, tx.amount)
        assertEquals(TxStatus.NEEDS_REVIEW, tx.status)
        assertNull(tx.memo)
        assertNull(tx.notifWhen)
        assertNull(tx.cancelledAt)
    }

    @Test
    fun farFutureDateDoesNotCrashTheMapper() {
        val far = full.copy(occurredAt = LocalDateTime.of(999_999, 1, 1, 0, 0))
        transactionOf(far.id, far.toMap())
    }

    private val period = PeriodDoc(
        start = LocalDate.of(2026, 12, 25), end = LocalDate.of(2027, 1, 24), salary = 2_400_000, savings = 600_000,
        fixedItems = listOf(PeriodFixedItem("rent", "월세", 450_000, 25), PeriodFixedItem("netflix", "넷플릭스", 17_000, 17)),
        extraIncomes = listOf(ExtraIncomeEntry("e1", "설 상여금", 1_000_000, 700_000)),
    )

    @Test
    fun periodDocRoundTrips() {
        assertEquals(period, periodDocOf(period.toMap()))
        assertEquals(setOf("start", "end", "salary", "savings", "fixedItems", "extraIncomes"), period.toMap().keys)
        assertEquals("2026-12-25", period.toMap()["start"])
    }

    @Test
    fun periodDocSkipsMalformedItems() {
        val good = mapOf("fixedId" to "rent", "name" to "월세", "amount" to 450_000L, "dayOfMonth" to 25L)
        val income = mapOf("id" to "e1", "name" to "상여금", "amount" to 100L, "toSavings" to 0L)
        val doc = periodDocOf(
            period.toMap() + mapOf(
                "fixedItems" to listOf(7, "월세", mapOf("name" to "이름만"), null, good, mapOf("fixedId" to "x", "name" to "y", "amount" to "z", "dayOfMonth" to 1L)),
                "extraIncomes" to listOf("상여금", mapOf("amount" to 5L), income, listOf(1)),
            ),
        )!!
        assertEquals(listOf(PeriodFixedItem("rent", "월세", 450_000, 25)), doc.fixedItems)
        assertEquals(listOf(ExtraIncomeEntry("e1", "상여금", 100, 0)), doc.extraIncomes)
    }

    @Test
    fun periodDocWithListsOfTheWrongTypeHasNoItems() {
        val doc = periodDocOf(period.toMap() + mapOf("fixedItems" to "없음", "extraIncomes" to 3))!!
        assertEquals(emptyList<PeriodFixedItem>(), doc.fixedItems)
        assertEquals(emptyList<ExtraIncomeEntry>(), doc.extraIncomes)
    }

    @Test
    fun periodDocWithUnreadableDatesIsNull() {
        // 규칙의 날짜 형식은 2월 31일도 통과시킨다.
        assertNull(periodDocOf(period.toMap() + ("end" to "2027-02-31")))
        assertNull(periodDocOf(period.toMap() + ("start" to 20261225)))
        assertNull(periodDocOf(emptyMap()))
    }

    @Test
    fun fixedExpenseRoundTrips() {
        val netflix = FixedExpense("netflix", "넷플릭스", 17_000, 17, "넷플릭스", true)
        assertEquals(netflix, fixedExpenseOf("netflix", netflix.toMap()))
        assertEquals(setOf("name", "amount", "dayOfMonth", "merchantKey", "active"), netflix.toMap().keys)
        val rent = FixedExpense("rent", "월세", 450_000, 25, null, false)
        assertEquals(rent, fixedExpenseOf("rent", rent.toMap()))
    }

    @Test
    fun brokenFixedExpenseIsNotActive() {
        assertEquals(false, fixedExpenseOf("x", mapOf("name" to "월세")).active)
    }

    @Test
    fun userSettingsRoundTripAndMissingFields() {
        val settings = UserSettings(2_400_000, 25, 600_000)
        assertEquals(settings, userSettingsOf(settings.toMap()))
        assertEquals(setOf("salary", "payday", "savings"), settings.toMap().keys)
        assertNull(userSettingsOf(mapOf("salary" to 2_400_000L, "payday" to 25L)))
        assertNull(userSettingsOf(mapOf("salary" to "많이", "payday" to 25L, "savings" to 0L)))
        assertNull(userSettingsOf(emptyMap()))
    }

    @Test
    fun merchantRuleDocIdIsSafeForAnyMerchantName() {
        // 가맹점 이름은 알림에서 온다. 문서 ID에는 '/'를 쓸 수 없고 '.', '..', '__이름__'도 안 된다.
        listOf("우아한형제들", "GS25/강남점", ".", "..", "__name__", "a b+c%2F", "스타벅스 😀").forEach { key ->
            val id = merchantRuleDocId(key)!!
            assert('/' !in id && '.' !in id && '_' !in id) { "$key -> $id" }
            assertEquals(key, merchantKeyOfDocId(id))
        }
    }

    @Test
    fun merchantRuleDocIdRejectsEmptyAndOversizedKeys() {
        assertNull(merchantRuleDocId(""))
        assertNull(merchantRuleDocId("가".repeat(200)))
    }
}
