package com.damon.mobilebox.data.tmdb

import com.damon.mobilebox.core.text.TitleNormalizer
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 搜索：详情页刮削用的三轮匹配（[enrich]）、搜索页的影视搜索（[searchCatalog]）与人物搜索（[searchPeople]）。
 *
 * 为什么单独成文件：三者都是「拿一句话去 TMDB 换条目」，共用同一套打分与降级口径
 * （[TmdbMatcher] 分数不足就不算命中、网络失败不写负缓存）。它们和首页/分类的
 * 「按榜单拉片」是相反方向的查询：那边是接口指定的列表，这边是关键词。
 *
 * 结果类型 [TmdbRepository.TmdbSearchCatalogResult] 属于对外契约，定义留在门面文件里；
 * 这里只负责产出它。
 */
internal object TmdbSearch {

    private val gson = Gson()

    /**
     * 刮削编排：缓存 → 搜索 → 详情 → 熔断降级。
     *
     * 降级顺序由配置决定，但**任何一条路线失败都不会抛给 UI**：详情页拿不到就保持订阅源
     * 数据，不弹错误、不显示空态。刮削是增强，不是功能依赖。
     */
    suspend fun enrich(
        title: String,
        yearText: String,
        typeHint: String,
        subtitle: String = ""
    ): TmdbMeta? {
        val query = TitleNormalizer.normalize(title)
        if (query.length < 2) return null
        val year = TitleNormalizer.extractYear(yearText)
        val type = TmdbMatcher.guessType(typeHint, subtitle)

        val primaryKey = queryKey(query, year, type)
        android.util.Log.d(
            "MB-TMDB",
            "enrich title=$title year=$yearText type=$type query=$query"
        )
        TmdbCache.get(primaryKey)?.let {
            android.util.Log.d("MB-TMDB", "cache hit id=${it.tmdbId} score=${it.score}")
            return it
        }
        if (TmdbCache.isMiss(primaryKey)) {
            android.util.Log.d("MB-TMDB", "negative cache hit $primaryKey")
            return null
        }

        when (val primary = searchOnce(query, year, type)) {
            is SearchOutcome.Found -> {
                android.util.Log.d("MB-TMDB", "matched($type) \"${primary.meta.title}\" id=${primary.meta.tmdbId}")
                return primary.meta
            }
            SearchOutcome.NetworkFailed -> {
                android.util.Log.w("MB-TMDB", "network failed, skip scraping (no negative cache)")
                return null
            }
            SearchOutcome.NoMatch -> Unit
        }

        // 第二轮：类型推断不可靠（「影视」「片库」这类分类名没有任何类型信息），换另一种类型补一次。
        val altType = if (type == "tv") "movie" else "tv"
        val altKey = queryKey(query, year, altType)
        TmdbCache.get(altKey)?.let {
            TmdbCache.put(primaryKey, it)
            return it
        }
        when (val alt = searchOnce(query, year, altType)) {
            is SearchOutcome.Found -> {
                TmdbCache.put(altKey, alt.meta)
                TmdbCache.put(primaryKey, alt.meta)
                return alt.meta
            }
            // 网络中断不记负缓存：联网后应重试，而不是 7 天内都当作没有这部片。
            SearchOutcome.NetworkFailed -> return null
            SearchOutcome.NoMatch -> Unit
        }

        // 第三轮：不限类型的全域搜索。前两轮皆空时，原因往往不是「TMDB 没有这部」，
        // 而是类型判错 —— 综艺、纪录片在源里常被分到电影类，multi 不做类型约束能救回来。
        val multiKey = queryKey(query, year, "multi")
        TmdbCache.get(multiKey)?.let {
            TmdbCache.put(primaryKey, it)
            return it
        }
        return when (val m = searchOnce(query, year, "multi")) {
            is SearchOutcome.Found -> {
                TmdbCache.put(multiKey, m.meta)
                TmdbCache.put(primaryKey, m.meta)
                m.meta
            }
            SearchOutcome.NetworkFailed -> null
            SearchOutcome.NoMatch -> {
                TmdbCache.putMiss(primaryKey)
                TmdbCache.putMiss(multiKey)
                android.util.Log.d("MB-TMDB", "no match in tv/movie/multi: \"$query\"")
                null
            }
        }
    }

