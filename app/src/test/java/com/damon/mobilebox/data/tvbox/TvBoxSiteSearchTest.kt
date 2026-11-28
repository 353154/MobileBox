package com.damon.mobilebox.data.tvbox

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvBoxSiteSearchTest {
    private fun site(api: String, searchable: Int? = 1) =
        TvBoxSite(key = "k", name = "n", api = api, searchable = searchable)

    @Test
    fun canSearchRequiresHttpApiAndEnabledSearch() {
        assertTrue(site("https://example.test/api.php/provide/vod").canSearch)
        assertTrue(site("HTTP://example.test/api").canSearch)
        // 旧订阅可能不写 searchable，按默认允许搜索处理。
        assertTrue(site("https://example.test/api", searchable = null).canSearch)
        assertFalse(site("https://example.test/api", searchable = 0).canSearch)
        // json 路径、clan:// 与空地址都发不出请求。
        assertFalse(site("csp_Example").canSearch)
        assertFalse(site("clan://example").canSearch)
        assertFalse(site("").canSearch)
    }
}
