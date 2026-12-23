package app.salaryledger.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException

enum class EmailField { EMAIL, PASSWORD, CONFIRM }

private val EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
private const val MIN_PASSWORD = 8

/**
 * 고쳐야 할 첫 번째 칸과 그 이유. 문제가 없으면 null이다.
 * [confirm]이 null이면 로그인, 아니면 회원가입이다. 비밀번호 길이는 회원가입할 때만 따진다.
 */
fun emailFormError(email: String, password: String, confirm: String?): Pair<EmailField, String>? = when {
    !EMAIL.matches(email.trim()) -> EmailField.EMAIL to "이메일 주소를 확인해 주세요"
    password.isEmpty() -> EmailField.PASSWORD to "비밀번호를 입력해 주세요"
    confirm != null && password.length < MIN_PASSWORD -> EmailField.PASSWORD to "비밀번호는 ${MIN_PASSWORD}자 이상으로 입력해 주세요"
    confirm != null && confirm != password -> EmailField.CONFIRM to "비밀번호가 서로 달라요"
    else -> null
}

const val TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS"
const val NETWORK_ERROR = "NETWORK_ERROR"
const val RESET_SENT = "비밀번호를 바꿀 수 있는 메일을 보냈어요. 메일함을 확인해 주세요"

/** 오류 내용에는 계정 정보가 들어 있을 수 있어 종류만 꺼낸다. */
fun emailAuthCode(error: Throwable): String? = when (error) {
    is FirebaseNetworkException -> NETWORK_ERROR
    is FirebaseTooManyRequestsException -> TOO_MANY_REQUESTS
    is FirebaseAuthException -> error.errorCode
    else -> null
}

fun emailAuthMessage(code: String?): String = when (code) {
    // 어느 쪽이 틀렸는지는 알려 주지 않는다. 가입된 이메일인지 알아낼 수 있기 때문이다.
    "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_EMAIL" -> "이메일 또는 비밀번호가 맞지 않아요"
    "ERROR_EMAIL_ALREADY_IN_USE" -> "이미 가입된 이메일이에요. 로그인해 주세요"
    "ERROR_WEAK_PASSWORD" -> "비밀번호는 ${MIN_PASSWORD}자 이상으로 입력해 주세요"
    TOO_MANY_REQUESTS -> "여러 번 실패했어요. 잠시 뒤에 다시 시도해 주세요"
    NETWORK_ERROR -> "인터넷 연결을 확인하고 다시 시도해 주세요"
    else -> "처리하지 못했어요. 잠시 뒤에 다시 시도해 주세요"
}

/** 비밀번호 재설정 메일을 보내지 못했을 때의 문구. 가입하지 않은 이메일이어도 보냈다고 답해 가입 여부를 알려 주지 않는다. */
fun resetFailureMessage(code: String?): String = if (code == "ERROR_USER_NOT_FOUND") RESET_SENT else emailAuthMessage(code)
