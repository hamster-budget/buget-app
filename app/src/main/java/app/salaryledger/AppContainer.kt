package app.salaryledger

import android.app.Application
import app.salaryledger.auth.AuthRepository
import app.salaryledger.data.Repositories
import com.google.firebase.firestore.FirebaseFirestore

/** 앱 전체가 함께 쓰는 객체를 모아 둔다. */
class AppContainer(app: Application) {
    val auth = AuthRepository(app)

    private var current: Pair<String, Repositories>? = null

    /** 로그인한 사용자의 저장소. 사용자가 바뀌면 새로 만들어, 이전 계정의 저장소를 다시 쓰지 않는다. */
    @Synchronized
    fun repositories(uid: String): Repositories =
        current?.takeIf { it.first == uid }?.second ?: Repositories(FirebaseFirestore.getInstance(), uid).also { current = uid to it }
}
