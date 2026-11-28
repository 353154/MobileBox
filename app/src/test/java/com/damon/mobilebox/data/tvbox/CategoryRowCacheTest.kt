package com.damon.mobilebox.data.tvbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryRowCacheTest {
    private var now = 100L
    private val cache = CategoryRowCache { now }

    @Test
    fun `已加载空分类与从未加载不同，30 分钟后过期`() {
        assertNull(cache.peek("site", 1))
        cache.put("site", 1, emptyList())
        now += 30 * 60 * 1000L
        assertEquals(emptyList<Any>(), cache.peek("site", 1))
        now += 1
        assertNull(cache.peek("site", 1))
    }

    @Test
    fun `按站点刷新只删除目标桶，清订阅删除全部桶`() {
        cache.put("site", 1, emptyList())
        cache.put("site", 2, emptyList())
        cache.put("site:child", 1, emptyList())
        assertNull(cache.peek("site", 3))

        cache.invalidate("site")
        assertNull(cache.peek("site", 1))
        assertNull(cache.peek("site", 2))
        assertNotNull(cache.peek("site:child", 1))

        cache.clear()
        assertNull(cache.peek("site:child", 1))
    }
}
