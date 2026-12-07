package com.dokkl.gagyebu.capture

/**
 * 채팅+(RCS) 메시지 본문을 사람이 읽는 글자로 바꾼다.
 *
 * 카드사 RCS 메시지는 본문이 JSON(리치 카드)으로 저장될 수 있다. 정확한 구조는 공개되어 있지 않아,
 * JSON 이면 글자 값만 순서대로 뽑아 줄바꿈으로 잇는다. 주소(URL)와 설정값처럼 보이는 것은 뺀다.
 * JSON 이 아니면 그대로 돌려준다.
 */
object RcsBody {
    private val STRING_FIELD = Regex(""""([^"\\]*)"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val SKIP_KEYS = setOf(
        "url", "uri", "mediaurl", "thumbnailurl", "type", "contenttype", "mediacontenttype", "orientation",
        "height", "width", "imagealignment", "postbackdata", "data", "id", "messageid", "color", "style",
    )
    private val ENUM_VALUE = Regex("""[A-Z][A-Z_]{2,}""")
    private val UNICODE = Regex("""\\u([0-9a-fA-F]{4})""")

    fun toPlainText(body: String): String {
        val trimmed = body.trim()
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) return body
        val values = STRING_FIELD.findAll(trimmed)
            .filter { it.groupValues[1].lowercase() !in SKIP_KEYS }
            .map { unescape(it.groupValues[2]).trim() }
            // 주소와 설정값("VERTICAL", "SHORT_HEIGHT")은 뺀다
            .filter { it.isNotEmpty() && !it.startsWith("http") && !it.startsWith("tel:") && !ENUM_VALUE.matches(it) }
            .toList()
        return if (values.isEmpty()) body else values.joinToString("\n")
    }

    private fun unescape(s: String): String =
        UNICODE.replace(s) { it.groupValues[1].toInt(16).toChar().toString() }
            .replace("\\n", "\n").replace("\\r", "").replace("\\t", " ")
            .replace("\\\"", "\"").replace("\\/", "/").replace("\\\\", "\\")
}
