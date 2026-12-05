package com.dokkl.gagyebu.domain

/** 카테고리 관리 규칙. 화면·DB 와 분리해 단위 테스트한다. */
object CategoryRules {
    const val MAX_NAME_LENGTH = 12

    /** 카테고리 색 선택지 (ARGB) */
    val PALETTE: List<Long> = listOf(
        0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF9575CD,
        0xFF7986CB, 0xFF64B5F6, 0xFF4FC3F7, 0xFF4DB6AC,
        0xFF81C784, 0xFFAED581, 0xFFFFD54F, 0xFFFFB74D,
        0xFFFF8A65, 0xFFA1887F, 0xFF90A4AE, 0xFF78909C,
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
