package app.salaryledger.ui.format

import java.util.Locale

/** 음수는 붙임표가 아니라 빼기 기호(−)로 쓴다. */
fun formatWon(amount: Long): String = String.format(Locale.KOREA, "%,d원", amount).replace('-', '−')
