// 搜索等待期的骨架屏：分区标题条 + 海报卡轮廓 + 20° 倾斜扫光。
// 与 SearchScreen.kt 分开，是因为它只认「哪种模式、搜什么词」两个入参，
// 内部是自成一体的无限动画（进度只在 draw 阶段读，避免整棵树重组），和页面状态无关。
package com.damon.mobilebox.ui.search

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 现代流媒体搜索骨架屏 (Shimmer Skeleton Grid)
 * 提前勾勒出搜索区域的分区标题与海报卡片轮廓，配合 20° 倾斜微扫光动效，消除等待焦虑感
 */
@Composable
internal fun SearchSkeletonGrid(serviceMode: SearchServiceMode, keyword: String) {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "search_shimmer")
    // 进度保留为 State<Float>，只在 draw 阶段读：扫光期间不重组整棵骨架树。
    val translateAnim = transition.animateFloat(
        initialValue = -300f,
        targetValue = 1600f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_anim"
    )

    val baseAlpha = if (scheme.surface.luminance() > 0.5f) 0.08f else 0.12f
    val highlightAlpha = if (scheme.surface.luminance() > 0.5f) 0.22f else 0.26f

    val skeletonColor = scheme.onSurface
    val shimmerModifier = Modifier.drawBehind {
        val t = translateAnim.value
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    skeletonColor.copy(alpha = baseAlpha),
                    skeletonColor.copy(alpha = highlightAlpha),
                    skeletonColor.copy(alpha = baseAlpha)
                ),
                start = Offset(t, t),
                end = Offset(t + 360f, t + 360f)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        // 顶部微状态指示行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(scheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (serviceMode == SearchServiceMode.TMDB) {
                    "正在从 TMDB 检索「$keyword」…"
                } else {
                    "正在聚合搜索全部配置数据源…"
                },
                fontSize = 13.sp,
                color = scheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            userScrollEnabled = false
        ) {
            items(2) { sectionIdx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    // 分区标题骨架条
                    Box(
                        modifier = Modifier
                            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                            .width(if (sectionIdx == 0) 130.dp else 150.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .then(shimmerModifier)
                    )

                    // 横向卡片骨架
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        items(4) {
                            Column(modifier = Modifier.width(112.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(shimmerModifier)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .then(shimmerModifier)
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.5f)
                                        .height(11.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .then(shimmerModifier)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
