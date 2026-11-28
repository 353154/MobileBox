package com.damon.mobilebox.data.settings

import java.util.Locale

/**
 * 地区选项由首页设置与榜单筛选共用，枚举名称也是现有偏好的存储值。
 *
 * 两套文案是同一个概念的两个说法，都按**地区**读：
 * - [label] 给筛选 chips 用，短（受宽度限制），沿用它原有的写法；
 * - [settingsTitle] 给设置行与选项弹窗用，长而明确（「中国大陆」「台湾」），
 *   默认项叫「跟随系统」。
 *
 * 改造前 `settingsTitle` 默认取 [label]，于是设置页把「台剧」「日文」这种体裁/语种说法
 * 当成地区显示，副标题写着「当前: 台剧」。这是 D-12 的产品口径：显示地区。
 */
enum class TmdbRegionFilter(val label: String, val settingsTitle: String) {
    FOLLOW("跟随语言", "跟随系统"),
    ZH("中文", "中国大陆"),
    WEST("欧美", "欧美"),
    UK("英剧", "英国"),
    TW("台剧", "台湾"),
    HK("港剧", "香港"),
    JA("日文", "日本"),
    KO("韩文", "韩国"),
    TH("泰文", "泰国");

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
