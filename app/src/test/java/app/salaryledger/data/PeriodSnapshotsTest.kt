package app.salaryledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodSnapshotsTest {
    private val settings = UserSettings(2_400_000, 25, 600_000)
    private val rent = FixedExpense("rent", "월세", 450_000, 25, null, true)
    private val netflix = FixedExpense("netflix", "넷플릭스", 17_000, 17, "넷플릭스", true)
    private val off = FixedExpense("old", "해지", 9_900, 1, null, false)
    private val start = LocalDate.of(2026, 12, 25)
    private val end = LocalDate.of(2027, 1, 24)

    @Test
    fun newPeriodSnapshotsActiveFixedOnly() {
        val p = newPeriodDoc(start, end, settings, listOf(rent, off))
        assertEquals(listOf(PeriodFixedItem("rent", "월세", 450_000, 25)), p.fixedItems)
        assertEquals(2_400_000, p.salary)
        assertEquals(600_000, p.savings)
        assertEquals(start, p.start)
        assertEquals(end, p.end)
        assertTrue(p.extraIncomes.isEmpty())
    }

    @Test
    fun withSettingsChangesOnlySalaryAndSavings() {
        val p = newPeriodDoc(start, end, settings, listOf(rent))
        val changed = p.withSettings(UserSettings(2_600_000, 10, 700_000))
        assertEquals(p.copy(salary = 2_600_000, savings = 700_000), changed)
    }

    @Test
    fun upsertReplacesAddsAndRemoves() {
        val p = newPeriodDoc(start, end, settings, listOf(rent, netflix))
        // 같은 id는 자리를 지키며 바뀐다.
        val replaced = p.withFixedUpserted(rent.copy(name = "월세(인상)", amount = 480_000))
        assertEquals(listOf(PeriodFixedItem("rent", "월세(인상)", 480_000, 25), PeriodFixedItem("netflix", "넷플릭스", 17_000, 17)), replaced.fixedItems)
        // 새 id는 뒤에 붙는다.
        val added = p.withFixedUpserted(FixedExpense("phone", "통신비", 55_000, 10, null, true))
        assertEquals(listOf("rent", "netflix", "phone"), added.fixedItems.map { it.fixedId })
        // 끈 항목은 빠진다. 없는 항목을 꺼도 그대로다.
        assertEquals(listOf("netflix"), p.withFixedUpserted(rent.copy(active = false)).fixedItems.map { it.fixedId })
        assertEquals(p, p.withFixedUpserted(off))
    }

    @Test
    fun fixedAmountOverrideChangesOnlyThatItem() {
        val p = newPeriodDoc(start, end, settings, listOf(rent, netflix))
        val changed = p.withFixedAmount("rent", 460_000)
        assertEquals(listOf(460_000L, 17_000L), changed.fixedItems.map { it.amount })
        assertEquals(p, p.withFixedAmount("없는 항목", 1))
    }

    @Test
    fun truncateEndsDayBeforeNextStart() {
        val p = newPeriodDoc(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 24), settings, emptyList())
        assertEquals(LocalDate.of(2026, 12, 19), p.truncatedBefore(LocalDate.of(2026, 12, 20)).end)
        assertEquals(LocalDate.of(2026, 12, 31), p.truncatedBefore(LocalDate.of(2027, 1, 1)).end)
    }
}
