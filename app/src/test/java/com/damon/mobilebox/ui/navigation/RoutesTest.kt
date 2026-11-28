package com.damon.mobilebox.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 路由字符串是全应用跳转的唯一来源，编解码一旦出错表现为「点进去参数丢了」，
 * 靠真机很难发现。这里锁住往返与原样透传两类行为。
 */
class RoutesTest {

    @Test
    fun `encode 与 decode 往返`() {
        listOf(
            "普通标题",
            "带 空格 的标题",
            "a/b?c=d&e=f",
            "100% 好评",
            "emoji 🎬 标题"
        ).forEach { raw ->
            assertEquals(raw, Routes.decode(Routes.encode(raw)))
        }
    }

    @Test
    fun `detail 路径包含编码后的查询参数与默认续播值`() {
        val path = Routes.detail(movieId = " 12345 ", title = "我的 电影", poster = "https://x/y.jpg")
        assertTrue(path, path.startsWith("detail/12345?title="))
        assertTrue(path, path.contains("poster=https%3A%2F%2Fx%2Fy.jpg"))
        assertTrue(path, path.contains("&resume=0&ep=0"))
        // movieId 保持原样拼进路径段（与改造前一致，不加 encode）
        assertEquals("detail/12345", path.substringBefore('?'))
    }

    @Test
    fun `detail 续播参数按原值拼接`() {
        val path = Routes.detail("9", "t", "p", resumeMs = 90_000L, episodeId = 3)
        assertTrue(path, path.contains("&resume=90000&ep=3"))
    }

    @Test
    fun `tmdbDetail 路径形状`() {
        val path = Routes.tmdbDetail("movie", 603, "黑客帝国", "")
        assertTrue(path, path.startsWith("detail/tmdb/movie/603?title="))
        assertTrue(path, path.contains("&poster="))
    }

    @Test
    fun `tmdbSection 与人名编码`() {
        assertTrue(Routes.tmdbSection("hot", "热门推荐").startsWith("tmdb_section/hot?title="))
        assertEquals("person/42?name=" + Routes.encode("张 三"), Routes.person(42, "张 三"))
    }

    @Test
    fun `watchlist 直接用枚举名`() {
        assertEquals("watchlist/HISTORY", Routes.watchlist("HISTORY"))
    }

    @Test
    fun `模板常量与构造器保持同一批参数名`() {
        listOf("movieId", "title", "poster", "resume", "ep").forEach {
            assertTrue("detail 模板缺少 $it", Routes.DETAIL.contains("{$it}"))
        }
        listOf("type", "tmdbId", "title", "poster").forEach {
            assertTrue("tmdb detail 模板缺少 $it", Routes.TMDB_DETAIL.contains("{$it}"))
        }
    }
}
