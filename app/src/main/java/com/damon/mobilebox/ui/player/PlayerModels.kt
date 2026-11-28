package com.damon.mobilebox.ui.player

import com.damon.mobilebox.core.model.VideoDetailData
import com.damon.mobilebox.core.model.VideoEpisode
import com.damon.mobilebox.core.model.VideoRoute

/** 播放源 chip 的统一文案：`站名·线路名 标签`。 */
fun VideoRoute.displayName(): String = buildString {
    val site = siteName.substringBefore('(').substringBefore('（').trim()
    if (site.isNotEmpty()) append(site).append('·')
    append(routeName)
    if (tag.isNotBlank()) append(' ').append(tag)
}

private const val PREVIEW_URL = "https://sf1-cdn-tos.huoshanstatic.com/obj/media-fe/xgplayer_doc_video/mp4/xgplayer-demo-720p.mp4"

/** 保留无详情时的历史回退；这个样片不是采集站返回的真实线路。 */
internal fun previewVideoDetail(
    id: String,
    title: String,
    subtitle: String,
    rating: String,
    posterUrl: String
): VideoDetailData {
    val routeEpisodes = (1..12).map { ep -> VideoEpisode(ep, "第 $ep 集", PREVIEW_URL) }
    return VideoDetailData(
        id = id,
        title = title,
        subtitle = subtitle,
        rating = rating,
        year = "2026",
        category = "影视精选",
        tags = listOf("4K 超清", "HDR10+", "杜比全景声", "免嗅探秒播"),
        description = "本片讲述了在全新时代背景下，主角历经重重考验与技术蜕变，最终完成自我救赎与突破的宏大故事。画质采用原生 4K 数字中间件调色，全流程杜比视界高动态呈现。",
        posterUrl = posterUrl,
        routes = listOf(
            VideoRoute("route_speed", "极速秒播专线", "直连", routeEpisodes),
            VideoRoute("route_4k", "4K 蓝光高码专区", "原画", routeEpisodes.map { it.copy(name = "${it.name} [4K]") })
        )
    )
}
