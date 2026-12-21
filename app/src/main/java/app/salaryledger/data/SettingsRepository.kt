package app.salaryledger.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 설정은 `users/{uid}` 문서에, 고정지출 항목은 그 아래 `fixedExpenses`에 있다. */
class SettingsRepository(db: FirebaseFirestore, uid: String) {
    private val user = db.collection("users").document(uid)
    private val fixed = user.collection("fixedExpenses")

    /** 아직 설정하지 않았으면 null이다. */
    fun settings(): Flow<UserSettings?> = user.snapshots().map { it.data?.let(::userSettingsOf) }

    suspend fun saveSettings(s: UserSettings) = user.set(s.toMap()).orReport()

    /** 켜져 있는 항목만 준다. */
    fun fixedExpenses(): Flow<List<FixedExpense>> =
        fixed.whereEqualTo("active", true).snapshots().map { q -> q.documents.map { fixedExpenseOf(it.id, it.data.orEmpty()) } }

    /** id가 비어 있으면 새 ID를 붙여 돌려준다. */
    suspend fun upsertFixedExpense(f: FixedExpense): FixedExpense {
        val doc = if (f.id.isEmpty()) fixed.document() else fixed.document(f.id)
        doc.set(f.toMap()).orReport()
        return f.copy(id = doc.id)
    }

    /** 지우지 않고 끈다. 지난 기간이 이 항목을 가리키고 있을 수 있다. */
    suspend fun deactivateFixedExpense(id: String) = fixed.document(id).update("active", false).orReport()
}
