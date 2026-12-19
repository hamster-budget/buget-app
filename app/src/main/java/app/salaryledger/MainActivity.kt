package app.salaryledger

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.salaryledger.mock.HOME_MOCK_START
import app.salaryledger.mock.homeMocks
import app.salaryledger.ui.home.HomeScreen
import app.salaryledger.ui.theme.SalaryLedgerTheme
import app.salaryledger.ui.theme.label

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SalaryLedgerTheme {
                // 가짜 데이터로 보여 주는 화면이다. 다른 화면이 생기면 notYet을 실제 이동으로 바꾼다.
                var index by rememberSaveable { mutableIntStateOf(HOME_MOCK_START) }
                HomeScreen(
                    state = homeMocks[index],
                    onPrev = { index-- },
                    onNext = { index++ },
                    onOpenSettings = { notYet("설정") },
                    onEnableAccess = { notYet("알림 권한 설정") },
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

    private fun notYet(screen: String) = Toast.makeText(this, "아직 없는 화면입니다: $screen", Toast.LENGTH_SHORT).show()
}