    /**
     * 搜索页专用 TMDB 影视搜索：并发检索电影（`/3/search/movie`）与剧集（`/3/search/tv`），
     * 并在 TMDB 未配置、凭据失效或网络不可达时返回明确的 [TmdbRepository.TmdbSearchCatalogResult.Unavailable] 提示。
     */
    suspend fun searchCatalog(keyword: String): TmdbRepository.TmdbSearchCatalogResult {
        val word = keyword.trim()
        if (word.isEmpty()) return TmdbRepository.TmdbSearchCatalogResult.Success(emptyList(), emptyList())
        if (!TmdbConfig.isConfigured) {
            return TmdbRepository.TmdbSearchCatalogResult.Unavailable("TMDB 服务不可用：尚未配置 TMDB 访问凭据（Token）")
        }
        if (TmdbConfig.tokenInvalid) {
            return TmdbRepository.TmdbSearchCatalogResult.Unavailable("TMDB 服务不可用：当前 TMDB 访问凭据（Token）已失效或被拒绝")
        }

        val (movieBody, tvBody) = coroutineScope {
            val movieDeferred = async {
                TmdbTransport.request(
                    "/3/search/movie",
                    mapOf(
                        "language" to LANGUAGE,
                        "query" to word,
                        "include_adult" to "false",
                        "page" to "1"
                    )
                )
            }
            val tvDeferred = async {
                TmdbTransport.request(
                    "/3/search/tv",
                    mapOf(
                        "language" to LANGUAGE,
                        "query" to word,
                        "include_adult" to "false",
                        "page" to "1"
                    )
                )
            }
            movieDeferred.await() to tvDeferred.await()
        }

        if (movieBody == null && tvBody == null) {
            return TmdbRepository.TmdbSearchCatalogResult.Unavailable(
                "TMDB 服务当前不可用：网络连接超时或无法访问 TMDB 接口，请检查网络或切换至「配置数据源」搜索"
            )
        }

        fun mapSearchItems(body: String?, mediaType: String): List<TmdbMeta> {
            val items = body?.let {
                runCatching { gson.fromJson(it, TmdbSearchResponse::class.java) }.getOrNull()
            }?.results.orEmpty()
            return items
                .filter { it.id > 0 && it.displayTitle.isNotBlank() }
                .sortedWith(
                    compareByDescending<TmdbSearchItem> { it.displayTitle.trim() == word }
                        .thenByDescending { !it.posterPath.isNullOrBlank() }
                        .thenByDescending { it.popularity ?: 0.0 }
                )
                .map { item ->
                    TmdbMetaIndex.remember(
                        TmdbMeta(
                            tmdbId = item.id,
                            mediaType = mediaType,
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
                    )
                }
        }

        return TmdbRepository.TmdbSearchCatalogResult.Success(
            movies = mapSearchItems(movieBody, "movie"),
            tvShows = mapSearchItems(tvBody, "tv")
        )
    }

    /** 搜索人物/演员列表（`/3/search/person`）。 */
    suspend fun searchPeople(keyword: String, limit: Int = 12): List<TmdbPerson> {
        val word = keyword.trim()
        if (word.isEmpty() || !TmdbConfig.isConfigured || TmdbConfig.tokenInvalid) return emptyList()
        val body = TmdbTransport.request(
            "/3/search/person",
            mapOf(
                "language" to LANGUAGE,
                "query" to word,
                "include_adult" to "false",
                "page" to "1"
            )
        ) ?: return emptyList()
        val parsed = runCatching { gson.fromJson(body, TmdbPersonSearchResponse::class.java) }.getOrNull()
        return parsed?.results.orEmpty()
            .filter { it.id > 0 && !it.name.isNullOrBlank() }
            .sortedWith(
                compareByDescending<TmdbPersonSearchItem> {
                    it.name?.trim().equals(word, ignoreCase = true)
                }
                    .thenByDescending { !it.profilePath.isNullOrBlank() }
                    .thenByDescending { it.popularity ?: 0.0 }
            )
            .take(limit)
            .map { item ->
                val dept = when (item.department) {
                    "Acting" -> "演员"
                    "Directing" -> "导演"
                    "Writing" -> "编剧"
                    else -> "影人"
                }
                TmdbPerson(
                    name = item.name?.trim().orEmpty(),
                    role = dept,
                    profileUrl = TmdbImage.profile(item.profilePath),
                    personId = item.id
                )
            }
    }

    // ---------------- 搜索 ----------------

    private sealed class SearchOutcome {
        data class Found(val meta: TmdbMeta) : SearchOutcome()
        data object NoMatch : SearchOutcome()
        data object NetworkFailed : SearchOutcome()
    }

    private fun queryKey(query: String, year: Int?, type: String) = "$query|${year ?: 0}|$type"

    private suspend fun searchOnce(
        query: String,
        year: Int?,
        type: String
    ): SearchOutcome {
        val params = mutableMapOf(
            "query" to query,
            "language" to LANGUAGE,
            "include_adult" to "false"
        )
        // 故意不传 year / first_air_date_year：TMDB 的年份过滤是精确匹配，
        // 而源标注的年份（「更新至2026」「2025」）与 TMDB 首播年经常差 1~2 年，
        // 一旦不符就直接返回空数组 —— 实测「你好时光」带 2026 是 0 条、不带年份立刻命中。
        // 年份改由 TmdbMatcher.score 参与打分，这里只负责把候选捞回来。

        val path = if (type == "multi") "/3/search/multi" else "/3/search/$type"
        val body = TmdbTransport.request(path, params) ?: return SearchOutcome.NetworkFailed
        val parsed = runCatching { gson.fromJson(body, TmdbSearchResponse::class.java) }
            .getOrNull() ?: return SearchOutcome.NoMatch
        val candidates = parsed.results.orEmpty()
            .filter { it.id > 0 && it.mediaType != "person" }
        if (candidates.isEmpty()) return SearchOutcome.NoMatch

        val best = candidates.maxByOrNull { TmdbMatcher.score(query, year, it) }
            ?: return SearchOutcome.NoMatch
        val score = TmdbMatcher.score(query, year, best)
        android.util.Log.d(
            "MB-TMDB",
            "search $type \"$query\" -> ${candidates.size} candidates, best=\"${best.displayTitle}\" id=${best.id} score=$score/${TmdbMatcher.ACCEPT_SCORE}"
        )
        if (score < TmdbMatcher.ACCEPT_SCORE) return SearchOutcome.NoMatch

        // 全域搜索（/search/multi）不区分 movie/tv，用条目自带的 media_type 决定详情该打哪个端点。
        val effectiveType = if (type == "multi") (best.mediaType ?: "movie") else type

        // 搜索结果不含类型名（genres 只有 genre_ids），必须再打一次详情；
        // 详情失败不影响主流程，用搜索结果的字段兜底。
        val detail = TmdbDetailMeta.fetchDetail(best.id, effectiveType)

        return SearchOutcome.Found(
            TmdbMetaIndex.remember(
                TmdbMeta(
                    tmdbId = best.id,
                    mediaType = effectiveType,
                    title = best.displayTitle,
                    overview = detail?.overview?.takeIf { it.isNotBlank() }
                        ?: best.overview.orEmpty(),
                    voteAverage = detail?.voteAverage ?: best.voteAverage ?: 0.0,
                    voteCount = detail?.voteCount ?: best.voteCount ?: 0,
                    year = (detail?.releaseDate ?: detail?.firstAirDate).orEmpty().take(4)
                        .ifBlank { best.yearText },
                    genres = detail?.genres.orEmpty()
                        .mapNotNull { TmdbGenreZh.of(it.name).takeIf(String::isNotBlank) },
                    posterUrl = TmdbImage.poster(detail?.posterPath ?: best.posterPath),
                    backdropUrl = TmdbImage.backdrop(detail?.backdropPath ?: best.backdropPath),
                    cast = TmdbDetailMeta.pickCast(detail),
                    stills = TmdbDetailMeta.pickStills(detail),
                    score = score,
                    updatedAt = System.currentTimeMillis()
                )
            )
        )
    }
}
