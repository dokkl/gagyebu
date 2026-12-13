package com.dokkl.gagyebu.capture

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 앱 설정 (SharedPreferences). 리스너 서비스와 화면이 같은 프로세스의 싱글턴을 공유한다. */
@Singleton
class AppSettings @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("capture", Context.MODE_PRIVATE)

    private val _captureEnabled = MutableStateFlow(prefs.getBoolean(KEY_CAPTURE_ENABLED, true))

    /** 자동 인식 on/off. 알림 접근 권한은 시스템 설정에 있고, 이건 앱 안의 스위치다. */
    val captureEnabled: StateFlow<Boolean> = _captureEnabled.asStateFlow()

    private val _splitInstallments = MutableStateFlow(prefs.getBoolean(KEY_SPLIT_INSTALLMENTS, false))

    /** true: 할부를 매월 나눠 기록 / false: 결제한 달에 전액 기록 */
    val splitInstallments: StateFlow<Boolean> = _splitInstallments.asStateFlow()

    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME_MODE, null) } ?: ThemeMode.SYSTEM,
    )

    /** 화면 테마. 기본은 기기 설정을 따른다. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dismissedDuplicates = MutableStateFlow(prefs.getStringSet(KEY_DISMISSED_DUPLICATES, emptySet())!!.toSet())

    /** "두 번 결제됐나요?"에서 "괜찮아요"를 누른 내역 쌍 (DuplicateSuspect.key) */
    val dismissedDuplicates: StateFlow<Set<String>> = _dismissedDuplicates.asStateFlow()

    fun dismissDuplicate(key: String) {
        val next = _dismissedDuplicates.value + key
        prefs.edit().putStringSet(KEY_DISMISSED_DUPLICATES, next).apply()
        _dismissedDuplicates.value = next
    }

    private val _aiEnabled = MutableStateFlow(prefs.getBoolean(KEY_AI_ENABLED, false))

    /** 기기 안 AI 도움 (실험 기능, 기본 꺼짐) */
    val aiEnabled: StateFlow<Boolean> = _aiEnabled.asStateFlow()

    fun setAiEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_AI_ENABLED, value).apply()
        _aiEnabled.value = value
    }

    private val _cardMethods = MutableStateFlow(
        prefs.getStringSet(KEY_CARD_METHODS, emptySet())!!.mapNotNull { entry ->
            val key = entry.substringBeforeLast('=')
            PaymentMethod.entries.firstOrNull { it.name == entry.substringAfterLast('=') }?.let { key to it }
        }.toMap(),
    )

    /** 내 카드: "신한카드 0123" → 결제수단. 문구에 신용·체크 표시가 없는 카드를 사용자가 직접 정한다 */
    val cardMethods: StateFlow<Map<String, PaymentMethod>> = _cardMethods.asStateFlow()

    /** [method] 가 null 이면 등록을 지운다 (다시 자동 추정) */
    fun setCardMethod(cardKey: String, method: PaymentMethod?) {
        val next = if (method == null) _cardMethods.value - cardKey else _cardMethods.value + (cardKey to method)
        prefs.edit().putStringSet(KEY_CARD_METHODS, next.map { (k, v) -> "$k=${v.name}" }.toSet()).apply()
        _cardMethods.value = next
    }

    fun setCaptureEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_CAPTURE_ENABLED, value).apply()
        _captureEnabled.value = value
    }

    fun setSplitInstallments(value: Boolean) {
        prefs.edit().putBoolean(KEY_SPLIT_INSTALLMENTS, value).apply()
        _splitInstallments.value = value
    }

    fun setThemeMode(value: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        _themeMode.value = value
    }

    private companion object {
        const val KEY_CAPTURE_ENABLED = "enabled"
        const val KEY_SPLIT_INSTALLMENTS = "split_installments"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AI_ENABLED = "ai_enabled"
        const val KEY_CARD_METHODS = "card_methods"
        const val KEY_DISMISSED_DUPLICATES = "dismissed_duplicates"
    }
}

object NotificationAccess {
    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * 알림 접근은 허용되어 있는데 리스너가 연결되어 있지 않으면 다시 연결한다. 앱이 화면에 있을 때 부른다.
     *
     * 삼성 등에서 앱이 동결·종료되는 사이 시스템이 리스너 연결을 기다리는 상태로 멈추고 서비스를 다시 띄우지 않는 일이 있다.
     * 이때는 알림 접근을 껐다 켜거나 requestRebind 를 불러도 "already binding" 으로 건너뛴다.
     * 서비스를 직접 시작하면 시스템이 기다리던 연결이 그 서비스로 이어진다.
     */
    fun ensureListenerConnected(context: Context) {
        if (!isGranted(context) || PaymentNotificationListener.isConnected) return
        Log.i(TAG, "알림 접근은 허용됐지만 리스너가 연결되어 있지 않아 다시 연결한다")
        val component = ComponentName(context, PaymentNotificationListener::class.java)
        // 시스템이 연결을 풀어 둔 경우
        NotificationListenerService.requestRebind(component)
        // 시스템이 연결을 기다리는 채 서비스가 떠 있지 않은 경우. 시작 상태는 바로 풀고 연결만 남긴다.
        val intent = Intent().setComponent(component)
        runCatching {
            context.startService(intent)
            context.stopService(intent)
        }.onFailure { Log.w(TAG, "리스너 서비스를 시작하지 못했다", it) }
    }

    private const val TAG = "NotificationAccess"
}
