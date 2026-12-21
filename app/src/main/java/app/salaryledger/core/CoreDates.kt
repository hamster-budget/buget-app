package app.salaryledger.core

import uniffi.ledger_core.LocalDate as CoreDate
import uniffi.ledger_core.LocalDateTime as CoreDateTime

// Rust 코어는 날짜를 숫자 묶음으로 주고받는다. 시각은 분까지만 다룬다.

fun java.time.LocalDate.toCore() = CoreDate(year, monthValue, dayOfMonth)

fun CoreDate.toJava(): java.time.LocalDate = java.time.LocalDate.of(year, month, day)

fun java.time.LocalDateTime.toCore() = CoreDateTime(toLocalDate().toCore(), hour, minute)

fun CoreDateTime.toJava(): java.time.LocalDateTime = date.toJava().atTime(hour, minute)
