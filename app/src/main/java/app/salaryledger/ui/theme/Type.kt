package app.salaryledger.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.salaryledger.R

// Wanted Sans (SIL OFL 1.1). 굵기를 조절할 수 있는 파일 하나를 굵기별로 나눠 쓴다.
@OptIn(ExperimentalTextApi::class)
private fun wantedSans(weight: FontWeight) = Font(
    R.font.wanted_sans,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val WantedSans = FontFamily(
    wantedSans(FontWeight.Normal),
    wantedSans(FontWeight.SemiBold),
    wantedSans(FontWeight.ExtraBold),
)

private val Base = TextStyle(
    fontFamily = WantedSans,
    fontFeatureSettings = "tnum", // 금액의 자릿수가 세로로 맞도록 숫자 폭을 같게 한다.
    // 한글 낱말 중간에서 줄을 바꾸지 않는다. 지원하지 않는 기기에서는 기본 방식대로 바꾼다.
    lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase),
    localeList = LocaleList("ko"),
)

private fun style(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double = 0.0) = Base.copy(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
)

// 화면에서 쓰는 크기는 13, 15, 17, 20, 40이고 굵기는 400, 600, 800(큰 금액)이다.
val Typography = Typography(
    displayLarge = style(56, 64, FontWeight.ExtraBold, -0.02),
    displayMedium = style(48, 56, FontWeight.ExtraBold, -0.02),
    displaySmall = style(40, 48, FontWeight.ExtraBold, -0.02),
    headlineLarge = style(32, 40, FontWeight.SemiBold, -0.02),
    headlineMedium = style(28, 36, FontWeight.SemiBold, -0.01),
    headlineSmall = style(24, 32, FontWeight.SemiBold, -0.01),
    titleLarge = style(20, 28, FontWeight.SemiBold, -0.01),
    titleMedium = style(17, 24, FontWeight.SemiBold, -0.01),
    titleSmall = style(15, 22, FontWeight.SemiBold),
    bodyLarge = style(17, 24, FontWeight.Normal),
    bodyMedium = style(15, 22, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.SemiBold),
    labelMedium = style(13, 18, FontWeight.SemiBold),
    labelSmall = style(13, 18, FontWeight.Normal),
)
