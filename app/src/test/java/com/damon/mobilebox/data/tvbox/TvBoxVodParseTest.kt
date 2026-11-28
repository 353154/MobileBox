package com.damon.mobilebox.data.tvbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 采集站详情 → 播放线路的转换：`vod_play_from` / `vod_play_url` 是全应用唯一的线路来源，
 * 播放器、追剧清单和历史都读这份结果。
 *
 * 这里的用例描述的是现行实现（含几处已知限制），改动解析规则前先改这里并说明原因。
 *
 * 写法说明：TVBox 协议用 `$$$` 分隔线路、`#` 分隔分集、`$` 分隔「集名 + 地址」。
 * Kotlin 字符串里 `$` 是模板起始符，所以单个分隔符写成 `\$`，三连用 [sep] 拼接。
 */
class TvBoxVodParseTest {

    private val sep = "\$\$\$"

    private fun vod(
        playFrom: String? = null,
        playUrl: String? = null,
        remarks: String? = null,
        year: String? = null,
        typeName: String? = null,
        score: String? = null,
        content: String? = null,
        pic: String? = null
    ) = MacCmsVod(
        vodId = 42,
        vodName = "繁花",
        vodRemarks = remarks,
        vodPic = pic,
        vodYear = year,
        typeName = typeName,
        vodScore = score,
        vodContent = content,
        vodPlayFrom = playFrom,
        vodPlayUrl = playUrl
    )

