package app.salaryledger.ui.onboarding

import app.salaryledger.data.FixedExpense
import app.salaryledger.data.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.ledger_core.SettingsError

class SalarySetupStateTest {
    private val fixed = listOf(450_000L, 70_000L, 55_000L, 17_000L, 14_900L).mapIndexed { i, a -> FixedExpense("f$i", "x", a, 1, null, true) }

    // 단위 테스트에서는 Rust를 부를 수 없어 같은 규칙의 검사를 넣어 준다.
    private val check = { salary: Long, payday: Int, savings: Long ->
        when {
            salary !in 1..999_999_999 -> SettingsError.SALARY_OUT_OF_RANGE
            payday !in 1..31 -> SettingsError.PAYDAY_OUT_OF_RANGE
            savings !in 0..salary -> SettingsError.SAVINGS_EXCEEDS_SALARY
            else -> null
        }
    }

    @Test
    fun parsesAmountsWithCommas() {
        assertEquals(2_400_000L, parseAmount("2,400,000"))
        assertEquals(2_400_000L, parseAmount(" 2 400 000 "))
        assertEquals(0L, parseAmount("0"))
        assertNull(parseAmount("abc"))
        assertNull(parseAmount(""))
        assertNull(parseAmount(",, "))
        assertNull(parseAmount("-5"))
        assertNull(parseAmount("1.5"))
        assertNull(parseAmount("１２３")) // 전각 숫자
        assertNull(parseAmount("99999999999999999999")) // Long을 넘는다
    }

    @Test
    fun spendableMatchesSpecExample() {
        assertEquals(1_193_100L, SalarySetupState("2,400,000", "25", "600,000", fixed).spendable())
        assertNull(SalarySetupState("", "25", "0", emptyList()).spendable())
        assertNull(SalarySetupState("2,400,000", "25", "많이", emptyList()).spendable())
    }

    @Test
    fun blankSavingsCountsAsZero() {
        assertEquals(2_400_000L, SalarySetupState("2400000", "25", "", emptyList()).spendable())
        assertEquals(UserSettings(2_400_000, 25, 0), SalarySetupState("2400000", "25", " ", emptyList()).settings(check))
    }

    @Test
    fun spendableCanBeNegative() {
        assertEquals(-106_900L, SalarySetupState("1,100,000", "25", "600,000", fixed).spendable())
    }

    @Test
    fun errorTexts() {
        assertNull(settingsErrorText(null))
        assertEquals("월급을 1원 이상 입력해 주세요", settingsErrorText(SettingsError.SALARY_OUT_OF_RANGE))
        assertEquals("월급일은 1~31 사이로 입력해 주세요", settingsErrorText(SettingsError.PAYDAY_OUT_OF_RANGE))
        assertEquals("저축은 월급을 넘지 않게 입력해 주세요", settingsErrorText(SettingsError.SAVINGS_EXCEEDS_SALARY))
    }

    @Test
    fun emptyFormHasNoErrorButCannotBeSaved() {
        val empty = SalarySetupState("", "", "", emptyList())
        assertNull(empty.error(check))
        assertNull(empty.settings(check))
        // 월급만 넣은 상태에서도 아직 나무라지 않는다.
        assertNull(SalarySetupState("2,400,000", "", "", emptyList()).error(check))
        assertNull(SalarySetupState("2,400,000", "", "", emptyList()).settings(check))
    }

    @Test
    fun errorsFollowTheRules() {
        assertEquals("숫자만 입력해 주세요", SalarySetupState("이백만", "25", "", emptyList()).error(check))
        assertEquals("숫자만 입력해 주세요", SalarySetupState("2,400,000", "25", "x", emptyList()).error(check))
        assertEquals("월급을 1원 이상 입력해 주세요", SalarySetupState("0", "25", "", emptyList()).error(check))
        assertEquals("월급일은 1~31 사이로 입력해 주세요", SalarySetupState("2,400,000", "32", "", emptyList()).error(check))
        assertEquals("월급일은 1~31 사이로 입력해 주세요", SalarySetupState("2,400,000", "99999999999", "", emptyList()).error(check))
        assertEquals("저축은 월급을 넘지 않게 입력해 주세요", SalarySetupState("2,400,000", "25", "2,400,001", emptyList()).error(check))
        assertNull(SalarySetupState("2,400,000", "25", "2,400,000", emptyList()).error(check))
        assertNull(SalarySetupState("2,400,000", "25", "x", emptyList()).settings(check))
        assertEquals(UserSettings(2_400_000, 31, 600_000), SalarySetupState("2,400,000", "31", "600,000", emptyList()).settings(check))
    }

