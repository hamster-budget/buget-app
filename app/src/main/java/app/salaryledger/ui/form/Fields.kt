package app.salaryledger.ui.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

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

/**
 * 이름표가 위에 있는 입력란. 숫자는 오른쪽에 붙여 쓰고 [suffix](원, 일)를 뒤에 둔다.
 * [helper]는 입력란 아래의 설명이다. [isError]면 테두리와 설명이 빨갛게 바뀐다.
 */
@Composable
fun LedgerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    suffix: String? = null,
    helper: String? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Number,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val number = keyboardType == KeyboardType.Number
    val shape = RoundedCornerShape(16.dp)
    val textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.onSurface, textAlign = if (number) TextAlign.End else TextAlign.Start)
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            textStyle = textStyle,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.onSurface),
            decorationBox = { inner ->
                Row(
                    Modifier
                        .background(colors.surfaceContainer, shape)
                        .border(1.5.dp, if (isError) colors.error else if (focused) colors.onSurface else Color.Transparent, shape)
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = if (number) Alignment.CenterEnd else Alignment.CenterStart) {
                        // 예시 글자는 입력한 값으로 보이지 않게 가늘고 옅게 쓴다.
                        if (value.isEmpty()) Text(placeholder, style = textStyle.copy(fontWeight = FontWeight.Normal), color = colors.outline)
                        inner()
                    }
                    if (suffix != null) Text(suffix, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
            },
        )
        if (helper != null) {
            Text(helper, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = if (isError) colors.error else colors.onSurfaceVariant)
        }
    }
}

/** 화면에서 가장 중요한 버튼. 로그인 화면의 버튼과 같은 모양이다. [primary]가 false면 테두리만 있는 보조 버튼이다. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, primary: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (!primary) colors.background else if (enabled) colors.primary else colors.surfaceVariant,
        contentColor = if (!primary) colors.onSurface else if (enabled) colors.onPrimary else colors.outline,
        // 보조 버튼은 테두리만 둔다. 꺼진 주 버튼(회색 바탕)과 헷갈리지 않는다.
        border = if (primary) null else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}
