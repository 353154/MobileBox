package com.damon.mobilebox.ui.navigation

import android.os.Bundle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.navArgument

/**
 * 路由模板 ↔ `navArgument` 声明 ↔ 类型化读取。
 *
 * 与 [Routes]（纯字符串层）分开：这里依赖 Navigation 的类型系统，无法在 JVM 单测里跑，
 * 因此只放「声明」和「读参数」两件事，不含任何业务判断。
 *
 * ## 这里禁止解码（A-1）
 *
 * Navigation 写进 `arguments` Bundle 的值**已经是解码后的原文**：查询值由
 * `Uri.getQueryParameters` 解一次（`+`→空格），路径段由 `Uri.decode` 解一次（`+` 保留）。
 * 读取侧再调一次 `URLDecoder` 就是第二次解码，`+` 会被吞成空格 ——「流浪地球+番外」
 * 显示成「流浪地球 番外」正是这么来的。所以 [Routes] 不再提供 decode，这里全部直读。
 */
object NavArgs {

    val detail = listOf(
        navArgument("movieId") { type = NavType.StringType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" },
        navArgument("poster") { type = NavType.StringType; defaultValue = "" },
        navArgument("resume") { type = NavType.LongType; defaultValue = 0L },
        navArgument("ep") { type = NavType.IntType; defaultValue = 0 }
    )

    val tmdbDetail = listOf(
        navArgument("type") { type = NavType.StringType },
        navArgument("tmdbId") { type = NavType.IntType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" },
        navArgument("poster") { type = NavType.StringType; defaultValue = "" }
    )

    val tmdbSection = listOf(
        navArgument("sectionKey") { type = NavType.StringType },
        navArgument("title") { type = NavType.StringType; defaultValue = "" }
    )

    val person = listOf(
        navArgument("personId") { type = NavType.IntType },
        navArgument("name") { type = NavType.StringType; defaultValue = "" }
    )

    val watchlist = listOf(navArgument("type") { type = NavType.StringType })
}

// 读取一律以 Bundle 为入口而不是 NavBackStackEntry：Bundle 就是 Navigation 填好的那份数据，
// 少了 entry 这层包装，整套读参数逻辑才能在真机用例里被直接验证（见 RouteDecodingInstrumentedTest）。

private fun Bundle?.stringArg(name: String): String = this?.getString(name).orEmpty()

private fun Bundle?.longArg(name: String): Long = this?.getLong(name) ?: 0L

private fun Bundle?.intArg(name: String): Int = this?.getInt(name) ?: 0

/** 采集站详情页参数。 */
data class DetailArgs(
    val movieId: String,
    val title: String,
    val poster: String,
    val resumePositionMs: Long,
    val resumeEpisodeId: Int
) {
    companion object {
        fun from(entry: NavBackStackEntry) = fromArguments(entry.arguments)

        /** Navigation 填好的参数 Bundle → 类型化参数。真机用例直接喂 `matchingArgs`。 */
        internal fun fromArguments(args: Bundle?) = DetailArgs(
            movieId = args.stringArg("movieId").trim(),
            title = args.stringArg("title"),
            poster = args.stringArg("poster"),
            resumePositionMs = args.longArg("resume"),
            resumeEpisodeId = args.intArg("ep")
        )
    }
}

/** TMDB 详情页参数。 */
data class TmdbDetailArgs(val mediaType: String, val tmdbId: Int, val title: String, val poster: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = fromArguments(entry.arguments)

        internal fun fromArguments(args: Bundle?) = TmdbDetailArgs(
            mediaType = args.stringArg("type"),
            tmdbId = args.intArg("tmdbId"),
            title = args.stringArg("title"),
            poster = args.stringArg("poster")
        )
    }
}

/** 分区页参数。 */
data class SectionArgs(val sectionKey: String, val title: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = fromArguments(entry.arguments)

        internal fun fromArguments(args: Bundle?) = SectionArgs(
            sectionKey = args.stringArg("sectionKey"),
            title = args.stringArg("title")
        )
    }
}

/** 演员时间轴页参数。 */
data class PersonArgs(val personId: Int, val name: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = fromArguments(entry.arguments)

        internal fun fromArguments(args: Bundle?) = PersonArgs(
            personId = args.intArg("personId"),
            name = args.stringArg("name")
        )
    }
}

/** 观影列表页参数：未知类型在调用点回退到 HISTORY。 */
data class WatchlistArgs(val typeName: String) {
    companion object {
        fun from(entry: NavBackStackEntry) = fromArguments(entry.arguments)

        internal fun fromArguments(args: Bundle?) = WatchlistArgs(args.stringArg("type"))
    }
}
