package com.damon.mobilebox.data.source

import com.damon.mobilebox.core.model.VideoDetailData
import com.damon.mobilebox.core.text.TitleNormalizer
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tvbox.TvBoxParser
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import kotlin.math.abs

/**
 * 把 TMDB 条目映射回本地订阅源里「真能播」的那一条。
 *
 * 为什么需要它：首页轮播的内容来自 TMDB（趋势榜），只有 tmdbId，没有采集站的 `vod_id`。
 * 想播就必须拿中文片名回源站搜一次 —— 搜到的是源站的 VideoDetailData（带 routes），
 * 详情页再拿它当"播放底座"，展示层用 TMDB 的文案与图。
 *
 * 它同时依赖 TMDB 条目和订阅源，所以放在 `data/source`：元数据层不必反过来认识采集源。
 *
 * 匹配必须严：源站搜索对长片名是模糊匹配，`maxByOrNull` 随便挑一条会把《流浪地球2》
 * 的线路挂到《流浪地球》上，用户点开就发现放错片。所以沿用刮削那套硬底线：
 * **标题必须完全相同或包含**，模糊命中直接丢弃；同分时选集数多的（信息更全）。
 */
object TmdbSourceFinder {
    /** 与刮削同一套阈值：包含关系 30 + 年份接近 10 起才够 45。 */
    private const val ACCEPT_SCORE = 45

    /**
     * 先查**当前站点**（一个请求，快到几乎无感），没命中再并发搜全部站点。
     *
     * 不直接上 `searchAll`：它会同时打几十个站、8 秒封顶，而首页轮播的片子
     * 十有八九就在当前站里。全站兜底只在当前站确实没有时才付这个代价。
     */
    suspend fun find(meta: TmdbMeta): VideoDetailData? =
        findByTitle(rawTitle = meta.title, wantYear = meta.year.toIntOrNull())

    /**
     * 按片名查找本地订阅源中的可播放条目：
     * 1. 若提供了上次播放时的站点名提示（[preferredSourceHint]，如 `"🌀 暴风影视·BFZYM3U8"`），优先直查该站点；
     * 2. 再查当前激活站点 `selectedSite`（单次请求，几百毫秒返回）；
     * 3. 最后并发查全部可搜索站点兜底。
     */
    suspend fun findByTitle(
        rawTitle: String,
        wantYear: Int? = null,
        preferredSourceHint: String = ""
    ): VideoDetailData? {
        val word = rawTitle.trim()
        if (word.isBlank()) return null
        val want = TitleNormalizer.normalize(word)
        if (want.isEmpty()) return null

        val allSites = TvBoxRepository.currentSites.value
        val preferredSite = if (preferredSourceHint.isNotBlank()) {
            allSites.firstOrNull { site ->
                site.name.isNotBlank() && preferredSourceHint.contains(site.name) && site.canSearch
            }
        } else null

        if (preferredSite != null) {
            val hit = querySingleSite(preferredSite.api, preferredSite.name, word, want, wantYear)
            if (hit != null) return hit
        }

        TvBoxRepository.selectedSite.value?.takeIf { it.key != preferredSite?.key }?.let { site ->
            val hit = querySingleSite(site.api, site.name, word, want, wantYear)
            if (hit != null) return hit
        }

        return best(TvBoxRepository.searchAll(word).map { it.detail }, want, wantYear)
    }

    private suspend fun querySingleSite(
        api: String,
        siteName: String,
        word: String,
        want: String,
        wantYear: Int?
    ): VideoDetailData? {
        val local = runCatching {
            TvBoxParser.fetchMacCmsVodList(
                api = api,
                page = 1,
                keyword = word,
                callTimeoutMs = 5_000
            ).getOrNull()?.list.orEmpty()
                .map { TvBoxParser.parseMacCmsVodToDetail(it, siteName) }
        }.getOrDefault(emptyList())
        return best(local, want, wantYear)
    }

    private fun best(
        candidates: List<VideoDetailData>,
        want: String,
        wantYear: Int?
    ): VideoDetailData? = candidates
        .filter { it.routes.isNotEmpty() }
        .mapNotNull { detail ->
            val score = scoreOf(detail, want, wantYear) ?: return@mapNotNull null
            Triple(detail, score, detail.routes.sumOf { route -> route.episodes.size })
        }
        .filter { (_, score, _) -> score >= ACCEPT_SCORE }
        .maxWithOrNull(
            compareBy<Triple<VideoDetailData, Int, Int>> { it.second }
                .thenBy { it.third }
        )
        ?.first

    private fun scoreOf(detail: VideoDetailData, want: String, wantYear: Int?): Int? {
        val name = TitleNormalizer.normalize(detail.title)
        if (name.isBlank()) return null
        var score = when {
            name == want -> 60
            // 当没有年份辅助（如从观看历史/追剧清单按片名反查）时，包含关系给到阈值 45，保证能命中带后缀的源站条目
            name.contains(want) || want.contains(name) -> if (wantYear == null) 45 else 30
            // 没有公共前缀近似这档：源站的「第二季」「剧场版」会被当成同一部。
            else -> return null
        }
        val year = TitleNormalizer.extractYear(detail.year)
        if (wantYear != null && year != null) {
            score += when {
                year == wantYear -> 25
                abs(year - wantYear) <= 1 -> 10
                else -> -10
            }
        }
        return score
    }
}
