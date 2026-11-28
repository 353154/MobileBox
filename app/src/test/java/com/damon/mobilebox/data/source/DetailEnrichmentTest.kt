package com.damon.mobilebox.data.source

import com.damon.mobilebox.core.model.VideoDetailData
import com.damon.mobilebox.core.model.VideoEpisode
import com.damon.mobilebox.core.model.VideoRoute
import com.damon.mobilebox.data.tmdb.TmdbMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 详情页合并口径的契约（A-3 / B28）。
 *
 * 这些规则以前住在 `MovieDetailScreen` 的 `remember` 块里，JVM 单测碰不到；搬进
 * `data/source/DetailEnrichment` 之后逐条钉住。改行为先改这里，并说明是改了哪条口径。
 */
class DetailEnrichmentTest {

    private fun episode(id: Int, name: String = "第${id}集") =
        VideoEpisode(episodeId = id, name = name, streamUrl = "https://example.test/$id.m3u8")

    private fun route(vararg ids: Int) = VideoRoute(
        routeId = "FFM3U8",
        routeName = "FF线路",
        tag = "高清",
        episodes = ids.map { episode(it) }
    )

    private val source = VideoDetailData(
        id = "42",
        title = "流浪地球",
        subtitle = "正片",
        rating = "7.2",
        year = "2019",
        category = "科幻片",
        tags = listOf("科幻片", "高清", "抢看"),
        description = "源站简介，后面常带一句站点广告。",
        posterUrl = "https://src.test/poster.jpg",
        routes = listOf(route(1, 2, 3))
    )

    private fun meta(
        voteAverage: Double = 8.4,
        voteCount: Int = 1200,
        genres: List<String> = listOf("科幻", "灾难"),
        posterUrl: String = "https://tmdb.test/poster.jpg"
    ) = TmdbMeta(
        tmdbId = 1,
        mediaType = "movie",
        title = "流浪地球",
        overview = "TMDB 简介。",
        voteAverage = voteAverage,
        voteCount = voteCount,
        year = "2019",
        genres = genres,
        posterUrl = posterUrl
    )

    // ---- 评分：票数门槛只定义一次 ----

    @Test
    fun ratingNeedsAtLeastTenVotes() {
        // 9 票的 10.0 不采信，保留源站的随手评分
        assertEquals("7.2", DetailEnrichment.overlayTmdb(source, meta(voteAverage = 10.0, voteCount = 9)).rating)
        assertEquals("8.4", DetailEnrichment.overlayTmdb(source, meta(voteAverage = 8.4, voteCount = 10)).rating)
    }

    @Test
    fun ratingIsFormattedToOneDecimal() {
        assertEquals("8.0", DetailEnrichment.overlayTmdb(source, meta(voteAverage = 7.999)).rating)
    }

    @Test
    fun zeroVoteAverageKeepsSourceRating() {
        assertEquals("7.2", DetailEnrichment.overlayTmdb(source, meta(voteAverage = 0.0)).rating)
    }

    // ---- 类型与标签：两条路径的语义不同，不能合并 ----

    @Test
    fun overlayKeepsSourceTagsAfterTmdbGenresAndDedupesByContainment() {
        // 「科幻」与源站的「科幻片」互相包含 = 同一个类型，只留 TMDB 那个
        val merged = DetailEnrichment.overlayTmdb(source, meta())
        assertEquals(listOf("科幻", "灾难", "高清", "抢看"), merged.tags)
    }

    @Test
    fun overlayCapsTagsAtSix() {
        val many = meta(genres = listOf("科幻", "灾难", "冒险", "动作", "悬疑", "惊悚", "剧情"))
        assertEquals(6, DetailEnrichment.overlayTmdb(source, many).tags.size)
    }

    @Test
    fun tmdbEntryReplacesTagsWithTmdbGenres() {
        // 从 TMDB 入口反查到的源：标签整份换成 TMDB 的标准分类，源站运营标签不保留
        assertEquals(listOf("科幻", "灾难"), DetailEnrichment.withTmdbCopy(source, meta()).tags)
    }

    @Test
    fun emptyGenresFallBackToSourceTags() {
        assertEquals(source.tags, DetailEnrichment.withTmdbCopy(source, meta(genres = emptyList())).tags)
    }

    @Test
    fun placeholderCategoryIsTreatedAsMissing() {
        val noCategory = source.copy(category = "影视")
        assertEquals("科幻", DetailEnrichment.overlayTmdb(noCategory, meta()).category)
        assertEquals("科幻", DetailEnrichment.withTmdbCopy(noCategory, meta()).category)
    }

    @Test
    fun realCategoryIsNotOverwrittenByGenre() {
        assertEquals("科幻片", DetailEnrichment.overlayTmdb(source, meta()).category)
    }

    // ---- 海报：TMDB 覆盖文字，但首屏取值顺序是三条路径各一份判断 ----

    @Test
    fun heroPosterPrefersTmdbThenMergedThenEntry() {
        assertEquals(
            "https://tmdb.test/p.jpg",
            DetailEnrichment.heroPoster("entry.jpg", "merged.jpg", "https://tmdb.test/p.jpg")
        )
        assertEquals("merged.jpg", DetailEnrichment.heroPoster("entry.jpg", "merged.jpg", ""))
        assertEquals("merged.jpg", DetailEnrichment.heroPoster("entry.jpg", "merged.jpg", null))
        assertEquals("entry.jpg", DetailEnrichment.heroPoster("entry.jpg", "", null))
    }

    // ---- 只走 TMDB 的底座：绝不带测试流 ----

    @Test
    fun tmdbOnlyDetailHasNoRoutesAndLabelsItsMedium() {
        val movie = DetailEnrichment.tmdbOnlyDetail("42", meta(), fallbackTitle = "", fallbackPoster = "")
        assertTrue("TMDB 入口没有可播源时不能凭空造线路", movie.routes.isEmpty())
        assertEquals("电影", movie.subtitle)
        assertEquals("8.4", movie.rating)
        assertEquals("TMDB 简介。", movie.description)

        val tv = DetailEnrichment.tmdbOnlyDetail(
            "42",
            meta().copy(mediaType = "tv"),
            fallbackTitle = "",
            fallbackPoster = ""
        )
        assertEquals("剧集", tv.subtitle)
    }

    @Test
    fun tmdbOnlyDetailFallsBackToEntryTitleAndPoster() {
        val bare = DetailEnrichment.tmdbOnlyDetail(
            "42",
            meta = null,
            fallbackTitle = "无名片",
            fallbackPoster = "entry.jpg"
        )
        assertEquals("无名片", bare.title)
        assertEquals("entry.jpg", bare.posterUrl)
        assertEquals("", bare.rating)
    }

    // ---- 源站负责的东西（线路 / 集数）一条都不能被覆盖 ----

    @Test
    fun routesAndEpisodesAlwaysComeFromSource() {
        val merged = DetailEnrichment.withTmdbCopy(source, meta())
        assertEquals(source.routes, merged.routes)
        assertEquals(3, merged.routes.single().episodes.size)
        assertEquals(source.id, merged.id)
        assertEquals(source.subtitle, merged.subtitle)
    }

    @Test
    fun nullMetaLeavesSourceUntouched() {
        assertEquals(source, DetailEnrichment.overlayTmdb(source, null))
        assertEquals(source, DetailEnrichment.withTmdbCopy(source, null))
    }
}
