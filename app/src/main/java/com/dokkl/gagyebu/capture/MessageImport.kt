package com.dokkl.gagyebu.capture

import java.time.LocalDateTime

/** 가져올 메시지 한 건. receivedAt 은 문자 저장소의 수신 시각 (붙여넣기는 알 수 없어 null) */
data class RawMessage(val body: String, val receivedAt: LocalDateTime? = null)

/** 문자 저장소를 읽는 쪽. full 빌드에만 실제 구현이 있고, play 빌드는 isAvailable = false */
interface SmsSource {
    val isAvailable: Boolean

    /** 런타임에 요청할 권한 (없으면 null) */
    val permission: String?

    /** [fromMillis] ~ [toMillis] 사이에 받은 문자 (SMS + 장문 MMS) */
    suspend fun read(fromMillis: Long, toMillis: Long): List<RawMessage>
}

/**
 * 붙여넣거나 공유받은 텍스트를 메시지 단위로 나눈다.
 * - 빈 줄은 메시지 경계
 * - "[Web발신]"으로 시작하는 줄은 새 메시지 시작
 * - "[신한카드]"처럼 금융기관 머리말로 시작하는 줄도 새 메시지 시작 (단, 바로 앞이 [Web발신] 뿐이면 같은 메시지)
 */
object MessageSplitter {
    fun split(text: String): List<String> {
        val messages = mutableListOf<List<String>>()
        var current = mutableListOf<String>()

        fun flush() {
            if (current.isNotEmpty()) messages += current
            current = mutableListOf()
        }

        for (raw in text.lines()) {
            val line = raw.trim()
            val hasContent = current.any { !it.startsWith("[Web발신]") }
            when {
                line.isEmpty() -> flush()
                line.startsWith("[Web발신]") -> { flush(); current += line }
                isInstitutionHeader(line) && hasContent -> { flush(); current += line }
                else -> current += line
            }
        }
        flush()
        return messages.map { it.joinToString("\n") }
    }

    private fun isInstitutionHeader(line: String): Boolean =
        line.startsWith("[") && line.contains("]") && Institutions.find(line.substringBefore("]")) != null
}

/** 메시지 목록에서 결제 알림만 골라 시간순으로 돌려준다 (승인 → 취소 순서가 지켜져야 취소가 원거래를 찾는다) */
object ImportAnalyzer {
    fun analyze(parser: PaymentParser, messages: List<RawMessage>, now: LocalDateTime): List<ParsedPayment> =
        messages
            .mapNotNull { parser.parse(SourceKind.SMS, null, null, it.body, it.receivedAt ?: now) }
            .distinctBy { it.dedupKey() }
            .sortedBy { it.occurredAt }
}
