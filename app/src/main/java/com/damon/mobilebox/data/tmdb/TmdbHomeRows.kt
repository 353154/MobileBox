package com.damon.mobilebox.data.tmdb

import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 首页要的几份内容：Hero 轮播（[trending]）与横滑榜单（[nowPlaying]、[onTheAir]、[topRated] …）。
 *
 * 为什么单独成文件：这一层回答的是「首页这一行该打哪个接口、带哪些筛选、留几条」，
 * 都是产品口径；请求怎么发在 [TmdbTransport]，响应怎么裁成卡片在 [TmdbListFeed]，
 * 缓存与索引在 [TmdbMetaIndex]。三者混在一个 object 里时，调一条榜单要跨着读三段互不相干的代码。
 */
internal object TmdbHomeRows {

    private val gson = Gson()

    // ---------------- 首页轮播 ----------------

    private const val TRENDING_TTL_MS = 60L * 60 * 1000

    /**
     * 轮播缓存：key 是地区，域只有九个。
     *
     * 原先这里是三个 `@Volatile` 字段（时间戳、地区、列表）拼成的一份「单槽缓存」——
     * 只能记住一个地区，切地区就把上一份扔掉。改成按地区索引的缓存后，三个字段一起消失。
     */
    private val trendingCache = TmdbMemoryCache<List<TmdbMeta>>(TRENDING_TTL_MS, 9)

    /**
     * 首页 Hero 轮播：对齐 Rex，直接拉取 TMDB 今日趋势 (`/3/trending/all/day`)，
     * 为空时降级为本周趋势 (`/3/trending/all/week`)，保证每日动态更新。
     *
     * 只留有 `backdrop_path` 的条目（优先同时有 `overview`），标题去重。
     *
     * **失败时返回空表，不回退上一次的缓存**——与 [TmdbListFeed.list] 相反。这个差异是刻意的，
     * 不是漏改（D-13 的第二半在此结案）：唯一调用方 `TmdbHomeContent` 手上有 `heroEntries`，
     * 空结果不覆盖当前轮播（`if (trending.isNotEmpty())`），全挂时先保留磁盘快照，
     * 连快照都没有才用 `heroFallback` 拿「正在热映」顶上，最后才落到错误空态。
     * 而 `list()` 服务的是分类页、各展开页与首页榜单，那些地方没有这套逐字段的兜底，
     * 所以它必须自己回退。两层各兜一次不会改变任何可见行为，只会多一条要同时维护的路径。
     */
    suspend fun trending(limit: Int = 8, force: Boolean = false): List<TmdbMeta> {
        val regionKey = TmdbRegionParams.current().name
        // 空列表不会进缓存（见下方 put 的条件），所以命中即非空。
        if (!force) {
            trendingCache.get(regionKey)?.let { return it.take(limit) }
        }
        val dayBody = TmdbTransport.request("/3/trending/all/day", mapOf("language" to LANGUAGE))
        val dayParsed = dayBody?.let {
            runCatching { gson.fromJson(it, TmdbSearchResponse::class.java) }.getOrNull()
        }?.results.orEmpty()

        val rawCandidates = if (dayParsed.isNotEmpty()) {
            dayParsed
        } else {
            val fallbackBody = TmdbTransport.request("/3/trending/all/week", mapOf("language" to LANGUAGE))
            fallbackBody?.let {
                runCatching { gson.fromJson(it, TmdbSearchResponse::class.java) }.getOrNull()
            }?.results.orEmpty()
        }

        val withOverview = rawCandidates.filter { item ->
            item.id > 0 &&
                (item.mediaType == "movie" || item.mediaType == "tv") &&
                !item.backdropPath.isNullOrBlank() &&
                !item.overview.isNullOrBlank()
        }
        val withoutOverview = rawCandidates.filter { item ->
            item.id > 0 &&
                (item.mediaType == "movie" || item.mediaType == "tv") &&
                !item.backdropPath.isNullOrBlank() &&
                item.overview.isNullOrBlank()
        }
        // 缓存**全量**候选，裁剪留给出口（take(limit)）：缓存里存的是裁过的结果，
        // 换一个 limit 再取就只能拿到上一次裁剩的那几条 —— 这正是 D-13 的另一半。
        val items = (withOverview + withoutOverview)
            .distinctBy { it.displayTitle.trim() }
            .map { item -> item.toTmdbMeta("movie") }
        if (items.isNotEmpty()) {
            items.forEach { TmdbMetaIndex.remember(it) }
            trendingCache.put(regionKey, items)
            android.util.Log.d("MB-TMDB", "trending($regionKey) -> ${items.size} items, take $limit")
        }
        return items.take(limit)
    }

    // ---------------- 首页横滑榜单 ----------------

    /** 正在热映：对齐 Rex，调用 TMDB `/3/movie/now_playing`。 */
    suspend fun nowPlaying(limit: Int = 14, force: Boolean = false): List<TmdbMeta> =
        TmdbListFeed.list(
            path = "/3/movie/now_playing",
            mediaType = "movie",
            limit = limit,
            force = force
        )

