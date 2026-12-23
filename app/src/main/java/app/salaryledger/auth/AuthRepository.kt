package app.salaryledger.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import app.salaryledger.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** [firebase]는 기기 테스트가 로컬 에뮬레이터를 넣을 때만 바꾼다. */
class AuthRepository(context: Context, private val firebase: FirebaseAuth = FirebaseAuth.getInstance()) {
    private val credentials = CredentialManager.create(context.applicationContext)

    private val _uid = MutableStateFlow(firebase.currentUser?.uid)

    /** 로그인한 사용자의 ID. 로그인하지 않았으면 null이다. */
    val uid: StateFlow<String?> = _uid.asStateFlow()

    init {
        firebase.addAuthStateListener { _uid.value = it.currentUser?.uid }
    }

    /** 실패한 이유는 [signInErrorMessage]로 문장으로 바꾼다. 오류 내용에는 계정 정보가 들어 있을 수 있어 로그로 남기지 않는다. */
    suspend fun signInWithGoogle(activity: Activity): Result<Unit> = try {
        // 버튼을 눌러 시작하는 로그인이라 계정 고르기 창을 띄운다. 기기에 계정이 없으면 계정 추가로 이어진다.
        val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val response = credentials.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val idToken = GoogleIdTokenCredential.createFrom(response.credential.data).idToken
        firebase.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** 실패한 이유는 [emailAuthCode]와 [emailAuthMessage]로 문장으로 바꾼다. */
    suspend fun signInWithEmail(email: String, password: String): Result<Unit> =
        attempt { firebase.signInWithEmailAndPassword(email.trim(), password).await() }

    suspend fun signUpWithEmail(email: String, password: String): Result<Unit> =
        attempt { firebase.createUserWithEmailAndPassword(email.trim(), password).await() }

    suspend fun sendPasswordReset(email: String): Result<Unit> =
        attempt { firebase.sendPasswordResetEmail(email.trim()).await() }

    private inline fun attempt(block: () -> Unit): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun signOut() {
        firebase.signOut()
        try {
            // 다음에 로그인할 때 계정을 다시 고르게 한다.
            credentials.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Firebase 로그아웃은 이미 끝났다. 계정 고르기 기억을 지우지 못해도 로그아웃은 된 것이다.
        }
    }
}

fun signInErrorMessage(error: Throwable): String = when (error) {
    is GetCredentialCancellationException -> "로그인을 취소했어요"
    is NoCredentialException -> "이 기기에 Google 계정이 없어요. 기기 설정에서 계정을 추가한 뒤 다시 시도해 주세요"
    else -> "로그인하지 못했어요. 인터넷 연결을 확인하고 다시 시도해 주세요"
}
