package com.damon.mobilebox.ui.navigation

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * 全应用路由的唯一权威来源（Single Source of Truth）。
 *
 * 为什么要有这个文件：改造前每处跳转都自己拼字符串、自己 `URLEncoder.encode` 两次、
 * 每个 composable 自己 `URLDecoder.decode` 三次，同一条 `detail/tmdb/{type}/{tmdbId}`
 * 在 `AppNavigation.kt` 里被手写了 6 遍。加一个路由参数要改十几处，且漏一处就静默丢参数。
 *
 * 分工：
 * - 本文件只管**字符串层**——模板、路径构造、编解码。刻意不依赖 Android/Navigation，
 *   因此可以在 JVM 单测里直接验证（见 `RoutesTest`）。
 * - 参数声明与类型化读取在 [NavArgs]；NavHost 只与那两者打交道。
 *
 * 约束（RULES R10）：`navigate(` 的目标字符串只能来自本文件。
 */
object Routes {

    /** 首页（底部 Tab 容器，含 Pager 的全部页面）。 */
    const val HOME = "home"

    /** 聚合搜索页。 */
    const val SEARCH = "search"

    /**
     * 采集站影片详情：movieId 是源站 id。
     * resume / ep 供「观看历史」续播；普通入口不传，默认 0 表示浏览态。
     */
    const val DETAIL = "detail/{movieId}?title={title}&poster={poster}&resume={resume}&ep={ep}"

    /**
     * TMDB 影片详情：首页轮播 / 分区页 / 演员年表 / 相关作品共用。
     * TMDB 条目没有采集站 id，详情页自己按 type + tmdbId 取元数据再回源站找线路。
     */
    const val TMDB_DETAIL = "detail/tmdb/{type}/{tmdbId}?title={title}&poster={poster}"

    /** 首页 discover 分区页（热门 / 类型 / 人物 / 高分墙…），sectionKey 见 TmdbSectionScreen。 */
    const val TMDB_SECTION = "tmdb_section/{sectionKey}?title={title}"

    /** 演员作品时间轴页。 */
    const val PERSON = "person/{personId}?name={name}"

    /** 「我的」四类观影列表，type 取 [com.damon.mobilebox.ui.profile.WatchListType] 的枚举名。 */
    const val WATCHLIST = "watchlist/{type}"

    // ---------------------------------------------------------------------
    // 路径构造
    // ---------------------------------------------------------------------

    fun detail(
        movieId: String,
        title: String,
        poster: String,
        resumeMs: Long = 0L,
        episodeId: Int = 0
    ): String = "detail/${movieId.trim()}" +
        "?title=${encode(title)}&poster=${encode(poster)}&resume=$resumeMs&ep=$episodeId"

    fun tmdbDetail(mediaType: String, tmdbId: Int, title: String, poster: String): String =
        "detail/tmdb/$mediaType/$tmdbId?title=${encode(title)}&poster=${encode(poster)}"

    fun tmdbSection(sectionKey: String, title: String): String =
        "tmdb_section/$sectionKey?title=${encode(title)}"

    fun person(personId: Int, name: String): String = "person/$personId?name=${encode(name)}"

    /** 入参直接用枚举名，避免 navigation 层依赖 UI 枚举类型。 */
    fun watchlist(typeName: String): String = "watchlist/$typeName"

    /** 查询参数编解码：失败时退回原文（原实现逐处 try/catch 的语义，集中在这里一次）。 */
    fun encode(raw: String): String = runCatching { URLEncoder.encode(raw, "UTF-8") }.getOrDefault(raw)

    fun decode(raw: String): String = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
}
