package com.damon.mobilebox.ui.navigation

import android.os.Bundle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavDestination
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 路由编解码的真机契约（A-1）。
 *
 * 为什么只能在设备上跑：这条链路的正确性完全取决于 Navigation 自己怎么解码 ——
 * 查询值走 `Uri.getQueryParameters`（percent-decode 且 `+`→空格），路径段走 `Uri.decode`
 * （percent-decode，`+` 保留），匹配走原始串 `uri.toString()`。这三条在 JVM 上都没有实现
 * （`android.net.Uri` 是抛 "not mocked" 的桩），而 A-1 那个「标题里的 `+` 变成空格」的缺陷
 * 正是因为读取侧又多解了一次。`RoutesTest` 只能保证编码侧自洽，只有这里能钉死整条链路。
 *
 * 用 [NavDestination.matchDeepLink] 而不是整套 NavHost：它就是 NavController 找目的地时
 * 调的那个函数，产出同一个 `matchingArgs` Bundle，但没有 Activity / Compose / 生命周期依赖。
 */
@RunWith(AndroidJUnit4::class)
class RouteDecodingInstrumentedTest {

    // ---- 采集站详情：查询值只解一次 ----

    @Test
    fun detailQueryValuesSurviveExactlyOneDecode() {
        val cases = listOf(
            "普通标题",
            "带 空格 的标题",
            "流浪地球+番外",
            "100% 好评",
            "a&b=c",
            "#1 集",
            "emoji 🎬 标题"
        )
        cases.forEach { title ->
            val args = DetailArgs.fromArguments(matchDetail(Routes.detail("123", title, POSTER)))
            assertEquals("标题被多解或少解了一次：$title", title, args.title)
            assertEquals(POSTER, args.poster)
            assertEquals("123", args.movieId)
        }
    }

    @Test
    fun detailPathSegmentCarryingSlashStillMatchesTheRoute() {
        // 改造前 movieId 原样拼进路径段：含 '/' 时整条 route 匹配不上，跳转直接失败
        listOf("A/B 测试", "a?b#c", "x+y", "100%").forEach { id ->
            val match = matchDeepLink(Routes.detail(id, "标题", POSTER), Routes.DETAIL, DETAIL_ARGS)
            assertNotNull("含「$id」的 movieId 让整条 route 匹配失败", match)
            assertEquals(id, DetailArgs.fromArguments(match).movieId)
        }
    }

    @Test
    fun detailResumeParametersKeepTheirTypes() {
        val args = DetailArgs.fromArguments(
            matchDetail(Routes.detail("7", "t", "p", resumeMs = 90_000L, episodeId = 3))
        )
        assertEquals(90_000L, args.resumePositionMs)
        assertEquals(3, args.resumeEpisodeId)
    }

    @Test
    fun detailNegativeResumeNeverReachesTheUrl() {
        val args = DetailArgs.fromArguments(
            matchDetail(Routes.detail("7", "t", "p", resumeMs = -1L, episodeId = -2))
        )
        assertEquals(0L, args.resumePositionMs)
        assertEquals(0, args.resumeEpisodeId)
    }

    // ---- 其余三条路由 ----

    @Test
    fun tmdbDetailRoundTrips() {
        val args = TmdbDetailArgs.fromArguments(
            matchDeepLink(Routes.tmdbDetail("movie", 603, "黑客帝国+重装上阵", POSTER), Routes.TMDB_DETAIL, TMDB_ARGS)
        )
        assertEquals("movie", args.mediaType)
        assertEquals(603, args.tmdbId)
        assertEquals("黑客帝国+重装上阵", args.title)
        assertEquals(POSTER, args.poster)
    }

    @Test
    fun sectionAndPersonRoundTrip() {
        val section = SectionArgs.fromArguments(
            matchDeepLink(Routes.tmdbSection("hot", "热门 推荐"), Routes.TMDB_SECTION, SECTION_ARGS)
        )
        assertEquals("hot", section.sectionKey)
        assertEquals("热门 推荐", section.title)

        val person = PersonArgs.fromArguments(
            matchDeepLink(Routes.person(42, "张 三+李四"), Routes.PERSON, PERSON_ARGS)
        )
        assertEquals(42, person.personId)
        assertEquals("张 三+李四", person.name)
    }

    // ---- 复现「框架解一次」这一步本身 ----

    @Test
    fun frameworkFillsTheBundleWithDecodedValues() {
        // 直接看 Navigation 填进 Bundle 的原始形态：这是 A-1 的事实依据
        val raw = matchDetailRaw(Routes.detail("1", "流浪地球+番外", "https://x/y.jpg"))
        assertEquals("流浪地球+番外", raw.getString("title"))
        assertEquals("https://x/y.jpg", raw.getString("poster"))
    }

    // ------------------------------------------------------------------

    /** 返回 Navigation 为这条路由填好的参数 Bundle。 */
    private fun matchDetail(route: String): Bundle? = matchDeepLink(route, Routes.DETAIL, DETAIL_ARGS)

    private fun matchDetailRaw(route: String): Bundle =
        requireNotNull(matchDeepLink(route, Routes.DETAIL, DETAIL_ARGS))

    private fun matchDeepLink(
        route: String,
        template: String,
        arguments: List<NamedNavArgument>
    ): Bundle? {
        val destination = NavDestination(TAG)
        destination.route = template
        arguments.forEach { destination.addArgument(it.name, it.argument) }
        // 用 String 重载：scheme-less 的路由串走 NavDeepLinkRequest 那条重载会匹配失败（实测 null），
        // 而 NavController.navigate(route: String) 用的正是这个 String 重载
        return destination.matchDeepLink(route)?.matchingArgs
    }

    private companion object {
        const val TAG = "route-decode-test"
        const val POSTER = "https://image.tmdb.org/t/p/w500/a b+c.jpg"

        // 与 NavArgs 的声明逐项对应：NavDestination 要按名字注册参数，才能把值按类型解析进 Bundle
        val DETAIL_ARGS: List<NamedNavArgument> = listOf(
            navArgument("movieId") { type = NavType.StringType },
            navArgument("title") { type = NavType.StringType; defaultValue = "" },
            navArgument("poster") { type = NavType.StringType; defaultValue = "" },
            navArgument("resume") { type = NavType.LongType; defaultValue = 0L },
            navArgument("ep") { type = NavType.IntType; defaultValue = 0 }
        )

        val TMDB_ARGS: List<NamedNavArgument> = listOf(
            navArgument("type") { type = NavType.StringType },
            navArgument("tmdbId") { type = NavType.IntType },
            navArgument("title") { type = NavType.StringType; defaultValue = "" },
            navArgument("poster") { type = NavType.StringType; defaultValue = "" }
        )

        val SECTION_ARGS: List<NamedNavArgument> = listOf(
            navArgument("sectionKey") { type = NavType.StringType },
            navArgument("title") { type = NavType.StringType; defaultValue = "" }
        )

        val PERSON_ARGS: List<NamedNavArgument> = listOf(
            navArgument("personId") { type = NavType.IntType },
            navArgument("name") { type = NavType.StringType; defaultValue = "" }
        )
    }
}
