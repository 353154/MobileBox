package com.damon.mobilebox.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.damon.mobilebox.ui.theme.MotionTokens

/**
 * 跟随控件自身按压状态缩放到 [MotionTokens.PressScale] 并弹簧回弹。
 *
 * 这是「给现成组件（`Card` / `Surface` / `Box` + `clickable`）套一层按压反馈」的标准做法：
 * 把控件自己的 `interactionSource` 传进来，取回缩放值，再喂给 `graphicsLayer`：
 *
 * ```kotlin
 * val interactionSource = remember { MutableInteractionSource() }
 * val scale = rememberPressScale(interactionSource)
 * Box(
 *     Modifier
 *         .graphicsLayer { scaleX = scale; scaleY = scale }
 *         .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
 * )
 * ```
 *
 * **与 [bouncyClickable] 的分工**：那个自己接管点击，能对「瞬时轻触」也播完整段动画、
 * 并在跳转前留出回弹时间，适合列表卡片与可跳转的入口；这里只读按压状态，不接管点击，
 * 适合已经有 `onClick` 的现成组件。两者都叫「按压反馈」但机制不同，不要互相替换。
 *
 * @param source 控件自己的 `interactionSource`，必须与 `clickable` 用的是同一个，
 *   否则按压状态永远收不到。
 * @param enabled 为 false 时恒为 1f——禁用态不该有按压反馈。
 * @param soft 大块区域（整行设置项、大卡片）用更软的弹簧，回弹更缓；小按钮用默认档。
 */
@Composable
fun rememberPressScale(
    source: InteractionSource,
    enabled: Boolean = true,
    soft: Boolean = false
): Float {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) MotionTokens.PressScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = if (soft) Spring.StiffnessMediumLow else Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    return scale
}
