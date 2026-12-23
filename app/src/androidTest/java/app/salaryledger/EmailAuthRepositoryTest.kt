package app.salaryledger

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.salaryledger.auth.AuthRepository
import app.salaryledger.auth.emailAuthCode
import app.salaryledger.auth.emailAuthMessage
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

/**
 * 이메일 가입과 로그인이 실제로 되는지, 실패했을 때 Firebase가 주는 오류 종류가 우리 문구와 맞는지 본다.
 * 개발 컴퓨터에서 Firebase 에뮬레이터를 켜야 돈다. `cd firebase && firebase emulators:start --only auth --project demo-salary-ledger`
 * 꺼져 있으면 건너뛴다. 앱의 실제 로그인은 건드리지 않는다(따로 만든 FirebaseApp을 쓴다).
 */
@RunWith(AndroidJUnit4::class)
class EmailAuthRepositoryTest {
    companion object {
        private const val HOST = "10.0.2.2" // 안드로이드 에뮬레이터에서 본 개발 컴퓨터
        private lateinit var auth: FirebaseAuth
        private lateinit var repo: AuthRepository

        @BeforeClass
        @JvmStatic
        fun connect() {
            val listening = try {
                Socket().use { it.connect(InetSocketAddress(HOST, 9099), 1500) }
                true
            } catch (_: Exception) {
                false
            }
            assumeTrue("Firebase 에뮬레이터가 꺼져 있어 건너뛴다", listening)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val options = FirebaseOptions.Builder()
                .setProjectId("demo-salary-ledger").setApplicationId("1:1:android:1").setApiKey("emulator").build()
            val app = FirebaseApp.initializeApp(context, options, "email-auth")
            auth = FirebaseAuth.getInstance(app).apply { useEmulator(HOST, 9099) }
            repo = AuthRepository(context, auth)
        }
    }

    private fun message(result: Result<Unit>) = emailAuthMessage(emailAuthCode(result.exceptionOrNull()!!))

    @Test
    fun signUpThenSignInWithTheSameAccount() = runBlocking {
        val email = "${UUID.randomUUID()}@example.com"
        auth.signOut()

        assertTrue(repo.signUpWithEmail(" $email ", "password1").isSuccess)
        val uid = auth.currentUser?.uid
        assertNotNull(uid)

        auth.signOut()
        assertNull(auth.currentUser)
        assertTrue(repo.signInWithEmail(email, "password1").isSuccess)
        assertEquals(uid, auth.currentUser?.uid)

        assertTrue(repo.sendPasswordReset(email).isSuccess)
    }

    @Test
    fun failuresMapToOurMessages() = runBlocking {
        val email = "${UUID.randomUUID()}@example.com"
        auth.signOut()
        assertTrue(repo.signUpWithEmail(email, "password1").isSuccess)
        auth.signOut()

        assertEquals("이미 가입된 이메일이에요. 로그인해 주세요", message(repo.signUpWithEmail(email, "password2")))
        assertEquals("이메일 또는 비밀번호가 맞지 않아요", message(repo.signInWithEmail(email, "wrong-password")))
        assertEquals("이메일 또는 비밀번호가 맞지 않아요", message(repo.signInWithEmail("${UUID.randomUUID()}@example.com", "password1")))
        assertNull(auth.currentUser)
    }
}
