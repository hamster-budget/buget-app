package app.salaryledger.auth

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.salaryledger.R
import app.salaryledger.ui.components.PrimaryButton
import app.salaryledger.ui.theme.SalaryLedgerTheme

/**
 * Figma "B · 01 로그인"에 이메일 버튼을 더했다. 주황 버튼은 이메일 로그인·회원가입으로 가고([onEmail]), 흰 버튼은 Google 로그인이다([onSignIn]).
 * [message]는 Google로 로그인하지 못한 이유다. [busy]는 Google로 로그인하는 중이다.
 */
@Composable
fun SignInScreen(busy: Boolean, message: String?, onEmail: () -> Unit, onSignIn: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .wrapContentWidth()
                .widthIn(max = 600.dp)
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            // 글자를 키우거나 화면이 낮으면 소개 부분만 스크롤하고 버튼은 늘 보인다.
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 64.dp, bottom = 24.dp)) {
                Text(
                    "월급날부터 다음 월급날까지,\n남은 돈을 한눈에",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.secondary,
                )
                Text(
                    "카드 결제 알림을 읽어 지출을 자동으로 기록해요. 손으로 적지 않아도 됩니다.",
                    Modifier.padding(top = 18.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Feature(R.drawable.ic_bell, "지출 자동 등록", "카드 결제 알림에서 가져와요")
                    Feature(R.drawable.ic_tag, "카테고리 자동 분류", "가맹점 이름으로 나눠요")
                    Feature(R.drawable.ic_wallet, "남은 돈 계산", "월급에서 저축·고정지출을 빼요")
                }
            }
            if (message != null) {
                Text(
                    message,
                    Modifier.fillMaxWidth().padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            PrimaryButton("이메일로 시작하기", onEmail)
            GoogleButton(busy, onSignIn, Modifier.padding(top = 10.dp))
            Text(
                "로그인하면 기기를 바꿔도 내역이 그대로 이어져요",
                Modifier.fillMaxWidth().padding(top = 14.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Google이 정한 로그인 버튼 모양이다. 흰 바탕, 회색 테두리, 색을 바꾸지 않은 로고. 어두운 화면에서도 같은 색을 쓴다. */
@Composable
private fun GoogleButton(busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = !busy,
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        contentColor = Color(0xFF1F1F1F),
        border = BorderStroke(1.dp, Color(0xFF747775)),
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
            // 글자를 키우면 로고도 함께 커진다.
            val mark = Modifier.size(with(LocalDensity.current) { 18.sp.toDp() }.coerceAtMost(28.dp))
            if (busy) {
                CircularProgressIndicator(mark, color = LocalContentColor.current, strokeWidth = 2.dp)
            } else {
                Icon(painterResource(R.drawable.ic_google), contentDescription = null, mark, tint = Color.Unspecified)
            }
            Text(
                if (busy) "로그인하는 중이에요" else "Google 계정으로 시작하기",
                Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Feature(@DrawableRes icon: Int, title: String, description: String) {
    val colors = MaterialTheme.colorScheme
    // 한 줄을 한 덩어리로 읽는다.
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = colors.primary)
        }
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SignInScreenPreview() {
    SalaryLedgerTheme { SignInScreen(busy = false, message = null, onEmail = {}, onSignIn = {}) }
}
