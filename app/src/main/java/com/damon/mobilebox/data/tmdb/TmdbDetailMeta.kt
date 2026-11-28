package com.damon.mobilebox.data.tmdb

import com.google.gson.Gson

/**
 * 把「一部片」拼成 [TmdbMeta]：详情请求（[fetchDetail]）、演职员与剧照的挑选（[pickCast]、[pickStills]），
 * 以及按 id 补齐全份条目（[load]）。
 *
 * 为什么单独成文件：详情页拿到的是一整份 meta，而它由三份语义不同的东西组成——
 * 主详情、credits、images。裁切规则（裁到几条、宽多少才算剧照）是产品口径，
 * 与「打哪个接口」和「附加块（相关作品 / 预告片 / 分集）」分开写，
 * 改裁切不会碰到缓存，改缓存也不会碰到裁切。
 */
internal object TmdbDetailMeta {

    private val gson = Gson()

    /** 内存没有（冷启动直达）才按 id 拉一次完整详情。失败返回 null，不抛给 UI。 */
    suspend fun load(mediaType: String, tmdbId: Int): TmdbMeta? {
        val cached = TmdbMetaIndex.peek(mediaType, tmdbId)
        // 轮播那份来自 /trending，只有标题 / 图 / 简介 / 评分，**没有演职员和剧照**。
        // 所以「命中就不请求」是错的：详情页要用这两块，缺了必须补一次完整详情。
        if (cached != null && (cached.cast.isNotEmpty() || cached.stills.isNotEmpty())) return cached
        val detail = fetchDetail(tmdbId, mediaType) ?: return cached
        val title = detail.title ?: detail.name.orEmpty()
        if (title.isBlank()) return cached
        val logo = TmdbLogos.pickLogo(detail.images)
        return TmdbMetaIndex.remember(
            TmdbMeta(
                tmdbId = tmdbId,
                mediaType = mediaType,
                title = title,
                overview = detail.overview.orEmpty().trim(),
                voteAverage = detail.voteAverage ?: 0.0,
                voteCount = detail.voteCount ?: 0,
                year = (detail.releaseDate ?: detail.firstAirDate).orEmpty().take(4),
                genres = detail.genres.orEmpty()
                    .mapNotNull { TmdbGenreZh.of(it.name).takeIf(String::isNotBlank) },
                posterUrl = TmdbImage.poster(detail.posterPath),
                backdropUrl = TmdbImage.backdrop(detail.backdropPath),
                logoUrl = logo?.first.orEmpty(),
                logoAspect = logo?.second ?: 0f,
                cast = pickCast(detail),
                stills = pickStills(detail),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun fetchDetail(tmdbId: Int, type: String): TmdbDetailResponse? {
        // 一次请求把详情 + 剧照 + 演职员一起拿回来：append_to_response 不额外计费，
        // 分成多次请求反而让熔断判断变复杂、详情页等待更长。
        // 11-09：预告片改由独立的 `/3/{type}/{id}/videos` 异步拉取（见 videos()）。
        // 主详情请求仍不带 videos / include_video_language —— 它会把 zh-CN 一起带过去，
        // 而 videos 在中文语言过滤下实测返回空列表。
        val body = TmdbTransport.request(
            "/3/$type/$tmdbId",
            mapOf(
                "language" to LANGUAGE,
                "append_to_response" to "images,credits",
                // 只留中文/英文/无语言的图，否则日韩版海报会挤掉可用的剧照。
                "include_image_language" to "zh,en,null"
            )
        ) ?: return null
        return runCatching { gson.fromJson(body, TmdbDetailResponse::class.java) }.getOrNull()
    }

    // ---------------- 剧照 / 演职人员 ----------------

    /**
     * 演职人员：导演（剧集用 created_by 的「主创」）排前，其后按 TMDB 戏份顺序的演员。
     *
     * 裁到 12 条的理由：横滑一屏最多看 6~7 个头像，再多用户也不会划完；
     * 而缓存是 500 条上限的 JSON，每人一条含头像 URL，不裁会让文件白白膨胀。
     * 姓名去重，因为 TMDB 会把同一人按不同部门重复返回。
     */
    fun pickCast(detail: TmdbDetailResponse?): List<TmdbPerson> {
        val credits = detail?.credits ?: return emptyList()
        val directors = credits.crew.orEmpty()
            .filter { it.job == "Director" }
            .mapNotNull { crew ->
                crew.name?.takeIf(String::isNotBlank)
                    ?.let {
                        TmdbPerson(
                            name = it,
                            role = "导演",
                            profileUrl = TmdbImage.profile(crew.profilePath),
                            personId = crew.id
                        )
                    }
            }
        // 剧集没有 Director 这个 crew 职位，主创信息在详情顶层的 created_by 上。
        val creators = detail.createdBy.orEmpty()
            .mapNotNull { crew ->
                crew.name?.takeIf(String::isNotBlank)
                    ?.let {
                        TmdbPerson(
                            name = it,
                            role = "主创",
                            profileUrl = TmdbImage.profile(crew.profilePath),
                            personId = crew.id
                        )
                    }
            }
        val actors = credits.cast.orEmpty()
            .sortedBy { it.order }
            .mapNotNull { member ->
                member.name?.takeIf(String::isNotBlank)?.let {
                    TmdbPerson(
                        name = it,
                        // 角色名为空时显示「演员」，避免头像下面留一条空白
                        role = member.character?.trim().orEmpty().ifBlank { "演员" },
                        profileUrl = TmdbImage.profile(member.profilePath),
                        personId = member.id
                    )
                }
            }
        val leads = (directors + creators).distinctBy { it.name }.take(2)
        val leadNames = leads.mapTo(HashSet()) { it.name }
        val rest = actors.distinctBy { it.name }.filter { it.name !in leadNames }
        return (leads + rest).take(12)
    }

    /** 剧照取全部横版大图。宽度不足 780 的都算缩略图，铺满卡片会糊。 */
    fun pickStills(detail: TmdbDetailResponse?): List<String> =
        detail?.images?.backdrops.orEmpty()
            .filter { (it.width ?: 0) >= 780 }
            .mapNotNull { TmdbImage.still(it.filePath).takeIf(String::isNotBlank) }
            .distinct()
}
