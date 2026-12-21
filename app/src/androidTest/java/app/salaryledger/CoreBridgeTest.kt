package app.salaryledger

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.salaryledger.core.toCore
import app.salaryledger.core.toJava
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.ledger_core.periodContaining
import java.time.LocalDate

/** 기기에서 Rust 코어를 실제로 부른다. JVM 단위 테스트는 Rust를 부르지 않는다. */
@RunWith(AndroidJUnit4::class)
class CoreBridgeTest {
    @Test fun rustCoreIsCallableFromKotlin() {
        val p = periodContaining(LocalDate.of(2026, 12, 16).toCore(), 25)
        assertEquals(LocalDate.of(2026, 11, 25), p.start.toJava())
        assertEquals(LocalDate.of(2026, 12, 24), p.end.toJava())
    }
}
