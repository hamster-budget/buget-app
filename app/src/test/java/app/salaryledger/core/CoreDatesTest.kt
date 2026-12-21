package app.salaryledger.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CoreDatesTest {
    @Test fun roundTripsDatesAndTimes() {
        val d = LocalDate.of(2026, 12, 16)
        assertEquals(d, d.toCore().toJava())
        val t = LocalDateTime.of(2026, 12, 10, 18, 0)
        assertEquals(t, t.toCore().toJava())
    }

    @Test fun mapsEachFieldToTheSameNamedField() {
        val core = LocalDateTime.of(2027, 1, 2, 3, 4).toCore()
        assertEquals(uniffi.ledger_core.LocalDate(2027, 1, 2), core.date)
        assertEquals(3, core.hour)
        assertEquals(4, core.minute)
    }

    // Rust는 분까지만 다룬다.
    @Test fun dropsSecondsAndNanos() {
        val t = LocalDateTime.of(2026, 12, 31, 23, 59, 58, 999)
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 59), t.toCore().toJava())
    }
}
