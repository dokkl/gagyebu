package com.dokkl.gagyebu

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.capture.NotificationAccess
import com.dokkl.gagyebu.capture.SharedTextHolder
import com.dokkl.gagyebu.domain.ThemeMode
import com.dokkl.gagyebu.ui.navigation.AppNavHost
import com.dokkl.gagyebu.ui.theme.GagyebuTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sharedTextHolder: SharedTextHolder
    @Inject lateinit var appSettings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 회전 등으로 다시 만들어질 때 같은 공유를 두 번 처리하지 않는다
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            val themeMode by appSettings.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // 상태바·내비게이션바 아이콘 색을 기기 설정이 아니라 앱 테마에 맞춘다
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose { }
            }
            GagyebuTheme(darkTheme = darkTheme) {
                AppNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 결제 알림 리스너가 끊긴 채 멈춰 있으면 앱을 열 때 다시 연결한다
        NotificationAccess.ensureListenerConnected(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** 문자 앱 등에서 "공유 → 저금이 가계부"로 보낸 텍스트 */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let(sharedTextHolder::offer)
    }

    private companion object {
        // enableEdgeToEdge 기본값과 같은 내비게이션바 스크림
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
