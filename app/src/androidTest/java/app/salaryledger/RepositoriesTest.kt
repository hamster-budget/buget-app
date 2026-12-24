package app.salaryledger

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.salaryledger.data.ExtraIncomeEntry
import app.salaryledger.data.FixedExpense
import app.salaryledger.data.PaymentMethod
import app.salaryledger.data.PeriodFixedItem
import app.salaryledger.data.Repositories
import app.salaryledger.data.Transaction
import app.salaryledger.data.UserSettings
import app.salaryledger.data.withFixedAmount
import app.salaryledger.data.writeFailures
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.ledger_core.Category
import uniffi.ledger_core.MerchantRule
import uniffi.ledger_core.ReviewReason
import uniffi.ledger_core.TxSource
import uniffi.ledger_core.TxStatus
import java.net.InetSocketAddress
import java.net.Socket
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 저장소가 쓰는 문서를 실제 보안 규칙이 받아들이는지 본다. 개발 컴퓨터에서 Firebase 에뮬레이터를 켜야 돈다.
 * `cd firebase && firebase emulators:start --only firestore,auth --project demo-salary-ledger`
 * 꺼져 있으면 건너뛴다. 앱의 실제 로그인과 데이터는 건드리지 않는다(따로 만든 FirebaseApp을 쓴다).
 */
@RunWith(AndroidJUnit4::class)
class RepositoriesTest {
    companion object {
        private const val HOST = "10.0.2.2" // 안드로이드 에뮬레이터에서 본 개발 컴퓨터
        private lateinit var auth: FirebaseAuth
        private lateinit var db: FirebaseFirestore

        private fun listening(port: Int) = try {
            Socket().use { it.connect(InetSocketAddress(HOST, port), 1500) }
            true
        } catch (_: Exception) {
            false
        }

        @BeforeClass
        @JvmStatic
        fun connect() {
            assumeTrue("Firebase 에뮬레이터가 꺼져 있어 건너뛴다", listening(8080) && listening(9099))
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val options = FirebaseOptions.Builder()
                .setProjectId("demo-salary-ledger").setApplicationId("1:1:android:1").setApiKey("emulator").build()
            val app = FirebaseApp.initializeApp(context, options, "emulator")
            auth = FirebaseAuth.getInstance(app).apply { useEmulator(HOST, 9099) }
            db = FirebaseFirestore.getInstance(app).apply { useEmulator(HOST, 8080) }
        }
    }

    private lateinit var repos: Repositories

    private val settings = UserSettings(2_400_000, 25, 600_000)
    private val rent = FixedExpense("", "월세", 450_000, 25, null, true)
    private val netflix = FixedExpense("", "넷플릭스", 17_000, 17, "넷플릭스", true)

    @Before
    fun freshUser() = runBlocking {
        auth.signOut()
        repos = Repositories(db, auth.signInAnonymously().await().user!!.uid)
    }

    /** 서버가 받거나 거부할 때까지 기다린다. 거부된 쓰기는 기기에서도 되돌려진다. */
    private suspend fun sync() = withTimeout(15_000) { db.waitForPendingWrites().await() }

    private fun tx(at: LocalDateTime, amount: Long = 10_000, source: TxSource = TxSource.CARD) = Transaction(
        id = "", amount = amount, merchantRaw = "(주)우아한형제들", merchantName = "배달의민족", merchantKey = "우아한형제들",
        occurredAt = at, category = Category.FOOD, source = source, sourcePackage = "com.shcard.smartpay",
        paymentMethod = PaymentMethod.CARD, issuer = "신한카드", status = TxStatus.NORMAL, reviewReason = null, fixedId = null,
        memo = null, rawText = "[Web발신] 신한카드 승인 😀", notifWhen = 1_797_417_125_000,
        cancelPackage = null, cancelWhen = null, cancelledAt = null,
    )

    @Test
    fun settingsAndFixedExpensesAreAccepted() = runBlocking {
        assertNull(repos.settings.settings().first())
        repos.settings.saveSettings(settings)
        val savedRent = repos.settings.upsertFixedExpense(rent)
        val savedNetflix = repos.settings.upsertFixedExpense(netflix)
        sync()
        assertEquals(settings, repos.settings.settings().first())
        assertEquals(setOf(savedRent, savedNetflix), repos.settings.fixedExpenses().first().toSet())

        repos.settings.upsertFixedExpense(savedRent.copy(amount = 480_000))
        repos.settings.deactivateFixedExpense(savedNetflix.id)
        repos.settings.saveSettings(settings.copy(savings = 0))
        sync()
        assertEquals(listOf(savedRent.copy(amount = 480_000)), repos.settings.fixedExpenses().first())
        assertEquals(settings.copy(savings = 0), repos.settings.settings().first())
    }

