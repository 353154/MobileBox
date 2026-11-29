package com.damon.mobilebox.data.tmdb

import com.google.gson.Gson

/**
 * 详情页的三个「附加块」，各有一份独立的接口与缓存：相关作品（[relatedWorks]）、
 * 预告片（[videos]）、分集剧照与简介（[episodeInfos]）。
 *
 * 为什么单独成文件：它们都不构成 [TmdbMeta] 本体，失败时 UI 整块隐藏，
 * 因此各带一份「空结果也缓存」的 6 小时缓存。这份缓存语义与条目本体、首页行都不同，
 * 混在一起时很容易把某个块的 TTL 套到另一个上。
 *
 * 四个缓存的 key 都含 tmdbId，也就是「用户看过多少部片就有多少条」，所以都走
 * [TmdbMemoryCache] 的过期清理与上限淘汰 —— 之前它们各自是裸 map，TTL 只用于
 * 「不返回」，条目从不被清理（见 B48）。
 */
internal object TmdbDetailExtras {

    private val gson = Gson()

    private const val DETAIL_EXTRA_TTL_MS = 6L * 60 * 60 * 1000

    /**
     * 三个块各自的 key 都含 tmdbId —— 也就是「用户看过多少部片就有多少条」。
     * 上限按一次会话的合理浏览深度取，超出的按最久未用淘汰，最多让下次访问多打一次请求。
     */
    private const val MAX_ENTRIES = 64

    // ---------------- 详情页：相关作品 ----------------

    private val relatedCache =
        TmdbMemoryCache<List<TmdbRelatedWork>>(DETAIL_EXTRA_TTL_MS, MAX_ENTRIES)

    /**
     * 「相关作品」：优先 `/recommendations`（相关性更高），空结果回退 `/similar`。
     * 两条都是读接口、Worker 白名单早已放行。只保留有标题 + 有海报的条目，
     * 最多 12 条；拿不到就返回空列表，UI 整块隐藏（TMDB 是增强，不是功能依赖）。
     */
    suspend fun relatedWorks(mediaType: String, tmdbId: Int): List<TmdbRelatedWork> {
        if (tmdbId <= 0 || mediaType.isBlank()) return emptyList()
        val key = "$mediaType:$tmdbId"
        relatedCache.get(key)?.let { return it }
        val params = mapOf("language" to LANGUAGE)
        val paths = listOf(
            "/3/$mediaType/$tmdbId/recommendations",
            "/3/$mediaType/$tmdbId/similar"
        )
        for (path in paths) {
            val body = TmdbTransport.request(path, params) ?: continue
            val results = runCatching { gson.fromJson(body, TmdbSearchResponse::class.java) }
                .getOrNull()?.results.orEmpty()
            val items = results.mapNotNull { item ->
                val title = item.displayTitle.trim()
                val poster = TmdbImage.poster(item.posterPath)
                if (item.id <= 0 || title.isBlank() || poster.isBlank()) null
                else TmdbRelatedWork(
                    tmdbId = item.id,
                    // recommendations / similar 的响应不带 media_type，沿用当前影片类型。
                    mediaType = mediaType,
                    title = title,
                    posterUrl = poster,
                    voteAverage = item.voteAverage ?: 0.0,
                    year = item.yearText,
                    overview = item.overview.orEmpty().trim()
                )
            }.distinctBy { it.tmdbId }.take(12)
            if (items.isNotEmpty()) {
                relatedCache.put(key, items)
                return items
            }
        }
        // 空结果也缓存，避免每次进详情页都打两遍接口。
        relatedCache.put(key, emptyList())
        return emptyList()
    }

    // ---------------- 详情页：预告片 ----------------

    private val videoCache = TmdbMemoryCache<List<TmdbVideo>>(DETAIL_EXTRA_TTL_MS, MAX_ENTRIES)

