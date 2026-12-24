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
import androidx.compose.ui.text.style.LineHeightStyle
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
    wantedSans(FontWeight.Bold),
    wantedSans(FontWeight.ExtraBold),
)

private val Base = TextStyle(
    fontFamily = WantedSans,
    fontFeatureSettings = "tnum", // 금액의 자릿수가 세로로 맞도록 숫자 폭을 같게 한다.
    // 한글 낱말 중간에서 줄을 바꾸지 않는다. 지원하지 않는 기기에서는 기본 방식대로 바꾼다.
    lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase),
    localeList = LocaleList("ko"),
    // Figma처럼 줄 높이의 남는 공간을 글자 위아래에 똑같이 나눈다. 기본값은 첫 줄 위와 끝 줄 아래를 잘라내 간격이 Figma보다 좁아진다.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private fun style(size: Int, lineHeight: Int, weight: FontWeight, tracking: Double = 0.0) = Base.copy(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
)

// Figma 버전 B는 굵기 400과 700을 쓴다. "Figma"라고 적은 줄이 옮긴 값이고, 나머지는 아직 옮기지 않은 홈 화면의 이전 값이다.
val Typography = Typography(
    displayLarge = style(56, 64, FontWeight.ExtraBold, -0.02),
    displayMedium = style(48, 56, FontWeight.ExtraBold, -0.02),
    displaySmall = style(40, 50, FontWeight.Bold), // Figma: 큰 금액
    headlineLarge = style(36, 50, FontWeight.Bold), // Figma: 홈의 남은 돈
    headlineMedium = style(28, 36, FontWeight.SemiBold, -0.01),
    headlineSmall = style(24, 35, FontWeight.Bold), // Figma: 화면의 큰 제목
    titleLarge = style(19, 26, FontWeight.Bold), // Figma: 구역 제목
    titleMedium = style(17, 24, FontWeight.Bold), // Figma: 화면 제목, 입력한 값
    titleSmall = style(15, 20, FontWeight.Bold), // Figma: 목록 줄의 제목, 글자만 있는 버튼
    bodyLarge = style(15, 24, FontWeight.Normal), // Figma: 본문
    bodyMedium = style(14, 22, FontWeight.Normal), // Figma: 목록의 본문
    bodySmall = style(13, 18, FontWeight.Normal), // Figma: 목록 줄의 설명
    labelLarge = style(16, 22, FontWeight.Bold), // Figma: 버튼, 목록 줄의 이름과 금액
    labelMedium = style(13, 18, FontWeight.Bold), // Figma: 입력란 이름표
    labelSmall = style(12, 16, FontWeight.Normal), // Figma: 버튼 아래 안내
)
