package com.damon.mobilebox.data.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * [TmdbMemoryCache] 的过期与淘汰口径。跑在 JVM 上，时钟是构造时注入的假时钟
 * （`SystemClock` 在单测里是抛 "not mocked" 的桩）。
 *
 * 值类型用 `String` 而不是 `List<TmdbMeta>`：这个类被首页行、相关作品、预告片、
 * 剧集季表与分集资料共用，缓存本身对值类型没有任何假设，用例也不该假装有。
 */
class TmdbMemoryCacheTest {

    private var now = 0L
    private val ttl = 1_000L

    private fun cache(maxRows: Int = 96) = TmdbMemoryCache<String>(ttl, maxRows) { now }

    @Test
    fun freshValueIsReturned() {
        val c = cache()
        c.put("a", "row-a")
        assertSame("row-a", c.get("a"))
        assertNull(c.get("missing"))
    }

    /** TTL 的边界是左闭右开：差 1 毫秒仍新鲜，正好到点即过期。 */
    @Test
    fun expiryStartsExactlyAtTtl() {
        val c = cache()
        c.put("a", "row-a")
        now = ttl - 1
        assertEquals("row-a", c.get("a"))
        now = ttl
        assertNull(c.get("a"))
    }

    /** 网络失败时要拿得到过期值：旧榜单比一屏空白强。 */
    @Test
    fun lastKnownSurvivesExpiry() {
        val c = cache()
        c.put("a", "row-a")
        now = ttl * 10
        assertNull(c.get("a"))
        assertEquals("row-a", c.getLastKnown("a"))
        assertNull(c.getLastKnown("b"))
    }

    /** 上限按「最久未用」淘汰，而不是按写入顺序：读一次就算用过，不该先被淘汰。 */
    @Test
    fun leastRecentlyUsedIsEvicted() {
        val c = cache(maxRows = 2)
        c.put("a", "row-a")
        c.put("b", "row-b")
        // 读 a 让它的顺序变新，此时最久未用的是 b
        assertEquals("row-a", c.get("a"))
        c.put("c", "row-c")
        assertEquals(2, c.size())
        assertEquals("row-a", c.get("a"))
        assertEquals("row-c", c.get("c"))
        assertNull(c.get("b"))
    }

    /**
     * 过期条目不能靠「撞上同一个 key」才被替换：写入时要顺手清掉。
     * 否则 TTL 只是「不返回」，表里的规模仍随 key 域无限涨——这正是 B46/B48 的原症状。
     */
    @Test
    fun expiredEntriesArePrunedOnPut() {
        val c = cache(maxRows = 96)
        repeat(50) { c.put("old$it", "row-$it") }
        assertEquals(50, c.size())
        now = ttl
        c.put("fresh", "row-fresh")
        assertEquals(1, c.size())
        assertEquals("row-fresh", c.get("fresh"))
        assertNull(c.getLastKnown("old0"))
    }

    /** 同一个 key 重复写入只留一条，并刷新时间戳（首页下拉刷新走的就是这条路）。 */
    @Test
    fun rewriteReplacesInsteadOfAccumulating() {
        val c = cache()
        c.put("a", "v1")
        now = ttl - 1
        c.put("a", "v2")
        assertEquals(1, c.size())
        now = ttl + 1
        assertEquals("v2", c.get("a"))
    }
}
