package com.damon.mobilebox.ui.navigation

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 路由字符串是全应用跳转的唯一来源，编解码一旦出错表现为「点进去参数丢了」或
 * 「标题少一个字」，靠真机很难发现。这里锁住三件事：编码一次就能被框架解回原文、
 * 路径段不出现分隔符、以及默认值/负数参数。
 *
 * 这里**刻意不测 decode**：`Routes` 不提供解码能力（A-1），读取侧一律直读框架
 * 已经解好的值。框架那一次解码的行为由 `RouteDecodingInstrumentedTest` 在真机上钉死。
 */
class RoutesTest {

    // ---- 查询值：URLEncoder 的输出，经框架一次 percent-decode 必须回到原文 ----

    @Test
    fun `查询值只应被框架解码一次`() {
        listOf(
            "普通标题",
            "带 空格 的标题",
            "流浪地球+番外",
            "100% 好评",
            "a&b=c",
            "#1 集",
            "a/b?c=d&e=f",
            "emoji 🎬 标题"
        ).forEach { raw ->
            val path = Routes.detail("1", raw, "p")
            assertEquals(raw, frameworkQueryDecode(queryValue(path, "title")))
        }
    }

    @Test
    fun `加号与空格各自编成百分号转义`() {
        // A-1 的核心：URLEncoder 把 '+' 编成 %2B，空格编成 '+'（表单语义）—— 后者必须换回 %20，
        // 否则框架解一次会原样留下一个 '+'，标题里的空格就变成加号
        val path = Routes.detail("1", "流浪地球+番外", "p")
        assertTrue(path, path.contains("title=%E6%B5%81%E6%B5%AA%E5%9C%B0%E7%90%83%2B%E7%95%AA%E5%A4%96"))
        val spaced = Routes.detail("1", "流浪 地球", "p")
        assertTrue(spaced, spaced.contains("title=%E6%B5%81%E6%B5%AA%20%E5%9C%B0%E7%90%83"))
        assertFalse("查询值里不该出现表单加号", spaced.substringAfter("?title=").substringBefore('&').contains('+'))
    }

    @Test
    fun `海报地址里的冒号与斜杠被完整编码`() {
        val path = Routes.detail(movieId = "1", title = "t", poster = "https://x/y.jpg")
        assertTrue(path, path.contains("poster=https%3A%2F%2Fx%2Fy.jpg"))
    }

    // ---- 路径段：空格必须是 %20，且不能出现分隔符 ----

    @Test
    fun `纯数字 movieId 的路径形状不变`() {
        val path = Routes.detail(movieId = " 12345 ", title = "t", poster = "p")
        // 两端空白照旧被 trim，不加多余的编码 —— 改造前的期望值必须继续成立
        assertEquals("detail/12345", path.substringBefore('?'))
    }

    @Test
    fun `路径段里的斜杠与空格必须被编码`() {
        val path = Routes.detail(movieId = "A/B 测试", title = "t", poster = "p")
        assertEquals("detail/A%2FB%20%E6%B5%8B%E8%AF%95", path.substringBefore('?'))
    }

    @Test
    fun `路径段不出现任何分隔符与表单加号`() {
        // 分隔符会让整条 route 匹配不上（'/'）、或把查询段整段吃掉（'?' '#')；
        // '+' 则会被路径段的 Uri.decode 原样保留，等于多出一个字符
        listOf("A/B 测试", "a?b#c", "x+y", "  ", "100%").forEach { id ->
            val segment = Routes.detail(id, "t", "p").substringAfter("detail/").substringBefore('?')
            listOf('/', '?', '#', '+', ' ').forEach { bad ->
                assertFalse("路径段「$segment」不该含 '$bad'", segment.contains(bad))
            }
        }
    }

    @Test
    fun `路径段的解码语义只认 percent-encoding`() {
        // 框架对路径段用的 Uri.decode 与查询侧的 URLDecoder 不同：它不把 '+' 当空格。
        // 所以路径段编码必须把空格写成 %20（见 encodePathSegment），否则会多出一个 '+'
        assertEquals("A/B test", percentDecode("A%2FB%20test"))
        assertEquals("x+y", percentDecode("x%2By"))
        // 反证：若误用查询侧编码（空格→'+'），同一串经路径解码就回不到原文
        assertEquals("A+B", percentDecode("A+B"))
    }

    @Test
    fun `tmdbDetail 的媒体类型也走路径段编码`() {
        assertEquals("detail/tmdb/movie/603", Routes.tmdbDetail("movie", 603, "黑客帝国", "").substringBefore('?'))
        assertEquals("detail/tmdb/a%2Fb/603", Routes.tmdbDetail("a/b", 603, "t", "p").substringBefore('?'))
    }

    @Test
    fun `person 只编查询值不编数字 id`() {
        assertEquals("person/42?name=" + Routes.encode("张 三"), Routes.person(42, "张 三"))
        assertEquals("person/42", Routes.person(42, "张 三").substringBefore('?'))
    }

    @Test
    fun `watchlist 直接用枚举名`() {
        assertEquals("watchlist/HISTORY", Routes.watchlist("HISTORY"))
    }

    // ---- 默认值与负数 ----

    @Test
    fun `detail 默认续播值为 0`() {
        val path = Routes.detail("1", "t", "p")
        assertTrue(path, path.contains("&resume=0&ep=0"))
    }

    @Test
    fun `detail 续播参数按原值拼接`() {
        val path = Routes.detail("9", "t", "p", resumeMs = 90_000L, episodeId = 3)
        assertTrue(path, path.contains("&resume=90000&ep=3"))
    }

    @Test
    fun `负数续播参数被归零而不是进 URL`() {
        val path = Routes.detail("9", "t", "p", resumeMs = -1L, episodeId = -2)
        assertTrue(path, path.contains("&resume=0&ep=0"))
    }

    // ---- 模板 ----

    @Test
    fun `模板常量与构造器保持同一批参数名`() {
        listOf("movieId", "title", "poster", "resume", "ep").forEach {
            assertTrue("detail 模板缺少 $it", Routes.DETAIL.contains("{$it}"))
        }
        listOf("type", "tmdbId", "title", "poster").forEach {
            assertTrue("tmdb detail 模板缺少 $it", Routes.TMDB_DETAIL.contains("{$it}"))
        }
    }

    private fun queryValue(path: String, key: String): String =
        path.substringAfter('?').split('&')
            .first { it.substringBefore('=') == key }
            .substringAfter('=')

    /**
     * 模拟 Navigation 填 Bundle 时的那一次解码：**只做 percent-decode，`+` 不转空格**。
     *
     * 这一条是在真机上实测出来的（`RouteDecodingInstrumentedTest`），与 `URLDecoder.decode`
     * 的表单语义不同 —— 所以编码侧必须自己把空格编成 `%20`。
     */
    private fun frameworkQueryDecode(encoded: String): String = percentDecode(encoded)

    /** 模拟框架的解码：只把 `%XX` 还原成字节再按 UTF-8 解码，`+` 保持原样。 */
    private fun percentDecode(encoded: String): String {
        val bytes = ByteArrayOutputStream(encoded.length)
        var i = 0
        while (i < encoded.length) {
            val c = encoded[i]
            if (c == '%' && i + 2 < encoded.length) {
                bytes.write(encoded.substring(i + 1, i + 3).toInt(16))
                i += 3
            } else {
                bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
            }
        }
        return bytes.toByteArray().toString(Charsets.UTF_8)
    }
}
