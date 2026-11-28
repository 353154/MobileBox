package com.damon.mobilebox.ui.detail

import com.damon.mobilebox.core.model.VideoEpisode
import com.damon.mobilebox.core.model.VideoRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 详情页播放接力与续播定位的契约（A-3 / B31）。
 *
 * 这两条规则原来只藏在 `MovieDetailScreen` 的局部函数里，真机上要「播放失败」才能看到；
 * 抽成纯函数后逐条钉住，改动顺序或兜底策略会在这里立刻显形。
 */
class DetailPlaybackRulesTest {

    private fun ep(id: Int, name: String) = VideoEpisode(episodeId = id, name = name, streamUrl = "u$id")

    private fun route(name: String, vararg episodes: VideoEpisode) =
        VideoRoute(routeId = name, routeName = name, tag = "", episodes = episodes.toList())

    // 线路 A 与线路 B 集编号一致；线路 C 换了一套编号，只能用集名对上
    private val routes = listOf(
        route("A", ep(1, "第1集"), ep(2, "第2集"), ep(3, "第3集")),
        route("B", ep(1, "第1集"), ep(2, "第2集"), ep(3, "第3集")),
        route("C", ep(101, "第1集"), ep(102, "第2集"), ep(103, "第3集"))
    )

    @Test
    fun failureRelaysToNextRouteWithSameEpisodeId() {
        val relay = DetailPlaybackRules.nextOnFailure(
            routes = routes,
            anchor = 0,
            attemptCount = 0,
            currentEpisodeId = 2,
            currentEpisodeName = "第2集"
        )
        assertEquals(1, relay?.routeIndex)
        assertEquals(2, relay?.episode?.episodeId)
        assertEquals(1, relay?.attempt)
    }

    @Test
    fun failureMatchesByNameWhenEpisodeIdsDiffer() {
        // 线路 C 的编号是 101/102/103，靠集名「第2集」接上
        val relay = DetailPlaybackRules.nextOnFailure(
            routes = routes,
            anchor = 0,
            attemptCount = 1,
            currentEpisodeId = 2,
            currentEpisodeName = "第2集"
        )
        assertEquals(2, relay?.routeIndex)
        assertEquals(102, relay?.episode?.episodeId)
    }

    @Test
    fun failureFallsBackToFirstEpisodeWhenNothingMatches() {
        val odd = listOf(
            routes[0],
            route("D", ep(9, "花絮"))
        )
        val relay = DetailPlaybackRules.nextOnFailure(
            routes = odd,
            anchor = 0,
            attemptCount = 0,
            currentEpisodeId = 3,
            currentEpisodeName = "第3集"
        )
        assertEquals(1, relay?.routeIndex)
        assertEquals(9, relay?.episode?.episodeId)
    }

    @Test
    fun failureWrapsAroundFromAnchor() {
        // anchor=2、试过 1 条之后，下一条应当是 (2+2)%3 = 1
        val relay = DetailPlaybackRules.nextOnFailure(
            routes = routes,
            anchor = 2,
            attemptCount = 1,
            currentEpisodeId = 1,
            currentEpisodeName = "第1集"
        )
        assertEquals(1, relay?.routeIndex)
    }

    @Test
    fun allRoutesTriedYieldsNull() {
        // attemptCount == size 表示每条都试过了：不再接力，交给终态失败提示
        assertNull(
            DetailPlaybackRules.nextOnFailure(
                routes = routes,
                anchor = 0,
                attemptCount = routes.size,
                currentEpisodeId = 1,
                currentEpisodeName = "第1集"
            )
        )
    }

    @Test
    fun emptyRoutesNeverRelay() {
        assertNull(DetailPlaybackRules.nextOnFailure(emptyList(), 0, 0, 1, "第1集"))
    }

    @Test
    fun resumePicksTheFirstRouteContainingThatEpisode() {
        val relay = DetailPlaybackRules.resumeTarget(routes, resumeEpisodeId = 3)
        assertEquals(0, relay?.routeIndex)
        assertEquals(3, relay?.episode?.episodeId)
    }

    @Test
    fun resumeFindsEpisodeOnLaterRoute() {
        val onlyOnC = listOf(
            route("A", ep(1, "第1集")),
            routes[2]
        )
        val relay = DetailPlaybackRules.resumeTarget(onlyOnC, resumeEpisodeId = 103)
        assertEquals(1, relay?.routeIndex)
        assertEquals(103, relay?.episode?.episodeId)
    }

    @Test
    fun resumeReturnsNullWhenEpisodeIsGoneOrIdIsAbsent() {
        assertNull(DetailPlaybackRules.resumeTarget(routes, resumeEpisodeId = 999))
        assertNull(DetailPlaybackRules.resumeTarget(routes, resumeEpisodeId = 0))
        assertNull(DetailPlaybackRules.resumeTarget(emptyList(), resumeEpisodeId = 1))
    }
}
