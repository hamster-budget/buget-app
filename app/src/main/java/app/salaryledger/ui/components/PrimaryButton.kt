package app.salaryledger.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 화면에서 가장 중요한 버튼(Figma의 B/Button/Primary).
 * [busy]인 동안에는 돌아가는 표시가 붙고 눌리지 않는다. [enabled]가 false면 회색이 된다(Figma에 없어 정한 색이다).
 */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled && !busy,
        shape = RoundedCornerShape(28.dp),
        color = if (enabled) colors.primary else colors.surfaceVariant,
        contentColor = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
            if (busy) {
                // 글자를 키우면 표시도 함께 커진다.
                val size = with(LocalDensity.current) { 18.sp.toDp() }.coerceAtMost(28.dp)
                CircularProgressIndicator(Modifier.padding(end = 10.dp).size(size), color = LocalContentColor.current, strokeWidth = 2.dp)
            }
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** 덜 중요한 버튼(Figma의 Button/Soft). 옅은 주황 바탕에 붉은 글자다. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.error,
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.Center, Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}
