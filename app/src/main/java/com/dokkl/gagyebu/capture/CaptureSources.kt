package com.dokkl.gagyebu.capture

enum class SourceKind {
    /** 카드사·은행·페이 앱. 앱 자체가 금융기관이므로 기관명은 패키지로 알 수 있다. */
    FINANCIAL_APP,

    /** 문자 앱. 본문에 [신한카드] 같은 기관명이 있어야 처리한다. */
    SMS,

    /** 카카오톡. 일반 대화가 섞여 있으므로 발신자(제목)가 금융기관 채널일 때만 처리한다. */
    MESSENGER,
}

data class CaptureSource(val packageName: String, val label: String, val kind: SourceKind)

/**
 * 알림을 읽을 앱의 허용 목록. 여기에 없는 앱의 알림은 내용을 보지 않고 즉시 버린다.
 *
 * TODO: 패키지명은 공개된 스토어 정보 기준이다. 실제 기기에서
 *   `adb shell pm list packages | grep -iE 'card|bank|pay'` 로 확인할 것.
 */
object CaptureSources {
    val all: List<CaptureSource> = listOf(
        // 문자
        CaptureSource("com.samsung.android.messaging", "삼성 메시지", SourceKind.SMS),
        CaptureSource("com.google.android.apps.messaging", "Google 메시지", SourceKind.SMS),
        // 메신저 (알림톡)
        CaptureSource("com.kakao.talk", "카카오톡", SourceKind.MESSENGER),
        // 카드
        CaptureSource("com.shcard.smartpay", "신한카드", SourceKind.FINANCIAL_APP),
        CaptureSource("com.kbcard.cxh.appcard", "KB국민카드", SourceKind.FINANCIAL_APP),
        CaptureSource("kr.co.samsungcard.mpocket", "삼성카드", SourceKind.FINANCIAL_APP),
        CaptureSource("com.hyundaicard.appcard", "현대카드", SourceKind.FINANCIAL_APP),
        CaptureSource("com.lcacApp", "롯데카드", SourceKind.FINANCIAL_APP), // 디지로카
        CaptureSource("com.wooricard.smartapp", "우리카드", SourceKind.FINANCIAL_APP), // 우리WON카드
        CaptureSource("com.hanaskcard.paycla", "하나카드", SourceKind.FINANCIAL_APP), // 하나Pay (출처 1곳, 기기 확인 필요)
        // 은행·페이
        CaptureSource("com.kakaobank.channel", "카카오뱅크", SourceKind.FINANCIAL_APP),
        CaptureSource("viva.republica.toss", "토스", SourceKind.FINANCIAL_APP),
        CaptureSource("com.kbstar.kbbank", "KB국민은행", SourceKind.FINANCIAL_APP),
        CaptureSource("com.shinhan.sbanking", "신한은행", SourceKind.FINANCIAL_APP),
    )

    private val byPackage = all.associateBy { it.packageName }

    fun find(packageName: String): CaptureSource? = byPackage[packageName]

    fun isAllowed(packageName: String): Boolean = packageName in byPackage
}

/**
 * 알림 문구에서 금융기관을 찾는다. 긴 이름을 먼저 검사한다 (토스뱅크 → 토스).
 * 체크카드 문자는 "[KB국민체크]"처럼 "카드" 대신 "체크"로 적는 경우가 있어 별칭에 넣는다.
 */
object Institutions {
    private val entries: List<Pair<String, List<String>>> = listOf(
        "신한카드" to listOf("신한카드", "신한체크"),
        "KB국민카드" to listOf("KB국민카드", "국민카드", "KB카드", "KB국민체크", "국민체크"),
        "삼성카드" to listOf("삼성카드", "삼성체크"),
        "현대카드" to listOf("현대카드", "현대체크"),
        "롯데카드" to listOf("롯데카드", "롯데체크"),
        "하나카드" to listOf("하나카드", "하나체크"),
        "우리카드" to listOf("우리카드", "우리체크"),
        "NH농협카드" to listOf("NH농협카드", "농협카드", "NH카드", "NH농협체크", "농협체크", "NH체크"),
        "BC카드" to listOf("BC카드", "비씨카드", "BC체크"),
        "씨티카드" to listOf("씨티카드"),
        "카카오뱅크" to listOf("카카오뱅크"),
        "토스뱅크" to listOf("토스뱅크"),
        "케이뱅크" to listOf("케이뱅크"),
        "KB국민은행" to listOf("KB국민은행", "국민은행", "KB스타"),
        "신한은행" to listOf("신한은행"),
        "우리은행" to listOf("우리은행"),
        "하나은행" to listOf("하나은행"),
        "NH농협은행" to listOf("NH농협은행", "농협은행", "NH농협"),
        "IBK기업은행" to listOf("IBK기업은행", "기업은행", "IBK"),
        "카카오페이" to listOf("카카오페이"),
        "네이버페이" to listOf("네이버페이"),
        "토스" to listOf("토스"),
    )

    val names: List<String> = entries.map { it.first }

    fun find(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return entries.firstOrNull { (_, aliases) -> aliases.any { text.contains(it, ignoreCase = true) } }?.first
    }
}
