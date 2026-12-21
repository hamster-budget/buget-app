package app.salaryledger.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import app.salaryledger.ui.home.amountWithSmallUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.salaryledger.R
import app.salaryledger.ui.home.SegmentBar
import app.salaryledger.ui.theme.SalaryLedgerTheme
import app.salaryledger.ui.theme.color
import uniffi.ledger_core.Category

// 홈 화면의 "남은 돈" 패널을 줄인 것이다. 로그인하면 무엇을 보게 되는지 알린다.
private val SampleBar = listOf(
    Category.FOOD to 0.18f,
    Category.SHOPPING to 0.13f,
    Category.CAFE_SNACK to 0.05f,
    Category.TRANSPORT to 0.04f,
    Category.ETC to 0.02f,
    null to 0.58f,
)

/** [message]는 로그인하지 못한 이유다. [busy]인 동안에는 버튼을 누를 수 없다. */
@Composable
fun SignInScreen(busy: Boolean, message: String?, onSignIn: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .wrapContentWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp),
        ) {
            // 앱 이름은 임시다. 이름이 정해지면 바꾼다.
            Text("월급 가계부", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
            // 글자를 키우거나 화면이 낮으면 소개 부분만 스크롤하고 버튼은 늘 보인다.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // 예시 카드가 잘려 보이지 않게, 다 들어갈 높이가 안 되면 숨긴다.
                // shortcut: 글과 카드의 높이를 어림한 값이다. 문구나 카드 구성을 바꾸면 다시 맞춘다.
                val showSample = maxHeight >= (200 * LocalDensity.current.fontScale + 190).dp
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 40.dp, bottom = 24.dp)) {
                    Text(
                        "월급날까지 남은 돈을\n보여 드려요",
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        "카드 결제 알림만 읽어서 지출을 자동으로 기록해요",
                        Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                    if (showSample) SamplePanel(Modifier.padding(top = 32.dp))
                }
            }
            // 문구가 생겨도 위쪽 소개가 움직이지 않게 한 줄 자리를 늘 비워 둔다.
            Box(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
                if (message != null) {
                    Text(
                        message,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Surface(
                onClick = onSignIn,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                color = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
                    // 글자를 키우면 로고도 함께 커진다.
                    val mark = Modifier.size(with(LocalDensity.current) { 18.sp.toDp() }.coerceAtMost(28.dp))
                    if (busy) {
                        CircularProgressIndicator(mark, color = LocalContentColor.current, strokeWidth = 2.dp)
                    } else {
                        // Google 로고는 정해진 색 그대로 쓴다.
                        Icon(painterResource(R.drawable.ic_google), contentDescription = null, mark, tint = Color.Unspecified)
                    }
                    Text(
                        if (busy) "로그인하는 중이에요" else "Google로 시작하기",
                        Modifier.padding(start = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Text(
                "내 기록은 다른 사용자가 볼 수 없어요",
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 화면 낭독기는 건너뛴다. 실제 금액이 아니라 예시이기 때문이다. */
@Composable
private fun SamplePanel(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        border = if (isSystemInDarkTheme()) BorderStroke(1.dp, colors.onPrimaryContainer.copy(alpha = 0.1f)) else null,
    ) {
        val quiet = LocalContentColor.current.copy(alpha = 0.64f)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("남은 돈", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = quiet)
                Text(
                    "예시",
                    Modifier.background(LocalContentColor.current.copy(alpha = 0.12f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = quiet,
                )
            }
            Text(
                amountWithSmallUnit("704,936원"),
                Modifier.offset(x = (-2).dp),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "pnum"),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 40.sp, stepSize = 2.sp),
            )
            Text(
                "쓸 수 있는 돈 1,193,100원\u00A0중 488,164원 사용",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "pnum"),
                color = quiet,
            )
            SegmentBar(
                SampleBar.map { (category, share) -> category?.color() to share },
                height = 32.dp,
                modifier = Modifier.padding(top = 24.dp),
                emptyColor = LocalContentColor.current.copy(alpha = 0.42f),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun SignInScreenPreview() {
    SalaryLedgerTheme { SignInScreen(busy = false, message = "로그인을 취소했어요", onSignIn = {}) }
}
