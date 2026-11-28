package com.damon.mobilebox.core.format

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 机器用日期格式与外部时间戳解析的唯一实现（RULES R8）。
 *
 * 外部接口与缓存用固定区域设置；用户相册中的文件名保留原有本地化行为。
 *
 * 改造前同一组 EPG 时间格式在 `TvBoxParser` 与 `EpgGlobalSource` 各写一份（三行完全
 * 相同），`yyyyMMdd` 日键在三个文件里各写一次。
 */
object DateParse {

    /**
     * EPG / XMLTV 里出现过的三种时间写法。
     * `SimpleDateFormat` 非线程安全，这里保持单例 + 调用点 `synchronized`，与改造前一致。
     */
    private val epgFormats = listOf(
        SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    )

    /**
     * 每种格式认得的字符串形状，逐条与 [epgFormats] 对齐。
     *
     * `SimpleDateFormat` 默认宽松：`yyyyMMddHHmmss` 去解析 `2026-01-28 16:00:00` 会「成功」，
     * 把负号当成负的月/日，归一化成一个 2025-11-30 的乱值，于是带连字符的节目单整条错位。
     * 先按形状筛，再交给宽松解析器，序号 1 的格式就不会抢走本该归序号 3 的时间。
     */
    private val epgShapes = listOf(
        Regex("""\d{14}\s+\S+"""),
        Regex("""\d{14}(\s+\S+)?"""),
        Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")
    )

    /** 逐个格式尝试解析；全部失败返回 null（调用方据此丢弃该条节目，不猜时间）。 */
    fun epgTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val text = raw.trim()
        val zone = TimeZone.getDefault()
        for ((index, format) in epgFormats.withIndex()) {
            if (!epgShapes[index].matches(text)) continue
            try {
                val parsed = synchronized(format) {
                    // 同进程更换时区后，无后缀时间仍按当前本地时区解析。
                    format.timeZone = zone
                    format.parse(text)
                }
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // 换下一种格式
            }
        }
        return null
    }

    /** 接口与缓存用的日键：`yyyyMMdd`。 */
    fun dayKey(millis: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(millis))

    /** 用户相册中的截图文件名：保留历史的设备区域设置。 */
    fun fileStamp(millis: Long): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date(millis))
}
