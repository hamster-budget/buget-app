package app.salaryledger.ui.format

import java.util.Locale

fun formatWon(amount: Long): String = String.format(Locale.KOREA, "%,d원", amount)