    @Test
    fun twoRoutesKeepTheirOrderAndUppercaseTheFlag() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(
                playFrom = "youku" + sep + "qq",
                playUrl = "第1集\$http://a/1.m3u8#第2集\$http://a/2.m3u8" +
                    sep + "正片\$http://b/1.m3u8"
            ),
            siteName = "源A"
        )

        assertEquals(listOf("route_0", "route_1"), detail.routes.map { it.routeId })
        // 线路名来自 vod_play_from 并统一转大写（中文原样）
        assertEquals(listOf("YOUKU", "QQ"), detail.routes.map { it.routeName })
        assertEquals(listOf(1, 2), detail.routes[0].episodes.map { it.episodeId })
        assertEquals(listOf("第1集", "第2集"), detail.routes[0].episodes.map { it.name })
        assertEquals(listOf("http://a/1.m3u8", "http://a/2.m3u8"), detail.routes[0].episodes.map { it.streamUrl })
        assertEquals("源A", detail.routes[0].siteName)
        assertEquals("直连", detail.routes[0].tag)
    }

    @Test
    fun tokenWithoutSeparatorIsTreatedAsWholeFeature() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = "m3u8", playUrl = "http://a/whole.m3u8")
        )

        val episode = detail.routes.single().episodes.single()
        assertEquals("正片", episode.name)
        assertEquals("http://a/whole.m3u8", episode.streamUrl)
    }

    @Test
    fun routeWithoutEpisodesIsDroppedButLaterRouteIdsKeepTheirIndex() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(
                playFrom = "A" + sep + "B" + sep + "C",
                playUrl = "正片\$http://a/1.m3u8" + sep + sep + "正片\$http://c/1.m3u8"
            )
        )

        // 中间线路的播放地址为空 → 整条线路不出现；id 用的是 play_from 的下标，所以从 0 跳到 2
        assertEquals(listOf("route_0", "route_2"), detail.routes.map { it.routeId })
        assertEquals(listOf("A", "C"), detail.routes.map { it.routeName })
    }

    @Test
    fun extraPlayUrlBlocksWithoutFlagAreIgnored() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(
                playFrom = "A",
                playUrl = "正片\$http://a/1.m3u8" + sep + "正片\$http://b/1.m3u8"
            )
        )

        assertEquals(1, detail.routes.size)
        assertEquals(listOf("http://a/1.m3u8"), detail.routes.single().episodes.map { it.streamUrl })
    }

    @Test
    fun episodeIdsFollowTokenPositionsSoBlankSegmentsLeaveGaps() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = "A", playUrl = "第1集\$http://a/1.m3u8##第3集\$http://a/3.m3u8")
        )

        val episodes = detail.routes.single().episodes
        assertEquals(listOf(1, 3), episodes.map { it.episodeId })
        assertEquals(listOf("第1集", "第3集"), episodes.map { it.name })
    }

    @Test
    fun missingPlayFromFallsBackToSampleStream() {
        // 现行回退：没有任何可用线路时塞一条内置示例流，播放器不会空着进不去。
        // 这是界面上的「总有东西可播」，不是真实片源（见任务池 D-7）。
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = null, playUrl = "正片\$http://a/1.m3u8")
        )

        val route = detail.routes.single()
        assertEquals("route_default", route.routeId)
        assertEquals("默认线路", route.routeName)
        val episode = route.episodes.single()
        assertEquals("正片", episode.name)
        assertEquals("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", episode.streamUrl)
    }

    @Test
    fun emptyPlayFromStillBuildsARouteButWithBlankName() {
        // 空串不是 null：play_from 会算作「有一个线路」，于是不走示例流回退，
        // 线路名留空（界面上就是没有名字的线路按钮）。记录现状，不在这里改判据。
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = "", playUrl = "正片\$http://a/1.m3u8")
        )

        val route = detail.routes.single()
        assertEquals("route_0", route.routeId)
        assertEquals("", route.routeName)
        assertEquals(listOf("http://a/1.m3u8"), route.episodes.map { it.streamUrl })
    }

    @Test
    fun hashInsideStreamUrlBreaksTheEpisode() {
        // 已知限制：分集之间用 '#' 分隔，流地址里出现 '#' 会被切成两段；
        // 后半段没有 '$'，于是被当成「正片」再收一条。真实协议里若出现带 '#' 的地址，
        // 需要先拿到样本再改这里，别直接改解析器。
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = "A", playUrl = "第1集\$http://a/live.m3u8#frag")
        )

        val episodes = detail.routes.single().episodes
        assertEquals(2, episodes.size)
        assertEquals("http://a/live.m3u8", episodes[0].streamUrl)
        assertEquals("frag", episodes[1].streamUrl)
    }

    @Test
    fun missingFieldsFallBackToPlaceholders() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(playFrom = "A", playUrl = "正片\$http://a/1.m3u8")
        )

        assertEquals("42", detail.id)
        assertEquals("繁花", detail.title)
        assertEquals("更新至最新", detail.subtitle)
        assertEquals("0.0", detail.rating)
        assertEquals("2026", detail.year)
        assertEquals("影视", detail.category)
        assertEquals("暂无剧情简介", detail.description)
        assertEquals("", detail.posterUrl)
        assertEquals("", detail.actor)
        assertEquals("", detail.director)
    }

    @Test
    fun presentFieldsPassThroughVerbatim() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(
                playFrom = "A",
                playUrl = "正片\$http://a/1.m3u8",
                remarks = "更新至12集",
                year = "2019",
                typeName = "国产剧",
                score = "8.7",
                pic = "http://img/p.jpg"
            )
        )

        assertEquals("更新至12集", detail.subtitle)
        assertEquals("2019", detail.year)
        assertEquals("国产剧", detail.category)
        assertEquals("8.7", detail.rating)
        assertEquals("http://img/p.jpg", detail.posterUrl)
        // 标签顺序：类型、备注，再加两个固定营销词
        assertEquals(listOf("国产剧", "更新至12集", "4K超清", "免嗅探"), detail.tags)
    }

    @Test
    fun htmlTagsAreStrippedFromDescription() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(
            vod(
                playFrom = "A",
                playUrl = "正片\$http://a/1.m3u8",
                content = "<p>  剧情&amp;梗概 </p><br/>"
            )
        )

        // 只去掉标签本身与首尾空白，HTML 实体不解码
        assertEquals("剧情&amp;梗概", detail.description)
    }

    @Test
    fun absoluteUrlsAreReturnedUntouchedButTrimmed() {
        // 相对路径分支要用 android.net.Uri，JVM 单测跑不了，这里只锁提前返回的两类绝对地址。
        assertEquals(
            "https://cdn.example.com/a/b.m3u8",
            TvBoxParser.resolveRelativeUrl("https://site.example.com/cfg/x.json", " https://cdn.example.com/a/b.m3u8 ")
        )
        assertEquals(
            "clan://192.168.1.9:9978/store.json",
            TvBoxParser.resolveRelativeUrl("https://site.example.com/cfg/x.json", "clan://192.168.1.9:9978/store.json")
        )
    }

    @Test
    fun declaredFallbackIsNotEmptySoPlayerNeverGetsAnEmptyRouteList() {
        val detail = TvBoxParser.parseMacCmsVodToDetail(vod())

        assertTrue(detail.routes.isNotEmpty())
        assertTrue(detail.routes.single().episodes.isNotEmpty())
    }
}
