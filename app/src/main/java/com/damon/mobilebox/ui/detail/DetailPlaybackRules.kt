package com.damon.mobilebox.ui.detail

import com.damon.mobilebox.core.model.VideoEpisode
import com.damon.mobilebox.core.model.VideoRoute

/**
 * 详情页播放编排里两件**纯决策**的事（A-3 / B31）：
 * 失败后挑哪条线路接力、从历史续播时定位到哪一集。
 *
 * 抽出来的理由和 B28 一样：它们是可判定的规则，却埋在 `MovieDetailScreen` 的局部函数里，
 * 只能靠真机点播去碰。副作用（起播、动画、写历史）留在页面，决策在这里，因此可以被 JVM 用例覆盖。
 *
 * 两条规则都刻意保留「尽力而为」的兜底顺序，见各自注释 —— 顺序本身就是产品行为。
 */
internal object DetailPlaybackRules {

    /** 接力结果：从哪条线路的哪一集重新起播，以及这是本轮的第几次尝试。 */
    data class Relay(val routeIndex: Int, val episode: VideoEpisode, val attempt: Int)

    /**
     * 当前播放源失败后，挑下一条还没试过的线路。
     *
     * 从 `anchor + attempt + 1` 开始环形轮转（anchor 是本轮起始线路），每条线路按
     * episodeId → 集名 → 第一集 的顺序找「尽量同一集」：同一站的集数编号与跨站线路未必一致，
     * 编号对不上时用集名兜，再不行退回该线路第一集。
     *
     * 全部试完返回 null，由调用方置终态失败提示。
     */
    fun nextOnFailure(
        routes: List<VideoRoute>,
        anchor: Int,
        attemptCount: Int,
        currentEpisodeId: Int?,
        currentEpisodeName: String?
    ): Relay? {
        if (routes.isEmpty()) return null
        var next = attemptCount + 1
        while (next < routes.size) {
            val index = (anchor + next) % routes.size
            val episodes = routes[index].episodes
            val ep = episodes.firstOrNull { it.episodeId == currentEpisodeId }
                ?: episodes.firstOrNull { it.name == currentEpisodeName }
                ?: episodes.firstOrNull()
            if (ep != null) return Relay(routeIndex = index, episode = ep, attempt = next)
            next++
        }
        return null
    }

    /**
     * 从观看历史进入时的定位：找出记录那一集现在在哪条线路里。
     *
     * 多条线路都含这一集时取**第一条**（线路顺序就是站点的推荐顺序）。找不到返回 null，
     * 调用方退回第一集从头播 —— 绝不把 A 集的位置套到 B 集上。
     */
    fun resumeTarget(routes: List<VideoRoute>, resumeEpisodeId: Int): Relay? {
        if (resumeEpisodeId <= 0) return null
        routes.forEachIndexed { index, route ->
            route.episodes.firstOrNull { it.episodeId == resumeEpisodeId }?.let { ep ->
                return Relay(routeIndex = index, episode = ep, attempt = 0)
            }
        }
        return null
    }
}
