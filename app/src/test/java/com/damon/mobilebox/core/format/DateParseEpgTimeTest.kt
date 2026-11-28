package com.damon.mobilebox.core.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * EPG / XMLTV 时间解析的契约。
 *
 * 这里钉住的是「形状先对齐、再宽松解析」这条规则：`SimpleDateFormat` 默认宽松，
 * 让紧凑格式去啃带连字符的字符串会得到一个看似成功的乱值，节目单就整条错位。
 * 用例来自真机 XMLTV 用例实测发现的回归（B27）。
 */
class DateParseEpgTimeTest {

    private fun localStamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .also { it.timeZone = TimeZone.getDefault() }
            .format(Date(millis))

    private fun localMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = java.util.Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    @Test
    fun hyphenatedTextIsNotSwallowedByTheCompactFormat() {
        // 修复前：紧凑格式「成功」解析出 2025-11-30 22:08，节目被排到最前面
        val parsed = DateParse.epgTime("2026-01-28 16:00:00")
        assertEquals("2026-01-28 16:00", localStamp(requireNotNull(parsed)))
        assertEquals(localMillis(2026, 1, 28, 16, 0), parsed)
    }

    @Test
    fun compactTextStillParsesInLocalZone() {
        val parsed = DateParse.epgTime("20260128180000")
        assertEquals("2026-01-28 18:00", localStamp(requireNotNull(parsed)))
        assertEquals(localMillis(2026, 1, 28, 18, 0), parsed)
    }

    @Test
    fun compactTextWithZoneSuffixKeepsItsOwnOffset() {
        // 带 +0800 的是绝对时刻：与运行机器在哪个时区无关
        val expected = java.util.Calendar.getInstance(TimeZone.getTimeZone("GMT+0800")).apply {
            clear()
            set(2026, 0, 28, 12, 0, 0)
        }.timeInMillis
        assertEquals(expected, DateParse.epgTime("20260128120000 +0800"))
    }

    @Test
    fun unknownShapesAreRejectedInsteadOfGuessed() {
        assertNull(DateParse.epgTime(null))
        assertNull(DateParse.epgTime(""))
        assertNull(DateParse.epgTime("  "))
        assertNull(DateParse.epgTime("今天 18:00"))
        assertNull(DateParse.epgTime("2026-01-28"))
        assertNull(DateParse.epgTime("2026/01/28 18:00:00"))
    }

    @Test
    fun compactTextWithAnUnparseableSuffixFallsBackToLocalZone() {
        // 现状保留：`+08:00` 这种带冒号的偏移 `yyyyMMddHHmmss Z` 解析不了，
        // 于是落到「14 位数字 + 忽略后缀」那条，按本地时区算。改动前就是这样，不在这里改口径。
        val parsed = DateParse.epgTime("20260128120000 +08:00")
        assertEquals("2026-01-28 12:00", localStamp(requireNotNull(parsed)))
    }
}
