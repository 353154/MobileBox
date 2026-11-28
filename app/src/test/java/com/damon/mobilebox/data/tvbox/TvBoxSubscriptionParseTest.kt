package com.damon.mobilebox.data.tvbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 订阅文本 → 站点/多仓列表的解析用例。
 *
 * 只钉「拿到已解码的 JSON 文本之后」这一段：网络壳、Base64/AES 解码、gzip 都不在这里。
 * 断言写的是现行实现的真实结果，不是理想语义 —— 想把某条当 bug 修掉，先改这里，
 * 再同步 engineering 台账。
 *
 * 这里的所有站点 api / 多仓 url 都是绝对地址：相对路径分支依赖 android.net.Uri，
 * JVM 上跑不了，由 ResolveRelativeUrlInstrumentedTest 负责。
 */
class TvBoxSubscriptionParseTest {

    private val baseUrl = "https://sub.example.com/tvbox/config.json"

    private fun parse(json: String) = TvBoxParser.parseSubscriptionContent(json, baseUrl)

    private fun sitesOf(json: String): List<TvBoxSite> =
        (parse(json).getOrThrow() as TvBoxSubscriptionResult.SingleConfig).config.sites.orEmpty()

    private fun warehousesOf(json: String): List<TvBoxWarehouse> =
        (parse(json).getOrThrow() as TvBoxSubscriptionResult.MultiWarehouse).warehouses

    @Test
    fun singleConfigKeepsEverySiteInJsonOrderIncludingLiveOnlyOnes() {
        // 解析层不做任何站点过滤：直播专属项（api 是 .m3u）照样留在 sites 里，
        // 剔除它的是 TvBoxRepository.applySingleConfig。这里钉住「谁都没被丢」。
        val json = """
            {
              "spider": "http://cdn.example.com/spider.jar",
              "sites": [
                {"key":"cms","name":"通用CMS","api":"http://a.example.com/api.php/provide/vod","type":0,"searchable":1},
                {"key":"spider","name":"爬虫线路","api":"clan://localhost/spider/index","type":3,"searchable":0,"ext":{"flag":["qq"]}},
                {"key":"live","name":"专属直播频道","api":"https://a.example.com/live.m3u","type":0}
              ]
            }
        """.trimIndent()

        val sites = sitesOf(json)

        assertEquals(listOf("cms", "spider", "live"), sites.map { it.key })
        // 绝对地址与 clan:// 都原样保留；顺带钉住 resolveRelativeUrl 会去掉两端空白
        assertEquals(
            listOf(
                "http://a.example.com/api.php/provide/vod",
                "clan://localhost/spider/index",
                "https://a.example.com/live.m3u"
            ),
            sites.map { it.api }
        )
        assertEquals(1, sites[0].searchable)
        assertEquals(0, sites[1].searchable)
        // ext 是 Any?：Gson 给的是通用结构（Map），不是强类型，值原样带过来
        assertEquals(listOf("qq"), (sites[1].ext as Map<*, *>)["flag"])
        // 模型没有 jar 字段，spider 的 jar 地址在这一层落到 config.spider 上
        assertEquals(
            "http://cdn.example.com/spider.jar",
            (parse(json).getOrThrow() as TvBoxSubscriptionResult.SingleConfig).config.spider
        )
    }

    @Test
    fun missingOptionalSiteFieldsFallBackToGsonZeroValuesNotKotlinDefaults() {
        // 现状（不是笔误）：TvBoxSite 声明了 `type: Int = 1`、`searchable: Int? = 1`，
        // 但 Gson 用反射 + Unsafe 造对象，绕开构造器，Kotlin 默认值一律不生效 ——
        // 缺失的 Int 变 0，缺失的可空类型变 null。所以「没写 type」的站点是 type=0（CMS-XML），
        // 不是文档暗示的 1。
        val json = """{"sites":[{"key":"k","name":"n","api":"http://a.example.com/api.php"}]}"""

        val site = sitesOf(json).single()

        assertEquals("k", site.key)
        assertEquals(0, site.type)
        assertNull(site.searchable)
        assertNull(site.quickSearch)
        assertNull(site.filterable)
        assertNull(site.ext)
    }

    @Test
    fun explicitOptionalSiteFieldsSurviveAndUnknownSiteFieldsAreDropped() {
        // jar / js / playerType 这类字段模型里根本没有，Gson 静默忽略；写了也不报错。
        val json = """
            {"sites":[{"key":"s","name":"爬虫","api":"http://a.example.com/api.php","type":3,
                       "searchable":0,"quickSearch":0,"filterable":0,
                       "jar":"http://cdn.example.com/spider.jar","js":"./js/a.js"}]}
        """.trimIndent()

        val site = sitesOf(json).single()

        assertEquals(3, site.type)
        assertEquals(0, site.searchable)
        assertEquals(0, site.quickSearch)
        assertEquals(0, site.filterable)
        assertEquals("爬虫", site.name)
    }

    @Test
    fun siteMissingApiFailsWholeSubscriptionInsteadOfDroppingThatSite() {
        // 现状如此：api 声明为非空，Gson 却照填 null，紧接着的 resolveRelativeUrl/site.copy
        // 参数检查抛 NPE，整份订阅因此失败 —— 一个坏站点连坐全部站点，没有「跳过」语义。
        val result = parse("""{"sites":[{"key":"k","name":"n"}]}""")

        assertTrue("缺 api 现在会让整份订阅失败", result.isFailure)
        assertTrue("失败原因是 Kotlin 非空参数检查", result.exceptionOrNull() is NullPointerException)
    }

