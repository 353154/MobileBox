package com.damon.mobilebox.data.settings

import java.util.Locale

/** 地区选项由首页设置与榜单筛选共用，枚举名称也是现有偏好的存储值。 */
enum class TmdbRegionFilter(val label: String, val settingsTitle: String = label) {
    FOLLOW("跟随语言", "跟随系统语言"),
    ZH("中文"),
    WEST("欧美"),
    UK("英剧"),
    TW("台剧"),
    HK("港剧"),
    JA("日文"),
    KO("韩文"),
    TH("泰文");

    fun resolve(globalSetting: TmdbRegionFilter = FOLLOW): TmdbRegionFilter {
        val target = if (this == FOLLOW) globalSetting else this
        return if (target == FOLLOW) fromSystemLocale() else target
    }

    companion object {
        fun fromSystemLocale(): TmdbRegionFilter {
            val locale = Locale.getDefault()
            val lang = locale.language.lowercase()
            val country = locale.country.uppercase()
            return when {
                lang == "zh" && country == "TW" -> TW
                lang == "zh" && (country == "HK" || country == "MO") -> HK
                lang == "zh" -> ZH
                lang == "ja" -> JA
                lang == "ko" -> KO
                lang == "th" -> TH
                lang == "en" && country == "GB" -> UK
                else -> WEST
            }
        }
    }
}
