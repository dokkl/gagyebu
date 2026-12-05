package com.dokkl.gagyebu.domain

/** 카테고리 관리 규칙. 화면·DB 와 분리해 단위 테스트한다. */
object CategoryRules {
    const val MAX_NAME_LENGTH = 12

    /** 카테고리 색 선택지 (ARGB). 피치+민트 테마에 맞춘 파스텔 톤 (v7) */
    val PALETTE: List<Long> = listOf(
        0xFFF4A09C, 0xFFF7A8C4, 0xFFD4A5E0, 0xFFB9A7E6,
        0xFFA5B4EC, 0xFF9CCBF5, 0xFF94DCF2, 0xFF8ED7C3,
        0xFFA8DBA8, 0xFFC9E59A, 0xFFFFE08A, 0xFFFFC98B,
        0xFFFFAE94, 0xFFC8AFA4, 0xFFB4C3CB, 0xFFA3B1BA,
    )

    /**
     * v6 까지 쓰던 진한 색 → 같은 계열 파스텔 색. DB v7 마이그레이션이 이 표로 기존 카테고리 색을 바꾼다.
     * 앞의 16개는 예전 선택지(같은 순서), 뒤의 3개는 예전 기본 수입 카테고리 색.
     */
    val LEGACY_TO_PASTEL: Map<Long, Long> = mapOf(
        0xFFE57373 to 0xFFF4A09C,
        0xFFF06292 to 0xFFF7A8C4,
        0xFFBA68C8 to 0xFFD4A5E0,
        0xFF9575CD to 0xFFB9A7E6,
        0xFF7986CB to 0xFFA5B4EC,
        0xFF64B5F6 to 0xFF9CCBF5,
        0xFF4FC3F7 to 0xFF94DCF2,
        0xFF4DB6AC to 0xFF8ED7C3,
        0xFF81C784 to 0xFFA8DBA8,
        0xFFAED581 to 0xFFC9E59A,
        0xFFFFD54F to 0xFFFFE08A,
        0xFFFFB74D to 0xFFFFC98B,
        0xFFFF8A65 to 0xFFFFAE94,
        0xFFA1887F to 0xFFC8AFA4,
        0xFF90A4AE to 0xFFB4C3CB,
        0xFF78909C to 0xFFA3B1BA,
        0xFF43A047 to 0xFFA8DBA8,
        0xFF26A69A to 0xFF8ED7C3,
        0xFF5C6BC0 to 0xFFA5B4EC,
    )

    /**
     * @param otherNames 같은 유형(지출/수입)의 다른 카테고리 이름 (편집 중인 자기 자신 제외)
     * @return 오류 메시지, 문제가 없으면 null
     */
    fun validateName(name: String, otherNames: Collection<String>): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "이름을 입력해 주세요"
            trimmed.length > MAX_NAME_LENGTH -> "이름은 ${MAX_NAME_LENGTH}자 이하로 입력해 주세요"
            otherNames.any { it.trim() == trimmed } -> "같은 이름의 카테고리가 이미 있어요"
            else -> null
        }
    }

    /** [from] 위치의 항목을 [to] 위치로 옮긴 새 순서. 범위를 벗어나면 그대로 돌려준다. */
    fun <T> move(items: List<T>, from: Int, to: Int): List<T> {
        if (from !in items.indices || to !in items.indices || from == to) return items
        return items.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** 새 카테고리 기본 색: 같은 유형에서 아직 안 쓴 첫 색, 다 썼으면 순환 */
    fun suggestColor(usedColors: Collection<Long>): Long =
        PALETTE.firstOrNull { it !in usedColors } ?: PALETTE[usedColors.size % PALETTE.size]
}
