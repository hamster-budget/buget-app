package app.salaryledger

import android.app.Application
import app.salaryledger.auth.AuthRepository

/** 앱 전체가 함께 쓰는 객체를 모아 둔다. */
class AppContainer(app: Application) {
    val auth = AuthRepository(app)
}
