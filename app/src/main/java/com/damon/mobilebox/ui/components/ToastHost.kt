package com.damon.mobilebox.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 极简提示条的出场：从下方半个身位弹入（弹簧 + 160ms 淡入 + 0.92 缩放起手），
 * 退出时向下方三分之一身位 tween 回落。
 *
 * 这段 9 个数值的动画规格原先在 `AnimatedMainScreen`（主壳）与 `AppNavigation`（导航层）
 * 各写一遍，**逐字相同**，只有底部留白不同（76dp / 36dp）。改一处手感不会带动另一处，
 * 表现出来的就是「两个页面的 toast 弹起来不一样高」——没人会主动报这种 bug，
 * 但手指能察觉。
 *
 * 位置与留白仍由调用方的 [Modifier] 决定：`align(BottomCenter)` 只能在 BoxScope 里取，
 * 底部留白要按页面避开底部导航栏与系统手势条，收进来就得开参数。
 *
 * **不含**观影列表的 toast（`WatchListScreen`）：那一处的进出手势是 `fadeIn + slideInVertically`
 * 的默认 tween，没有弹簧也没有缩放，是另一种手感；统一它属于产品决定，不顺手改。
 */
@Composable
fun ToastHost(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(160)) + scaleIn(
            initialScale = 0.92f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { it / 3 },
            animationSpec = tween(160, easing = FastOutLinearInEasing)
        ) + fadeOut(tween(140)) + scaleOut(
            targetScale = 0.95f,
            animationSpec = tween(160)
        ),
        modifier = modifier
    ) {
        message?.let { ModernToastMessage(message = it) }
    }
}
