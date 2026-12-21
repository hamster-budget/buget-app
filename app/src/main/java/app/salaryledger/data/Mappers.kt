package app.salaryledger.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

// Firestore 문서(Map)와 모델을 서로 바꾼다. 필드 이름과 형식은 `firebase/firestore.rules`와 같다.
// 읽는 쪽은 형식이 틀린 문서에도 죽지 않는다. 규칙이 막지 못하는 값(목록 안의 항목, 2월 31일)이 있기 때문이다.

private fun Any?.long() = (this as? Number)?.toLong()
private fun Any?.int() = (this as? Number)?.toInt()

// Timestamp가 담을 수 있는 범위는 1년 ~ 9999년이다. 벗어나면 가장 가까운 값으로 맞춘다.
internal fun LocalDateTime.toTimestamp(): Timestamp {
    val instant = atZone(ZoneId.systemDefault()).toInstant()
    val seconds = instant.epochSecond.coerceIn(-62_135_596_800, 253_402_300_799)
    return Timestamp(seconds, if (seconds == instant.epochSecond) instant.nano else 0)
}

private fun Any?.localDateTime(): LocalDateTime? = (this as? Timestamp)?.let {
    Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()).atZone(ZoneId.systemDefault()).toLocalDateTime()
}

private fun Any?.localDate(): LocalDate? = try {
    (this as? String)?.let(LocalDate::parse)
} catch (_: DateTimeParseException) {
    null
}

fun Transaction.toMap(): Map<String, Any?> = mapOf(
    "amount" to amount,
    "merchantRaw" to merchantRaw,
    "merchantName" to merchantName,
    "merchantKey" to merchantKey,
    "occurredAt" to occurredAt.toTimestamp(),
    "category" to category.code(),
    "source" to source.code(),
    "sourcePackage" to sourcePackage,
    "paymentMethod" to paymentMethod.code(),
    "issuer" to issuer,
    "status" to status.code(),
    "reviewReason" to reviewReason?.code(),
    "fixedId" to fixedId,
    "memo" to memo,
    "rawText" to rawText,
    "notifWhen" to notifWhen,
    "updatedAt" to FieldValue.serverTimestamp(),
    "cancelPackage" to cancelPackage,
    "cancelWhen" to cancelWhen,
    "cancelledAt" to cancelledAt?.toTimestamp(),
)

fun transactionOf(id: String, data: Map<String, Any?>) = Transaction(
    id = id,
    amount = data["amount"].long() ?: 0,
    merchantRaw = data["merchantRaw"] as? String,
    merchantName = data["merchantName"] as? String,
    merchantKey = data["merchantKey"] as? String,
    // 일시가 없는 문서는 어느 기간에도 들지 않게 아주 옛날로 둔다.
    occurredAt = data["occurredAt"].localDateTime() ?: LocalDateTime.of(1970, 1, 1, 0, 0),
    category = categoryOf(data["category"] as? String),
    source = txSourceOf(data["source"] as? String),
    sourcePackage = data["sourcePackage"] as? String,
    paymentMethod = paymentMethodOf(data["paymentMethod"] as? String),
    issuer = data["issuer"] as? String,
    status = txStatusOf(data["status"] as? String),
    reviewReason = reviewReasonOf(data["reviewReason"] as? String),
    fixedId = data["fixedId"] as? String,
    memo = data["memo"] as? String,
    rawText = data["rawText"] as? String,
    notifWhen = data["notifWhen"].long(),
    cancelPackage = data["cancelPackage"] as? String,
    cancelWhen = data["cancelWhen"].long(),
    cancelledAt = data["cancelledAt"].localDateTime(),
)

fun PeriodDoc.toMap(): Map<String, Any?> = mapOf(
    "start" to start.toString(),
    "end" to end.toString(),
    "salary" to salary,
    "savings" to savings,
    "fixedItems" to fixedItems.map { mapOf("fixedId" to it.fixedId, "name" to it.name, "amount" to it.amount, "dayOfMonth" to it.dayOfMonth) },
    "extraIncomes" to extraIncomes.map { mapOf("id" to it.id, "name" to it.name, "amount" to it.amount, "toSavings" to it.toSavings) },
)

/** 날짜를 읽을 수 없으면 null이다. 목록 안에서 형식이 틀린 항목은 그 항목만 건너뛴다. */
fun periodDocOf(data: Map<String, Any?>): PeriodDoc? {
    fun <T> items(key: String, read: (Map<*, *>) -> T?) = (data[key] as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.let(read) }
    return PeriodDoc(
        start = data["start"].localDate() ?: return null,
        end = data["end"].localDate() ?: return null,
        salary = data["salary"].long() ?: 0,
        savings = data["savings"].long() ?: 0,
        fixedItems = items("fixedItems") {
            PeriodFixedItem(
                it["fixedId"] as? String ?: return@items null,
                it["name"] as? String ?: return@items null,
                it["amount"].long() ?: return@items null,
                it["dayOfMonth"].int() ?: return@items null,
            )
        },
        extraIncomes = items("extraIncomes") {
            ExtraIncomeEntry(
                it["id"] as? String ?: return@items null,
                it["name"] as? String ?: return@items null,
                it["amount"].long() ?: return@items null,
                it["toSavings"].long() ?: return@items null,
            )
        },
    )
}

fun FixedExpense.toMap(): Map<String, Any?> =
    mapOf("name" to name, "amount" to amount, "dayOfMonth" to dayOfMonth, "merchantKey" to merchantKey, "active" to active)

fun fixedExpenseOf(id: String, data: Map<String, Any?>) = FixedExpense(
    id = id,
    name = data["name"] as? String ?: "",
    amount = data["amount"].long() ?: 0,
    dayOfMonth = data["dayOfMonth"].int() ?: 1,
    merchantKey = data["merchantKey"] as? String,
    active = data["active"] as? Boolean ?: false,
)

fun UserSettings.toMap(): Map<String, Any?> = mapOf("salary" to salary, "payday" to payday, "savings" to savings)

fun userSettingsOf(data: Map<String, Any?>): UserSettings? = UserSettings(
    salary = data["salary"].long() ?: return null,
    payday = data["payday"].int() ?: return null,
    savings = data["savings"].long() ?: return null,
)

/**
 * 가맹점 분류 규칙은 가맹점 키가 곧 문서 ID다. 가맹점 이름은 알림에서 오므로 ID에 쓸 수 없는 글자('/', '.', '_')를 바꿔 쓴다.
 * 빈 키와 ID 한도(1500바이트)를 넘는 키는 저장할 수 없어 null이다.
 */
fun merchantRuleDocId(merchantKey: String): String? =
    URLEncoder.encode(merchantKey, "UTF-8").replace(".", "%2E").replace("_", "%5F").takeIf { it.isNotEmpty() && it.length <= 1500 }

fun merchantKeyOfDocId(id: String): String = try {
    URLDecoder.decode(id, "UTF-8")
} catch (_: IllegalArgumentException) {
    id
}
