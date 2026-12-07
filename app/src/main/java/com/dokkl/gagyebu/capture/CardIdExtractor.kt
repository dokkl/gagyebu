package com.dokkl.gagyebu.capture

/**
 * 결제 문구에서 카드를 구분하는 번호 표기를 찾는다.
 * "신한복지(0123)승인" → "0123", "카드 하나0*5*" → "0*5*", "삼성1337승인" → "1337", "KB국민카드1234승인" → "1234"
 *
 * 카드사 이름·"카드"·"체크" 바로 뒤의 숫자/별표 4자리만 본다. 뒤에 숫자나 쉼표가 이어지면 금액이므로 아니다
 * ("신한카드 12,500원", "체크 10000원"). 별표만 있는 표기("****")는 카드를 구분할 수 없어 버린다.
 */
object CardIdExtractor {
    private val CARD_ID = Regex(
        """(?:카드|체크|복지|법인|삼성|하나|우리|롯데|현대|신한|국민|KB|NH|농협|BC|비씨|씨티)\s*[:：]?\s*\(?([\d*]{4})\)?(?![\d,*원])""",
    )

    fun extract(text: String): String? =
        CARD_ID.findAll(text).map { it.groupValues[1] }.firstOrNull { id -> id.any(Char::isDigit) }

    /** 설정에 저장하는 키이자 화면에 보이는 이름: "신한카드 0123" */
    fun key(institution: String, cardId: String): String = "$institution $cardId"
}
