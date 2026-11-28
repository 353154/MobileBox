package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbMatcherTest {
    private fun item(
        title: String,
        releaseDate: String? = "2023-01-01",
        popularity: Double? = 0.0,
        voteCount: Int? = 0
    ) = TmdbSearchItem(title = title, release_date = releaseDate, popularity = popularity, voteCount = voteCount)

    @Test
    fun exactTitleAloneIsAccepted() {
        // 完全相同 = 60 分，已高于阈值，不依赖年份与热度
        assertEquals(60, TmdbMatcher.score("三体", null, item("三体")))
    }

    @Test
    fun containmentAloneStaysBelowThreshold() {
        // 包含关系只有 30 分，单靠它命中不了阈值
        assertEquals(30, TmdbMatcher.score("庆余年", null, item("庆余年2")))
        // 同年份补 25 分后才够
        assertEquals(55, TmdbMatcher.score("庆余年", 2019, item("庆余年2", "2019-01-01")))
        assertTrue(TmdbMatcher.score("庆余年", 2019, item("庆余年2", "2019-01-01")) >= TmdbMatcher.ACCEPT_SCORE)
    }

    @Test
    fun unrelatedTitleIsRejected() {
        assertEquals(0, TmdbMatcher.score("三体", 2023, item("狂飙")))
    }

    @Test
    fun sequelContainingTheQueryOnlyPassesWhenYearMatches() {
        val query = "流浪地球"
        // 续集标题包含原名，年份差太多时靠罚分压到阈值以下
        assertEquals(20, TmdbMatcher.score(query, 2019, item("流浪地球2", "2023-01-01")))
        // 年份相同则会被接受：这是包含规则的已知边界，改动前先有真机样本
        assertEquals(55, TmdbMatcher.score(query, 2023, item("流浪地球2", "2023-01-01")))
    }

    @Test
    fun yearDistanceAddsBonusOrPenalty() {
        val query = "三体"
        assertEquals(85, TmdbMatcher.score(query, 2023, item(query, "2023-01-01")))
        assertEquals(70, TmdbMatcher.score(query, 2023, item(query, "2024-01-01")))
        assertEquals(50, TmdbMatcher.score(query, 1990, item(query, "2023-01-01")))
    }

    @Test
    fun blankTitlesScoreZero() {
        assertEquals(0, TmdbMatcher.score("", null, item("三体")))
        assertEquals(0, TmdbMatcher.score("三体", null, item("")))
    }

    @Test
    fun typeInferenceFollowsCategoryThenFallsBackToMovie() {
        assertEquals("tv", TmdbMatcher.guessType("国产剧"))
        assertEquals("tv", TmdbMatcher.guessType("动漫"))
        assertEquals("movie", TmdbMatcher.guessType("电影"))
        assertEquals("movie", TmdbMatcher.guessType(""))
    }
}
