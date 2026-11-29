// 配置数据源搜索结果：按站点分行、行内横滑竖版海报，海报带详情页的共享转场键。
// 与 TmdbSearchResults.kt 分开的理由见那边的文件头（A-2：两种卡片不合并）；
// 与 SearchScreen.kt 分开，是因为这里的入参只有结果列表与两个转场 scope，不含页面状态。
package com.damon.mobilebox.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.data.tvbox.SearchHit
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.posterParallax3D
import com.damon.mobilebox.ui.theme.AppTypography
import com.damon.mobilebox.ui.theme.MotionTokens

/**
 * 配置数据源搜索结果按站点分行：行标题 = 站点名，行内横滑竖版海报。
 * 标题加粗加重，间距 12dp，片名单行打点省略。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SearchResultRows(
    results: List<SearchHit>,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onMovieClick: (SearchHit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val grouped = remember(results) {
        val bySite = LinkedHashMap<String, MutableList<SearchHit>>()
        results.forEach { hit ->
            bySite.getOrPut(hit.siteName) { mutableListOf() }.add(hit)
        }
        bySite.entries.sortedByDescending { it.value.size }
            .map { it.key to it.value.toList() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        items(
            count = grouped.size,
            key = { grouped[it].first },
            contentType = { "source_search_section" }
        ) { rowIndex ->
            val (siteName, hits) = grouped[rowIndex]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                Text(
                    text = siteName,
                    style = AppTypography.title(),
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        count = hits.size,
                        key = { hits[it].key },
                        contentType = { "source_search_tile" }
                    ) { i ->
                        SearchPosterTile(
                            hit = hits[i],
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onClick = { resolvedHit -> onMovieClick(resolvedHit) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 配置源搜索结果卡：单行标题溢出打点省略，副文本弱化。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SearchPosterTile(
    hit: SearchHit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onClick: (SearchHit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val detail = hit.detail
    var resolvedPosterUrl by remember(detail.id, detail.posterUrl) { mutableStateOf(detail.posterUrl) }

    Column(
        modifier = Modifier
            .width(112.dp)
            .bouncyClickable(
                scaleDown = MotionTokens.PressScale,
                onClick = {
                    onClick(
                        if (resolvedPosterUrl != detail.posterUrl && resolvedPosterUrl.isNotBlank()) {
                            hit.copy(detail = detail.copy(posterUrl = resolvedPosterUrl))
                        } else {
                            hit
                        }
                    )
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .let { m ->
                    if (sharedTransitionScope != null && animatedVisibilityScope != null &&
                        detail.id.isNotBlank()
                    ) {
                        with(sharedTransitionScope) {
                            m.sharedBounds(
                                sharedContentState = rememberSharedContentState(
                                    key = "poster_${detail.id.trim()}"
                                ),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = { _, _ -> tween(280, easing = FastOutSlowInEasing) },
                                resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
                                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(12.dp))
                            )
                        }
                    } else m
                }
                .posterParallax3D(12.dp)
                .background(scheme.onSurface.copy(alpha = 0.06f))
        ) {
            PosterImage(
                url = detail.posterUrl,
                title = detail.title,
                seed = detail.id,
                fallbackToTmdb = true,
                yearHint = detail.year,
                typeHint = detail.category,
                subtitleHint = detail.subtitle,
                onFallbackResolved = { resolvedPosterUrl = it },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = detail.title,
            color = scheme.onBackground,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildList {
            if (detail.rating.isNotBlank() && detail.rating != "0.0") add(detail.rating)
            if (detail.subtitle.isNotBlank()) add(detail.subtitle)
        }.joinToString(" · ")
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}
