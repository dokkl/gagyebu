package com.dokkl.gagyebu.ai

/**
 * 가맹점 → 카테고리 추천.
 *
 * 작은 모델(Gemma 3 1B)에게 카테고리를 직접 고르게 하면 목록의 아무 항목이나 찍는다
 * (실기기에서 대부분 "의료·건강"으로 답했다). 그래서 모델에게는 잘하는 일만 시킨다:
 * "이 가게가 무엇을 하는 곳인지" 짧게 말하게 하고, 그 업종 낱말을 앱이 카테고리로 옮긴다.
 * 아는 업종 낱말이 없으면 추천하지 않는다 (틀린 추천보다 추천 없음이 낫다).
 */
object AiCategoryPrompt {
    const val UNKNOWN = "모름"

    fun build(merchant: String, categories: List<String> = emptyList()): String = """
        |한국의 가게나 서비스 이름을 보고, 무엇을 하는 곳인지 업종을 짧게 답하세요.
        |업종만 한 줄로 답하고 설명은 쓰지 마세요. 모르면 "$UNKNOWN"이라고 답하세요.
        |
        |가게: 이디야커피 강남점
        |업종: 카페
        |가게: (주)우아한형제들
        |업종: 음식 배달
        |가게: 온누리약국
        |업종: 약국
        |가게: 카카오T블루
        |업종: 택시
        |가게: 11번가
        |업종: 온라인 쇼핑몰
        |가게: CU 서초점
        |업종: 편의점
        |가게: 메가박스 코엑스
        |업종: 영화관
        |가게: $merchant
        |업종:
    """.trimMargin()

    /** 업종 낱말 → 기본 카테고리. 위에서부터 검사하므로 구체적인 것을 먼저 둔다 */
    private val TYPE_WORDS: List<Pair<String, List<String>>> = listOf(
        "육아" to listOf("어린이집", "유치원", "장난감", "유아", "아기", "키즈", "완구"),
        "카페·간식" to listOf("카페", "커피", "빵", "베이커리", "제과", "디저트", "아이스크림", "도넛", "음료"),
        "식비" to listOf(
            "음식", "식당", "배달", "레스토랑", "치킨", "피자", "햄버거", "패스트푸드", "분식",
            "한식", "중식", "일식", "양식", "고기", "요리", "술집", "주점", "외식",
        ),
        "교통" to listOf("택시", "버스", "지하철", "철도", "기차", "주유", "정유", "주차", "교통", "대리운전", "렌터카", "항공"),
        "의료·건강" to listOf("병원", "의원", "약국", "치과", "한의원", "의료", "안과", "피부과", "헬스", "피트니스"),
        "주거·통신" to listOf("통신", "인터넷", "전기", "가스", "수도", "관리비", "부동산", "월세"),
        "교육" to listOf("학원", "교육", "강의", "학교", "서점", "도서", "책"),
        "문화·여가" to listOf(
            "영화", "게임", "여행", "숙박", "호텔", "음악", "동영상", "스트리밍", "OTT", "공연", "노래방", "놀이공원", "스포츠", "레저",
        ),
        "경조사·선물" to listOf("꽃", "선물"),
        "생활·마트" to listOf("마트", "편의점", "슈퍼", "생활용품", "잡화", "세탁", "미용", "식료품"),
        "쇼핑" to listOf("쇼핑", "의류", "옷", "패션", "화장품", "전자", "가전", "백화점", "신발", "가구"),
    )

    /**
     * 모델이 말한 업종을 카테고리로 옮긴다. [categories] 에 있는 이름만 돌려준다.
     * 사용자가 만든 카테고리 이름이 답에 그대로 들어 있으면 그것을 먼저 쓴다.
     */
    fun parse(answer: String?, categories: List<String>): String? {
        val line = answer?.lineSequence()
            ?.map { it.trim().removePrefix("업종:").trim().trim('"', '\'', '.', '`', '*', ' ') }
            ?.firstOrNull { it.isNotEmpty() }
            ?: return null
        if (line.contains(UNKNOWN)) return null
        categories.firstOrNull { it == line }?.let { return it }
        // "스마트폰"의 "마트"처럼 다른 낱말 속에 든 것은 세지 않는다
        val text = line.replace("스마트", "")
        TYPE_WORDS.firstOrNull { (_, words) -> words.any { text.contains(it, ignoreCase = true) } }
            ?.first?.takeIf { it in categories }?.let { return it }
        return categories.filter { line.contains(it) }.singleOrNull()
    }
}
