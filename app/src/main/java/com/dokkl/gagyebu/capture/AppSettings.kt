package com.dokkl.gagyebu.capture

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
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
        const val KEY_DISMISSED_DUPLICATES = "dismissed_duplicates"
    }
}

object NotificationAccess {
    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
