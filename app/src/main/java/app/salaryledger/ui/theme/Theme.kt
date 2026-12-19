package app.salaryledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 카테고리 색이 눈에 띄도록 바탕과 버튼은 무채색으로 둔다. 같은 이유로 배경화면에서 색을 뽑는 기능은 쓰지 않는다.
private val LightColors = lightColorScheme(
    primary = Color(0xFF17191C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF17191C),
    onPrimaryContainer = Color.White,
    background = Color.White,
    onBackground = Color(0xFF17191C),
    surface = Color.White,
    onSurface = Color(0xFF17191C),
    surfaceVariant = Color(0xFFE3E5E9),
    onSurfaceVariant = Color(0xFF5F6672),
    surfaceContainer = Color(0xFFF5F6F8),
    outlineVariant = Color(0xFFE3E5E9),
    error = Color(0xFFD92D20),
    errorContainer = Color(0xFFFDECEA),
    onErrorContainer = Color(0xFF8A1C13),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFECEDEF),
    onPrimary = Color(0xFF17191C),
    primaryContainer = Color(0xFFECEDEF),
    onPrimaryContainer = Color(0xFF17191C),
    background = Color(0xFF121316),
    onBackground = Color(0xFFECEDEF),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFECEDEF),
    surfaceVariant = Color(0xFF3A3D44),
    onSurfaceVariant = Color(0xFFA9AEB8),
    surfaceContainer = Color(0xFF1D1F23),
    outlineVariant = Color(0xFF33363C),
    error = Color(0xFFFF7A70),
    errorContainer = Color(0xFF4A1D19),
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
