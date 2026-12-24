package app.salaryledger

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.salaryledger.auth.EmailAuthScreen
import app.salaryledger.auth.AuthRepository
import app.salaryledger.auth.SignInScreen
import app.salaryledger.auth.signInErrorMessage
import app.salaryledger.data.writeFailures
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.components.NavTab
import app.salaryledger.ui.home.HomeScreen
import app.salaryledger.ui.onboarding.NotificationConsentScreen
import app.salaryledger.ui.onboarding.SalarySetupScreen
import app.salaryledger.ui.settings.FixedExpensesScreen
import app.salaryledger.ui.theme.label
import kotlinx.coroutines.launch

object Routes {
    const val SIGN_IN = "signin"
    const val EMAIL = "email"
    const val SETUP = "setup"
    const val CONSENT = "consent"
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val TRANSACTION = "transaction/{id}"
    const val ENTRY = "entry"
    const val INCOME = "income/{periodStart}"
    const val SETTINGS = "settings"
    const val FIXED = "fixed"
}

@Composable
fun LedgerNavHost() {
    val context = LocalContext.current
    val container = (context.applicationContext as App).container
    val uid by container.auth.uid.collectAsState()

    // 서버가 저장을 거부하면 어느 화면에서든 알린다.
    LaunchedEffect(Unit) {
        writeFailures.collect { Toast.makeText(context, "저장하지 못했어요. 다시 시도해 주세요", Toast.LENGTH_LONG).show() }
    }

    // 사용자가 바뀌면 화면 기록을 통째로 버린다. 뒤로 가기로 이전 계정의 화면에 돌아갈 수 없다.
    key(uid) {
        val user = uid
        if (user == null) {
            SignedOutScreens(container.auth)
        } else {
            // 월급을 설정했는지 알 때까지는 빈 화면이다. 처음 정한 시작 화면은 화면을 돌려도 바뀌지 않는다.
            var start by rememberSaveable { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                if (start == null) {
                    container.repositories(user).settings.settings().collect {
                        if (start == null) start = if (it == null) Routes.SETUP else Routes.HOME
                    }
                }
            }
            when (val route = start) {
                null -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                else -> SignedInScreens(route)
            }
        }
    }
}

/** 로그인하면 uid가 바뀌어 이 화면들이 통째로 사라진다. */
@Composable
private fun SignedOutScreens(auth: AuthRepository) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.SIGN_IN) {
        composable(Routes.SIGN_IN) {
            val activity = LocalActivity.current
            val scope = rememberCoroutineScope()
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }
            SignInScreen(busy, message, onEmail = { nav.navigate(Routes.EMAIL) }) {
                if (activity != null) {
                    scope.launch {
                        busy = true
                        message = null
                        // 성공할 때까지 버튼은 눌리지 않게 둔다.
                        auth.signInWithGoogle(activity).onFailure {
                            message = signInErrorMessage(it)
                            busy = false
                        }
                    }
                }
            }
        }
        composable(Routes.EMAIL) {
            EmailAuthScreen({ nav.popBackStack() }, auth::signInWithEmail, auth::signUpWithEmail, auth::sendPasswordReset)
        }
    }
}

@Composable
private fun SignedInScreens(start: String) {
    val context = LocalContext.current
    val nav = rememberNavController()
    // 다른 화면이 생기면 notYet을 실제 동작으로 바꾼다.
    fun notYet(screen: String) = Toast.makeText(context, "아직 없는 화면입니다: $screen", Toast.LENGTH_SHORT).show()
    NavHost(nav, startDestination = start) {
        composable(Routes.SETUP) {
            SalarySetupScreen(onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.SETUP) { inclusive = true } } })
        }
        composable(Routes.CONSENT) {
            // 화면만 있다. 알림을 읽는 기능(계획 Task 12)이 생기면 동의했을 때 시스템의 알림 접근 설정을 열고, 월급 설정 직후에 한 번 보여 준다.
            NotificationConsentScreen(
                onBack = { nav.popBackStack() },
                onAgree = { notYet("알림 접근 설정") },
                onLater = { nav.popBackStack() },
            )
        }
        composable(Routes.HOME) {
            // 가짜 데이터로 보여 주는 화면이다.
            var index by rememberSaveable { mutableIntStateOf(HOME_MOCK_START) }
            HomeScreen(
                state = homeMocks[index],
                periods = homeMocks.map { it.periodLabel },
                onSelectPeriod = { index = it },
                onOpenNotifications = { notYet("알림") },
                onEnableAccess = { nav.navigate(Routes.CONSENT) },
                onOpenReview = { notYet("확인 필요 목록") },
                onOpenIncome = { notYet("추가 수입") },
                onOpenCategory = { notYet("${it.label()} 지출 목록") },
                onOpenFixed = { nav.navigate(Routes.FIXED) },
                onEditFixed = { notYet("고정지출 금액 수정") },
                onOpenTransaction = { notYet("지출 상세") },
                onAdd = { notYet("직접 입력") },
                onSelectTab = {
                    when (it) {
                        NavTab.HOME -> Unit
                        NavTab.LIST -> notYet("지출 내역")
                        NavTab.STATS -> notYet("통계")
                        NavTab.SETTINGS -> notYet("설정")
                    }
                },
            )
        }
        composable(Routes.FIXED) { FixedExpensesScreen(onBack = { nav.popBackStack() }) }
    }
}
