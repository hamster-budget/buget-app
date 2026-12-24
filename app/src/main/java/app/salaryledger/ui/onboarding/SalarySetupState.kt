package app.salaryledger.ui.onboarding

import app.salaryledger.data.FixedExpense
import app.salaryledger.data.UserSettings
import app.salaryledger.ui.format.formatWon
import uniffi.ledger_core.SettingsError
import uniffi.ledger_core.isValidAmount
import uniffi.ledger_core.validateSettings

/** 화면에 입력한 글자 그대로와 고정지출 목록. 저축을 비워 두면 0원으로 본다. */
data class SalarySetupState(val salaryText: String, val paydayText: String, val savingsText: String, val fixed: List<FixedExpense>)

/** 콤마와 공백을 지우고 숫자(0~9)만 있으면 읽는다. */
fun parseAmount(text: String): Long? =
    text.filterNot { it == ',' || it.isWhitespace() }.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toLongOrNull()

private fun SalarySetupState.savings(): Long? = if (savingsText.isBlank()) 0 else parseAmount(savingsText)

private fun SalarySetupState.fixedTotal(): Long = fixed.sumOf { it.amount }

// 날짜 자리에 아주 큰 수를 넣어도 넘치지 않게 줄인다. 어차피 범위 밖이다.
private fun SalarySetupState.payday(): Int? = parseAmount(paydayText)?.coerceAtMost(99)?.toInt()

/** 월급 − 저축 − 고정지출 합. 고정지출이 많으면 음수다. 월급이나 저축을 읽을 수 없으면 null이다. */
fun SalarySetupState.spendable(): Long? {
    val salary = parseAmount(salaryText) ?: return null
    return salary - (savings() ?: return null) - fixedTotal()
}

fun SalarySetupState.formula(): String? {
    val salary = parseAmount(salaryText) ?: return null
    return "월급 ${plain(salary)} − 저축 ${plain(savings() ?: return null)} − 고정지출 ${plain(fixedTotal())}"
}

// 계산식에는 "원"을 붙이지 않는다(Figma).
private fun plain(amount: Long) = formatWon(amount).removeSuffix("원")

fun settingsErrorText(e: SettingsError?): String? = when (e) {
    null -> null
    SettingsError.SALARY_OUT_OF_RANGE -> "월급을 1원 이상 입력해 주세요"
    SettingsError.PAYDAY_OUT_OF_RANGE -> "월급일은 1~31 사이로 입력해 주세요"
    SettingsError.SAVINGS_EXCEEDS_SALARY -> "저축은 월급을 넘지 않게 입력해 주세요"
}

/** 아직 비어 있는 칸은 나무라지 않는다. 그동안은 [settings]가 null이라 저장할 수 없다. */
fun SalarySetupState.error(validate: (Long, Int, Long) -> SettingsError? = ::validateSettings): String? {
    if (listOf(salaryText, paydayText, savingsText).any { it.isNotBlank() && parseAmount(it) == null }) return "숫자만 입력해 주세요"
    val salary = parseAmount(salaryText) ?: return null
    val payday = payday() ?: return null
    return settingsErrorText(validate(salary, payday, savings() ?: 0))
}

enum class SetupField { SALARY, PAYDAY, SAVINGS }

/** [error]가 있을 때 고쳐야 할 칸. 오류 문구는 그 칸 아래에 보여 준다. */
fun SalarySetupState.errorField(validate: (Long, Int, Long) -> SettingsError? = ::validateSettings): SetupField? {
    val texts = listOf(SetupField.SALARY to salaryText, SetupField.PAYDAY to paydayText, SetupField.SAVINGS to savingsText)
    texts.firstOrNull { (_, text) -> text.isNotBlank() && parseAmount(text) == null }?.let { return it.first }
    val salary = parseAmount(salaryText) ?: return null
    val payday = payday() ?: return null
    return when (validate(salary, payday, savings() ?: 0)) {
        null -> null
        SettingsError.SALARY_OUT_OF_RANGE -> SetupField.SALARY
        SettingsError.PAYDAY_OUT_OF_RANGE -> SetupField.PAYDAY
        SettingsError.SAVINGS_EXCEEDS_SALARY -> SetupField.SAVINGS
    }
}

/** 저장할 수 있는 값이면 설정을 준다. */
fun SalarySetupState.settings(validate: (Long, Int, Long) -> SettingsError? = ::validateSettings): UserSettings? {
    val salary = parseAmount(salaryText) ?: return null
    val payday = payday() ?: return null
    val savings = savings() ?: return null
    return UserSettings(salary, payday, savings).takeIf { validate(salary, payday, savings) == null }
}

/** 31일은 달마다 말일로 당겨진다. */
fun fixedDayLabel(day: Int): String = if (day >= 31) "매월 말일" else "매월 ${day}일"

/** 목록에서 이름 아래에 쓰는 설명. 가맹점을 기억한 항목은 카드로 나가는 것이다. */
fun fixedCaption(f: FixedExpense): String = "${fixedDayLabel(f.dayOfMonth)} · ${if (f.merchantKey == null) "이체" else "카드"}"

const val FIXED_NAME_MAX = 40

/**
 * 대화상자에 입력한 값으로 고정지출을 만든다. 저장할 수 없는 값이면 null이다.
 * 고칠 때는 [old]의 ID와 기억한 가맹점을 지킨다.
 */
fun fixedExpenseFrom(old: FixedExpense?, name: String, amountText: String, dayText: String, amountOk: (Long) -> Boolean = ::isValidAmount): FixedExpense? {
    val trimmed = name.trim().takeIf { it.isNotEmpty() && it.length <= FIXED_NAME_MAX } ?: return null
    val amount = parseAmount(amountText)?.takeIf(amountOk) ?: return null
    val day = parseAmount(dayText)?.takeIf { it in 1..31 }?.toInt() ?: return null
    return old?.copy(name = trimmed, amount = amount, dayOfMonth = day) ?: FixedExpense("", trimmed, amount, day, null, true)
}
