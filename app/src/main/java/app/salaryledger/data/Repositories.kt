package app.salaryledger.data

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDate

/** 한 사용자의 저장소 묶음. 모두 `users/{uid}` 아래에서만 읽고 쓴다. */
class Repositories(db: FirebaseFirestore, uid: String) {
    val settings = SettingsRepository(db, uid)
    val periods = PeriodRepository(db, uid, settings)
    val transactions = TransactionRepository(db, uid)

    /** 설정을 저장하고 [today]가 든 기간에 반영한다. 기간이 없으면 만든다. 지난 기간은 건드리지 않는다. */
    suspend fun applySettings(s: UserSettings, today: LocalDate) {
        settings.saveSettings(s)
        periods.ensurePeriod(today)?.let { periods.save(it.withSettings(s)) }
    }

    /**
     * 고정지출을 저장하고([FixedExpense.active]가 false면 끈다) [today]가 든 기간에 반영한다.
     * 월급을 아직 설정하지 않았으면 항목만 저장한다. 새 ID가 붙은 항목을 돌려준다.
     */
    suspend fun applyFixedExpense(f: FixedExpense, today: LocalDate): FixedExpense {
        val saved = if (f.active) settings.upsertFixedExpense(f) else f.also { settings.deactivateFixedExpense(it.id) }
        periods.ensurePeriod(today)?.let { periods.save(it.withFixedUpserted(saved)) }
        return saved
    }
}

/**
 * 서버가 쓰기를 거부하면(보안 규칙 위반 등) 알린다. 거부된 쓰기는 기기에서도 되돌려진다.
 * 오프라인은 실패가 아니다. 기기에 먼저 저장되고 연결되면 보내진다.
 */
val writeFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

// 쓰기는 서버 응답을 기다리지 않는다. 기다리면 오프라인에서 끝나지 않는다.
internal fun Task<*>.orReport() {
    addOnFailureListener { writeFailures.tryEmit(Unit) }
}

/** 저장하다 서버 오류가 나면 앱을 죽이지 않고 [writeFailures]로 알린다. 성공하면 true다. */
suspend fun reportingFailure(block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (_: FirebaseFirestoreException) {
    writeFailures.tryEmit(Unit)
    false
}
