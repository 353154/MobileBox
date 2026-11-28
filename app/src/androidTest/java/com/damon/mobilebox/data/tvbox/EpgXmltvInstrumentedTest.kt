package com.damon.mobilebox.data.tvbox

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPOutputStream

/**
 * XMLTV 节目单与 gzip 分支的仪器化用例。
 *
 * 这两条路径 JVM 单测永远覆盖不到：解析入口用 `android.util.Xml`（真机实现才存在），
 * 解压分支读的是 `response.body.bytes()`。用本机 MockWebServer 喂内容，不碰外网。
 *
 * 用例描述的是现行行为，不是理想行为：改行为先改这里并说明原因。
 */
@RunWith(AndroidJUnit4::class)
class EpgXmltvInstrumentedTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /** 本地时区下把毫秒格式化成 `yyyy-MM-dd HH:mm`，用来做可读断言。 */
    private fun localStamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .also { it.timeZone = TimeZone.getDefault() }
            .format(Date(millis))

    @Test
    fun parseXmltvKeepsOrderDropsInvalidSlotsAndAliasesDisplayName() {
        // 故意乱序、重复 start、stop 早于 start（应被丢弃）、以及三种时间写法
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="CCTV1"><display-name>CCTV-1 综合</display-name></channel>
              <programme start="20260128130000 +0800" stop="20260128140000 +0800" channel="CCTV1">
                <title>新闻直播间</title>
              </programme>
              <programme start="20260128120000 +0800" stop="20260128130000 +0800" channel="CCTV1">
                <title>朝闻天下</title>
              </programme>
              <programme start="20260128120000 +0800" stop="20260128123000 +0800" channel="CCTV1">
                <title>重复的同一时段</title>
              </programme>
              <programme start="20260128150000 +0800" stop="20260128140000 +0800" channel="CCTV1">
                <title>stop 早于 start 的坏数据</title>
              </programme>
              <programme start="2026-01-28 16:00:00" stop="2026-01-28 17:00:00" channel="CCTV1">
                <title>连字符写法</title>
              </programme>
            </tv>
        """.trimIndent()
        server.enqueue(MockResponse().setBody(xml))

        val result = runBlocking { TvBoxParser.fetchEpg(server.url("/epg.xml").toString()) }
        val programs = result.getOrThrow()

        // 归一化后 id 与 display-name 两种 key 都能命中（CCTV-1 综合 -> cctv1）
        val slots = programs["cctv1"]
        requireNotNull(slots) { "归一化 key 缺失，实际 keys=${programs.keys}" }

        // 乱序输入按 start 升序输出，重复 start 只留一条，坏数据被丢
        assertEquals(
            listOf("朝闻天下", "新闻直播间", "连字符写法"),
            slots.map { it.title }
        )
        assertFalse(slots.any { it.title.contains("坏数据") })
        assertTrue(slots.all { it.endMillis > it.startMillis })
    }

    @Test
    fun hyphenatedTimeIsParsedInLocalZoneNotSwallowedByCompactFormat() {
        // D-8 的实测点：紧凑格式 yyyyMMddHHmmss 与连字符写法同处一张格式表，
        // 这里固定「连字符写法落到本地时区的 16:00」这一现行结果。
        val xml = """
            <tv>
              <channel id="CCTV1"><display-name>CCTV-1</display-name></channel>
              <programme start="2026-01-28 16:00:00" stop="2026-01-28 17:00:00" channel="CCTV1">
                <title>连字符写法</title>
              </programme>
              <programme start="20260128180000" stop="20260128190000" channel="CCTV1">
                <title>紧凑写法</title>
              </programme>
            </tv>
        """.trimIndent()
        server.enqueue(MockResponse().setBody(xml))

        val slots = runBlocking { TvBoxParser.fetchEpg(server.url("/epg.xml").toString()) }
            .getOrThrow()["cctv1"]
        requireNotNull(slots) { "没有解析出节目" }

        val hyphen = slots.first { it.title == "连字符写法" }
        val compact = slots.first { it.title == "紧凑写法" }
        assertEquals("2026-01-28 16:00", localStamp(hyphen.startMillis))
        assertEquals("2026-01-28 18:00", localStamp(compact.startMillis))
    }

    @Test
    fun gzipEpgIsInflatedBeforeParsing() {
        val xml = """
            <tv>
              <channel id="CCTV5"><display-name>CCTV5体育</display-name></channel>
              <programme start="20260128083000 +0800" stop="20260128100000 +0800" channel="CCTV5">
                <title>体育晨报</title>
              </programme>
            </tv>
        """.trimIndent()
        val compressed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(xml.toByteArray(Charsets.UTF_8)) }
        }.toByteArray()
        server.enqueue(MockResponse().setBody(Buffer().write(compressed)))

        // 后缀判断优先：地址带 .gz 即按 gzip 解，不看内容嗅探
        val slots = runBlocking { TvBoxParser.fetchEpg(server.url("/epg.xml.gz").toString()) }
            .getOrThrow()["cctv5"]
        requireNotNull(slots) { "gzip 分支没有解析出节目" }
        assertEquals("体育晨报", slots.single().title)
    }

    @Test
    fun nonSuccessResponseFailsInsteadOfReturningEmptyMap() {
        server.enqueue(MockResponse().setResponseCode(503))
        val result = runBlocking { TvBoxParser.fetchEpg(server.url("/epg.xml").toString()) }
        assertTrue(result.isFailure)
    }
}
