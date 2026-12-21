package app.salaryledger.data

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

/** 한 사용자의 저장소 묶음. 모두 `users/{uid}` 아래에서만 읽고 쓴다. */
class Repositories(db: FirebaseFirestore, uid: String) {
    val settings = SettingsRepository(db, uid)
    val periods = PeriodRepository(db, uid, settings)
    val transactions = TransactionRepository(db, uid)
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
