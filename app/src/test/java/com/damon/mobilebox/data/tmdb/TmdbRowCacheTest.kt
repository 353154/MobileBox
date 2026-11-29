package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * [TmdbRowCache] 的过期与淘汰口径。跑在 JVM 上，时钟是构造时注入的假时钟
 * （`SystemClock` 在单测里是抛 "not mocked" 的桩）。
 */
class TmdbRowCacheTest {

    private var now = 0L
    private val ttl = 1_000L

    private fun cache(maxRows: Int = 96) = TmdbRowCache(ttl, maxRows) { now }

    private fun row(id: Int) = listOf(TmdbMeta(tmdbId = id, title = "片$id"))

    @Test
    fun freshValueIsReturned() {
        val c = cache()
        val items = row(1)
        c.put("a", items)
        assertSame(items, c.get("a"))
        assertNull(c.get("missing"))
    }

    /** TTL 的边界是左闭右开：差 1 毫秒仍新鲜，正好到点即过期。 */
    @Test
    fun expiryStartsExactlyAtTtl() {
        val c = cache()
        c.put("a", row(1))
        now = ttl - 1
        assertEquals(1, c.get("a")!!.size)
        now = ttl
        assertNull(c.get("a"))
    }

    /** 网络失败时要拿得到过期值：旧榜单比一屏空白强。 */
    @Test
    fun lastKnownSurvivesExpiry() {
        val c = cache()
        c.put("a", row(1))
        now = ttl * 10
        assertNull(c.get("a"))
        assertEquals(1, c.getLastKnown("a")!!.size)
        assertNull(c.getLastKnown("b"))
    }

    /** 上限按「最久未用」淘汰，而不是按写入顺序：读一次就算用过，不该先被淘汰。 */
    @Test
    fun leastRecentlyUsedIsEvicted() {
        val c = cache(maxRows = 2)
        c.put("a", row(1))
        c.put("b", row(2))
        // 读 a 让它的顺序变新，此时最久未用的是 b
        assertEquals(1, c.get("a")!!.size)
        c.put("c", row(3))
        assertEquals(2, c.size())
        assertEquals(1, c.get("a")!!.size)
        assertEquals(3, c.get("c")!!.first().tmdbId)
        assertNull(c.get("b"))
    }

    /**
     * 过期条目不能靠「撞上同一个 key」才被替换：写入时要顺手清掉。
     * 否则 TTL 只是「不返回」，表里的规模仍随筛选组合无限涨——这正是 D-14 的原症状。
     */
    @Test
    fun expiredEntriesArePrunedOnPut() {
        val c = cache(maxRows = 96)
        repeat(50) { c.put("old$it", row(it)) }
        assertEquals(50, c.size())
        now = ttl
        c.put("fresh", row(99))
        assertEquals(1, c.size())
        assertEquals(99, c.get("fresh")!!.first().tmdbId)
        assertNull(c.getLastKnown("old0"))
    }
}
