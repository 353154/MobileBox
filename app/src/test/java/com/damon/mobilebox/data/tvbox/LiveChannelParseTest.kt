package com.damon.mobilebox.data.tvbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 直播源文本 → 频道分组：txt（`频道名,url` + `#genre#`）与 m3u（`#EXTINF` + 播放地址）
 * 两条路径共用一个入口，按有没有 `#EXTM3U` 行自适应。
 *
 * 用例描述现行实现，包括几处会影响真实源的行为限制（rtmp 被丢、group-title 会串组、
 * 相对 EPG 地址被过滤）。改判据前先改这里。
 *
 * 说明：解析路径会调用 [TvBoxParser.resolveRelativeUrl]，相对地址分支依赖 `android.net.Uri`，
 * JVM 单测跑不了，因此这里全部使用绝对 http 地址。
 */
class LiveChannelParseTest {

    @Test
    fun txtSplitsGroupsByGenreHeader() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            CCTV1,http://cdn/cctv1.m3u8
            CCTV2,http://cdn/cctv2.m3u8
            地方频道,#genre#
            湖南卫视,http://cdn/hunan.m3u8
            """.trimIndent(),
            "http://cdn/live.txt"
        )

        assertEquals(listOf("央视频道", "地方频道"), groups.map { it.groupName })
        assertEquals(listOf("CCTV1", "CCTV2"), groups[0].channels.map { it.name })
        assertEquals(listOf("湖南卫视"), groups[1].channels.map { it.name })
        assertEquals("地方频道", groups[1].channels[0].group)
    }

    @Test
    fun txtKeepsCommasInsideTheStreamUrl() {
        // 只按第一个逗号切分，地址里再出现逗号属于地址的一部分
        val groups = TvBoxParser.parseLiveChannelsContent(
            "CH,http://cdn/x.m3u8?a=1,2",
            "http://cdn/live.txt"
        )

        assertEquals("http://cdn/x.m3u8?a=1,2", groups.single().channels.single().url)
    }

    @Test
    fun txtSkipsBlankLinesCommentsAndLinesWithoutUrl() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            # 普通注释行
            没有逗号的一行

            CH1,
            CH2,http://cdn/2.m3u8
            """.trimIndent(),
            "http://cdn/live.txt"
        )

        assertEquals(listOf("CH2"), groups.single().channels.map { it.name })
    }

    @Test
    fun txtGenreHeaderWithNoChannelsBeforeItCreatesNoEmptyGroup() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            卫视,#genre#
            浙江卫视,http://cdn/zj.m3u8
            """.trimIndent(),
            "http://cdn/live.txt"
        )

        assertEquals(listOf("卫视"), groups.map { it.groupName })
    }

    @Test
    fun m3uIsDetectedByHeaderAndKeepsGroupMetadata() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U url-tvg="http://epg/a.xml"
            #EXTINF:-1 tvg-id="cctv1" tvg-logo="http://img/c1.png" group-title="央视",CCTV1
            http://cdn/cctv1.m3u8
            #EXTINF:-1 tvg-id="cctv2" tvg-logo="http://img/c2.png" group-title="央视",CCTV2
            http://cdn/cctv2.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        val group = groups.single()
        assertEquals("央视", group.groupName)
        assertEquals(listOf("CCTV1", "CCTV2"), group.channels.map { it.name })
        assertEquals(listOf("cctv1", "cctv2"), group.channels.map { it.tvgId })
        assertEquals(listOf("http://img/c1.png", "http://img/c2.png"), group.channels.map { it.logo })
        assertEquals("央视", group.channels[0].group)
    }

    @Test
    fun m3uEntryWithoutGroupTitleInheritsThePreviousGroup() {
        // 已知限制：group-title 只在出现时更新，缺失的条目沿用上一条的分组，不会回到默认分组
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1 group-title="央视",CCTV1
            http://cdn/cctv1.m3u8
            #EXTINF:-1,CCTV2
            http://cdn/cctv2.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        assertEquals(listOf("央视"), groups.map { it.groupName })
        assertEquals(listOf("CCTV1", "CCTV2"), groups.single().channels.map { it.name })
    }

    @Test
    fun m3uFirstEntryWithoutGroupTitleUsesDefaultGroup() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1,某台
            http://cdn/a.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        assertEquals("默认分组", groups.single().groupName)
    }

    @Test
    fun m3uTvgIdAndLogoDoNotLeakToTheNextChannel() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="a" tvg-logo="http://img/a.png",A
            http://cdn/a.m3u8
            #EXTINF:-1,B
            http://cdn/b.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        val second = groups.single().channels[1]
        assertNull(second.tvgId)
        assertNull(second.logo)
    }

    @Test
    fun m3uNonHttpStreamsAreDropped() {
        // 已知限制：只有 http(s) 地址会被收下，rtmp/rtsp 源在解析阶段就丢了
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1 group-title="G",RTMP台
            rtmp://live/a
            #EXTINF:-1 group-title="G",HTTP台
            http://cdn/b.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        assertEquals(listOf("HTTP台"), groups.single().channels.map { it.name })
    }

    @Test
    fun m3uChannelWithoutNameGetsPositionalPlaceholder() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1 group-title="G",
            http://cdn/a.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        assertEquals("频道 1", groups.single().channels.single().name)
    }

    @Test
    fun m3uGroupsAreOrderedByFirstAppearance() {
        val groups = TvBoxParser.parseLiveChannelsContent(
            """
            #EXTM3U
            #EXTINF:-1 group-title="B",b1
            http://cdn/b1.m3u8
            #EXTINF:-1 group-title="A",a1
            http://cdn/a1.m3u8
            #EXTINF:-1 group-title="B",b2
            http://cdn/b2.m3u8
            """.trimIndent(),
            "http://cdn/live.m3u"
        )

        assertEquals(listOf("B", "A"), groups.map { it.groupName })
        assertEquals(listOf("b1", "b2"), groups[0].channels.map { it.name })
    }

    @Test
    fun emptyContentProducesNoGroups() {
        assertTrue(TvBoxParser.parseLiveChannelsContent("", "http://cdn/live.txt").isEmpty())
    }

    @Test
    fun epgUrlsComeFromTheM3uHeaderAndAreDeduplicated() {
        val urls = TvBoxParser.extractEpgUrls(
            listOf(
                """#EXTM3U x-tvg-url="http://epg/a.xml,http://epg/b.xml" url-tvg="http://epg/a.xml"""",
                "#EXTINF:-1,CCTV1",
                "http://cdn/cctv1.m3u8"
            )
        )

        assertEquals(listOf("http://epg/a.xml", "http://epg/b.xml"), urls)
    }

    @Test
    fun relativeEpgUrlsAreDropped() {
        // 已知限制：只接受 http(s) 的 EPG 地址，同目录的相对路径会被丢掉
        val urls = TvBoxParser.extractEpgUrls(
            listOf("""#EXTM3U url-tvg="epg.xml,https://epg/a.xml"""")
        )

        assertEquals(listOf("https://epg/a.xml"), urls)
    }

    @Test
    fun noM3uHeaderMeansNoEpgUrls() {
        assertTrue(TvBoxParser.extractEpgUrls(listOf("#EXTINF:-1,A", "http://cdn/a.m3u8")).isEmpty())
    }
}
