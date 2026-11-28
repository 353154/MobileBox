package com.damon.mobilebox.core.model

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDetailCacheContractTest {
    @Test
    fun `旧版详情缓存无需迁移即可读取和重写`() {
        // WatchStore 持久化的是字段 JSON，不包含 Kotlin 或 Java 类名。
        val cached = """
            [{"id":"42","title":"示例影片","subtitle":"全一集","rating":"8.0","year":"2026",
              "category":"电影","tags":["剧情"],"description":"示例","posterUrl":"https://example.test/a.jpg",
              "routes":[{"routeId":"r1","routeName":"线路","tag":"直连","siteName":"站点",
                "episodes":[{"episodeId":1,"name":"第 1 集","streamUrl":"https://example.test/e.m3u8"}]}],
              "actor":"演员","director":"导演"}]
        """.trimIndent()
        val gson = Gson()
        val type = object : TypeToken<List<VideoDetailData>>() {}.type
        val details = gson.fromJson<List<VideoDetailData>>(cached, type)
        val route = details.single().routes.single()
        assertEquals("42", details.single().id)
        assertEquals("站点", route.siteName)
        assertEquals("https://example.test/e.m3u8", route.episodes.single().streamUrl)
        assertEquals(JsonParser.parseString(cached), JsonParser.parseString(gson.toJson(details)))
    }
}
