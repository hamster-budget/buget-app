package app.salaryledger.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import uniffi.ledger_core.Category
import uniffi.ledger_core.MerchantRule
import uniffi.ledger_core.TxSource
import java.time.LocalDate

/** 지출은 `users/{uid}/transactions`에, 가맹점 분류 규칙은 `users/{uid}/merchantRules/{가맹점 키}`에 있다. */
class TransactionRepository(db: FirebaseFirestore, uid: String) {
    private val user = db.collection("users").document(uid)
    private val txs = user.collection("transactions")
    private val rules = user.collection("merchantRules")

    private fun QuerySnapshot.toTransactions() = documents.map { transactionOf(it.id, it.data.orEmpty()) }

    private fun LocalDate.startOfDay() = atStartOfDay().toTimestamp()

    /** [start]부터 [end]까지(끝 날 포함)의 지출을 최신순으로 준다. */
    fun inPeriod(start: LocalDate, end: LocalDate): Flow<List<Transaction>> = txs
        .whereGreaterThanOrEqualTo("occurredAt", start.startOfDay())
        .whereLessThan("occurredAt", end.plusDays(1).startOfDay())
        .orderBy("occurredAt", Query.Direction.DESCENDING)
        .snapshots().map { it.toTransactions() }

    fun byId(id: String): Flow<Transaction?> = txs.document(id).snapshots().map { doc -> doc.data?.let { transactionOf(doc.id, it) } }

    /**
     * 알림이 왔을 때 중복과 취소 대상을 찾는 데 쓴다. 네트워크를 기다리지 않게 기기에 있는 것부터 읽는다.
     * 출처는 받은 뒤에 거른다. 서버에서 거르려면 색인을 따로 만들어야 한다.
     */
    suspend fun recentCardTransactions(since: LocalDate): List<Transaction> {
        val query = txs.whereGreaterThanOrEqualTo("occurredAt", since.startOfDay())
        val snapshot = try {
            query.get(Source.CACHE).await()
        } catch (_: FirebaseFirestoreException) {
            query.get().await()
        }
        return snapshot.toTransactions().filter { it.source == TxSource.CARD }
    }

    /** id가 비어 있으면 새 ID를 붙인다. 저장한 ID를 돌려준다. */
    suspend fun add(tx: Transaction): String {
        val doc = if (tx.id.isEmpty()) txs.document() else txs.document(tx.id)
        doc.set(tx.toMap()).orReport()
        return doc.id
    }

    suspend fun update(tx: Transaction) = txs.document(tx.id).set(tx.toMap()).orReport()

    suspend fun delete(id: String) = txs.document(id).delete().orReport()

    suspend fun merchantRules(): List<MerchantRule> =
        rules.get().await().documents.map { MerchantRule(merchantKeyOfDocId(it.id), categoryOf(it.get("category") as? String)) }

    /** 문서 ID로 쓸 수 없는 키(빈 키, 너무 긴 키)는 저장하지 않는다. */
    suspend fun saveMerchantRule(merchantKey: String, category: Category) {
        val id = merchantRuleDocId(merchantKey) ?: return
        rules.document(id).set(mapOf("category" to category.code())).orReport()
    }
}
