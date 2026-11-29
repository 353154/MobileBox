package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [toTmdbMeta] 是榜单/搜索四条取数路径的唯一构造点，逐字段钉住它，
 * 免得哪天又有一处「自己写一份」时悄悄少映射一个字段。
 */
class TmdbMetaMappingTest {

    @Test
    fun fieldsAreCopied() {
        val meta = TmdbSearchItem(
            id = 603,
            title = "  黑客帝国  ",
            release_date = "1999-03-31",
            voteAverage = 8.2,
            voteCount = 24000,
            posterPath = "/p.jpg",
            backdropPath = "/b.jpg",
            overview = "  简介  ",
            mediaType = "movie"
        ).toTmdbMeta("tv")

        assertEquals(603, meta.tmdbId)
        assertEquals("黑客帝国", meta.title)
        assertEquals("简介", meta.overview)
        assertEquals(8.2, meta.voteAverage, 0.0)
        assertEquals(24000, meta.voteCount)
        assertEquals("1999", meta.year)
        assertEquals("1999-03-31", meta.releaseDate)
        assertEquals(TmdbImage.poster("/p.jpg"), meta.posterUrl)
        assertEquals(TmdbImage.backdrop("/b.jpg"), meta.backdropUrl)
        assertTrue(meta.updatedAt > 0)
    }

    /** `discover` 的响应不带 `media_type`，此时用调用方给的类型。 */
    @Test
    fun missingMediaTypeFallsBackToCaller() {
        assertEquals("tv", TmdbSearchItem(id = 1, name = "剧").toTmdbMeta("tv").mediaType)
        assertEquals("movie", TmdbSearchItem(id = 2, title = "片").toTmdbMeta("movie").mediaType)
    }

    /** 响应自带的 `media_type`（`/trending/all`、`/search/multi`）优先于调用方的类型。 */
    @Test
    fun ownMediaTypeWins() {
        val meta = TmdbSearchItem(id = 3, name = "剧", mediaType = "tv").toTmdbMeta("movie")
        assertEquals("tv", meta.mediaType)
    }

    /** 标题的兜底顺序是 title → name → original_title → original_name，剧集只有 name。 */
    @Test
    fun titleFallbackOrder() {
        assertEquals("原名", TmdbSearchItem(id = 1, original_title = "原名").toTmdbMeta("movie").title)
        assertEquals("剧名", TmdbSearchItem(id = 2, name = "剧名").toTmdbMeta("tv").title)
        assertEquals("", TmdbSearchItem(id = 3).toTmdbMeta("movie").title)
    }

    /** 剧集的首播日期同样进 `year` / `releaseDate`，不能只认 `release_date`。 */
    @Test
    fun tvFirstAirDateFillsYearAndReleaseDate() {
        val meta = TmdbSearchItem(id = 1399, name = "权游", first_air_date = "2011-04-17")
            .toTmdbMeta("tv")
        assertEquals("2011", meta.year)
        assertEquals("2011-04-17", meta.releaseDate)
    }

    @Test
    fun genresAreTranslatedAndUnknownIdsDropped() {
        assertEquals(
            listOf("动作", "科幻"),
            TmdbSearchItem(id = 1, genreIds =listOf(28, 878)).toTmdbMeta("movie").genres
        )
        assertEquals(
            emptyList<String>(),
            TmdbSearchItem(id = 2, genreIds =listOf(999999)).toTmdbMeta("movie").genres
        )
        assertEquals(emptyList<String>(), TmdbSearchItem(id = 3).toTmdbMeta("movie").genres)
    }

    /** 缺字段时给的是「空值」而不是 null 或占位串，UI 靠这一点判断「没有海报」。 */
    @Test
    fun missingOptionalsBecomeEmpty() {
        val meta = TmdbSearchItem(id = 1).toTmdbMeta("movie")
        assertEquals("", meta.posterUrl)
        assertEquals("", meta.backdropUrl)
        assertEquals("", meta.overview)
        assertEquals("", meta.year)
        assertEquals("", meta.releaseDate)
        assertEquals(0.0, meta.voteAverage, 0.0)
        assertEquals(0, meta.voteCount)
    }
}
