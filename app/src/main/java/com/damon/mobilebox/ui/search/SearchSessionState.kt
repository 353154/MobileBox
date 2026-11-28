// 搜索页的会话态：服务模式枚举 + 跨重组的进程内记忆。
// 与 SearchScreen.kt 分开，是因为它不是任何一次组合的局部状态：页面退出再进从这里恢复，
// 清订阅等外部动作也直接改这里（AnimatedMainScreen 引用 SearchMemory），不属于页面渲染逻辑。
package com.damon.mobilebox.ui.search

import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.data.tvbox.SearchHit

/**
 * 搜索服务模式：TMDB 影视库搜索 vs 配置数据源站点搜索
 */
enum class SearchServiceMode {
    TMDB,
    SOURCE
}

internal object SearchMemory {
    var serviceMode: SearchServiceMode = SearchServiceMode.TMDB
    var keyword: String = ""
    var searched: Boolean = false

    var sourceResults: List<SearchHit> = emptyList()
    var sourceUnavailableReason: String? = null
    var sourceNotConfigured: Boolean = false

    var tmdbMovies: List<TmdbMeta> = emptyList()
    var tmdbTvShows: List<TmdbMeta> = emptyList()
    var tmdbPeople: List<TmdbPerson> = emptyList()
    var tmdbUnavailableReason: String? = null

    var browsePeople: List<TmdbPerson> = emptyList()
    var browseMovies: List<TmdbMeta> = emptyList()
    var browseTvShows: List<TmdbMeta> = emptyList()

    fun clearResults() {
        sourceResults = emptyList()
        sourceUnavailableReason = null
        sourceNotConfigured = false
        tmdbMovies = emptyList()
        tmdbTvShows = emptyList()
        tmdbPeople = emptyList()
        tmdbUnavailableReason = null
    }
}
