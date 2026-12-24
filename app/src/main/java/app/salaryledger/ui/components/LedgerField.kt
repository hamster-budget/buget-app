package app.salaryledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import app.salaryledger.R
import app.salaryledger.ui.form.withSuffix
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 이름표가 위에 있는 입력란(Figma 버전 B의 Field). [suffix](원, 일)는 입력한 값 바로 뒤에 붙는다.
 * [helper]는 입력란 아래의 설명이다. [isError]면 테두리와 설명이 빨갛게 바뀐다.
 * [contentType]을 주면 비밀번호 관리 앱이 채워 넣을 수 있다. [onDone]은 키보드의 완료 버튼이다.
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
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    contentType: ContentType? = null,
    onDone: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.onSurface)
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (contentType != null) this.contentType = contentType
                if (isError && helper != null) error(helper)
            },
            textStyle = textStyle,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
            visualTransformation = if (suffix == null) visualTransformation else visualTransformation.withSuffix(suffix),
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceContainer, shape)
                        // 고르거나 틀린 칸의 테두리 색은 Figma에 없어 정한 값이다. 주황은 오류의 빨강과 비슷해 고른 칸에는 쓰지 않는다.
                        .border(1.dp, if (isError) colors.error else if (focused) colors.onSurface else colors.outlineVariant, shape)
                        .padding(16.dp),
                ) {
                    // 예시 글자는 입력한 값으로 보이지 않게 가늘고 옅게 쓴다.
                    if (value.isEmpty()) Text(placeholder + suffix.orEmpty(), style = textStyle.copy(fontWeight = FontWeight.Normal), color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                    inner()
                }
            },
        )
        if (helper != null) {
            Text(helper, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = if (isError) colors.error else colors.onSurfaceVariant)
        }
    }
}

/**
 * 눌러서 고르는 칸(Figma 버전 B의 Field에 화살표가 붙은 것). 모양은 [LedgerField]와 같다.
 * [value]가 비어 있으면 [placeholder]를 옅게 보여 준다.
 */
@Composable
fun LedgerSelect(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, placeholder: String = "") {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val textStyle = MaterialTheme.typography.titleMedium
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, shape)
                .clickable(onClickLabel = "고르기", role = Role.DropdownList, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = "$label, ${value.ifEmpty { placeholder }}" }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (value.isEmpty()) {
                Text(placeholder, Modifier.weight(1f), style = textStyle.copy(fontWeight = FontWeight.Normal), color = colors.onSurfaceVariant.copy(alpha = 0.6f), maxLines = 1)
            } else {
                Text(value, Modifier.weight(1f), style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        }
    }
}
