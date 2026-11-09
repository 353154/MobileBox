package com.damon.mobilebox.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * iOS 风格仿生开关 (CupertinoSwitch)
 * 51dp x 31dp 标准尺寸，纯白圆角滑块，开启时跟随全局主题色，去水波纹涟漪。
 * 遵循 Emil Kowalski 与 Apple WWDC 仿生动效准则：
 * 1. 采用 Spring 物理刚度与阻尼（dampingRatio = 0.8f）替代机械式匀速 tween。
 * 2. 引入真实 iOS UISwitch 的物理按压拉伸（isPressed 时滑块沿运动方向由 27dp 延展至 31dp 胶囊形）。
 */
@Composable
fun CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedTrackColor: Color = Color(0xFFE9E9EA),
    uncheckedTrackColorDark: Color = Color(0xFF39393D),
    thumbColor: Color = Color.White
) {
    val isSystemDark = isSystemInDarkTheme()
    val actualUncheckedTrackColor = if (isSystemDark) uncheckedTrackColorDark else uncheckedTrackColor
    
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // 轨迹颜色动画：迅速过渡
    val trackColor by animateColorAsState(
        targetValue = if (checked) checkedTrackColor else actualUncheckedTrackColor,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "trackColor"
    )

    // 滑块宽度：按压时向运动方向物理拉伸为 31dp 胶囊，松手回弹为 27dp 圆形
    val thumbWidth by animateDpAsState(
        targetValue = if (isPressed) 31.dp else 27.dp,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbWidth"
    )

    // 滑块起始位移：
    // 总宽 51dp，两端各留 2dp 间隙。
    // 未开启：静止从 2dp 开始（宽 27dp，右边至 29dp）；按住时仍从 2dp 开始（宽 31dp，向右拉伸至 33dp）。
    // 开启态：静止在 22dp（宽 27dp，右边至 49dp）；按住时退至 18dp（宽 31dp，向左拉伸，右边保持 49dp）。
    val targetOffset = when {
        checked && isPressed -> 18.dp
        checked -> 22.dp
        else -> 2.dp
    }

    val thumbOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "thumbOffset"
    )

    Box(
        modifier = modifier
            .width(51.dp)
            .height(31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null, // 去除安卓原生的水波纹效果
                onClick = { onCheckedChange?.invoke(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        // 仿生滑块：按压时自动变成胶囊形圆角（RoundedCornerShape(14.dp)）
        Box(
            modifier = Modifier
                .padding(start = thumbOffset)
                .height(27.dp)
                .width(thumbWidth)
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(14.dp), clip = false)
                .clip(RoundedCornerShape(14.dp))
                .background(thumbColor)
        )
    }
}
