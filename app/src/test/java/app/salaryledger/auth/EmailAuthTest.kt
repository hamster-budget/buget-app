package app.salaryledger.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmailAuthTest {
    @Test
    fun validLoginFormHasNoError() {
        assertNull(emailFormError("me@example.com", "password1", confirm = null))
    }

    @Test
    fun emailMustLookLikeAnEmail() {
        for (email in listOf("", "me", "me@", "me@example", "me @example.com", "@example.com")) {
            assertEquals(email, EmailField.EMAIL, emailFormError(email, "password1", confirm = null)?.first)
        }
    }

    @Test
    fun emailIsTrimmedBeforeChecking() {
        assertNull(emailFormError("  me@example.com ", "password1", confirm = null))
    }

    @Test
    fun passwordNeedsEightCharacters() {
        assertEquals(EmailField.PASSWORD to "비밀번호는 8자 이상으로 입력해 주세요", emailFormError("me@example.com", "1234567", confirm = "1234567"))
        assertNull(emailFormError("me@example.com", "12345678", confirm = "12345678"))
    }

    @Test
    fun loginOnlyAsksForAPassword() {
        // 로그인할 때는 길이를 따지지 않는다. 규칙이 바뀌기 전에 만든 비밀번호로도 로그인할 수 있어야 한다.
        assertNull(emailFormError("me@example.com", "123456", confirm = null))
        assertEquals(EmailField.PASSWORD, emailFormError("me@example.com", "", confirm = null)?.first)
    }

    @Test
    fun signUpPasswordsMustMatch() {
        assertEquals(EmailField.CONFIRM to "비밀번호가 서로 달라요", emailFormError("me@example.com", "password1", confirm = "password2"))
    }

    @Test
    fun firstProblemWins() {
        assertEquals(EmailField.EMAIL, emailFormError("nope", "", confirm = "x")?.first)
    }

    @Test
    fun wrongEmailOrPasswordGetTheSameMessage() {
        // 어느 쪽이 틀렸는지 알려 주면 가입된 이메일인지 알아낼 수 있다.
        val expected = "이메일 또는 비밀번호가 맞지 않아요"
        for (code in listOf("ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_EMAIL")) {
            assertEquals(code, expected, emailAuthMessage(code))
        }
    }

    @Test
    fun knownFailuresSayWhatToDo() {
        assertEquals("이미 가입된 이메일이에요. 로그인해 주세요", emailAuthMessage("ERROR_EMAIL_ALREADY_IN_USE"))
        assertEquals("비밀번호는 8자 이상으로 입력해 주세요", emailAuthMessage("ERROR_WEAK_PASSWORD"))
        assertEquals("여러 번 실패했어요. 잠시 뒤에 다시 시도해 주세요", emailAuthMessage(TOO_MANY_REQUESTS))
        assertEquals("인터넷 연결을 확인하고 다시 시도해 주세요", emailAuthMessage(NETWORK_ERROR))
    }

    @Test
    fun resetDoesNotRevealWhetherTheEmailIsRegistered() {
        assertEquals(RESET_SENT, resetFailureMessage("ERROR_USER_NOT_FOUND"))
        assertEquals("인터넷 연결을 확인하고 다시 시도해 주세요", resetFailureMessage(NETWORK_ERROR))
    }

    @Test
    fun unknownFailuresGetAGenericMessage() {
        assertEquals("처리하지 못했어요. 잠시 뒤에 다시 시도해 주세요", emailAuthMessage(null))
        assertEquals("처리하지 못했어요. 잠시 뒤에 다시 시도해 주세요", emailAuthMessage("ERROR_OPERATION_NOT_ALLOWED"))
    }
}
