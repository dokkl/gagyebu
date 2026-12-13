package com.dokkl.gagyebu.capture

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 시스템이 알림이 올라올 때마다 호출한다.
 * 사용자가 설정 > 알림 접근에서 허용해야 동작한다.
 *
 * 개인정보 원칙: 허용 목록에 없는 앱의 알림은 내용을 읽지 않고 바로 반환한다.
 * 허용 목록 앱이라도 결제 알림이 아니면 저장하지 않는다. 로그에도 본문을 남기지 않는다.
 */
@AndroidEntryPoint
class PaymentNotificationListener : NotificationListenerService() {

    @Inject lateinit var processor: CaptureProcessor

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!CaptureSources.isAllowed(sbn.packageName)) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.isOngoing) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        // 긴 문자는 EXTRA_TEXT 가 잘려 있으므로 BIG_TEXT 를 먼저 본다
        // 여러 건이 묶인 알림(InboxStyle)은 EXTRA_TEXT 가 비고 줄 목록만 있을 수 있다
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull())
            ?.toString()?.takeIf { it.isNotBlank() } ?: return

        scope.launch {
            runCatching { processor.process(sbn.packageName, title, text, sbn.postTime) }
                .onSuccess { Log.d(TAG, "${sbn.packageName}: $it") }
                .onFailure { Log.w(TAG, "처리 실패: ${sbn.packageName}", it) }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    /** 제조사 배터리 최적화 등으로 연결이 끊기면 다시 연결을 요청한다. */
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected = false
        requestRebind(ComponentName(this, PaymentNotificationListener::class.java))
    }

    override fun onDestroy() {
        isConnected = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PaymentListener"

        /** 이 프로세스에서 시스템과 연결되어 알림을 받고 있는지. 앱이 열릴 때 끊긴 연결을 찾는 데 쓴다. */
        @Volatile
        var isConnected: Boolean = false
            private set
    }
}
