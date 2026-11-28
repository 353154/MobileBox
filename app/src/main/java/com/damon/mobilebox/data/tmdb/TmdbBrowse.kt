package com.damon.mobilebox.data.tmdb

import android.os.SystemClock
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.data.settings.TmdbRegionFilter
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 分类与展开页：类型表（[genres]）、按类型拉片（[discover]）、搜索页筛选（[discoverFiltered]），
 * 以及三列网格展开页的分页（[fetchSectionPage]、[fetchGenrePage]）。
 *
 * 为什么单独成文件：这一层是「浏览」——用户主动挑类型和排序；首页那几行是「推荐」，
 * 参数由产品定死在 [TmdbHomeRows] 里。两者的失败兜底也不一样：首页宁可给上一次的缓存，
 * 这里的第一页空结果会放宽票数门槛再打一次。混在一起时这两套兜底很容易被互相改坏。
 */
internal object TmdbBrowse {

    private val gson = Gson()

    // ---------------- 分类页：类型表 + 按类型拉片 ----------------

    private const val GENRE_TTL_MS = 24L * 60 * 60 * 1000

    private class GenreEntry(val at: Long, val items: List<TmdbGenre>)

    /** key = mediaType。类型表一天内不会变，24 小时够用；不需要淘汰。 */
    private val genreCache = java.util.concurrent.ConcurrentHashMap<String, GenreEntry>()

    /**
     * 类型表（动作 / 喜剧 / 科幻 …），走 `/3/genre/{movie|tv}/list?language=zh-CN`。
     *
     * 剧集有少数类型 TMDB 不给中文（`Sci-Fi & Fantasy` 之类），由 [TmdbGenreZh] 兜底翻译；
     * 不在映射表里的原样返回，宁可显示英文也不吞掉一行内容。
     *
     * 失败返回空表（不是上一次的缓存）：调用方据此显示「加载失败」，而不是给一屏空行。
     */
    suspend fun genres(mediaType: String, force: Boolean = false): List<TmdbGenre> {
        if (!force) {
            genreCache[mediaType]?.let {
                if (SystemClock.elapsedRealtime() - it.at < GENRE_TTL_MS) return it.items
            }
        }
        val body = TmdbTransport.request("/3/genre/$mediaType/list", mapOf("language" to LANGUAGE))
            ?: return genreCache[mediaType]?.items.orEmpty()
        val parsed = runCatching {
            gson.fromJson(body, TmdbGenreListResponse::class.java)
        }.getOrNull()
        val items = parsed?.genres.orEmpty().mapNotNull { g ->
            val name = TmdbGenreZh.of(g.name)
            if (g.id <= 0 || name.isEmpty()) null else TmdbGenre(g.id, name)
        }
        if (items.isNotEmpty()) {
            genreCache[mediaType] = GenreEntry(SystemClock.elapsedRealtime(), items)
        }
        return items
    }

    /**
     * 某个类型下的热门片：优先按当前 TMDB 数据来源语言拉取，不足时自动补齐全球同类型高热条目。
     */
    suspend fun discover(
        mediaType: String,
        genreId: Int,
        limit: Int = 14,
        force: Boolean = false
    ): List<TmdbMeta> {
        val regionItems = TmdbListFeed.list(
            path = "/3/discover/$mediaType",
            mediaType = mediaType,
            limit = limit,
            force = force,
            extra = mapOf(
                "with_genres" to genreId.toString(),
                "sort_by" to "popularity.desc",
                "vote_count.gte" to "5",
                "include_adult" to "false"
            ) + TmdbRegionParams.params()
        )
        if (regionItems.size >= limit.coerceAtMost(4)) return regionItems
        val globalItems = TmdbListFeed.list(
            path = "/3/discover/$mediaType",
            mediaType = mediaType,
            limit = limit,
            force = force,
            extra = mapOf(
                "with_genres" to genreId.toString(),
                "sort_by" to "popularity.desc",
                "vote_count.gte" to "50",
                "include_adult" to "false"
            )
        )
        return (regionItems + globalItems)
            .distinctBy { "${it.mediaType}:${it.tmdbId}" }
            .take(limit)
    }

    /** 搜索页筛选模式（Rex 逻辑）：按媒体类型 + 分类 + 年份拉取 discover 列表。 */
    suspend fun discoverFiltered(
        mediaType: String,
        genreId: Int? = null,
        year: String? = null,
        limit: Int = 14
    ): List<TmdbMeta> {
        val extra = buildMap {
            put("sort_by", "popularity.desc")
            put("include_adult", "false")
            if (genreId != null) put("with_genres", genreId.toString())
            if (!year.isNullOrBlank()) {
                when (year) {
                    "2020s" -> {
                        val keyFrom = if (mediaType == "tv") "first_air_date.gte" else "primary_release_date.gte"
                        val keyTo = if (mediaType == "tv") "first_air_date.lte" else "primary_release_date.lte"
                        put(keyFrom, "2020-01-01")
                        put(keyTo, "2029-12-31")
                    }
                    "2010s" -> {
                        val keyFrom = if (mediaType == "tv") "first_air_date.gte" else "primary_release_date.gte"
                        val keyTo = if (mediaType == "tv") "first_air_date.lte" else "primary_release_date.lte"
                        put(keyFrom, "2010-01-01")
                        put(keyTo, "2019-12-31")
                    }
                    "earlier" -> {
                        val keyTo = if (mediaType == "tv") "first_air_date.lte" else "primary_release_date.lte"
                        put(keyTo, "2009-12-31")
                    }
                    else -> {
                        val keyYear = if (mediaType == "tv") "first_air_date_year" else "primary_release_year"
                        put(keyYear, year)
                    }
                }
            }
        }
        return TmdbListFeed.list(
            path = "/3/discover/$mediaType",
            mediaType = mediaType,
            limit = limit,
            force = false,
            extra = extra
        )
    }

