package com.dokkl.gagyebu.domain

/**
 * 카테고리 이모지.
 * minSdk 26(Android 8.0) 기기에서도 깨지지 않도록 Emoji 5.0 이전에 나온 이모지만 쓴다.
 */
object CategoryEmoji {
    const val DEFAULT = "🏷️"

    /** 편집 창에서 고를 수 있는 이모지 */
    val CHOICES: List<String> = listOf(
        "🍚", "🍜", "🍔", "🍕", "☕", "🍰", "🍺", "🍎",
        "🚌", "🚕", "🚗", "⛽", "✈️", "🏠", "💡", "📱",
        "🛒", "🛍️", "👕", "💄", "💊", "🏥", "💪", "🎬",
        "🎮", "🎵", "📚", "✏️", "👶", "🐶", "🎁", "💐",
        "💸", "💳", "💰", "💵", "🐷", "📈", "✨", "🏷️",
    )

    /** 이름에 들어간 낱말로 이모지를 추천한다. 앞에 있는 규칙이 먼저. */
    private val rules: List<Pair<List<String>, String>> = listOf(
        listOf("육아", "아이", "아기", "키즈", "유아") to "👶",
        listOf("카페", "커피", "간식", "디저트") to "☕",
        listOf("술", "회식") to "🍺",
        listOf("식비", "식사", "외식", "밥", "배달") to "🍚",
        listOf("주유", "자동차", "차량") to "⛽",
        listOf("택시") to "🚕",
        listOf("교통", "버스", "지하철") to "🚌",
        listOf("여행", "항공") to "✈️",
        listOf("통신", "휴대폰", "핸드폰") to "📱",
        listOf("주거", "월세", "관리비", "집") to "🏠",
        listOf("공과금", "전기", "가스", "수도") to "💡",
        listOf("마트", "생활", "장보기") to "🛒",
        listOf("쇼핑") to "🛍️",
        listOf("옷", "의류", "패션") to "👕",
        listOf("미용", "화장", "뷰티") to "💄",
        listOf("병원", "의료") to "🏥",
        listOf("약", "건강") to "💊",
        listOf("운동", "헬스", "필라테스") to "💪",
        listOf("게임") to "🎮",
        listOf("음악") to "🎵",
        listOf("문화", "여가", "영화", "취미") to "🎬",
        listOf("교육", "학원", "책", "도서") to "📚",
        listOf("반려", "강아지", "고양이", "펫") to "🐶",
        listOf("경조사", "선물", "축의", "조의") to "🎁",
        listOf("꽃") to "💐",
        listOf("카드") to "💳",
        listOf("급여", "월급", "보너스", "상여") to "💰",
        listOf("용돈") to "🐷",
        listOf("투자", "주식", "이자", "배당") to "📈",
        listOf("부수입", "부업", "알바") to "💵",
        listOf("지출") to "💸",
        listOf("수입") to "✨",
    )

    fun suggest(name: String): String {
        val n = name.trim()
        return rules.firstOrNull { (words, _) -> words.any { n.contains(it) } }?.second ?: DEFAULT
    }
}
