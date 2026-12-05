package com.dokkl.gagyebu

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dokkl.gagyebu.capture.SharedTextHolder
import com.dokkl.gagyebu.ui.navigation.AppNavHost
import com.dokkl.gagyebu.ui.theme.GagyebuTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sharedTextHolder: SharedTextHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 화면 회전 등으로 다시 만들어질 때 같은 공유를 두 번 처리하지 않는다
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            GagyebuTheme {
                AppNavHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** 문자 앱 등에서 "공유 → 가계부"로 보낸 텍스트 */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let(sharedTextHolder::offer)
    }
}
