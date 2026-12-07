package com.dokkl.gagyebu.ai

/**
 * 가맹점 → 카테고리 추천. 모델에게는 "번호 매긴 목록에서 하나 고르기"만 시키고,
 * 답이 목록의 번호나 이름과 맞을 때만 받아들인다 (지어낸 카테고리는 버린다).
 *
 * 작은 모델(Gemma 3 1B 등)은 이름만 늘어놓으면 "모름"으로 빠지기 쉬워서,
 * 카테고리마다 어떤 가게가 들어가는지 힌트를 붙이고 번호로 답하게 한다.
 */
object AiCategoryPrompt {
    const val UNKNOWN = "모름"

    /** 기본 카테고리에 붙이는 설명. 사용자가 만든 카테고리는 이름만 보여 준다 */
    private val HINTS = mapOf(
        "식비" to "식당, 음식점, 배달 음식",
        "카페·간식" to "카페, 커피, 빵집, 디저트",
        "교통" to "버스, 지하철, 택시, 주유소, 주차, 기차",
        "주거·통신" to "월세, 관리비, 전기, 가스, 휴대폰 요금, 인터넷",
        "생활·마트" to "마트, 편의점, 생활용품",
        "쇼핑" to "온라인 쇼핑몰, 옷, 화장품, 전자제품",
        "의료·건강" to "병원, 약국, 치과, 헬스장",
        "문화·여가" to "영화, 게임, 여행, 숙박, 음악·영상 구독",
        "교육" to "학원, 책, 강의, 학교",
        "육아" to "어린이집, 장난감, 아기용품",
        "경조사·선물" to "축의금, 조의금, 선물, 꽃",
    )

    /** (가맹점, 카테고리) 예시. 목록에 그 카테고리가 있을 때만 넣는다 */
    private val EXAMPLES = listOf(
        "(주)우아한형제들" to "식비",
        "카카오T블루" to "교통",
        "이디야커피 강남점" to "카페·간식",
        "CU 서초점" to "생활·마트",
        "온누리약국" to "의료·건강",
        "11번가" to "쇼핑",
    )

    fun build(merchant: String, categories: List<String>): String {
        val list = categories.mapIndexed { i, name ->
            "${i + 1}. $name" + (HINTS[name]?.let { " ($it)" } ?: "")
        }.joinToString("\n")
        val examples = EXAMPLES.mapNotNull { (m, c) ->
            categories.indexOf(c).takeIf { it >= 0 }?.let { "가맹점: $m\n답: ${it + 1}" }
        }.joinToString("\n")
        return """
            |한국 카드 결제 내역의 가맹점 이름을 보고, 가장 알맞은 가계부 카테고리의 번호를 고르세요.
            |
            |$list
            |0. $UNKNOWN
            |
            |번호 하나만 답하세요. 설명은 쓰지 마세요. 짐작이 되면 고르고, 전혀 모를 때만 0 이라고 답하세요.
            |
            |$examples
            |가맹점: $merchant
            |답:
        """.trimMargin()
    }

    private val LEADING_NUMBER = Regex("""^\D{0,4}?(\d{1,2})(?!\d)""")

    /** 답에서 카테고리를 찾는다: 번호 → 정확한 이름 → 이름이 딱 하나만 들어 있는 경우 */
    fun parse(answer: String?, categories: List<String>): String? {
        val line = answer?.lineSequence()
            ?.map { it.trim().removePrefix("답:").trim().trim('"', '\'', '.', '`', '*', ' ') }
            ?.firstOrNull { it.isNotEmpty() }
            ?: return null
        if (line.contains(UNKNOWN)) return null
        categories.firstOrNull { it == line }?.let { return it }
        // "→ 식비" "3. 교통" 처럼 이름이 딱 하나만 들어 있으면 인정
        val named = categories.filter { line.contains(it) }
        if (named.size == 1) return named.single()
        if (named.size > 1) return null
        LEADING_NUMBER.find(line)?.let { m ->
            return categories.getOrNull(m.groupValues[1].toInt() - 1) // 0 은 모름
        }
        // "카페" 처럼 이름의 한 토막만 답한 경우
        return categories.filter { c -> c.split('·', ' ').any { it == line } }.singleOrNull()
    }
}
