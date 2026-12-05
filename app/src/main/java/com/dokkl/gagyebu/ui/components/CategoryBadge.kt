package com.dokkl.gagyebu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 카테고리 표시: 카테고리 색을 옅게 깐 동그라미 안에 이모지.
 * 이모지가 없으면(직접 지운 경우) 색 점만 그린다.
 */
@Composable
fun CategoryBadge(emoji: String, color: Long, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    if (emoji.isBlank()) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * 0.35f).background(Color(color), CircleShape))
        }
        return
    }
    Box(
        modifier = modifier.size(size).background(Color(color).copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // 이모지는 dp 크기에 맞추고 글자 크기 설정(접근성 확대)과 무관하게 동그라미 안에 들어가게 한다
        Text(emoji, fontSize = (size.value * 0.5f).sp, lineHeight = (size.value * 0.6f).sp)
    }
}
