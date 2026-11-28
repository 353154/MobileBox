package com.damon.mobilebox.data.tmdb

import android.os.SystemClock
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

    @Volatile
    private var trendingAt = 0L

    @Volatile
    private var trendingRegionKey = ""

    @Volatile
    private var trendingList: List<TmdbMeta> = emptyList()

    /**
     * 首页 Hero 轮播：对齐 Rex，直接拉取 TMDB 今日趋势 (`/3/trending/all/day`)，
     * 为空时降级为本周趋势 (`/3/trending/all/week`)，保证每日动态更新。
     *
     * 只留有 `backdrop_path` 的条目（优先同时有 `overview`），标题去重。
     */
    suspend fun trending(limit: Int = 8, force: Boolean = false): List<TmdbMeta> {
        val regionKey = TmdbRegionParams.current().name
        if (!force &&
            trendingRegionKey == regionKey &&
            trendingList.isNotEmpty() &&
            SystemClock.elapsedRealtime() - trendingAt < TRENDING_TTL_MS
        ) {
            return trendingList.take(limit)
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
        val items = (withOverview + withoutOverview)
            .distinctBy { it.displayTitle.trim() }
            .take(limit)
            .map { item ->
                val type = item.mediaType ?: "movie"
                TmdbMeta(
                    tmdbId = item.id,
                    mediaType = type,
                    title = item.displayTitle.trim(),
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
        if (items.isNotEmpty()) {
            items.forEach { TmdbMetaIndex.remember(it) }
            trendingList = items
            trendingRegionKey = regionKey
            trendingAt = SystemClock.elapsedRealtime()
            android.util.Log.d("MB-TMDB", "trending($regionKey) -> ${items.size} items")
        }
        return items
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
        return (primary + global).distinctBy { "${it.mediaType}:${it.tmdbId}" }.take(limit)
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
        return (primary + global).distinctBy { "${it.mediaType}:${it.tmdbId}" }.take(limit)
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
        merged.distinctBy { "${it.mediaType}:${it.tmdbId}" }.take(limit)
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
