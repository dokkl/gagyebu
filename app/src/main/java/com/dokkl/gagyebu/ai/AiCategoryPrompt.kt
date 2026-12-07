package com.dokkl.gagyebu.ai

/**
 * 가맹점 → 카테고리 추천. 모델에게는 "목록에서 하나 고르기"만 시키고,
 * 답이 목록에 있는 이름과 정확히 맞을 때만 받아들인다 (지어낸 카테고리는 버린다).
 */
object AiCategoryPrompt {
    const val UNKNOWN = "모름"

    fun build(merchant: String, categories: List<String>): String = """
        |한국 카드 결제 내역의 가맹점 이름을 보고 가계부 카테고리를 고르세요.
        |- 아래 목록에 있는 이름 하나만, 글자 그대로 한 줄로 답하세요.
        |- 설명을 붙이지 마세요. 확실하지 않으면 "$UNKNOWN"이라고 답하세요.
        |
        |카테고리 목록: ${categories.joinToString(", ")}
        |
        |예시
        |가맹점: (주)우아한형제들 → 식비
        |가맹점: 카카오T블루 → 교통
        |
        |가맹점: $merchant →
    """.trimMargin()

    /** 답에서 카테고리 이름을 찾는다. 목록의 이름이 정확히 하나만 들어 있어야 한다 */
    fun parse(answer: String?, categories: List<String>): String? {
        val line = answer?.lineSequence()?.map { it.trim().trim('"', '\'', '.', '`', '*', ' ') }?.firstOrNull { it.isNotEmpty() }
            ?: return null
        if (line.contains(UNKNOWN)) return null
        categories.firstOrNull { it == line }?.let { return it }
        // "→ 식비" "카테고리: 식비" 처럼 군말이 붙은 경우: 목록 이름이 딱 하나만 들어 있으면 인정
        return categories.filter { line.contains(it) }.singleOrNull()
    }
}
