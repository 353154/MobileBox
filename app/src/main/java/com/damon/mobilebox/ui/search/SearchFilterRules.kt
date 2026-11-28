// 筛选的规则：选项表与按分类/年份过滤的纯函数，不含任何 Compose。
// 与 SearchFilterBar.kt 分开，是因为这里能在没有界面的地方被读、被验算；
// 栏位怎么摆、下拉怎么画属于那边。
package com.damon.mobilebox.ui.search

import com.damon.mobilebox.data.tmdb.TmdbMeta

internal val RexGenreOptions: List<Pair<Int?, String>> = listOf(
    null to "不限",
    28 to "动作",
    35 to "喜剧",
    10749 to "爱情",
    878 to "科幻",
    9648 to "悬疑",
    16 to "动画",
    18 to "剧情",
    99 to "纪录",
    80 to "犯罪",
    14 to "奇幻",
    53 to "惊悚"
)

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
    val targetGenreName = genreId?.let { id -> RexGenreOptions.firstOrNull { it.first == id }?.second }
    return items.filter { item ->
        val genreMatch = targetGenreName == null || item.genres.any { it.contains(targetGenreName) }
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
