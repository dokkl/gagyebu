package com.dokkl.gagyebu.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 누르는 동안 살짝 작아졌다가 놓으면 통통 튀며 돌아온다.
 * 버튼에 같은 interactionSource 를 넘겨 써야 한다:
 *   val source = remember { MutableInteractionSource() }
 *   Button(onClick, interactionSource = source, modifier = Modifier.pressBounce(source))
 */
@Composable
fun Modifier.pressBounce(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressBounce",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 저장·확정 같은 완료 동작의 짧은 진동 (Android 11+ 는 '확인' 진동, 그 전에는 가벼운 진동) */
fun View.confirmHaptic() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY,
    )
}

fun View.toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
