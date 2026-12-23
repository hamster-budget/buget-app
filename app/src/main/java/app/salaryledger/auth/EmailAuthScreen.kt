package app.salaryledger.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.salaryledger.ui.components.LedgerField
import app.salaryledger.ui.components.PrimaryButton
import app.salaryledger.ui.components.TopBar
import app.salaryledger.ui.theme.SalaryLedgerTheme
import kotlinx.coroutines.launch

/**
 * 이메일 로그인과 회원가입. 아래의 글자를 눌러 둘 사이를 오간다. Figma에 없는 화면이라 버전 B의 입력 화면 모양을 따랐다.
 * 성공하면 로그인한 사용자가 바뀌어 다른 화면으로 넘어가므로 이 화면은 실패만 다룬다.
 */
@Composable
fun EmailAuthScreen(
    onBack: () -> Unit,
    onSignIn: suspend (email: String, password: String) -> Result<Unit>,
    onSignUp: suspend (email: String, password: String) -> Result<Unit>,
    onReset: suspend (email: String) -> Result<Unit>,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var signUp by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // 비밀번호는 화면을 돌리면 지워진다. 기기에 저장되는 화면 상태에 넣지 않기 위해서다.
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var fieldError by remember { mutableStateOf<Pair<EmailField, String>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) } // 로그인하거나 가입하는 중
    var sending by remember { mutableStateOf(false) } // 재설정 메일을 보내는 중

    fun submit() {
        if (busy || sending) return
        message = null
        fieldError = emailFormError(email, password, confirm.takeIf { signUp })
        if (fieldError != null) return
        scope.launch {
            busy = true
            (if (signUp) onSignUp(email, password) else onSignIn(email, password)).onFailure {
                message = emailAuthMessage(emailAuthCode(it))
                messageIsError = true
                busy = false
            }
        }
    }

    fun reset() {
        if (busy || sending) return
        message = null
        fieldError = emailFormError(email, "-", confirm = null) // 이메일만 본다.
        if (fieldError != null) return
        scope.launch {
            sending = true
            val result = onReset(email)
            message = result.fold({ RESET_SENT }, { resetFailureMessage(emailAuthCode(it)) })
            messageIsError = message != RESET_SENT
            sending = false
        }
    }

    fun errorFor(field: EmailField) = fieldError?.takeIf { it.first == field }?.second

    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).wrapContentWidth().widthIn(max = 600.dp)) {
            TopBar(if (signUp) "회원가입" else "로그인", onBack)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                LedgerField(
                    "이메일", email, { email = it; fieldError = null },
                    placeholder = "name@example.com",
                    helper = errorFor(EmailField.EMAIL),
                    isError = errorFor(EmailField.EMAIL) != null,
                    keyboardType = KeyboardType.Email,
                    contentType = if (signUp) ContentType.NewUsername else ContentType.EmailAddress,
                )
                LedgerField(
                    "비밀번호", password, { password = it; fieldError = null },
                    helper = errorFor(EmailField.PASSWORD) ?: "8자 이상으로 정해 주세요".takeIf { signUp },
                    isError = errorFor(EmailField.PASSWORD) != null,
                    keyboardType = KeyboardType.Password,
                    imeAction = if (signUp) ImeAction.Next else ImeAction.Done,
                    visualTransformation = PasswordVisualTransformation(),
                    contentType = if (signUp) ContentType.NewPassword else ContentType.Password,
                    onDone = ::submit,
                )
                if (signUp) {
                    LedgerField(
                        "비밀번호 확인", confirm, { confirm = it; fieldError = null },
                        helper = errorFor(EmailField.CONFIRM),
                        isError = errorFor(EmailField.CONFIRM) != null,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        visualTransformation = PasswordVisualTransformation(),
                        contentType = ContentType.NewPassword,
                        onDone = ::submit,
                    )
                } else {
                    TextLink(if (sending) "메일을 보내는 중이에요" else "비밀번호를 잊으셨나요?", ::reset, Modifier.align(Alignment.End))
                }
            }
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (message != null) {
                    Text(
                        message.orEmpty(),
                        Modifier.fillMaxWidth().padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (messageIsError) colors.error else colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
                PrimaryButton(
                    when {
                        !busy -> if (signUp) "가입하기" else "로그인"
                        signUp -> "가입하는 중이에요"
                        else -> "로그인하는 중이에요"
                    },
                    ::submit,
                    busy = busy,
                )
                TextLink(
                    buildAnnotatedString {
                        append(if (signUp) "이미 계정이 있으신가요? " else "계정이 없으신가요? ")
                        withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) { append(if (signUp) "로그인" else "회원가입") }
                    },
                    onClick = {
                        if (!busy && !sending) {
                            signUp = !signUp
                            confirm = ""
                            fieldError = null
                            message = null
                        }
                    },
                )
            }
        }
    }
}

/** 글자만 있는 버튼. 누르는 영역의 높이는 48dp다. */
@Composable
private fun TextLink(text: CharSequence, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val style = MaterialTheme.typography.bodySmall
        if (text is androidx.compose.ui.text.AnnotatedString) Text(text, style = style, color = colors.onSurfaceVariant)
        else Text(text.toString(), style = style, color = colors.onSurfaceVariant)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EmailAuthScreenPreview() {
    SalaryLedgerTheme { EmailAuthScreen({}, { _, _ -> Result.success(Unit) }, { _, _ -> Result.success(Unit) }, { Result.success(Unit) }) }
}
