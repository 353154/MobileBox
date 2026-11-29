package com.damon.mobilebox.data.tmdb

import com.google.gson.Gson

/**
 * 「列表接口 → TmdbMeta」的解析与缓存：首页横滑行、分类行用的 [list]，展开页无限下拉用的 [listPaged]。
 *
 * 为什么单独成文件：这两个函数不含任何业务判断（哪个接口、什么排序），只负责把
 * `/3/discover/…`、`/3/movie/now_playing` 这类返回统一裁成海报卡片，并在
 * [list] 上挂一层短缓存。首页行、分类页、展开页都从这里取数据，
 * 放回 `TmdbRepository` 里就会和「这一行是热映还是综艺」的选择逻辑混在一起。
 */
internal object TmdbListFeed {

    /**
     * 首页行与热门人物共用的新鲜度口径（30 分钟）。
     * 两处共用一个常量：它们看的是同一批「最近热门」数据，改一处忘一处会导致同一屏里两种时效。
     */
    const val ROW_TTL_MS = 30L * 60 * 1000

    /**
     * 30 分钟内最多记住多少行。
     *
     * 不是拍脑袋：搜索页筛选是 11 个类型 × 8 个年份（含「不限」）= 88 种组合，加上首页四行与
     * 常用分类行，一次会话里真正会被来回切换的不会超过这个数。设得再大只是让内存跟着涨；
     * 设得更小则用户来回切筛选时反复走网络 —— 而后者是缓存本来要解决的问题。
     */
    private const val MAX_ROWS = 96

    /** 以「路径 + limit + 全部 query」为 key 的 30 分钟内存缓存，过期即清，超出上限按最久未用淘汰。 */
    private val rowCache = TmdbRowCache(ROW_TTL_MS, MAX_ROWS)

    private val gson = Gson()

    /**
     * 首页横滑行数据：TMDB 现成的榜单接口（正在热映 / 正在播出 / 高分佳作）。
     *
     * 与 [TmdbRepository.trending] 的差别：这里**必须有竖版海报**（横滑是海报墙，缺图的卡片会露出空槽），
     * 简介允许为空（卡片不展示简介）。失败时返回上一次的缓存而不是空列表，
     * 免得一次网络抖动把整屏内容清空。
     */
    suspend fun list(
        path: String,
        mediaType: String,
        limit: Int,
        force: Boolean,
        /**
         * 额外 query。分类页的 `discover` 要用 `with_genres` / `sort_by`，其余接口传空。
         * **必须进缓存 key**，否则「动作」和「喜剧」会共用同一份缓存。
         */
        extra: Map<String, String> = emptyMap()
    ): List<TmdbMeta> {
        val key = buildString {
            append(path).append('|').append(limit)
            extra.toSortedMap().forEach { (k, v) -> append('|').append(k).append('=').append(v) }
        }
        if (!force) {
            rowCache.get(key)?.let { return it }
        }
        val params = mapOf("language" to LANGUAGE, "page" to "1") + extra
        val body = TmdbTransport.request(path, params)
            ?: return rowCache.getLastKnown(key).orEmpty()
        val parsed = runCatching { gson.fromJson(body, TmdbSearchResponse::class.java) }.getOrNull()
        val items = parsed?.results.orEmpty()
            .filter { it.id > 0 && !it.posterPath.isNullOrBlank() }
            .mapNotNull { item ->
                val title = item.displayTitle.trim()
                if (title.isEmpty()) return@mapNotNull null
                TmdbMeta(
                    tmdbId = item.id,
                    mediaType = item.mediaType ?: mediaType,
                    title = title,
                    overview = item.overview.orEmpty().trim(),
                    voteAverage = item.voteAverage ?: 0.0,
                    voteCount = item.voteCount ?: 0,
                    year = item.yearText,
                    releaseDate = item.dateText,
                    genres = TmdbGenreZh.fromIds(item.genreIds),
                    posterUrl = TmdbImage.poster(item.posterPath),
                    backdropUrl = TmdbImage.backdrop(item.backdropPath),
                    updatedAt = System.currentTimeMillis()
                )
            }
            .distinctBy { it.title }
            .take(limit)
        if (items.isNotEmpty()) {
            items.forEach { TmdbMetaIndex.remember(it) }
            rowCache.put(key, items)
        }
        return items
    }

    /**
     * 按页拉取 TMDB 列表并返回是否还有下一页（供所有展开页无限下拉加载使用）。
     */
    suspend fun listPaged(
        path: String,
        mediaType: String,
        page: Int,
        extra: Map<String, String> = emptyMap()
    ): TmdbPageResult<TmdbMeta> {
        val params = mapOf("language" to LANGUAGE) + extra + ("page" to page.toString())
        val body = TmdbTransport.request(path, params) ?: return TmdbPageResult(emptyList(), false)
        val parsed = runCatching { gson.fromJson(body, TmdbSearchResponse::class.java) }.getOrNull()
            ?: return TmdbPageResult(emptyList(), false)
        val rawResults = parsed.results.orEmpty()
        val items = rawResults
            .filter { it.id > 0 && !it.posterPath.isNullOrBlank() }
            .mapNotNull { item ->
                val title = item.displayTitle.trim()
                if (title.isEmpty()) return@mapNotNull null
                TmdbMeta(
                    tmdbId = item.id,
                    mediaType = item.mediaType ?: mediaType,
                    title = title,
                    overview = item.overview.orEmpty().trim(),
                    voteAverage = item.voteAverage ?: 0.0,
                    voteCount = item.voteCount ?: 0,
                    year = item.yearText,
                    releaseDate = item.dateText,
                    genres = TmdbGenreZh.fromIds(item.genreIds),
                    posterUrl = TmdbImage.poster(item.posterPath),
                    backdropUrl = TmdbImage.backdrop(item.backdropPath),
                    updatedAt = System.currentTimeMillis()
                )
            }
            .distinctBy { "${it.mediaType}:${it.tmdbId}" }
        items.forEach { TmdbMetaIndex.remember(it) }
        val totalPages = parsed.totalPages.coerceAtMost(500)
        val hasMore = page < totalPages && rawResults.isNotEmpty()
        return TmdbPageResult(items, hasMore)
    }
}
