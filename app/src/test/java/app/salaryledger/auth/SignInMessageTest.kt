package app.salaryledger.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Test

class SignInMessageTest {
    @Test
    fun cancellingSaysCancelled() {
        assertEquals("로그인을 취소했어요", signInErrorMessage(GetCredentialCancellationException("user cancelled")))
    }

    @Test
    fun deviceWithoutGoogleAccountSaysHowToFix() {
        assertEquals(
            "이 기기에 Google 계정이 없어요. 기기 설정에서 계정을 추가한 뒤 다시 시도해 주세요",
            signInErrorMessage(NoCredentialException("no credentials")),
        )
    }

    @Test
    fun otherFailuresDoNotLeakTheErrorText() {
        val message = signInErrorMessage(IllegalStateException("token=abc123 for someone@example.com"))
        assertEquals("로그인하지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요", message)
    }
}
