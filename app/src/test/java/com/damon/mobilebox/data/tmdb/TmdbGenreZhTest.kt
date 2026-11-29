package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 类型表的两个入口必须指向同一份名字：`of` 收英文名（详情接口给的名字），`fromId` / `fromIds`
 * 收数字 id（`genre_ids` 与按类型筛选）。B54 之前它们各有一张表，其中 id 一侧还有第二份副本。
 */
class TmdbGenreZhTest {

    @Test
    fun fromIdTranslatesKnownIds() {
        assertEquals("纪录片", TmdbGenreZh.fromId(99))
        assertEquals("动作", TmdbGenreZh.fromId(28))
        assertEquals("科幻奇幻", TmdbGenreZh.fromId(10765))
    }

    @Test
    fun fromIdReturnsEmptyForUnknownId() {
        assertEquals("", TmdbGenreZh.fromId(0))
        assertEquals("", TmdbGenreZh.fromId(123456))
    }

    @Test
    fun fromIdsKeepsOrderDropsUnknownAndDeduplicates() {
        assertEquals(
            listOf("动作", "科幻", "纪录片"),
            TmdbGenreZh.fromIds(listOf(28, 878, 123456, 99, 28))
        )
        assertEquals(emptyList<String>(), TmdbGenreZh.fromIds(null))
        assertEquals(emptyList<String>(), TmdbGenreZh.fromIds(emptyList()))
    }

    /** 同一个类型从英文名进来和从 id 进来必须是同一个词——这是两张表合并后的核心断言。 */
    @Test
    fun englishNameAndIdAgree() {
        assertEquals(TmdbGenreZh.fromId(99), TmdbGenreZh.of("Documentary"))
        assertEquals(TmdbGenreZh.fromId(28), TmdbGenreZh.of("Action"))
        assertEquals(TmdbGenreZh.fromId(10765), TmdbGenreZh.of("Sci-Fi & Fantasy"))
    }

    @Test
    fun ofFallsBackToTheGivenNameAndTrimsIt() {
        // 表里没有的类型原样返回（中文名由 TMDB 的 zh-CN 直接给出时就是这种情况）。
        assertEquals("武侠", TmdbGenreZh.of("武侠"))
        assertEquals("动作", TmdbGenreZh.of("  Action  "))
        assertEquals("", TmdbGenreZh.of(null))
        assertEquals("", TmdbGenreZh.of("   "))
    }
}
