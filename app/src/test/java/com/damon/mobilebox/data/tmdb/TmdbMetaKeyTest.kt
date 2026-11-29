package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 条目唯一键只有一份定义（[TmdbMeta.keyOf]）。
 *
 * 这个字符串原先在 21 处手写：列表去重、`LazyColumn` 的 item key、共享元素转场 seed、
 * 内存索引与缓存 key。改一处格式不会带动其余二十处，症状是「命中率莫名下降」或
 * 「列表滚动位置错乱」——所以用 R19 禁掉内联，再用这几条钉住格式本身。
 */
class TmdbMetaKeyTest {

    @Test
    fun keyFormatIsStable() {
        assertEquals("movie:603", TmdbMeta.keyOf("movie", 603))
        assertEquals("tv:1399", TmdbMeta.keyOf("tv", 1399))
    }

    /** 实例属性与静态构造必须是同一个字符串，否则「按实例去重」和「按 id 查缓存」会错位。 */
    @Test
    fun instanceKeyMatchesFactory() {
        val meta = TmdbMeta(tmdbId = 603, mediaType = "movie", title = "黑客帝国")
        assertEquals(TmdbMeta.keyOf(meta.mediaType, meta.tmdbId), meta.key)
    }

    /** 索引用同一份键存与取；不同媒体类型的同一个 id 不能互相覆盖。 */
    @Test
    fun indexRoundTripsOnTheSameKey() {
        val movie = TmdbMeta(tmdbId = 900001, mediaType = "movie", title = "同名电影")
        val tv = TmdbMeta(tmdbId = 900001, mediaType = "tv", title = "同名剧集")
        TmdbMetaIndex.remember(movie)
        TmdbMetaIndex.remember(tv)
        assertSame(movie, TmdbMetaIndex.peek("movie", 900001))
        assertSame(tv, TmdbMetaIndex.peek("tv", 900001))

        val missing = TmdbMetaIndex.peek("movie", 900002)
        assertTrue(missing == null)
    }
}
