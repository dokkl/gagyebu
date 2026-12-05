package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.TransactionType

/**
 * 가맹점명 키워드로 기본 카테고리를 추측한다.
 * 사용자가 한 번 확정·수정한 가맹점은 MerchantCategoryRule 이 우선하므로 여기는 첫 추측용이다.
 * 위에서부터 검사하므로 구체적인 규칙을 먼저 둔다
 * (키즈카페 → 육아가 카페 → 카페·간식보다, 쿠팡이츠 → 식비가 쿠팡 → 쇼핑보다 먼저).
 */
object CategoryGuesser {
    private val expenseRules: List<Pair<String, List<String>>> = listOf(
        "육아" to listOf(
            "키즈카페", "키즈", "실내놀이터", "어린이집", "유치원", "토이저러스", "장난감", "베이비",
            "기저귀", "분유", "놀이방",
        ),
        "카페·간식" to listOf(
            "스타벅스", "커피", "카페", "투썸", "이디야", "메가MGC", "빽다방", "컴포즈", "할리스",
            "파리바게뜨", "뚜레쥬르", "베이커리", "배스킨", "던킨",
        ),
        "식비" to listOf(
            "배달의민족", "배민", "요기요", "쿠팡이츠", "맥도날드", "버거킹", "롯데리아", "맘스터치",
            "식당", "김밥", "치킨", "피자", "국밥", "분식",
        ),
        "교통" to listOf(
            "택시", "카카오T", "버스", "지하철", "코레일", "KTX", "SRT", "티머니", "하이패스",
            "주유", "GS칼텍스", "SK에너지", "S-OIL", "현대오일", "주차",
        ),
        "생활·마트" to listOf(
            "이마트", "홈플러스", "롯데마트", "코스트코", "GS25", "CU", "세븐일레븐", "다이소", "노브랜드", "편의점",
        ),
        "쇼핑" to listOf("쿠팡", "11번가", "G마켓", "옥션", "무신사", "올리브영", "SSG", "백화점"),
        "의료·건강" to listOf("병원", "의원", "약국", "치과", "한의원"),
        "문화·여가" to listOf("CGV", "메가박스", "롯데시네마", "넷플릭스", "유튜브", "멜론", "티빙", "웨이브"),
        "주거·통신" to listOf("관리비", "도시가스", "한국전력", "SKT", "LGU+", "KT"),
    )

    private val incomeRules: List<Pair<String, List<String>>> = listOf(
        "급여" to listOf("급여", "월급", "상여"),
    )

    fun guess(merchant: String?, type: TransactionType): String? {
        if (merchant.isNullOrBlank()) return null
        val rules = if (type == TransactionType.EXPENSE) expenseRules else incomeRules
        return rules.firstOrNull { (_, keywords) ->
            keywords.any { merchant.contains(it, ignoreCase = true) }
        }?.first
    }

    fun fallback(type: TransactionType): String =
        if (type == TransactionType.EXPENSE) "기타 지출" else "기타 수입"
}
