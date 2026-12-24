package app.salaryledger.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.salaryledger.ui.components.PrimaryButton
import app.salaryledger.ui.components.TextLink
import app.salaryledger.ui.components.TopBar
import app.salaryledger.ui.theme.SalaryLedgerTheme

/**
 * Figma "B · 02 알림 접근 허용". 알림 접근 권한을 켜기 전에 무엇을 읽고 무엇을 읽지 않는지 알린다.
 * 뒤로 가기([onBack])와 "나중에 할게요"([onLater])는 동의로 치지 않는다.
 */
@Composable
fun NotificationConsentScreen(onBack: () -> Unit, onAgree: () -> Unit, onLater: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).wrapContentWidth().widthIn(max = 600.dp)) {
            TopBar("", onBack)
            // 글자를 키우거나 화면이 낮으면 안내 부분만 스크롤하고 버튼은 늘 보인다.
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)) {
                Text(
                    "카드 결제 알림을\n읽을 수 있게 허용해 주세요",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.secondary,
                )
                Text(
                    "결제할 때 오는 알림에서 금액·가맹점·일시를 찾아 지출로 기록합니다.",
                    Modifier.padding(top = 18.dp, bottom = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
                Rule("읽어요", colors.tertiary, "문자 앱·카카오톡·카드사 앱의 결제 알림")
                Rule("버려요", colors.onSurfaceVariant, "그 밖의 알림은 저장하지 않고 바로 버려요")
                Rule("안 읽어요", colors.onSurfaceVariant, "은행 입출금 알림. 이체로 나간 돈은 직접 입력해요")
            }
            // 글자 버튼의 누르는 영역(48dp)이 글자보다 커서, 위아래 여백을 그만큼 줄여 Figma의 간격(18, 24)에 맞춘다.
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PrimaryButton("알림 접근 허용하기", onAgree)
                TextLink(AnnotatedString("나중에 할게요"), onLater, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun Rule(key: String, keyColor: Color, text: String) {
    val body = MaterialTheme.typography.bodyMedium
    // 한 줄을 한 덩어리로 읽는다.
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(mergeDescendants = true) {}) {
        // 글자를 키우면 이름 칸도 글자와 같은 비율로 넓어진다. 큰 sp 값은 덜 커지므로 글자 크기를 기준으로 잰다.
        val keyWidth = with(LocalDensity.current) { body.fontSize.toDp() } * (64f / 14f)
        Text(key, Modifier.width(keyWidth), style = body.copy(fontWeight = FontWeight.Bold), color = keyColor)
        Text(text, Modifier.padding(start = 12.dp).weight(1f), style = body)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun NotificationConsentScreenPreview() {
    SalaryLedgerTheme { NotificationConsentScreen({}, {}, {}) }
}