    @Test
    fun siteMissingNameOrKeyAlsoFailsWholeSubscription() {
        val missingName = parse("""{"sites":[{"key":"k","api":"http://a.example.com/api.php"}]}""")
        val missingKey = parse("""{"sites":[{"name":"n","api":"http://a.example.com/api.php"}]}""")

        assertTrue(missingName.isFailure)
        assertTrue(missingName.exceptionOrNull() is NullPointerException)
        assertTrue(missingKey.isFailure)
        assertTrue(missingKey.exceptionOrNull() is NullPointerException)
    }

    @Test
    fun noSitesAtAllFailsWithDedicatedMessage() {
        // 空数组和「根本没有 sites 键」走同一条失败分支（config.sites ?: emptyList() 之后判空）
        val emptyArray = parse("""{"sites":[]}""")
        val noSitesKey = parse("""{"spider":"http://cdn.example.com/spider.jar"}""")

        assertEquals("未在配置中找到可用的 sites 视频站点或 urls 多仓", emptyArray.exceptionOrNull()?.message)
        assertEquals("未在配置中找到可用的 sites 视频站点或 urls 多仓", noSitesKey.exceptionOrNull()?.message)
    }

    @Test
    fun invalidJsonFailsInsteadOfReturningEmptySites() {
        // 完全非法的内容不是「空表」，而是 Result 失败：上层据此提示用户订阅地址不对。
        // 失败类型是 Gson 的 JsonSyntaxException（"Expected BEGIN_OBJECT but was STRING"），
        // 只有「解析出 null」那一种（比如空串）才落到自己的错误文案上。
        val garbage = parse("这不是 JSON")
        val html = parse("<html><body>403 Forbidden</body></html>")
        val blank = parse("")

        assertTrue(garbage.isFailure)
        assertTrue(garbage.exceptionOrNull() !is NullPointerException)
        assertTrue(html.isFailure)
        assertTrue(html.exceptionOrNull() !is NullPointerException)
        // 空串只有绕过 fetchSubscription 的 isBlank 预检才走得到这里
        assertEquals("无法解析有效的 JSON 配置", blank.exceptionOrNull()?.message)
    }

    @Test
    fun urlsArrayWinsOverSitesAndFallbackNamesCountByAcceptedItems() {
        // 多仓判定先于单仓解析：同一个文档里既有 urls 又有 sites 时，sites 完全不看。
        // 缺 name 的对象用「线路 N」兜底，N 取的是已收下的条数 +1，所以被跳过的坏项会让编号错位。
        val json = """
            {"urls":[{"name":"线路A","url":"http://a.example.com/c.json"},
                     {"url":"http://b.example.com/c.json"},
                     "线路C@http://c.example.com/c.json",
                     "http://d.example.com/c.json"],
             "sites":[{"key":"k","name":"n","api":"http://a.example.com/api.php"}]}
        """.trimIndent()

        val warehouses = warehousesOf(json)

        assertEquals(
            listOf("线路A", "线路 2", "线路C", "线路 com/c.json"),
            warehouses.map { it.name }
        )
        assertEquals(
            listOf(
                "http://a.example.com/c.json",
                "http://b.example.com/c.json",
                "http://c.example.com/c.json",
                "http://d.example.com/c.json"
            ),
            warehouses.map { it.url }
        )
    }

    @Test
    fun rootArrayFormSkipsBlankUrlsAndNumbersFallbackNamesByOutputIndex() {
        val json = """
            [{"name":"甲","url":"http://a.example.com/c.json"},
             "乙,http://b.example.com/c.json",
             {"name":"坏","url":"  "},
             "#注释",
             {"url":"http://e.example.com/c.json"}]
        """.trimIndent()

        val warehouses = warehousesOf(json)

        // 空白 url 与 # 注释行被丢；最后一条没有 name，编号按已收下的 2 条算成「线路 3」
        assertEquals(listOf("甲", "乙", "线路 3"), warehouses.map { it.name })
        assertEquals(
            listOf(
                "http://a.example.com/c.json",
                "http://b.example.com/c.json",
                "http://e.example.com/c.json"
            ),
            warehouses.map { it.url }
        )
    }

    @Test
    fun plainTextWarehouseLinesFallBackOnlyWhenJsonParsingThrows() {
        // 现状如此：纯文本多仓是 tryParseMultiWarehouse 的 catch 分支捡起来的 ——
        // 只有 JsonParser 先抛异常才会去按行解析，所以「合法 JSON 但 urls 为空」不会走这里。
        val json = """
            线路A@http://a.example.com/c.json
            # 整行注释
            线路B,http://b.example.com/c.json
            http://c.example.com/c.json
            notaurl
        """.trimIndent()

        val warehouses = warehousesOf(json)

        assertEquals(listOf("线路A", "线路B", "线路 com/c.json"), warehouses.map { it.name })
        assertEquals(
            listOf(
                "http://a.example.com/c.json",
                "http://b.example.com/c.json",
                "http://c.example.com/c.json"
            ),
            warehouses.map { it.url }
        )
    }
}
