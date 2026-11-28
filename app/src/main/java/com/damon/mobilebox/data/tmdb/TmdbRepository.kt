package com.damon.mobilebox.data.tmdb

import android.content.Context
import com.damon.mobilebox.data.settings.TmdbRegionFilter

/**
 * 刮削编排：缓存 → 搜索 → 详情 → 熔断降级。
 *
 * 降级顺序由配置决定，但**任何一条路线失败都不会抛给 UI**：详情页拿不到就保持订阅源
 * 数据，不弹错误、不显示空态。刮削是增强，不是功能依赖。
 *
 * ---
 *
 * 本文件是 TMDB 元数据的**门面**：调用方（首页、搜索页、详情页、人物页、设置页）仍然只认
 * `TmdbRepository.xxx`，生命周期与凭据变更也由这里统一接。实现按职责分在下面几个文件里，
 * 每个动作的「为什么」注释都跟着实现走：
 *
 * - [TmdbTransport]：路线顺序与熔断冷却（一次请求怎么发）；
 * - [TmdbRegionParams]：地区设置 ↔ 请求参数、请求语言；
 * - [TmdbMetaIndex]：进程内条目索引（[peek] 与 [TmdbListFeed] 等写入的那一份）；
 * - [TmdbListFeed]：列表接口 → 海报卡片的解析与 30 分钟缓存；
 * - [TmdbHomeRows]：首页轮播与三行榜单；
 * - [TmdbBrowse]：类型表、按类型拉片、展开页分页；
 * - [TmdbSearch]：刮削匹配、搜索页影视与人物搜索；
 * - [TmdbPeople]：热门人物与作品年表；
 * - [TmdbDetailMeta]：详情条目本体（主详情 + 演职员 + 剧照 + logo 落位）；
 * - [TmdbDetailExtras]：详情页附加块（相关作品 / 预告片 / 分集）；
 * - [TmdbLogos]：片名透明 PNG 的挑选与按 id 补查。
 *
 * 这里只做委托，不重写任何逻辑；要改行为请改对应文件。
 */
object TmdbRepository {

    fun init(context: Context) {
        TmdbCache.init(context)
        HomeCache.init(context)
    }

    /** 是否存在编译期内置的默认 TMDB Key。 */
    fun hasBuiltInKey(): Boolean = TmdbConfig.hasDefaultToken

    /** 当用户在设置中修改或清空自定义 TMDB Key 时，立即重置失效标记与线路熔断冷却。 */
    fun onApiKeyChanged() {
        TmdbConfig.clearInvalid()
        TmdbTransport.resetCooldowns()
        if (!TmdbConfig.isConfigured) {
            HomeCache.clear()
        }
    }

    // ---------------- 对外入口 ----------------

    /** 见 [TmdbSearch.enrich]。 */
    suspend fun enrich(
        title: String,
        yearText: String,
        typeHint: String,
        subtitle: String = ""
    ): TmdbMeta? = TmdbSearch.enrich(title, yearText, typeHint, subtitle)

    /** TMDB 搜索页结果：区分「查询成功（含空列表）」与「TMDB 服务不可用（未配置/凭据失效/网络不可达）」。 */
    sealed interface TmdbSearchCatalogResult {
        data class Success(
            val movies: List<TmdbMeta>,
            val tvShows: List<TmdbMeta>
        ) : TmdbSearchCatalogResult

        data class Unavailable(val reason: String) : TmdbSearchCatalogResult
    }

    /** 检查 TMDB 服务基础配置是否可用。 */
    fun isServiceAvailable(): Boolean = TmdbConfig.isConfigured && !TmdbConfig.tokenInvalid

    /** 见 [TmdbSearch.searchCatalog]。 */
    suspend fun searchCatalog(keyword: String): TmdbSearchCatalogResult =
        TmdbSearch.searchCatalog(keyword)

    /** 当前全局生效的 TMDB 数据来源语言/地区（默认跟随系统语言）。 */
    fun activeRegion(): TmdbRegionFilter = TmdbRegionParams.current()

    // ---------------- 首页轮播 ----------------

