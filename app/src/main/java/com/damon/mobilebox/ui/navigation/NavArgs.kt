package com.damon.mobilebox.ui.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.navArgument

/**
 * 路由模板 ↔ `navArgument` 声明 ↔ 类型化读取。
 *
 * 与 [Routes]（纯字符串层）分开：这里依赖 Navigation 的类型系统，无法在 JVM 单测里跑，
 * 因此只放「声明」和「读参数」两件事，不含任何业务判断。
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