    @Test
    fun ensurePeriodCreatesOnceThenReuses() = runBlocking {
        assertNull("설정이 없으면 기간을 만들지 않는다", repos.periods.ensurePeriod(LocalDate.of(2026, 12, 16)))
        assertNull(repos.periods.firstPeriodStart())

        repos.settings.saveSettings(settings)
        val savedRent = repos.settings.upsertFixedExpense(rent)
        repos.settings.upsertFixedExpense(netflix.copy(active = false))
        sync()

        val created = repos.periods.ensurePeriod(LocalDate.of(2026, 12, 16))!!
        sync()
        assertEquals(LocalDate.of(2026, 11, 25), created.start)
        assertEquals(LocalDate.of(2026, 12, 24), created.end)
        assertEquals(2_400_000, created.salary)
        assertEquals(listOf(PeriodFixedItem(savedRent.id, "월세", 450_000, 25)), created.fixedItems)

        // 이 기간만 고친 값은, 설정이 바뀐 뒤에 다시 불러도 그대로다.
        val edited = created.withFixedAmount(savedRent.id, 460_000).copy(extraIncomes = listOf(ExtraIncomeEntry("e1", "상여금", 1_000_000, 700_000)))
        repos.periods.save(edited)
        repos.settings.saveSettings(settings.copy(salary = 2_600_000))
        sync()
        assertEquals(edited, repos.periods.ensurePeriod(LocalDate.of(2026, 11, 25)))
        assertEquals(edited, repos.periods.ensurePeriod(LocalDate.of(2026, 12, 24)))
        assertEquals(edited, repos.periods.period(edited.start).first())

        // 다음 기간은 새 설정으로 만든다.
        val next = repos.periods.ensurePeriod(LocalDate.of(2026, 12, 25))!!
        sync()
        assertEquals(LocalDate.of(2026, 12, 25), next.start)
        assertEquals(LocalDate.of(2027, 1, 24), next.end)
        assertEquals(2_600_000, next.salary)
        assertEquals(450_000, next.fixedItems.single().amount)
        assertEquals(LocalDate.of(2026, 11, 25), repos.periods.firstPeriodStart())
        assertNull(repos.periods.period(LocalDate.of(2020, 1, 1)).first())
    }

    @Test
    fun transactionsAreAcceptedAndQueriedByPeriod() = runBlocking {
        val start = LocalDate.of(2026, 11, 25)
        val end = LocalDate.of(2026, 12, 24)
        val first = repos.transactions.add(tx(start.atStartOfDay()))
        val last = repos.transactions.add(tx(end.atTime(23, 59, 59)))
        val manual = repos.transactions.add(
            tx(LocalDateTime.of(2026, 12, 1, 12, 0), source = TxSource.MANUAL).copy(
                merchantRaw = null, merchantKey = null, sourcePackage = null, paymentMethod = PaymentMethod.CASH, issuer = null,
                memo = "점심", rawText = null, notifWhen = null,
            ),
        )
        val review = repos.transactions.add(
            tx(LocalDateTime.of(2026, 12, 2, 9, 0), amount = 0).copy(status = TxStatus.NEEDS_REVIEW, reviewReason = ReviewReason.AMOUNT_MISSING),
        )
        repos.transactions.add(tx(start.minusDays(1).atTime(23, 59, 59)))
        val after = repos.transactions.add(tx(end.plusDays(1).atStartOfDay()))
        sync()

        val listed = repos.transactions.inPeriod(start, end).first()
        assertEquals("기간의 첫날 0시와 끝 날 23시 59분은 들어가고 그 바깥은 빠진다. 최신순이다", listOf(last, review, manual, first), listed.map { it.id })
        assertEquals(tx(start.atStartOfDay()).copy(id = first), repos.transactions.byId(first).first())
        assertEquals(PaymentMethod.CASH, listed[2].paymentMethod)
        assertEquals(ReviewReason.AMOUNT_MISSING, listed[1].reviewReason)

        // 취소로 고치고, 하나는 지운다.
        val cancelled = listed.last().copy(
            status = TxStatus.CANCELLED, cancelPackage = "com.shcard.smartpay", cancelWhen = 1_797_420_000_000,
            cancelledAt = LocalDateTime.of(2026, 11, 25, 9, 30),
        )
        repos.transactions.update(cancelled)
        repos.transactions.delete(manual)
        sync()
        assertEquals(cancelled, repos.transactions.byId(first).first())
        assertNull(repos.transactions.byId(manual).first())

        // 직접 입력은 빠지고(지웠다), 기준일 전날 것도 빠진다. 취소된 것과 확인 필요는 들어간다.
        val recent = repos.transactions.recentCardTransactions(start)
        assertEquals(setOf(first, last, review, after), recent.map { it.id }.toSet())
    }

    @Test
    fun merchantRulesSurviveAwkwardNames() = runBlocking {
        val names = listOf("우아한형제들", "GS25/강남점", "..", "__name__", "스타벅스 😀")
        names.forEach { repos.transactions.saveMerchantRule(it, Category.CAFE_SNACK) }
        repos.transactions.saveMerchantRule("우아한형제들", Category.FOOD)
        repos.transactions.saveMerchantRule("", Category.FOOD)
        sync()
        val rules = repos.transactions.merchantRules()
        assertEquals(names.toSet(), rules.map { it.merchantKey }.toSet())
        assertEquals(MerchantRule("우아한형제들", Category.FOOD), rules.single { it.merchantKey == "우아한형제들" })
    }