    /** 见 [TmdbHomeRows.trending]。 */
    suspend fun trending(limit: Int = 8, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.trending(limit, force)

    // ---------------- 首页横滑榜单 ----------------

    /** 正在热映：对齐 Rex，调用 TMDB `/3/movie/now_playing`。 */
    suspend fun nowPlaying(limit: Int = 14, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.nowPlaying(limit, force)

    /** 正在播出：对齐 Rex，调用 TMDB `/3/tv/on_the_air`。 */
    suspend fun onTheAir(limit: Int = 14, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.onTheAir(limit, force)

    /** 见 [TmdbHomeRows.topRated]。 */
    suspend fun topRated(limit: Int = 18, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.topRated(limit, force)

    /** 见 [TmdbHomeRows.topRatedTv]。 */
    suspend fun topRatedTv(limit: Int = 18, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.topRatedTv(limit, force)

    /** 见 [TmdbHomeRows.trendingWeek]。 */
    suspend fun trendingWeek(limit: Int = 18, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.trendingWeek(limit, force)

    /** 见 [TmdbHomeRows.recentHotVariety]。 */
    suspend fun recentHotVariety(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.recentHotVariety(limit, force)

    /** 见 [TmdbHomeRows.recentHotTv]。 */
    suspend fun recentHotTv(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.recentHotTv(limit, force)

    /** 见 [TmdbHomeRows.popularMovies]。 */
    suspend fun popularMovies(limit: Int = 16, force: Boolean = false): List<TmdbMeta> =
        TmdbHomeRows.popularMovies(limit, force)

    // ---------------- 展开页分页 ----------------

    /** 见 [TmdbBrowse.fetchSectionPage]。 */
    suspend fun fetchSectionPage(
        sectionKey: String,
        region: TmdbRegionFilter,
        page: Int = 1
    ): TmdbPageResult<TmdbMeta> = TmdbBrowse.fetchSectionPage(sectionKey, region, page)

    /** 见 [TmdbBrowse.fetchGenrePage]。 */
    suspend fun fetchGenrePage(
        genreId: Int,
        sort: TmdbSortOption,
        page: Int = 1
    ): TmdbPageResult<TmdbMeta> = TmdbBrowse.fetchGenrePage(genreId, sort, page)

    /** 见 [TmdbPeople.fetchPeoplePage]。 */
    suspend fun fetchPeoplePage(page: Int = 1): TmdbPageResult<TmdbPerson> =
        TmdbPeople.fetchPeoplePage(page)

    /** 见 [TmdbPeople.popularPeople]。 */
    suspend fun popularPeople(pages: Int = 1, force: Boolean = false): List<TmdbPerson> =
        TmdbPeople.popularPeople(pages, force)

    // ---------------- 分类页 ----------------

    /** 见 [TmdbBrowse.genres]。 */
    internal suspend fun genres(mediaType: String, force: Boolean = false): List<TmdbGenre> =
        TmdbBrowse.genres(mediaType, force)

    /** 见 [TmdbBrowse.discover]。 */
    suspend fun discover(
        mediaType: String,
        genreId: Int,
        limit: Int = 14,
        force: Boolean = false
    ): List<TmdbMeta> = TmdbBrowse.discover(mediaType, genreId, limit, force)

    /** 见 [TmdbBrowse.discoverFiltered]。 */
    suspend fun discoverFiltered(
        mediaType: String,
        genreId: Int? = null,
        year: String? = null,
        limit: Int = 14
    ): List<TmdbMeta> = TmdbBrowse.discoverFiltered(mediaType, genreId, year, limit)

    /** 见 [TmdbSearch.searchPeople]。 */
    suspend fun searchPeople(keyword: String, limit: Int = 12): List<TmdbPerson> =
        TmdbSearch.searchPeople(keyword, limit)

    // ---------------- 详情 ----------------

    /** 见 [TmdbMetaIndex.peek]。 */
    fun peek(mediaType: String, tmdbId: Int): TmdbMeta? = TmdbMetaIndex.peek(mediaType, tmdbId)

    /** 见 [TmdbDetailMeta.load]。 */
    suspend fun load(mediaType: String, tmdbId: Int): TmdbMeta? =
        TmdbDetailMeta.load(mediaType, tmdbId)

    /** 见 [TmdbLogos.logoOf]。 */
    suspend fun logoOf(meta: TmdbMeta): TmdbMeta = TmdbLogos.logoOf(meta)

    /** 见 [TmdbDetailExtras.relatedWorks]。 */
    suspend fun relatedWorks(mediaType: String, tmdbId: Int): List<TmdbRelatedWork> =
        TmdbDetailExtras.relatedWorks(mediaType, tmdbId)

    /** 见 [TmdbDetailExtras.videos]。 */
    suspend fun videos(mediaType: String, tmdbId: Int): List<TmdbVideo> =
        TmdbDetailExtras.videos(mediaType, tmdbId)

    /** 见 [TmdbDetailExtras.episodeInfos]。 */
    suspend fun episodeInfos(tmdbId: Int, episodeCount: Int): Map<Int, TmdbEpisodeInfo> =
        TmdbDetailExtras.episodeInfos(tmdbId, episodeCount)

    // ---------------- 人物 ----------------

    /** 见 [TmdbPeople.personProfile]。 */
    suspend fun personProfile(personId: Int, name: String): TmdbPersonProfile? =
        TmdbPeople.personProfile(personId, name)

    /** 见 [TmdbPeople.peekPerson]。 */
    fun peekPerson(personId: Int): TmdbPersonProfile? = TmdbPeople.peekPerson(personId)
}
