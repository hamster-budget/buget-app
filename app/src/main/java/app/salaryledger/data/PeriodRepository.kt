package app.salaryledger.data

import app.salaryledger.core.toCore
import app.salaryledger.core.toJava
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import uniffi.ledger_core.periodContaining
import java.time.LocalDate

/** 기간 문서는 `users/{uid}/periods/{시작일}`에 있다. 날짜는 `2026-12-25` 형식이라 글자 순서가 날짜 순서다. */
class PeriodRepository(db: FirebaseFirestore, uid: String, private val settingsRepo: SettingsRepository) {
    private val periods = db.collection("users").document(uid).collection("periods")

    /**
     * [date]가 든 기간을 준다. 저장된 것이 없으면 지금 설정과 고정지출로 새로 만들어 저장한다.
     * 설정이 아직 없으면 null이다.
     */
    suspend fun ensurePeriod(date: LocalDate): PeriodDoc? {
        val latest = periods.whereLessThanOrEqualTo("start", date.toString())
            .orderBy("start", Query.Direction.DESCENDING).limit(1).get().await()
            .documents.firstOrNull()?.data?.let(::periodDocOf)
        if (latest != null && !latest.end.isBefore(date)) return latest

        val settings = settingsRepo.settings().first() ?: return null
        val span = periodContaining(date.toCore(), settings.payday)
        // 앞 기간과 겹치면 같은 지출이 두 기간에 다 잡힌다. 앞 기간이 끝난 다음 날부터 시작한다.
        val start = listOfNotNull(span.start.toJava(), latest?.end?.plusDays(1)).max()
        return newPeriodDoc(start, span.end.toJava(), settings, settingsRepo.fixedExpenses().first()).also { save(it) }
    }

    fun period(start: LocalDate): Flow<PeriodDoc?> = periods.document(start.toString()).snapshots().map { it.data?.let(::periodDocOf) }

    suspend fun save(doc: PeriodDoc) = periods.document(doc.start.toString()).set(doc.toMap()).orReport()

    /** 가장 오래된 기간의 시작일. 홈 화면에서 이보다 앞으로는 넘기지 못한다. */
    suspend fun firstPeriodStart(): LocalDate? =
        periods.orderBy("start").limit(1).get().await().documents.firstOrNull()?.data?.let(::periodDocOf)?.start
}
