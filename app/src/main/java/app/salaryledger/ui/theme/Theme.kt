package app.salaryledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 색은 카테고리에만 쓴다. 바탕, 글자, 버튼은 무채색이다. 같은 이유로 배경화면에서 색을 뽑는 기능은 쓰지 않는다.
// primaryContainer는 "남은 돈" 패널이다. 밝은 화면과 어두운 화면 모두 어두운 바탕에 밝은 글자다.
private val LightColors = lightColorScheme(
    primary = Color(0xFF16181D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF16181D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF5F6573), // 고정지출 조각
    tertiary = Color(0xFF9499A5), // 저축 조각. 저축, 고정지출, 쓸 수 있는 돈 순서로 진해진다.
    background = Color.White,
    onBackground = Color(0xFF16181D),
    surface = Color.White,
    onSurface = Color(0xFF16181D),
    surfaceVariant = Color(0xFFE6E8EC),
    onSurfaceVariant = Color(0xFF5B6270),
    surfaceContainer = Color(0xFFF3F4F6),
    outline = Color(0xFF8D94A0),
    outlineVariant = Color(0xFFE6E8EC),
    error = Color(0xFFD93A3F),
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF8A1C1F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFECEEF1),
    onPrimary = Color(0xFF16181D),
    primaryContainer = Color(0xFF2A2D35),
    onPrimaryContainer = Color(0xFFECEEF1),
    secondary = Color(0xFF9AA0AC),
    tertiary = Color(0xFF5D626D), // 어두운 화면에서는 저축, 고정지출, 쓸 수 있는 돈 순서로 밝아진다.
    background = Color(0xFF111317),
    onBackground = Color(0xFFECEEF1),
    surface = Color(0xFF111317),
    onSurface = Color(0xFFECEEF1),
    surfaceVariant = Color(0xFF2E3138),
    onSurfaceVariant = Color(0xFFA4ABB6),
    surfaceContainer = Color(0xFF1E2127),
    outline = Color(0xFF7E8591),
    outlineVariant = Color(0xFF2A2D34),
    error = Color(0xFFFF8177),
    onError = Color(0xFF16181D),
    errorContainer = Color(0xFF4A1D1B),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun SalaryLedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
