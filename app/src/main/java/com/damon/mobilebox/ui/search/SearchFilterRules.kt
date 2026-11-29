// 筛选的规则：选项表与按分类/年份过滤的纯函数，不含任何 Compose。
// 与 SearchFilterBar.kt 分开，是因为这里能在没有界面的地方被读、被验算；
// 栏位怎么摆、下拉怎么画属于那边。
package com.damon.mobilebox.ui.search

import com.damon.mobilebox.data.tmdb.TmdbGenreZh
import com.damon.mobilebox.data.tmdb.TmdbMeta

/**
 * 筛选栏里的类型选项：**只决定有哪些类型、按什么顺序排**。
 *
 * 中文名统一从 [TmdbGenreZh.fromId] 取。这里原先自己写了一份名字表，其中 `99` 写作「纪录」，
 * 而 `TmdbGenreZh.ID_MAP` 写作「纪录片」——同一类型两个名字。筛选当时能用纯属侥幸：
 * `filterTmdbResults` 用 `contains` 比对（「纪录片」包含「纪录」），换个词就静默失效，
 * 而失配的表现是「筛选不出东西」，很难归因。名字只留一份。
 */
internal val RexGenreOptions: List<Pair<Int?, String>> =
    listOf(null, 28, 35, 10749, 878, 9648, 16, 18, 99, 80, 14, 53)
        .map { id -> id to (id?.let(TmdbGenreZh::fromId) ?: "不限") }

internal val RexYearOptions: List<Pair<String?, String>> = listOf(
    null to "不限",
    "2026" to "2026",
    "2025" to "2025",
    "2024" to "2024",
    "2023" to "2023",
    "2020s" to "2020年代",
    "2010s" to "2010年代",
    "earlier" to "更早"
)

internal fun filterTmdbResults(
    items: List<TmdbMeta>,
    genreId: Int?,
    year: String?
): List<TmdbMeta> {
    if (genreId == null && year == null) return items
    // 用 TmdbGenreZh 的名字而不是筛选栏里那份：卡片上的 `genres` 就是它翻译出来的，
    // 两边取同一份才不会因为「纪录 / 纪录片」这类差异静默失配。
    val targetGenreName = genreId?.let(TmdbGenreZh::fromId).orEmpty()
    return items.filter { item ->
        val genreMatch = targetGenreName.isEmpty() || item.genres.any { it.contains(targetGenreName) }
        val y = item.year.toIntOrNull()
        val yearMatch = when (year) {
            null -> true
            "2020s" -> y != null && y in 2020..2029
            "2010s" -> y != null && y in 2010..2019
            "earlier" -> y != null && y < 2010
            else -> item.year == year
        }
        genreMatch && yearMatch
    }
}
