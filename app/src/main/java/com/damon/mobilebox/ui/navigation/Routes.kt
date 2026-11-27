package com.damon.mobilebox.ui.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.navArgument
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * 全应用路由的唯一权威来源（Single Source of Truth）。
 *
 * 为什么要有这个文件：改造前每处跳转都自己拼字符串、自己 `URLEncoder.encode` 两次、
 * 每个 composable 自己 `URLDecoder.decode` 三次，同一条 `detail/tmdb/{type}/{tmdbId}`
 * 在 `AppNavigation.kt` 里被手写了 6 遍。加一个路由参数要改十几处，且漏一处就静默丢参数。
 *
 * 现在的规则：
 * - 路由模板与参数声明成对写在一起（[detailArgs] 等），NavHost 直接用；
 * - 只通过 `Routes.xxx(...)` 构造跳转路径，编码在内部完成；
 * - 页面只通过 `DetailArgs.from(entry)` 这类类型化对象读参数，不接触原始字符串。
 *
 * 约束（RULES R10）：`navController.navigate(` 的目标字符串只能来自本文件。
 */
object Routes {

    /** 首页（底部 Tab 容器，含 Pager 的全部页面）。 */
    const val HOME = "home"

    /** 聚合搜索页。 */
    const val SEARCH = "search"

    // ---------------------------------------------------------------------
    // 采集站影片详情：movieId 是源站 id。
    // resume / ep 供「观看历史」续播；普通入口不传，默认 0 表示浏览态。
    // ---------------------------------------------------------------------
    const val DETAIL = "detail/{movieId}?title={title}&poster={poster}&resume={resume}&ep={ep}"

    val detailArgs = listOf(
        navArgument("movieId") { type = NavType.StringType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" },
        navArgument("poster") { type = NavType.StringType; defaultValue = "" },
        navArgument("resume") { type = NavType.LongType; defaultValue = 0L },
        navArgument("ep") { type = NavType.IntType; defaultValue = 0 }
    )

    // ---------------------------------------------------------------------
    // TMDB 影片详情：首页轮播 / 分区页 / 演员年表 / 相关作品共用。
    // TMDB 条目没有采集站 id，详情页自己按 type + tmdbId 取元数据再回源站找线路。
    // ---------------------------------------------------------------------
    const val TMDB_DETAIL = "detail/tmdb/{type}/{tmdbId}?title={title}&poster={poster}"

    val tmdbDetailArgs = listOf(
        navArgument("type") { type = NavType.StringType },
        navArgument("tmdbId") { type = NavType.IntType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" },
        navArgument("poster") { type = NavType.StringType; defaultValue = "" }
    )

    /** 首页 discover 分区页（热门 / 类型 / 人物 / 高分墙…），sectionKey 见 TmdbSectionScreen。 */
    const val TMDB_SECTION = "tmdb_section/{sectionKey}?title={title}"

    val tmdbSectionArgs = listOf(
        navArgument("sectionKey") { type = NavType.StringType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" }
    )

    /** 演员作品时间轴页。 */
    const val PERSON = "person/{personId}?name={name}"

    val personArgs = listOf(
        navArgument("personId") { type = NavType.IntType },
        navArgument("name") { type = NavType.StringType; defaultValue = "" }
    )

    /** 「我的」四类观影列表，type 取 [com.damon.mobilebox.ui.profile.WatchListType] 的枚举名。 */
    const val WATCHLIST = "watchlist/{type}"

    val watchlistArgs = listOf(navArgument("type") { type = NavType.StringType })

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

private fun NavBackStackEntry.stringArg(name: String): String =
    arguments?.getString(name).orEmpty()

private fun NavBackStackEntry.decodedArg(name: String): String = Routes.decode(stringArg(name))

/** 采集站详情页参数。 */
data class DetailArgs(
    val movieId: String,
    val title: String,
    val poster: String,
    val resumePositionMs: Long,
    val resumeEpisodeId: Int
) {
    companion object {
        fun from(entry: NavBackStackEntry) = DetailArgs(
            movieId = entry.stringArg("movieId").trim(),
            title = entry.decodedArg("title"),
            poster = entry.decodedArg("poster"),
            resumePositionMs = entry.arguments?.getLong("resume") ?: 0L,
            resumeEpisodeId = entry.arguments?.getInt("ep") ?: 0
        )
    }
}

/** TMDB 详情页参数。 */
data class TmdbDetailArgs(val mediaType: String, val tmdbId: Int, val title: String, val poster: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = TmdbDetailArgs(
            mediaType = entry.stringArg("type"),
            tmdbId = entry.arguments?.getInt("tmdbId") ?: 0,
            title = entry.decodedArg("title"),
            poster = entry.decodedArg("poster")
        )
    }
}

/** 分区页参数。 */
data class SectionArgs(val sectionKey: String, val title: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = SectionArgs(
            sectionKey = entry.stringArg("sectionKey"),
            title = entry.decodedArg("title")
        )
    }
}

/** 演员时间轴页参数。 */
data class PersonArgs(val personId: Int, val name: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = PersonArgs(
            personId = entry.arguments?.getInt("personId") ?: 0,
            name = entry.decodedArg("name")
        )
    }
}

/** 观影列表页参数：未知类型在调用点回退到 HISTORY。 */
data class WatchlistArgs(val typeName: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = WatchlistArgs(entry.stringArg("type"))
    }
}
