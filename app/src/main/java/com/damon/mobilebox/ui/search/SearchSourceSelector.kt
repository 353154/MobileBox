// 搜索来源切换栏：高对比度胶囊（「TMDB」/「配置数据源 (n)」）。
// 与 SearchScreen.kt 分开，是因为它是纯呈现：模式值由页面持有，这里只负责把选中态画出来并回调。
package com.damon.mobilebox.ui.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.ui.theme.MotionTokens
import com.damon.mobilebox.ui.theme.MutedInkColor

/**
 * 搜索服务来源切换栏：高对比度胶囊（无绿点、无细边框）
 */
@Composable
internal fun SearchSourceSelectorBar(
    selectedMode: SearchServiceMode,
    searchableSiteCount: Int,
    onSelectMode: (SearchServiceMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "搜索来源",
            fontSize = 12.sp,
            color = MutedInkColor,
            fontWeight = FontWeight.Medium
        )
        SearchModePill(
            label = "TMDB",
            selected = selectedMode == SearchServiceMode.TMDB,
            onClick = { onSelectMode(SearchServiceMode.TMDB) }
        )
        SearchModePill(
            label = if (searchableSiteCount > 0) "配置数据源 ($searchableSiteCount)" else "配置数据源",
            selected = selectedMode == SearchServiceMode.SOURCE,
            onClick = { onSelectMode(SearchServiceMode.SOURCE) }
        )
    }
}

@Composable
private fun SearchModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val targetContainerColor = if (selected) {
        if (isLight) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    } else {
        if (isLight) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val targetContentColor = if (selected) {
        if (isLight) Color.White else Color.Black
    } else {
        MutedInkColor
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) MotionTokens.PressScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = contentColor,
            maxLines = 1
        )
    }
}