    /**
     * `/3/{type}/{id}/videos`。**必须不带 `language`**：实测 `language=zh-CN` 会返回
     * `results=[]`（中文区没有挂视频条目），不带参数或 `en-US` 才有完整列表。
     * 只留 YouTube 且 key 为 11 位的条目，官方 / Trailer 优先，最多 8 条；
     * 6h 进程缓存（空结果也缓存），拿不到返回空列表、UI 整块隐藏。
     */
    suspend fun videos(mediaType: String, tmdbId: Int): List<TmdbVideo> {
        if (tmdbId <= 0 || mediaType.isBlank()) return emptyList()
        val key = "$mediaType:$tmdbId"
        videoCache.get(key)?.let { return it }
        val results = TmdbTransport.request("/3/$mediaType/$tmdbId/videos", emptyMap())?.let { body ->
            runCatching { gson.fromJson(body, TmdbVideoResponse::class.java) }
                .getOrNull()?.results
        }.orEmpty()
        val rank = { t: String? -> when (t?.lowercase()) {
            "trailer" -> 0
            "teaser" -> 1
            "clip" -> 2
            "featurette" -> 3
            else -> 4
        } }
        val items = results
            .filter { it.site.orEmpty().equals("YouTube", ignoreCase = true) && it.key.orEmpty().length == 11 }
            .sortedWith(
                compareByDescending<TmdbVideoDto> { it.official == true }
                    .thenBy { rank(it.type) }
            )
            .take(8)
            .map {
                TmdbVideo(
                    key = it.key.orEmpty(),
                    name = it.name.orEmpty().trim(),
                    type = it.type.orEmpty(),
                    site = it.site.orEmpty(),
                    official = it.official == true
                )
            }
        videoCache.put(key, items)
        return items
    }

    // ---------------- 详情页：分集剧照 ----------------

    private val episodeCache =
        TmdbMemoryCache<Map<Int, TmdbEpisodeInfo>>(DETAIL_EXTRA_TTL_MS, MAX_ENTRIES)
    private val seasonBriefCache =
        TmdbMemoryCache<List<TmdbSeasonBrief>>(DETAIL_EXTRA_TTL_MS, MAX_ENTRIES)

    /** `/3/tv/{id}` 顶层的 seasons（排除 season 0 特别篇），按季号升序。 */
    private suspend fun seasonBriefs(tmdbId: Int): List<TmdbSeasonBrief> {
        seasonBriefCache.get(tmdbId.toString())?.let { return it }
        val body = TmdbTransport.request("/3/tv/$tmdbId", mapOf("language" to LANGUAGE)) ?: return emptyList()
        val seasons = runCatching { gson.fromJson(body, TmdbSeasonListResponse::class.java) }
            .getOrNull()?.seasons.orEmpty()
            .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
            .sortedBy { it.seasonNumber }
        if (seasons.isNotEmpty()) {
            seasonBriefCache.put(tmdbId.toString(), seasons)
        }
        return seasons
    }

    /**
     * 给采集站剧集的每一集补 TMDB 分集剧照 / 简介，key = 采集站集号（1-based）。
     *
     * 采集站只有「第 N 集」没有季信息，所以按 TMDB seasons 顺序把各季串成连续编号：
     * 单季剧直接按 `episode_count == 源站集数` 精确命中；多季剧按季序累加，最多拉 3 季
     * （避免一部 200 集的老剧打出十几个请求）。**只在 TV 且确实拿到分集资料时返回非空**，
     * 映射不上的集由 UI 保持原来的 chips，不伪造剧照和简介。
     */
    suspend fun episodeInfos(tmdbId: Int, episodeCount: Int): Map<Int, TmdbEpisodeInfo> {
        if (tmdbId <= 0 || episodeCount <= 1) return emptyMap()
        val key = "tv:$tmdbId:$episodeCount"
        episodeCache.get(key)?.let { return it }
        val seasons = seasonBriefs(tmdbId)
        if (seasons.isEmpty()) return emptyMap()

        val exact = seasons.firstOrNull { it.episodeCount == episodeCount }
        val picked = if (exact != null) listOf(exact) else buildList {
            var total = 0
            for (season in seasons) {
                if (size >= 3) break
                add(season)
                total += season.episodeCount
                if (total >= episodeCount) break
            }
        }

        val result = LinkedHashMap<Int, TmdbEpisodeInfo>()
        var global = 1
        for (season in picked) {
            if (global > episodeCount) break
            val body = TmdbTransport.request(
                "/3/tv/$tmdbId/season/${season.seasonNumber}",
                mapOf("language" to LANGUAGE)
            ) ?: continue
            val episodes = runCatching { gson.fromJson(body, TmdbSeasonResponse::class.java) }
                .getOrNull()?.episodes.orEmpty()
                .sortedBy { it.episodeNumber }
            for (ep in episodes) {
                if (global > episodeCount) break
                result[global] = TmdbEpisodeInfo(
                    episodeId = global,
                    name = ep.name.orEmpty().trim(),
                    overview = ep.overview.orEmpty().trim(),
                    stillUrl = TmdbImage.still(ep.stillPath),
                    airDate = ep.airDate.orEmpty(),
                    runtimeMinutes = ep.runtime ?: 0
                )
                global++
            }
        }
        val map: Map<Int, TmdbEpisodeInfo> = result.toMap()
        episodeCache.put(key, map)
        return map
    }
}