    /** 正在播出：对齐 Rex，调用 TMDB `/3/tv/on_the_air`。 */
    suspend fun onTheAir(limit: Int = 14, force: Boolean = false): List<TmdbMeta> =
        TmdbListFeed.list(
            path = "/3/tv/on_the_air",
            mediaType = "tv",
            limit = limit,
            force = force
        )

    /** 高分电影（按当前 TMDB 数据来源语言拉取高分电影，不足 15 部时自动补齐全球高分经典供海报墙展示）。 */
    suspend fun topRated(limit: Int = 18, force: Boolean = false): List<TmdbMeta> {
        val primary = TmdbListFeed.list(
            path = "/3/discover/movie",
            mediaType = "movie",
            limit = limit,
            force = force,
            extra = mapOf(
                "sort_by" to "vote_average.desc",
                "vote_count.gte" to "25",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        ).ifEmpty {
            TmdbListFeed.list(
                path = "/3/discover/movie",
                mediaType = "movie",
                limit = limit,
                force = force,
                extra = mapOf(
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "3",
                    "include_adult" to "false"
                ) + TmdbRegionParams.params()
            )
        }
        if (primary.size >= 15) return primary.take(limit)
        val global = TmdbListFeed.list(
            path = "/3/movie/top_rated",
            mediaType = "movie",
            limit = limit,
            force = force
        )
        return (primary + global).distinctBy { it.key }.take(limit)
    }

    /** 高分剧集（按当前 TMDB 数据来源语言拉取高分剧集，不足 15 部时自动补齐全球高分剧集供海报墙展示）。 */
    suspend fun topRatedTv(limit: Int = 18, force: Boolean = false): List<TmdbMeta> {
        val primary = TmdbListFeed.list(
            path = "/3/discover/tv",
            mediaType = "tv",
            limit = limit,
            force = force,
            extra = mapOf(
                "sort_by" to "vote_average.desc",
                "vote_count.gte" to "15",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        ).ifEmpty {
            TmdbListFeed.list(
                path = "/3/discover/tv",
                mediaType = "tv",
                limit = limit,
                force = force,
                extra = mapOf(
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "3",
                    "include_adult" to "false"
                ) + TmdbRegionParams.params()
            )
        }
        if (primary.size >= 15) return primary.take(limit)
        val global = TmdbListFeed.list(
            path = "/3/tv/top_rated",
            mediaType = "tv",
            limit = limit,
            force = force
        )
        return (primary + global).distinctBy { it.key }.take(limit)
    }

    /** 本周趋势（横向 16:9 卡片列表与更多展开页，融合当前语言的剧集与电影热门趋势）。 */
    suspend fun trendingWeek(limit: Int = 18, force: Boolean = false): List<TmdbMeta> = coroutineScope {
        val regionParams = TmdbRegionParams.params()
        val tvTask = async {
            TmdbListFeed.list(
                path = "/3/discover/tv",
                mediaType = "tv",
                limit = limit,
                force = force,
                extra = mapOf(
                    "sort_by" to "popularity.desc",
                    "include_adult" to "false"
                ) + regionParams
            )
        }
        val movieTask = async {
            TmdbListFeed.list(
                path = "/3/discover/movie",
                mediaType = "movie",
                limit = limit,
                force = force,
                extra = mapOf(
                    "sort_by" to "popularity.desc",
                    "include_adult" to "false"
                ) + regionParams
            )
        }
        val tvList = tvTask.await()
        val movieList = movieTask.await()
        val merged = mutableListOf<TmdbMeta>()
        val maxLen = maxOf(tvList.size, movieList.size)
        for (i in 0 until maxLen) {
            if (i < tvList.size) merged.add(tvList[i])
            if (i < movieList.size) merged.add(movieList[i])
        }
        merged.distinctBy { it.key }.take(limit)
    }

    /** 近一月 · 热门综艺（真人秀 10764 / 脱口秀 10767，跟随当前 TMDB 数据来源语言）。 */
    suspend fun recentHotVariety(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbListFeed.list(
            path = "/3/discover/tv",
            mediaType = "tv",
            limit = limit,
            force = force,
            extra = mapOf(
                "with_genres" to "10764|10767",
                "sort_by" to "popularity.desc",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        ).ifEmpty {
            TmdbListFeed.list(
                path = "/3/discover/tv",
                mediaType = "tv",
                limit = limit,
                force = force,
                extra = mapOf(
                    "with_genres" to "10764|10767",
                    "sort_by" to "popularity.desc",
                    "include_adult" to "false"
                )
            )
        }

    /** 近一月 · 热门剧集（排除综艺与动画，取当前数据来源语言的热播剧集）。 */
    suspend fun recentHotTv(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbListFeed.list(
            path = "/3/discover/tv",
            mediaType = "tv",
            limit = limit,
            force = force,
            extra = mapOf(
                "without_genres" to "10764,10767,16",
                "sort_by" to "popularity.desc",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        )

    /** 备受欢迎电影（取当前数据来源语言最受关注的电影）。 */
    suspend fun popularMovies(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbListFeed.list(
            path = "/3/discover/movie",
            mediaType = "movie",
            limit = limit,
            force = force,
            extra = mapOf(
                "sort_by" to "popularity.desc",
                "vote_count.gte" to "5",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        )
}
