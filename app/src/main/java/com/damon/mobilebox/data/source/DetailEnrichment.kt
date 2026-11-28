package com.damon.mobilebox.data.source

import com.damon.mobilebox.core.model.VideoDetailData
import com.damon.mobilebox.data.tmdb.TmdbMeta

/**
 * 详情页「TMDB 文案 + 订阅源线路」怎么拼的唯一实现（A-3 / B28）。
 *
 * 改造前这三条口径以 lambda 与私有函数的形态住在 `MovieDetailScreen` 的 Composable 里，
 * 其中「评分要够 10 票才采信」被抄了三遍。它们既不该由界面持有（是数据口径，不是排版），
 * 也没法测试（Composable 里的 `remember` 块 JVM 跑不了）。搬到这里之后：
 *
 * - 三条路径各自保留原有语义，**没有合并**：它们的结果不同，混成一条会改掉线上观感；
 * - `MIN_VOTES` 只定义一次；
 * - `DetailEnrichmentTest` 用纯 JVM 用例钉住每一条。
 *
 * 三条路径的分工：
 * | 场景 | 入口 | 路线 / 集数 / 演职员 | 文案 / 图 |
 * | :--- | :--- | :--- | :--- |
 * | 站内进入，刮削成功 | [overlayTmdb] | 源站 | TMDB 覆盖，标签去重后 TMDB 优先 |
 * | TMDB 入口，回源找到可播条目 | [withTmdbCopy] | 源站 | TMDB 覆盖，标签整份换成 TMDB 类型 |
 * | TMDB 入口，没找到源 | [tmdbOnlyDetail] | 无（不带测试流） | 全 TMDB |
 */
object DetailEnrichment {

    /**
     * TMDB 评分采信门槛。
     *
     * 票数太少时分数没有代表性：TMDB 上 1~2 票刷出的 10.0 会把源评分顶掉，用户反而觉得刮坏了。
     * 低于这个票数一律不采信，保留源站评分。
     */
    private const val MIN_VOTES = 10

    /** 采集源把没有分类的条目写成这个占位词，等于「没有分类」。 */
    private const val PLACEHOLDER_CATEGORY = "影视"

    /** TMDB 评分够票数才返回，否则 null 由调用方保留原值。 */
    private fun trustedRating(vote: Double, count: Int): String? =
        if (vote > 0.0 && count >= MIN_VOTES) "%.1f".format(vote) else null

    /**
     * 只有 TMDB 数据、还没有播放源时的详情底座。
     *
     * 绝不带测试流 —— 那会放错片；`routes` 必须是空表，界面据此把「播放资源」区块换成一句说明。
     */
    fun tmdbOnlyDetail(
        movieId: String,
        meta: TmdbMeta?,
        fallbackTitle: String,
        fallbackPoster: String
    ): VideoDetailData {
        val title = meta?.title?.takeIf { it.isNotBlank() }
            ?: fallbackTitle.ifBlank { "影片详情" }
        return VideoDetailData(
            id = movieId,
            title = title,
            subtitle = if (meta?.mediaType == "tv") "剧集" else "电影",
            rating = meta?.let { trustedRating(it.voteAverage, it.voteCount) }.orEmpty(),
            year = meta?.year.orEmpty(),
            category = meta?.genres?.firstOrNull().orEmpty(),
            tags = meta?.genres.orEmpty(),
            description = meta?.overview.orEmpty(),
            posterUrl = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: fallbackPoster,
            routes = emptyList()
        )
    }

    /**
     * 找到订阅源之后合成展示数据：线路 / 集数 / 演职员用源站，文案与年份评分用 TMDB。
     *
     * 为什么不整份用 TMDB：TMDB 没有可播地址；为什么不整份用源站：源站简介常带站点广告、
     * 评分随手填、也没有剧照。两边各取所长。
     *
     * 与 [overlayTmdb] 的差别（不是重复实作）：这里是从 TMDB 条目反查到的源，
     * 标签整份换成 TMDB 的标准分类；`overlayTmdb` 是站内进入后的增强，要保留源站的运营标签。
     */
    fun withTmdbCopy(source: VideoDetailData, meta: TmdbMeta?): VideoDetailData {
        val m = meta ?: return source
        return source.copy(
            title = m.title.takeIf { it.isNotBlank() } ?: source.title,
            description = m.overview.takeIf { it.isNotBlank() } ?: source.description,
            year = m.year.takeIf { it.isNotBlank() } ?: source.year,
            rating = trustedRating(m.voteAverage, m.voteCount) ?: source.rating,
            category = source.category.takeIf { it.isNotBlank() && it != PLACEHOLDER_CATEGORY }
                ?: m.genres.firstOrNull().orEmpty(),
            // TMDB 的类型是标准分类，比源站的运营标签（「高清」「抢看」）更值得占位。
            tags = m.genres.ifEmpty { source.tags },
            posterUrl = m.posterUrl.takeIf { it.isNotBlank() } ?: source.posterUrl
        )
    }

    /**
     * 站内入口的异步刮削增强：源数据先渲染，TMDB 结果回来只替换对应字段。
     *
     * 类型标签用「互相包含」去重而不是字符串相等：源写「科幻片」、TMDB 写「科幻」，
     * 只比相等会让两者并排出现。TMDB 的类型排在前面，源站标签随后补位，最多 6 个。
     */
    fun overlayTmdb(source: VideoDetailData, meta: TmdbMeta?): VideoDetailData {
        val m = meta ?: return source
        return source.copy(
            rating = trustedRating(m.voteAverage, m.voteCount) ?: source.rating,
            year = m.year.takeIf { it.isNotBlank() } ?: source.year,
            category = source.category.takeIf { it.isNotBlank() && it != PLACEHOLDER_CATEGORY }
                ?: m.genres.firstOrNull().orEmpty(),
            description = m.overview.takeIf { it.isNotBlank() } ?: source.description,
            tags = buildList<String> {
                m.genres.forEach { genre ->
                    if (none { it.contains(genre) || genre.contains(it) }) add(genre)
                }
                source.tags.forEach { tag ->
                    if (none { it.contains(tag) || tag.contains(it) }) add(tag)
                }
            }.take(6),
            posterUrl = m.posterUrl.takeIf { it.isNotBlank() } ?: source.posterUrl
        )
    }

    /**
     * 详情页首屏海报的取值顺序：TMDB 高清海报 → 合并后的海报 → 进入页面时带的那张。
     *
     * 来源分三层是因为界面要做交叉淡入：底层保持进入时的海报不动，上层等 TMDB 那张解码完再淡入。
     */
    fun heroPoster(entryPoster: String, mergedPoster: String, tmdbPoster: String?): String {
        val tmdb = tmdbPoster?.takeIf { it.isNotBlank() }
        return when {
            tmdb != null -> tmdb
            mergedPoster.isNotEmpty() -> mergedPoster
            else -> entryPoster
        }
    }
}
