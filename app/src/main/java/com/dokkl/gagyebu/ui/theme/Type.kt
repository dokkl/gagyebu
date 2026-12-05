package com.dokkl.gagyebu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.dokkl.gagyebu.R

/**
 * 제목·라벨용 둥근 글꼴 (주아체, SIL Open Font License 1.1 — assets/licenses/Jua-OFL.txt).
 * 본문과 금액은 읽기 쉬운 시스템 글꼴을 그대로 쓴다.
 */
val Jua = FontFamily(Font(R.font.jua_regular, FontWeight.Normal))

private val base = Typography()

private fun TextStyle.jua() = copy(fontFamily = Jua, fontWeight = FontWeight.Normal)

val AppTypography = Typography(
    displayLarge = base.displayLarge.jua(),
    displayMedium = base.displayMedium.jua(),
    displaySmall = base.displaySmall.jua(),
    headlineLarge = base.headlineLarge.jua(),
    headlineMedium = base.headlineMedium.jua(),
    headlineSmall = base.headlineSmall.jua(),
    titleLarge = base.titleLarge.jua(),
    titleMedium = base.titleMedium.jua(),
    titleSmall = base.titleSmall.jua(),
)

/** 금액 강조용. 제목 글꼴(주아)은 숫자 폭이 들쭉날쭉해서 금액에는 시스템 글꼴을 쓴다. */
val AmountLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = base.titleLarge.fontSize, lineHeight = base.titleLarge.lineHeight)
