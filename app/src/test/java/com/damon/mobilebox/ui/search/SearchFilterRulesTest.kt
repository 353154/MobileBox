package com.damon.mobilebox.ui.search

import com.damon.mobilebox.data.tmdb.TmdbGenreZh
import com.damon.mobilebox.data.tmdb.TmdbMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 搜索页筛选的两条规则：类型名与卡片上的类型标签必须是同一份，年份分档的边界要对。
 *
 * 这里曾有一个静默失配：筛选栏把类型 `99` 写作「纪录」，而卡片标签来自
 * `TmdbGenreZh.ID_MAP` 的「纪录片」。筛选靠 `contains`（「纪录片」包含「纪录」）才碰巧成立。
 */
class SearchFilterRulesTest {

    private fun item(id: Int, genres: List<String> = emptyList(), year: String = "") =
        TmdbMeta(tmdbId = id, title = "片$id", genres = genres, year = year)

    /** 每个选项都必须能翻译出非空中文名，否则下拉里会出现一个空白项。 */
    @Test
    fun everyGenreOptionHasALabel() {
        RexGenreOptions.forEach { (id, label) ->
            assertTrue("id=$id 的标签为空", label.isNotBlank())
            if (id != null) assertEquals(TmdbGenreZh.fromId(id), label)
        }
    }

    /** B54 的回归点：`99` 只认「纪录片」这一份名字。 */
    @Test
    fun documentaryUsesTheSameLabelAsCards() {
        assertEquals("纪录片", TmdbGenreZh.fromId(99))
        assertEquals("纪录片", RexGenreOptions.first { it.first == 99 }.second)
    }

    /** 按类型筛选用的是卡片标签那一份名字，与筛选栏显示什么无关。 */
    @Test
    fun genreFilterMatchesCardsTranslatedLabel() {
        val items = listOf(
            item(1, genres = listOf("纪录片")),
            item(2, genres = listOf("动作")),
            item(3)
        )
        val result = filterTmdbResults(items, genreId = 99, year = null)
        assertEquals(listOf(1), result.map { it.tmdbId })
    }

    @Test
    fun yearBucketsSplitOnDecadeBoundaries() {
        val items = listOf(
            item(1, year = "2026"),
            item(2, year = "2019"),
            item(3, year = "2009"),
            item(4, year = "")
        )
        assertEquals(listOf(1), filterTmdbResults(items, null, "2020s").map { it.tmdbId })
        assertEquals(listOf(2), filterTmdbResults(items, null, "2010s").map { it.tmdbId })
        assertEquals(listOf(3), filterTmdbResults(items, null, "earlier").map { it.tmdbId })
        assertEquals(listOf(1), filterTmdbResults(items, null, "2026").map { it.tmdbId })
    }

    /** 两个维度都未选时不做任何过滤，也不重新排序。 */
    @Test
    fun noFilterReturnsInputUnchanged() {
        val items = listOf(item(3), item(1), item(2))
        assertEquals(items, filterTmdbResults(items, genreId = null, year = null))
    }

    /** 两个维度同时给定时取交集。 */
    @Test
    fun genreAndYearCombine() {
        val items = listOf(
            item(1, genres = listOf("动作"), year = "2024"),
            item(2, genres = listOf("动作"), year = "2014"),
            item(3, genres = listOf("喜剧"), year = "2024")
        )
        assertEquals(
            listOf(1),
            filterTmdbResults(items, genreId = 28, year = "2020s").map { it.tmdbId }
        )
    }
}
