package com.damon.mobilebox.core.format

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

/**
 * 时间格式化是纯函数，也是全应用展示口径的唯一来源，必须有测试锁住边界。
 */
class TimeFormatTest {
    private val oldLocale = Locale.getDefault()
    private val oldTimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(oldTimeZone)
        Locale.setDefault(oldLocale)
    }

    @Test
    fun `clock 不足一小时用 mm ss`() {
        assertEquals("00:00", TimeFormat.clock(0))
        assertEquals("00:05", TimeFormat.clock(5_000))
        assertEquals("00:59", TimeFormat.clock(59_999))
        assertEquals("01:00", TimeFormat.clock(60_000))
        assertEquals("59:59", TimeFormat.clock(3_599_999))
    }

    @Test
    fun `clock 满一小时用 h mm ss 且小时不补零`() {
        assertEquals("1:00:00", TimeFormat.clock(3_600_000))
        assertEquals("1:02:03", TimeFormat.clock(3_723_000))
        assertEquals("10:00:00", TimeFormat.clock(36_000_000))
        assertEquals("01:00:00", TimeFormat.playerClock(3_600_000))
        assertEquals("59:59", TimeFormat.playerClock(3_599_999))
    }

    @Test
    fun `clock 负数按零处理`() {
        assertEquals("00:00", TimeFormat.clock(-1))
        assertEquals("00:00", TimeFormat.clock(-120_000))
    }

    @Test
    fun `watchDuration 文案分档`() {
        assertEquals("0 秒", TimeFormat.watchDuration(0))
        assertEquals("0 秒", TimeFormat.watchDuration(-5_000))
        assertEquals("1 秒", TimeFormat.watchDuration(500))
        assertEquals("59 秒", TimeFormat.watchDuration(59_000))
        assertEquals("1 分钟", TimeFormat.watchDuration(60_000))
        assertEquals("59 分钟", TimeFormat.watchDuration(59 * 60_000L))
        assertEquals("1 小时", TimeFormat.watchDuration(60 * 60_000L))
        assertEquals("1 小时 5 分钟", TimeFormat.watchDuration(65 * 60_000L))
        assertEquals("2 小时", TimeFormat.watchDuration(120 * 60_000L))
    }

    @Test
    fun `dayStamp 缺值返回空串，有值返回月日时分`() {
        assertEquals("", TimeFormat.dayStamp(0))
        assertEquals("", TimeFormat.dayStamp(-1))
        assertEquals("01月01日 00:00", TimeFormat.dayStamp(86_400_000L * 365L))
    }

    @Test
    fun `timeRange 保留跨午夜的起止时刻`() {
        assertEquals("23:50-00:10", TimeFormat.timeRange(85_800_000L, 87_000_000L))
    }

    @Test
    fun `EPG 保留紧凑时间格式和时区后缀`() {
        assertEquals(86_400_000L, DateParse.epgTime(" 19700102080000 +0800 "))
        assertEquals(86_400_000L, DateParse.epgTime("19700102000000"))
        assertNull(DateParse.epgTime(null))
        assertNull(DateParse.epgTime("无节目时间"))
    }

    @Test
    fun `EPG 无后缀时间随设备时区调整，显式时区不受影响`() {
        assertEquals(86_400_000L, DateParse.epgTime("19700102000000"))
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+08:00"))
        assertEquals(57_600_000L, DateParse.epgTime("19700102000000"))
        assertEquals(86_400_000L, DateParse.epgTime("19700102000000 +0000"))
    }

    @Test
    fun `EPG 日键与截图时间戳保持原格式`() {
        assertEquals("19700102", DateParse.dayKey(86_400_000L))
        assertEquals("19700102_000000", DateParse.fileStamp(86_400_000L))
    }

    @Test
    fun `transferRate 三档单位`() {
        assertEquals("0 B/s", TimeFormat.transferRate(0f))
        assertEquals("512 B/s", TimeFormat.transferRate(512f))
        assertEquals("2 KB/s", TimeFormat.transferRate(2048f))
        assertEquals("1.5 MB/s", TimeFormat.transferRate(1024f * 1024f * 1.5f))
    }
}
