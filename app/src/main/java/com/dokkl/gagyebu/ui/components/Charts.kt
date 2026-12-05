package com.dokkl.gagyebu.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import com.dokkl.gagyebu.ui.theme.AmountLarge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.util.formatWon

data class DonutSlice(val value: Long, val color: Color)

/**
 * 카테고리별 비중 도넛 차트. 외부 차트 라이브러리 의존성 없이 Canvas 로 그린다.
 * 더 화려한 차트가 필요해지면 Vico 같은 라이브러리로 교체하면 된다.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    centerEmoji: String? = null,
    size: Dp = 200.dp,
    thickness: Dp = 32.dp,
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    // 데이터가 바뀔 때마다 시계 방향으로 그려지며 나타난다
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
    // 조각 사이 틈 (한 조각뿐이면 틈 없음)
    val gapDegrees = if (slices.size > 1) 1.5f else 0f
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = thickness.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2, strokePx / 2)
            if (slices.isEmpty()) {
                drawArc(emptyColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(strokePx))
                return@Canvas
            }
            drawArc(emptyColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(strokePx))
            var startAngle = -90f
            slices.forEach { slice ->
                val sweep = 360f * slice.value / total * progress.value
                val visible = (sweep - gapDegrees).coerceAtLeast(0f)
                if (visible > 0f) {
                    drawArc(slice.color, startAngle + gapDegrees / 2, visible, false, topLeft, arcSize, style = Stroke(strokePx))
                }
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (centerEmoji != null) Text(centerEmoji, fontSize = 28.sp)
            Text(centerLabel, style = MaterialTheme.typography.labelMedium)
            Text(centerValue, style = AmountLarge)
        }
    }
}

/** 최근 N개월 추이 막대 차트. 선택된(마지막) 달을 강조한다. */
@Composable
fun MonthlyBarChart(
    data: List<MonthTotal>,
    barColor: Color,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 140.dp,
) {
    val max = data.maxOfOrNull { it.total }?.coerceAtLeast(1) ?: 1
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        data.forEachIndexed { index, item ->
            val isLast = index == data.lastIndex
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = if (item.total == 0L) "" else shortWon(item.total),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .height(chartHeight)
                        .width(24.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val fraction = (item.total.toFloat() / max).coerceIn(0.02f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction)
                            .background(
                                color = if (isLast) barColor else barColor.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text("${item.yearMonth.monthValue}월", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** 막대 위 라벨용 축약 표기: 1,234,000 → 123만 */
private fun shortWon(amount: Long): String = when {
    amount >= 10_000 -> "${amount / 10_000}만"
    else -> formatWon(amount)
}
