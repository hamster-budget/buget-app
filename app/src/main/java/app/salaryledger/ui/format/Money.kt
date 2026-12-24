package app.salaryledger.ui.format

import java.util.Locale

/** 음수는 붙임표가 아니라 빼기 기호(−)로 쓴다. */
fun formatWon(amount: Long): String = String.format(Locale.KOREA, "%,d원", amount).replace('-', '−')

/** 범례처럼 좁은 자리에 쓰는 짧은 금액. 천 원 단위에서 반올림해 "60.7만"처럼 쓴다. */
fun formatManWon(amount: Long): String {
    val thousands = (kotlin.math.abs(amount) + 500) / 1000
    val text = String.format(Locale.KOREA, "%,d", thousands / 10) + if (thousands % 10 == 0L) "" else ".${thousands % 10}"
    return (if (amount < 0) "−" else "") + text + "만"
}
