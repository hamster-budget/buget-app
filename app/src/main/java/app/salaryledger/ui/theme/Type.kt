package app.salaryledger.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak

private val Default = Typography()

/** 한글 낱말 중간에서 줄을 바꾸지 않는다. 지원하지 않는 기기에서는 기본 방식대로 바꾼다. */
val Typography = Typography(
    bodyMedium = Default.bodyMedium.copy(
        lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase),
        localeList = LocaleList("ko"),
    ),
)
