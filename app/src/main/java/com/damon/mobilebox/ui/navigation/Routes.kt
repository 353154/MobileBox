package com.damon.mobilebox.ui.navigation

import java.net.URLEncoder

/**
 * 全应用路由的唯一权威来源（Single Source of Truth）。
 *
 * 为什么要有这个文件：改造前每处跳转都自己拼字符串、自己 `URLEncoder.encode` 两次、
 * 每个 composable 自己 `URLDecoder.decode` 三次，同一条 `detail/tmdb/{type}/{tmdbId}`
 * 在 `AppNavigation.kt` 里被手写了 6 遍。加一个路由参数要改十几处，且漏一处就静默丢参数。
 *
 * 分工：
 * - 本文件只管**字符串层**——模板、路径构造、编码。刻意不依赖 Android/Navigation，
 *   因此可以在 JVM 单测里直接验证（见 `RoutesTest`）。
 * - 参数声明与类型化读取在 [NavArgs]；NavHost 只与那两者打交道。
 *
 * ## 编解码契约（A-1，改动前请先读完）
 *
 * Navigation 在**填写参数 Bundle 时已经解码一次**，因此这里只编码、绝不提供 decode。
 * 三条实测结论（`RouteDecodingInstrumentedTest` 在 CPH2723 / API 37 上钉住，不要凭印象改）：
 * - 查询值与路径段都只做 **percent-decode**，`+` **不会被还原成空格** ——
 *   所以空格必须编成 `%20`，不能用 `URLEncoder` 默认的 `+`；
 * - 匹配用的是原始串 `uri.toString()`，所以路径段里的 `/` 必须编成 `%2F` 才能被
 *   `{movieId}` 的 `[^/]+` 吃下，否则整条 route 匹配不上，含 `#` 时更会把后面整段吃掉；
 * - 读取侧（[NavArgs]）**禁止再解码**。历史缺陷是读取侧多解了一次，把「流浪地球+番外」
 *   显示成「流浪地球 番外」；那次多解恰好补上了 `+`→空格 这一步，所以含空格的标题
 *   一直看着正常，去掉多解的同时必须把编码改成 `%20`，否则空格会开始显示成 `+`。
 *
 * 一句话：**编码一次（`%20` / `%2F`），解码交给框架，读取侧直读。**
 *
 * 另有一条禁令：不要从 `NavBackStackEntry.route` 反解参数 —— `NavType.StringType`
 * 回写时用 `Uri.encode` 重新编码，里面的形态与这里构造的并不相同。
 *
 * 约束（RULES R10）：`navigate(` 的目标字符串只能来自本文件。
 */
object Routes {

    /** 首页（底部 Tab 容器，含 Pager 的全部页面）。 */
    const val HOME = "home"

    /** 聚合搜索页。 */
    const val SEARCH = "search"

    /**
     * 采集站影片详情：movieId 是源站 id。
     * resume / ep 供「观看历史」续播；普通入口不传，默认 0 表示浏览态。
     */
    const val DETAIL = "detail/{movieId}?title={title}&poster={poster}&resume={resume}&ep={ep}"

    /**
     * TMDB 影片详情：首页轮播 / 分区页 / 演员年表 / 相关作品共用。
     * TMDB 条目没有采集站 id，详情页自己按 type + tmdbId 取元数据再回源站找线路。
     */
    const val TMDB_DETAIL = "detail/tmdb/{type}/{tmdbId}?title={title}&poster={poster}"

    /** 首页 discover 分区页（热门 / 类型 / 人物 / 高分墙…），sectionKey 见 TmdbSectionScreen。 */
    const val TMDB_SECTION = "tmdb_section/{sectionKey}?title={title}"

    /** 演员作品时间轴页。 */
    const val PERSON = "person/{personId}?name={name}"

    /** 「我的」四类观影列表，type 取 [com.damon.mobilebox.ui.profile.WatchListType] 的枚举名。 */
    const val WATCHLIST = "watchlist/{type}"

    // ---------------------------------------------------------------------
    // 路径构造
    // ---------------------------------------------------------------------

    fun detail(
        movieId: String,
        title: String,
        poster: String,
        resumeMs: Long = 0L,
        episodeId: Int = 0
    ): String = "detail/${encode(movieId)}" +
        "?title=${encode(title)}&poster=${encode(poster)}" +
        "&resume=${resumeMs.coerceAtLeast(0L)}&ep=${episodeId.coerceAtLeast(0)}"

    fun tmdbDetail(mediaType: String, tmdbId: Int, title: String, poster: String): String =
        "detail/tmdb/${encode(mediaType)}/$tmdbId" +
            "?title=${encode(title)}&poster=${encode(poster)}"

    fun tmdbSection(sectionKey: String, title: String): String =
        "tmdb_section/${encode(sectionKey)}?title=${encode(title)}"

    fun person(personId: Int, name: String): String = "person/$personId?name=${encode(name)}"

    /** 入参直接用枚举名，避免 navigation 层依赖 UI 枚举类型。 */
    fun watchlist(typeName: String): String = "watchlist/${encode(typeName)}"

    /**
     * 查询值与路径段共用的编码：percent-encoding，空格编成 `%20`。
     *
     * `URLEncoder` 是**表单**编码，空格编成 `+`；而 Navigation 的解码只做 percent-decode，
     * 不认 `+`（实测见文件头）。所以这里把 `+` 换回 `%20`。
     * 路径段额外要求 `/`、`?`、`#` 不出现（它们是分隔符），percent-encoding 天然满足。
     */
    fun encode(raw: String): String {
        val trimmed = raw.trim()
        return runCatching { URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20") }
            .getOrDefault(trimmed)
    }
}
