package app.salaryledger.ui.form

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * 숫자(0~9)만 남기고 앞의 0을 뗀 뒤 [max]자리에서 자른다.
 * 숫자 입력란은 이 값을 그대로 들고 있고, 콤마는 보여 줄 때만 넣는다.
 */
fun digitsOnly(text: String, max: Int): String = text.filter { it in '0'..'9' }.trimStart('0').take(max)

/** 금액은 9자리(999,999,999원)까지다. */
const val AMOUNT_DIGITS = 9

/** 숫자를 세 자리마다 콤마로 끊어 보여 준다. 입력란이 들고 있는 값은 숫자뿐이다. */
object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val n = digits.length
        val shown = buildString {
            digits.forEachIndexed { i, c ->
                if (i > 0 && (n - i) % 3 == 0) append(',')
                append(c)
            }
        }
        // 커서 앞에 있는 콤마 수만큼 밀고 당긴다.
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + (1 until offset).count { (n - it) % 3 == 0 }
            override fun transformedToOriginal(offset: Int) = offset - shown.take(offset).count { it == ',' }
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}

/** 값 바로 뒤에 [suffix](원, 일)를 붙여 보여 준다. 값이 비어 있으면 붙이지 않는다. 커서는 붙인 글자 뒤로 가지 않는다. */
fun VisualTransformation.withSuffix(suffix: String) = VisualTransformation { text ->
    val inner = filter(text)
    if (text.isEmpty()) {
        inner
    } else {
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = inner.offsetMapping.originalToTransformed(offset)
            override fun transformedToOriginal(offset: Int) = inner.offsetMapping.transformedToOriginal(offset.coerceAtMost(inner.text.length))
        }
        TransformedText(inner.text + AnnotatedString(suffix), mapping)
    }
}
