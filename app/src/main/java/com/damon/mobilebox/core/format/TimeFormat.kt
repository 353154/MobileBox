package com.damon.mobilebox.core.format

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 应用的时刻、播放进度与观看时长展示口径。不负责外部协议日期的解析。 */
object TimeFormat {

    /**
     * 时间轴/进度：不足 1 小时 `mm:ss`，满 1 小时 `h:mm:ss`。
     * 负数按 0 处理（播放器 seek 期间会短暂出现负偏移）。
     */
    fun clock(millis: Long): String = elapsed(millis, "%d:%02d:%02d")

    /** 播放器延续两位小时的显示口径，观影记录则不补零。 */
    fun playerClock(millis: Long): String = elapsed(millis, "%02d:%02d:%02d")

    private fun elapsed(millis: Long, hourFormat: String): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val seconds = totalSeconds % 60L
        val minutes = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return if (hours > 0L) {
            String.format(Locale.getDefault(), hourFormat, hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * 累计观看时长文案：`0 秒` / `N 秒` / `N 分钟` / `X 小时 Y 分钟`。
     *
     * 0 毫秒必须如实显示「0 秒」：旧实现用 `coerceAtLeast(1L)` 会把空分类写成「1 秒」，
     * 让「共 1 条剧集记录」看起来凭空多统计了一部电影（用户 17:13 反馈）。
     * 不足 1 秒但非 0 的按「1 秒」显示，避免出现「0 秒」和「有记录」自相矛盾。
     */
    fun watchDuration(millis: Long): String {
        if (millis <= 0L) return "0 秒"
        val seconds = millis / 1000L
        if (seconds < 1L) return "1 秒"
        if (seconds < 60L) return "$seconds 秒"
        val totalMinutes = seconds / 60L
        if (totalMinutes < 60L) return "$totalMinutes 分钟"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (minutes == 0L) "$hours 小时" else "$hours 小时 $minutes 分钟"
    }

    /** 列表时间戳：`MM月dd日 HH:mm`。0 或负数返回空串（缺值不显示）。 */
    fun dayStamp(millis: Long): String =
        if (millis <= 0L) "" else dateFormat("MM月dd日 HH:mm").format(Date(millis))

    /** 当天时刻：`HH:mm`（EPG、时间轴刻度用）。 */
    fun clockOfDay(millis: Long): String =
        dateFormat("HH:mm").format(Date(millis))

    /** 节目单区间：`08:00-09:30`。 */
    fun timeRange(startMillis: Long, endMillis: Long): String =
        "${clockOfDay(startMillis)}-${clockOfDay(endMillis)}"

    /** 实时下行速率：系统计数换算，不编造数值。 */
    fun transferRate(bytesPerSec: Float): String = when {
        bytesPerSec >= 1024f * 1024f ->
            String.format(Locale.US, "%.1f MB/s", bytesPerSec / 1024f / 1024f)
        bytesPerSec >= 1024f ->
            String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024f)
        else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
    }

    /** SimpleDateFormat 非线程安全：每次新建，避免共享实例被并发格式化撕裂。 */
    private fun dateFormat(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault())
}
