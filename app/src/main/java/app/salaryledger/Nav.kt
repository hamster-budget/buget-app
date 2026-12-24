package app.salaryledger

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.salaryledger.auth.EmailAuthScreen
import app.salaryledger.auth.SignInScreen
import app.salaryledger.auth.signInErrorMessage
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.home.HomeScreen
import app.salaryledger.ui.onboarding.NotificationConsentScreen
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
    val auth = (context.applicationContext as App).container.auth
    val uid by auth.uid.collectAsState()
    val nav = rememberNavController()
    val start = remember { if (uid == null) Routes.SIGN_IN else Routes.HOME }
    // 다른 화면이 생기면 notYet을 실제 동작으로 바꾼다.
    fun notYet(screen: String) = Toast.makeText(context, "아직 없는 화면입니다: $screen", Toast.LENGTH_SHORT).show()

    // 로그인하거나 로그아웃하면 화면 기록을 모두 지운다. 뒤로 가기로 이전 계정의 화면에 돌아갈 수 없다.
    // 화면을 돌려도 값이 남아야 보던 화면이 유지된다.
    var shownFor by rememberSaveable { mutableStateOf(uid) }
    LaunchedEffect(uid) {
        if (uid != shownFor) {
            shownFor = uid
            nav.navigate(if (uid == null) Routes.SIGN_IN else Routes.HOME) { popUpTo(nav.graph.id) { inclusive = true } }
        }
    }

    NavHost(nav, startDestination = start) {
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
                        // 성공하면 uid가 바뀌어 홈으로 넘어간다. 그때까지 버튼은 눌리지 않게 둔다.
                        auth.signInWithGoogle(activity).onFailure {
                            message = signInErrorMessage(it)
                            busy = false
                        }
                    }
                }
            }
        }
        composable(Routes.EMAIL) {
            // 성공하면 uid가 바뀌어 홈으로 넘어간다.
            EmailAuthScreen({ nav.popBackStack() }, auth::signInWithEmail, auth::signUpWithEmail, auth::sendPasswordReset)
        }
        composable(Routes.CONSENT) {
            // 화면만 있다. 알림을 읽는 기능(계획 Task 12)이 생기면 동의했을 때 시스템의 알림 접근 설정을 연다.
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
                onPrev = { index-- },
                onNext = { index++ },
                onOpenSettings = { notYet("설정") },
                onEnableAccess = { nav.navigate(Routes.CONSENT) },
                onOpenReview = { notYet("확인 필요 목록") },
                onOpenIncome = { notYet("추가 수입") },
                onOpenCategory = { notYet("${it.label()} 지출 목록") },
                onOpenAll = { notYet("지출 목록") },
                onEditFixed = { notYet("고정지출 금액 수정") },
                onAdd = { notYet("직접 입력") },
            )
        }
    }
}
