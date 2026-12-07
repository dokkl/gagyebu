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
    /** 화면에 보이는 글자를 담는 항목 이름 */
    private val TEXT_KEYS = setOf("text", "title", "description", "subtitle", "label", "value", "body", "content", "message")

    private val SKIP_KEYS = setOf(
        "widget", "view", "class", "name", "action", "visibility",
        "url", "uri", "mediaurl", "thumbnailurl", "type", "contenttype", "mediacontenttype",
        "postbackdata", "data", "id", "messageid",
    )

    /** 모양을 정하는 항목 (정렬, 글꼴, 색, 크기 등). 이름에 이 낱말이 들어 있으면 값을 버린다 */
    private val LAYOUT_KEY_PARTS = listOf(
        "align", "style", "orientation", "height", "width", "color", "size", "weight", "gravity", "layout", "font", "margin", "padding",
    )

    /**
     * 값 자체가 모양 설정인 것. 실제 하나카드 메시지에서 "textStart"가 가맹점 자리에 섞여 나왔다.
     * (영문 대문자만으로 된 값을 통째로 버리면 "NETFLIX" 같은 가맹점이 사라지므로 목록으로만 거른다)
     */
    private val LAYOUT_VALUES = setOf(
        "textstart", "textend", "textcenter", "start", "end", "center", "left", "right", "top", "bottom",
        "bold", "normal", "italic", "vertical", "horizontal", "true", "false", "null",
        "textview", "imageview", "linearlayout", "relativelayout", "framelayout", "button", "view", "divider", "space",
    )
    private val ENUM_VALUE = Regex("""[A-Z]+(?:_[A-Z]+)+""") // SHORT_HEIGHT 처럼 밑줄이 있는 설정값

    private fun isLayoutKey(key: String): Boolean = key.lowercase().let { k -> k in SKIP_KEYS || LAYOUT_KEY_PARTS.any { it in k } }

    private fun isLayoutValue(value: String): Boolean = value.lowercase() in LAYOUT_VALUES || ENUM_VALUE.matches(value)

    private val UNICODE = Regex("""\\u([0-9a-fA-F]{4})""")

    fun toPlainText(body: String): String {
        val trimmed = body.trim()
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) return body
        val fields = STRING_FIELD.findAll(trimmed).map { it.groupValues[1] to unescape(it.groupValues[2]).trim() }.toList()
        // 글자를 담는 항목("text" 등)이 있으면 그것만 쓴다. 화면 구성 정보("widget":"TextView")가 섞이지 않는다.
        val textOnly = fields.filter { (key, _) -> key.lowercase() in TEXT_KEYS }
        val values = (textOnly.ifEmpty { fields.filter { (key, _) -> !isLayoutKey(key) } })
            .map { it.second }
            .filter { it.isNotEmpty() && !it.startsWith("http") && !it.startsWith("tel:") && !isLayoutValue(it) }
        return if (values.isEmpty()) body else values.joinToString("\n")
    }

    private fun unescape(s: String): String =
        UNICODE.replace(s) { it.groupValues[1].toInt(16).toChar().toString() }
            .replace("\\n", "\n").replace("\\r", "").replace("\\t", " ")
            .replace("\\\"", "\"").replace("\\/", "/").replace("\\\\", "\\")
}
