package com.damon.mobilebox.data.tmdb

import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.data.settings.TmdbRegionFilter

/**
 * 语种 / 地区口径：应用设置里的「数据来源地区」怎么变成 TMDB 的请求参数。
 *
 * 为什么单独成文件：它是设置与接口之间唯一的换算点，与任何具体接口无关。首页行、
 * 分类页、展开页分页、热门人物都要带上同一份口径，改算法时只看这一个文件，
 * 不必在四个业务文件里追 `with_origin_country` 是从哪冒出来的。
 */

/** TMDB 请求统一使用的界面语言。地区只影响内容筛选，不改这条。 */
internal const val LANGUAGE = "zh-CN"

/** 将应用的地区选项映射为 TMDB discover 的语种或原产国参数。 */
internal fun TmdbRegionFilter.queryParams(globalSetting: TmdbRegionFilter = TmdbRegionFilter.FOLLOW): Map<String, String> =
    when (resolve(globalSetting)) {
        TmdbRegionFilter.FOLLOW, TmdbRegionFilter.ZH -> mapOf("with_original_language" to "zh")
        TmdbRegionFilter.WEST -> mapOf("with_origin_country" to "US|CA|FR|DE|ES|IT")
        TmdbRegionFilter.UK -> mapOf("with_origin_country" to "GB")
        TmdbRegionFilter.TW -> mapOf("with_origin_country" to "TW")
        TmdbRegionFilter.HK -> mapOf("with_origin_country" to "HK")
        TmdbRegionFilter.JA -> mapOf("with_original_language" to "ja")
        TmdbRegionFilter.KO -> mapOf("with_original_language" to "ko")
        TmdbRegionFilter.TH -> mapOf("with_original_language" to "th")
    }

/** 当前生效的地区口径的读取点。写成对象成员而不是同名顶层函数，避免与门面的 `activeRegion()` 撞名。 */
internal object TmdbRegionParams {

    /** 当前全局生效的 TMDB 数据来源语言/地区（默认跟随系统语言）。 */
    fun current(): TmdbRegionFilter = PlaybackSettings.prefs.tmdbLanguage.resolve()

    /** [current] 对应的请求参数，即各业务接口要拼进 query 的那一份。 */
    fun params(): Map<String, String> = PlaybackSettings.prefs.tmdbLanguage.queryParams()
}
