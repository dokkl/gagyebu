package com.dokkl.gagyebu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dokkl.gagyebu.R

/** 마스코트 '저금이'(저금통 아기돼지)의 표정 */
enum class MascotMood(val drawable: Int) {
    /** 기본 */
    HAPPY(R.drawable.mascot_happy),
    /** 빈 화면: 꾸벅꾸벅 */
    SLEEPY(R.drawable.mascot_sleepy),
    /** 완료·결과: 신남 */
    CHEER(R.drawable.mascot_cheer),
}

/**
 * 마스코트 '저금이'. 처음 나타날 때 한 번 통통 튀어 들어온다.
 * (계속 움직이는 애니메이션은 배터리와 화면 캡처 테스트에 부담이라 쓰지 않는다)
 */
@Composable
fun Mascot(mood: MascotMood, modifier: Modifier = Modifier, size: Dp = 120.dp) {
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    Image(
        painter = painterResource(mood.drawable),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    )
}

/** 내용이 없을 때 보여 주는 화면: 마스코트 + 제목 + 안내 (+ 버튼) */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    mood: MascotMood = MascotMood.SLEEPY,
    mascotSize: Dp = 120.dp,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Mascot(mood, size = mascotSize)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action?.invoke()
    }
}
