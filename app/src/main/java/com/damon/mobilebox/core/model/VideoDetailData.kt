package com.damon.mobilebox.core.model

import androidx.compose.runtime.Immutable

/** 采集源、详情和观影缓存共用的影片结构。字段名是旧版详情缓存的 JSON 契约。 */
@Immutable
data class VideoDetailData(
    val id: String,
    val title: String,
    val subtitle: String,
    val rating: String,
    val year: String,
    val category: String,
    val tags: List<String>,
    val description: String,
    val posterUrl: String,
    val routes: List<VideoRoute>,
    val actor: String = "",
    val director: String = ""
)

@Immutable
data class VideoRoute(
    val routeId: String,
    val routeName: String,
    val tag: String,
    val episodes: List<VideoEpisode>,
    /** 该线路所属的采集站（TVBox 订阅里的 site.name）。 */
    val siteName: String = ""
)

@Immutable
data class VideoEpisode(
    val episodeId: Int,
    val name: String,
    val streamUrl: String
)
