package app.salaryledger.data

import java.time.LocalDate

// 기간 문서는 만들 때의 월급, 저축, 고정지출을 따로 보관한다. 설정을 바꾸면 현재 기간에만 아래 함수로 반영한다.

private fun FixedExpense.snapshot() = PeriodFixedItem(id, name, amount, dayOfMonth)

/** 켜져 있는 고정지출만 담는다. */
fun newPeriodDoc(start: LocalDate, end: LocalDate, settings: UserSettings, fixed: List<FixedExpense>) = PeriodDoc(
    start = start,
    end = end,
    salary = settings.salary,
    savings = settings.savings,
    fixedItems = fixed.filter { it.active }.map { it.snapshot() },
    extraIncomes = emptyList(),
)

fun PeriodDoc.withSettings(settings: UserSettings) = copy(salary = settings.salary, savings = settings.savings)

/** 같은 항목이 있으면 그 자리에서 바꾸고 없으면 뒤에 붙인다. 꺼진 항목은 뺀다. */
fun PeriodDoc.withFixedUpserted(f: FixedExpense): PeriodDoc = copy(
    fixedItems = when {
        !f.active -> fixedItems.filter { it.fixedId != f.id }
        fixedItems.any { it.fixedId == f.id } -> fixedItems.map { if (it.fixedId == f.id) f.snapshot() else it }
        else -> fixedItems + f.snapshot()
    },
)

/** 이 기간의 금액만 바꾼다. 관리비처럼 달마다 금액이 다른 항목에 쓴다. */
fun PeriodDoc.withFixedAmount(fixedId: String, amount: Long) =
    copy(fixedItems = fixedItems.map { if (it.fixedId == fixedId) it.copy(amount = amount) else it })

/** 월급일을 바꾸면 현재 기간을 새 월급일 전날에 끝낸다. */
fun PeriodDoc.truncatedBefore(nextStart: LocalDate) = copy(end = nextStart.minusDays(1))