    @Test
    fun errorPointsAtTheFieldToFix() {
        assertNull(SalarySetupState("", "", "", emptyList()).errorField(check))
        assertNull(SalarySetupState("2,400,000", "25", "600,000", emptyList()).errorField(check))
        assertEquals(SetupField.SALARY, SalarySetupState("0", "25", "", emptyList()).errorField(check))
        assertEquals(SetupField.PAYDAY, SalarySetupState("2,400,000", "32", "", emptyList()).errorField(check))
        assertEquals(SetupField.SAVINGS, SalarySetupState("2,400,000", "25", "2,400,001", emptyList()).errorField(check))
        // 숫자가 아닌 칸이 여럿이면 위에 있는 칸부터 고치게 한다.
        assertEquals(SetupField.PAYDAY, SalarySetupState("2,400,000", "x", "y", emptyList()).errorField(check))
        assertEquals(SetupField.SAVINGS, SalarySetupState("2,400,000", "25", "y", emptyList()).errorField(check))
    }

    @Test
    fun formulaShowsTheThreeNumbers() {
        assertEquals("월급 2,400,000 − 저축 600,000 − 고정지출 606,900", SalarySetupState("2,400,000", "25", "600,000", fixed).formula())
        assertNull(SalarySetupState("", "25", "600,000", fixed).formula())
    }

    @Test
    fun captionSaysTheDayAndHowItIsPaid() {
        // 가맹점을 기억한 항목은 카드로 나가는 것이다.
        assertEquals("매월 25일 · 이체", fixedCaption(FixedExpense("a", "월세", 450_000, 25, null, true)))
        assertEquals("매월 말일 · 카드", fixedCaption(FixedExpense("b", "넷플릭스", 17_000, 31, "넷플릭스", true)))
    }

    @Test
    fun dayLabelCallsThe31stTheLastDay() {
        assertEquals("매월 25일", fixedDayLabel(25))
        assertEquals("매월 1일", fixedDayLabel(1))
        assertEquals("매월 말일", fixedDayLabel(31))
    }

    @Test
    fun fixedDraftIsValidatedBeforeSaving() {
        val amountOk = { amount: Long -> amount in 1..999_999_999 }
        val old = FixedExpense("netflix", "넷플릭스", 17_000, 17, "넷플릭스", true)
        assertEquals(FixedExpense("", "월세", 450_000, 25, null, true), fixedExpenseFrom(null, " 월세 ", "450,000", "25", amountOk))
        // 고칠 때는 ID와 기억한 가맹점을 지킨다.
        assertEquals(old.copy(name = "넷플릭스 프리미엄", amount = 17_500), fixedExpenseFrom(old, "넷플릭스 프리미엄", "17500", "17", amountOk))
        assertNull(fixedExpenseFrom(null, "  ", "450,000", "25", amountOk))
        assertNull(fixedExpenseFrom(null, "가".repeat(41), "450,000", "25", amountOk))
        assertNull(fixedExpenseFrom(null, "월세", "0", "25", amountOk))
        assertNull(fixedExpenseFrom(null, "월세", "", "25", amountOk))
        assertNull(fixedExpenseFrom(null, "월세", "450,000", "0", amountOk))
        assertNull(fixedExpenseFrom(null, "월세", "450,000", "32", amountOk))
        assertNull(fixedExpenseFrom(null, "월세", "450,000", "", amountOk))
    }
}
