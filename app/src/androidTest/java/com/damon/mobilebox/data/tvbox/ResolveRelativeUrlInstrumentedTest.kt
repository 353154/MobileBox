package com.damon.mobilebox.data.tvbox

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `resolveRelativeUrl` 的相对路径分支仪器化用例。
 *
 * 函数体里 `Uri.parse(baseUrl)` 走的是 android.net.Uri，JVM 单测里只有会抛
 * "not mocked" 的桩，异常还会被函数自己的 catch 吞掉、返回原样目标 —— 结果看着像
 * 「解析成功」，实际什么也没验证。所以这一条只能在真机/模拟器上跑。
 *
 * 用例描述的是现行行为，不是理想行为：改行为先改这里并说明原因。
 * 站点字段这一层的解析见 JVM 侧的 TvBoxSubscriptionParseTest。
 */
@RunWith(AndroidJUnit4::class)
class ResolveRelativeUrlInstrumentedTest {

    /** 常见的单仓订阅地址：最后一段是文件名，所以 base 目录是它前面的部分 */
    private val base = "https://sub.example.com/tvbox/config.json"
    private val baseDir = "https://sub.example.com/tvbox/"

    @Test
    fun relativeTargetsAreJoinedOntoBaseDirectoryWithoutNormalization() {
        assertEquals("${baseDir}x.m3u8", TvBoxParser.resolveRelativeUrl(base, "./x.m3u8"))
        assertEquals("${baseDir}x.json", TvBoxParser.resolveRelativeUrl(base, "x.json"))

        // 现状如此：不解析 ../，原样拼在 base 目录后面，归一留给下游去解。
        // 「jar 在上一级目录」这类配置拿到的地址是带 ../ 的字面串。
        assertEquals("${baseDir}../a/b.json", TvBoxParser.resolveRelativeUrl(base, "../a/b.json"))

        // 两端空白会被 trim 掉再判断前缀
        assertEquals("${baseDir}x.m3u8", TvBoxParser.resolveRelativeUrl(base, "  ./x.m3u8  "))
    }

    @Test
    fun absoluteAndClanUrlsAreReturnedVerbatim() {
        val absolute = listOf(
            "http://cdn.example.com/a.json",
            "https://cdn.example.com/a.json",
            "clan://localhost/spider/index"
        )
        for (url in absolute) {
            assertEquals(url, TvBoxParser.resolveRelativeUrl(base, url))
        }

        // 现状如此：前缀判断是大小写敏感的，全大写 scheme 会被当成相对路径拼下去，
        // 得到一个 http:// 起始但不指向原主机的地址。
        assertEquals(
            "${baseDir}HTTPS://cdn.example.com/a.m3u8",
            TvBoxParser.resolveRelativeUrl(base, "HTTPS://cdn.example.com/a.m3u8")
        )
    }

    @Test
    fun leadingSlashIsRelativeToBaseDirectoryNotHostRoot() {
        // 现状如此：只 removePrefix("/") 一次，结果仍是相对 base 目录，
        // 不会回到域名根 —— 写 "/live.txt" 的订阅会指向 …/tvbox/live.txt。
        assertEquals("${baseDir}x.json", TvBoxParser.resolveRelativeUrl(base, "/x.json"))
        // 双斜杠只去一层，剩下的那个留在路径里
        assertEquals("${baseDir}/x.json", TvBoxParser.resolveRelativeUrl(base, "//x.json"))
    }

    @Test
    fun queryStringOnBaseIsDroppedBecauseBaseIsCutAtLastSlash() {
        val withQuery = "https://sub.example.com/tvbox/config.json?v=1&sign=abc"

        // 现状如此：只按最后一个 '/' 截断，查询串整体消失。
        // 订阅地址带 token/sign 时，相对写法的 api 会丢掉这段凭证。
        assertEquals("${baseDir}x.json", TvBoxParser.resolveRelativeUrl(withQuery, "x.json"))
        assertEquals("${baseDir}api.php/provide/vod", TvBoxParser.resolveRelativeUrl(withQuery, "./api.php/provide/vod"))
    }

    @Test
    fun trailingSlashDecidesWhetherLastSegmentIsKeptOrDropped() {
        // 带尾斜杠：最后一段是目录，保留
        assertEquals(
            "https://sub.example.com/tvbox/x.json",
            TvBoxParser.resolveRelativeUrl("https://sub.example.com/tvbox/", "x.json")
        )
        // 不带尾斜杠：最后一段被当文件名丢掉，往上退一级
        assertEquals(
            "https://sub.example.com/x.json",
            TvBoxParser.resolveRelativeUrl("https://sub.example.com/tvbox", "x.json")
        )
    }

    @Test
    fun baseWithoutAnyPathCollapsesToSchemeOnly() {
        // 现状如此（疑似 bug）：base 里唯一的 '/' 来自 "https://" 本身，
        // 截断后只剩 "https://"，域名整段丢失，结果是不指向任何主机的 https://x.json。
        // 顺带说明：函数里那个走 Uri.scheme/host 的 else 分支，只有 base 连一个 '/' 都没有
        // （比如裸域名 "example.com"）时才够得着，正常订阅地址永远走不到，等于死代码。
        assertEquals("https://x.json", TvBoxParser.resolveRelativeUrl("https://sub.example.com", "x.json"))
    }
}
