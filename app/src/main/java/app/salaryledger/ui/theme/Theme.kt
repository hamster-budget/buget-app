package app.salaryledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Figma "가계부 앱 UI 디자인" 버전 B의 색이다. 줄 끝의 B/…가 Figma 변수 이름이다.
// 배경화면에서 색을 뽑는 기능은 쓰지 않는다.
// outline, errorContainer는 아직 옮기지 않은 홈 화면이 쓰는 이전 값이다.
private val LightColors = lightColorScheme(
    primary = Color(0xFFE8461D), // B/brand
    onPrimary = Color.White, // B/inv
    primaryContainer = Color(0xFFFFF0E3), // B/soft. 아이콘 바탕
    onPrimaryContainer = Color(0xFF441C30),
    secondary = Color(0xFF441C30), // B/plum. 화면의 큰 제목
    onSecondary = Color.White,
    tertiary = Color(0xFF207146), // B/success. 좋은 쪽을 뜻하는 글자
    background = Color.White, // B/bg
    onBackground = Color(0xFF23171E), // B/ink
    surface = Color.White,
    onSurface = Color(0xFF23171E),
    surfaceVariant = Color(0xFFF0EAE5), // B/track
    onSurfaceVariant = Color(0xFF776C69), // B/sub
    surfaceContainer = Color(0xFFFAF7F4), // B/field
    outline = Color(0xFF8D94A0),
    outlineVariant = Color(0xFFF0EAE5),
    error = Color(0xFFBD3722), // B/danger
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF8A1C1F),
)

// shortcut: Figma에 어두운 화면 디자인이 없어 밝은 화면의 색을 어둡게 옮긴 임시 값이다. 디자인이 생기면 바꾼다.
private val DarkColors = darkColorScheme(
    primary = Color(0xFFE8461D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3D2319),
    onPrimaryContainer = Color(0xFFFFE1D1),
    secondary = Color(0xFFF3D9E3),
    onSecondary = Color(0xFF441C30),
    tertiary = Color(0xFF7CCB9C),
    background = Color(0xFF181214),
    onBackground = Color(0xFFF3ECE9),
    surface = Color(0xFF181214),
    onSurface = Color(0xFFF3ECE9),
    surfaceVariant = Color(0xFF362D2B),
    onSurfaceVariant = Color(0xFFB3A6A2),
    surfaceContainer = Color(0xFF231B1D),
    outline = Color(0xFF7E8591),
    outlineVariant = Color(0xFF2E2526),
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