    /**
     * 榜单展开页（三列网格）专用的地区/语言过滤分页请求。
     * 当 [region] 为 [TmdbRegionFilter.FOLLOW] 时，自动使用设置中配置的 TMDB 数据来源语言（默认系统语言）。
     */
    suspend fun fetchSectionPage(
        sectionKey: String,
        region: TmdbRegionFilter,
        page: Int = 1
    ): TmdbPageResult<TmdbMeta> {
        val regionParams = region.queryParams(PlaybackSettings.prefs.tmdbLanguage)
        if (sectionKey == "weekly_trend") {
            return coroutineScope {
                val tvTask = async {
                    TmdbListFeed.listPaged(
                        path = "/3/discover/tv",
                        mediaType = "tv",
                        page = page,
                        extra = mapOf("sort_by" to "popularity.desc", "include_adult" to "false") + regionParams
                    )
                }
                val movieTask = async {
                    TmdbListFeed.listPaged(
                        path = "/3/discover/movie",
                        mediaType = "movie",
                        page = page,
                        extra = mapOf("sort_by" to "popularity.desc", "include_adult" to "false") + regionParams
                    )
                }
                val tvRes = tvTask.await()
                val movieRes = movieTask.await()
                val merged = mutableListOf<TmdbMeta>()
                val maxLen = maxOf(tvRes.items.size, movieRes.items.size)
                for (i in 0 until maxLen) {
                    if (i < tvRes.items.size) merged.add(tvRes.items[i])
                    if (i < movieRes.items.size) merged.add(movieRes.items[i])
                }
                TmdbPageResult(
                    items = merged.distinctBy { "${it.mediaType}:${it.tmdbId}" },
                    hasMore = tvRes.hasMore || movieRes.hasMore
                )
            }
        }

        val (path, mediaType, baseExtra) = when (sectionKey) {
            "variety" -> Triple(
                "/3/discover/tv",
                "tv",
                mapOf(
                    "with_genres" to "10764|10767",
                    "sort_by" to "popularity.desc",
                    "include_adult" to "false"
                )
            )
            "hot_tv" -> Triple(
                "/3/discover/tv",
                "tv",
                mapOf(
                    "without_genres" to "10764,10767,16",
                    "sort_by" to "popularity.desc",
                    "include_adult" to "false"
                )
            )
            "popular_movie", "hot" -> Triple(
                "/3/discover/movie",
                "movie",
                mapOf(
                    "sort_by" to "popularity.desc",
                    "vote_count.gte" to "5",
                    "include_adult" to "false"
                )
            )
            "airing" -> Triple(
                "/3/discover/tv",
                "tv",
                mapOf("sort_by" to "popularity.desc", "include_adult" to "false")
            )
            "top_tv" -> Triple(
                "/3/discover/tv",
                "tv",
                mapOf(
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "10",
                    "include_adult" to "false"
                )
            )
            "top", "top_movie" -> Triple(
                "/3/discover/movie",
                "movie",
                mapOf(
                    "sort_by" to "vote_average.desc",
                    "vote_count.gte" to "20",
                    "include_adult" to "false"
                )
            )
            else -> Triple(
                "/3/discover/movie",
                "movie",
                mapOf("sort_by" to "popularity.desc", "include_adult" to "false")
            )
        }

        val primary = TmdbListFeed.listPaged(path, mediaType, page, baseExtra + regionParams)
        if (primary.items.isNotEmpty() || page > 1) return primary
        // 若某小语种第 1 页为空（如高分投票门槛过高），放宽票数门槛再试一次
        val relaxedExtra = baseExtra + ("vote_count.gte" to "2") + regionParams
        return TmdbListFeed.listPaged(path, mediaType, page, relaxedExtra)
    }

    /**
     * 分类浏览展开页（三列网格）专用的按类型 + 排序选项分页请求。
     */
    suspend fun fetchGenrePage(
        genreId: Int,
        sort: TmdbSortOption,
        page: Int = 1
    ): TmdbPageResult<TmdbMeta> {
        val minVotes = when (sort) {
            TmdbSortOption.VOTE_AVERAGE_DESC -> "20"
            TmdbSortOption.DATE_ASC -> "5"
            else -> "2"
        }
        val globalExtra = mapOf(
            "with_genres" to genreId.toString(),
            "sort_by" to sort.sortBy,
            "vote_count.gte" to minVotes,
            "include_adult" to "false"
        )
        val regionExtra = globalExtra + TmdbRegionParams.params()
        val regionPage = TmdbListFeed.listPaged("/3/discover/movie", "movie", page, regionExtra)
        if (regionPage.items.size >= 6 || regionPage.hasMore) {
            return regionPage
        }
        // 当某分类在当前单一语言下条目较少（如西部片在中文/泰文下不足一页）时，自动衔接全球同类型分页数据
        val globalPage = TmdbListFeed.listPaged("/3/discover/movie", "movie", page, globalExtra)
        val combined = (regionPage.items + globalPage.items).distinctBy { "${it.mediaType}:${it.tmdbId}" }
        return TmdbPageResult(combined, globalPage.hasMore)
    }
}
