package com.damon.mobilebox.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.damon.mobilebox.ui.theme.MotionTokens

/**
 * Emil Kowalski 触觉弹簧微交互 (Bouncy Clickable):
 * 解决标准 Compose clickable 在列表/横滑中快速点击无按压动画、或点击瞬间切页导致动画来不及播放的痛点。
 * 即使是瞬时轻触（20ms），也能完整呈现「物理压缩下沉 -> 阻尼回弹」，让卡片和头像具备极致的真实触感。
 */
@Composable
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    scaleDown: Float = MotionTokens.PressScale,
    hapticFeedback: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(enabled, hapticFeedback, onClick) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    if (hapticFeedback) {
                        HapticHelper.tap()
                    }
                    val pressStart = System.currentTimeMillis()
                    val pressAnim = scope.launch {
                        scale.animateTo(
                            scaleDown,
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    val released = tryAwaitRelease()
                    if (released) {
                        val elapsed = System.currentTimeMillis() - pressStart
                        if (elapsed < 65) {
                            delay(65 - elapsed)
                        }
                        scale.animateTo(
                            1f,
                            spring(
                                dampingRatio = 0.55f,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    } else {
                        pressAnim.cancel()
                        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy))
                    }
                },
                onTap = {
                    scope.launch {
                        // 留出 85ms 让回弹动效在屏幕上真实绘制出来，再跳转
                        delay(85)
                        onClick()
                    }
                }
            )
        }
}
