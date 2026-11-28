package com.damon.mobilebox.core.text

/**
 * 片名归一与年份提取。
 *
 * 同一套规则服务于两件互相独立的事：TMDB 刮削时比较片名，以及观影历史/追剧清单判断
 * 「是不是同一部作品」。所以它放在与 TMDB 无关的 `core/text`，改这里会同时影响两条路径，
 * 调整前先补用例。
 */
object TitleNormalizer {
    /** 括号内容（年份 / 别名 / 清晰度）、季数后缀、画质标签这类噪声，比对前先剥掉。 */
    private val NOISE = listOf(
        Regex("[（(\\[【].*?[)）\\]】]"),
        Regex("第\\s*[一二三四五六七八九十百\\d]+\\s*[季部]"),
        Regex("(?i)\\b(s\\d{1,2}|season\\d{1,2}|part\\d)\\b"),
        Regex("(?i)\\b(hd|bd|uhd|4k|2160p|1080p|720p|tc|ts|dvd|cam|web-?dl|remux)\\b")
    )

    private val SUFFIX_NOISE = listOf(
        "hd", "bd", "4k", "1080p", "720p", "tc", "ts",
        "全集", "高清", "超清", "蓝光", "完整版", "国语版", "粤语版", "未删减", "抢先版", "预告片", "预告", "修复版",
        "中字", "双字", "国粤双语", "中文字幕", "普通话版"
    )

    /** 归一化：去噪声、去大小写、去空白与标点。只保留可比较的字面内容。 */
    fun normalize(raw: String): String {
        var s = raw
        NOISE.forEach { s = it.replace(s, " ") }
        s = s.lowercase()
        s = s.replace(Regex("[\\s\\p{Punct}·、，。！？：；“”‘’（）《》【】「」…—－]+"), "")
        // 循环剥除多次（防止出现类似 "1080p高清" 叠加后缀）
        var changed = true
        while (changed) {
            changed = false
            for (suffix in SUFFIX_NOISE) {
                if (s.endsWith(suffix) && s.length > suffix.length) {
                    s = s.removeSuffix(suffix)
                    changed = true
                }
            }
        }
        return s.trim()
    }

    /** 剥离归一化标题末尾紧跟的 4 位年份数字（如 "我们的宿舍2025" -> "我们的宿舍"） */
    fun stripTrailingYear(normalizedTitle: String): String {
        if (normalizedTitle.length > 5 && normalizedTitle.takeLast(4).all { it.isDigit() }) {
            val yr = normalizedTitle.takeLast(4).toIntOrNull()
            if (yr != null && yr in 1900..2099) {
                return normalizedTitle.dropLast(4)
            }
        }
        return normalizedTitle
    }

    fun extractYear(raw: String): Int? =
        raw.filter { it.isDigit() }.take(4).toIntOrNull()?.takeIf { it in 1880..2100 }
}