    @Test
    fun rejectedWriteIsReportedAndRolledBack() = runBlocking {
        val failure = async(start = CoroutineStart.UNDISPATCHED) { withTimeoutOrNull(15_000) { writeFailures.first() } }
        repos.settings.saveSettings(UserSettings(salary = 0, payday = 25, savings = 0)) // 규칙은 월급 0원을 받지 않는다
        sync()
        assertEquals("거부된 쓰기를 알린다", Unit, failure.await())
        assertNull(repos.settings.settings().first())
    }

    @Test
    fun newPeriodNeverOverlapsThePreviousOne() = runBlocking {
        repos.settings.saveSettings(settings)
        val first = repos.periods.ensurePeriod(LocalDate.of(2026, 12, 16))!! // 11/25 ~ 12/24
        // 기간을 자르지 않고 월급일만 20일로 바뀐 경우. 12/20 ~ 1/19로 만들면 12/20 ~ 12/24가 두 기간에 다 들어간다.
        repos.settings.saveSettings(settings.copy(payday = 20))
        sync()
        val next = repos.periods.ensurePeriod(LocalDate.of(2026, 12, 26))!!
        assertEquals(first.end.plusDays(1), next.start)
        assertEquals(LocalDate.of(2027, 1, 19), next.end)
        // 오래 쓰지 않다가 켜면 사이가 비는 것은 괜찮다. 앞 기간에 붙이지 않는다.
        sync()
        assertEquals(LocalDate.of(2027, 5, 20), repos.periods.ensurePeriod(LocalDate.of(2027, 6, 10))!!.start)
    }

    @Test
    fun worksWithoutNetwork() = runBlocking {
        repos.settings.saveSettings(settings)
        repos.settings.upsertFixedExpense(rent)
        sync()
        db.disableNetwork().await()
        try {
            withTimeout(5_000) {
                val period = repos.periods.ensurePeriod(LocalDate.of(2026, 12, 16))!!
                val id = repos.transactions.add(tx(LocalDateTime.of(2026, 12, 16, 19, 32)))
                repos.transactions.saveMerchantRule("우아한형제들", Category.FOOD)
                assertEquals(listOf(id), repos.transactions.inPeriod(period.start, period.end).first().map { it.id })
                assertEquals(listOf(id), repos.transactions.recentCardTransactions(period.start).map { it.id })
                assertEquals(1, repos.transactions.merchantRules().size)
                assertEquals(period, repos.periods.ensurePeriod(LocalDate.of(2026, 12, 17)))
            }
        } finally {
            db.enableNetwork().await()
        }
        sync() // 연결되면 서버가 모두 받아들인다
        assertEquals(1, repos.transactions.inPeriod(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 24)).first().size)
    }

    @Test
    fun anotherUsersDataCannotBeReadOrWritten() = runBlocking {
        val other = Repositories(db, "someone-else")
        val failure = async(start = CoroutineStart.UNDISPATCHED) { withTimeoutOrNull(15_000) { writeFailures.first() } }
        other.settings.saveSettings(settings)
        sync()
        assertEquals(Unit, failure.await())
        // Firestore는 읽기 오류를 "수집 취소"로 전한다. 수집하던 코루틴은 조용히 멈추고 앱은 죽지 않는다. 원인은 안에 들어 있다.
        val error = runCatching { withTimeout(15_000) { other.settings.settings().first() } }.exceptionOrNull()
        val causes = generateSequence(error) { it.cause }.toList()
        assertEquals("$causes", "PERMISSION_DENIED", causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code?.name)
    }

    @Test
    fun settingsAndFixedChangesReachOnlyTheCurrentPeriod() = runBlocking {
        val today = LocalDate.of(2026, 12, 16)
        // 월급을 설정하기 전에 넣은 고정지출은 기간을 만들지 않는다.
        val savedRent = repos.applyFixedExpense(rent, today)
        sync()
        assertNull(repos.periods.firstPeriodStart())

        repos.applySettings(settings, today)
        sync()
        val created = repos.periods.period(LocalDate.of(2026, 11, 25)).first()!!
        assertEquals(2_400_000, created.salary)
        assertEquals(listOf(PeriodFixedItem(savedRent.id, "월세", 450_000, 25)), created.fixedItems)

        // 다음 기간으로 넘어간 뒤에 고정지출을 더하고, 끄고, 월급을 올린다.
        val later = LocalDate.of(2026, 12, 26)
        val savedNetflix = repos.applyFixedExpense(netflix, later)
        repos.applyFixedExpense(savedRent.copy(active = false), later)
        repos.applySettings(settings.copy(salary = 2_600_000), later)
        sync()
        val current = repos.periods.period(LocalDate.of(2026, 12, 25)).first()!!
        assertEquals(2_600_000, current.salary)
        assertEquals(listOf(savedNetflix.id), current.fixedItems.map { it.fixedId })
        assertEquals("지난 기간은 그대로다", created, repos.periods.period(created.start).first())
        assertEquals(listOf(savedNetflix), repos.settings.fixedExpenses().first())
    }
}
