package com.damon.mobilebox.data.tmdb

import android.os.SystemClock
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * 人物：首页「热门人物」（[popularPeople]）、其展开页（[fetchPeoplePage]），以及演员作品年表（[personProfile]）。
 *
 * 为什么单独成文件：人物的取值方式和影视条目完全不同——热门人物是从热门剧影的
 * `credits` 里反向提取再补齐，年表要先按 id 或姓名找到人、再把 cast 与 crew 合并成一条条作品；
 * 失败口径也不同（找不到人就返回 null，页面不展开）。这些规则与榜单/搜索无关。
 */
internal object TmdbPeople {

    private val gson = Gson()

    private val popularPeopleByRegion =
        java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<TmdbPerson>>>()

    /**
     * 首页「热门人物」模块与热门人物展开页：
     * 根据当前 TMDB 数据来源语言，从该语种/地区最热门的剧集与电影演职员表中提取代表人物，
     * 并用 `/3/person/popular` 兜底补齐。
     */
    suspend fun popularPeople(pages: Int = 1, force: Boolean = false): List<TmdbPerson> {
        val regionKey = TmdbRegionParams.current().name
        val targetCount = pages * 20
        if (!force) {
            popularPeopleByRegion[regionKey]?.let { (at, cached) ->
                if (cached.size >= (if (pages > 1) 20 else 10) &&
                    SystemClock.elapsedRealtime() - at < TmdbListFeed.ROW_TTL_MS
                ) {
                    return cached.take(targetCount)
                }
            }
        }

        val collected = mutableListOf<TmdbPerson>()
        // 1. 从当前数据源语言的热门剧集与热门电影中并发提取主要演职人员
        val seedWorks = coroutineScope {
            val tvSeeds = async { TmdbHomeRows.onTheAir(6, force) }
            val movieSeeds = async { TmdbHomeRows.nowPlaying(6, force) }
            (tvSeeds.await().take(4) + movieSeeds.await().take(4))
                .distinctBy { "${it.mediaType}:${it.tmdbId}" }
                .take(6)
        }
        if (seedWorks.isNotEmpty()) {
            val castLists = coroutineScope {
                seedWorks.map { work ->
                    async {
                        val body = TmdbTransport.request(
                            "/3/${work.mediaType}/${work.tmdbId}/credits",
                            mapOf("language" to LANGUAGE)
                        ) ?: return@async emptyList<TmdbPerson>()
                        val credits = runCatching {
                            gson.fromJson(body, TmdbCredits::class.java)
                        }.getOrNull() ?: return@async emptyList<TmdbPerson>()
                        val directors = credits.crew.orEmpty()
                            .filter { it.job == "Director" && it.id > 0 && !it.profilePath.isNullOrBlank() }
                            .take(1)
                            .mapNotNull { crew ->
                                val n = crew.name?.trim().orEmpty()
                                val url = TmdbImage.profile(crew.profilePath)
                                if (n.isEmpty() || url.isEmpty()) null
                                else TmdbPerson(name = n, role = "导演", profileUrl = url, personId = crew.id)
                            }
                        val actors = credits.cast.orEmpty()
                            .sortedBy { it.order }
                            .filter { it.id > 0 && !it.profilePath.isNullOrBlank() }
                            .take(6)
                            .mapNotNull { member ->
                                val n = member.name?.trim().orEmpty()
                                val url = TmdbImage.profile(member.profilePath)
                                if (n.isEmpty() || url.isEmpty()) null
                                else TmdbPerson(name = n, role = "演员", profileUrl = url, personId = member.id)
                            }
                        directors + actors
                    }
                }.awaitAll()
            }
            // 交错合并各部热门作品的主演与导演，避免同一部剧的演员扎堆
            val maxCast = castLists.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxCast) {
                for (list in castLists) {
                    if (i < list.size) collected.add(list[i])
                }
            }
        }

        // 2. 若数量不足（或需要展开页更多条目），用 /3/person/popular 补齐
        if (collected.distinctBy { it.personId }.size < targetCount) {
            for (p in 1..pages.coerceIn(1, 2)) {
                val body = TmdbTransport.request(
                    "/3/person/popular",
                    mapOf("language" to LANGUAGE, "page" to p.toString())
                ) ?: continue
                val parsed = runCatching {
                    gson.fromJson(body, TmdbPersonSearchResponse::class.java)
                }.getOrNull()
                parsed?.results.orEmpty().forEach { item ->
                    val name = item.name?.trim().orEmpty()
                    val profileUrl = TmdbImage.profile(item.profilePath)
                    if (item.id > 0 && name.isNotEmpty() && profileUrl.isNotEmpty()) {
                        val role = when (item.department?.trim()) {
                            "Directing" -> "导演"
                            "Writing" -> "编剧"
                            "Production" -> "制片"
                            else -> "演员"
                        }
                        collected.add(
                            TmdbPerson(
                                name = name,
                                role = role,
                                profileUrl = profileUrl,
                                personId = item.id
                            )
                        )
                    }
                }
            }
        }

        val distinct = collected.distinctBy { it.personId }
        if (distinct.isNotEmpty()) {
            popularPeopleByRegion[regionKey] = SystemClock.elapsedRealtime() to distinct
            return distinct.take(targetCount)
        }
        return popularPeopleByRegion[regionKey]?.second.orEmpty().take(targetCount)
    }

    /**
     * 热门人物展开页分页请求：第 1 页融合当前语言代表演员与流行人物榜，后续页按页码递增拉取。
     */
    suspend fun fetchPeoplePage(page: Int = 1): TmdbPageResult<TmdbPerson> {
        if (page == 1) {
            val firstBatch = popularPeople(pages = 1, force = false)
            return TmdbPageResult(firstBatch, hasMore = firstBatch.isNotEmpty())
        }
        val body = TmdbTransport.request(
            "/3/person/popular",
            mapOf("language" to LANGUAGE, "page" to page.toString())
        ) ?: return TmdbPageResult(emptyList(), false)
        val parsed = runCatching {
            gson.fromJson(body, TmdbPersonSearchResponse::class.java)
        }.getOrNull() ?: return TmdbPageResult(emptyList(), false)
        val rawResults = parsed.results.orEmpty()
        val items = rawResults.mapNotNull { item ->
            val name = item.name?.trim().orEmpty()
            val profileUrl = TmdbImage.profile(item.profilePath)
            if (item.id > 0 && name.isNotEmpty() && profileUrl.isNotEmpty()) {
                val role = when (item.department?.trim()) {
                    "Directing" -> "导演"
                    "Writing" -> "编剧"
                    "Production" -> "制片"
                    else -> "演员"
                }
                TmdbPerson(
                    name = name,
                    role = role,
                    profileUrl = profileUrl,
                    personId = item.id
                )
            } else null
        }.distinctBy { it.personId }
        val totalPages = parsed.totalPages.coerceAtMost(500)
        return TmdbPageResult(items, hasMore = page < totalPages && rawResults.isNotEmpty())
    }

    // ---------------- 演员作品年表 ----------------

    private const val PERSON_TTL_MS = 6L * 60 * 60 * 1000
    /** 年表上限： prolific 演员的 combined_credits 动辄两三白条，整页滚不完也没意义。 */
    private const val PERSON_WORK_LIMIT = 60

    private class PersonEntry(val at: Long, val profile: TmdbPersonProfile)

    /** 进程内缓存。详情页点击时已经查过一次，时间轴页命中即首帧有数据。 */
    private val personCache = java.util.concurrent.ConcurrentHashMap<String, PersonEntry>()

    /** 姓名 → personId：订阅源文本没有 id，按姓名搜过一次就别再搜。 */
    private val personNameIndex = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /**
     * 查一位演职人员的作品年表。
     *
     * 有 personId（TMDB credits 带出来的）直接按 id 拉；没有（订阅源 actor 文本兜底）
     * 走 `/3/search/person` 找人。**失败或没有作品一律返回 null**，调用方据此「不展开」时间轴，
     * 与详情页的刮削降级口径一致：TMDB 是增强，不是功能依赖。
     */
    suspend fun personProfile(personId: Int, name: String): TmdbPersonProfile? {
        val cleanName = name.trim()
        if (personId <= 0 && cleanName.isEmpty()) return null
        val key = if (personId > 0) "id:$personId" else "name:$cleanName"
        personCache[key]?.let {
            if (SystemClock.elapsedRealtime() - it.at < PERSON_TTL_MS) return it.profile
        }

        val resolvedId = if (personId > 0) personId
        else personNameIndex[cleanName] ?: searchPerson(cleanName)
            ?.also { personNameIndex[cleanName] = it }
        if (resolvedId == null || resolvedId <= 0) return null

        // combined_credits 一次拿到电影 + 剧集的全部参演/幕后记录，external_ids 给社交账号。
        val body = TmdbTransport.request(
            "/3/person/$resolvedId",
            mapOf(
                "language" to LANGUAGE,
                "append_to_response" to "combined_credits,external_ids"
            )
        ) ?: return null
        val detail = runCatching {
            gson.fromJson(body, TmdbPersonDetailResponse::class.java)
        }.getOrNull() ?: return null

        val works = buildWorks(detail)
        if (works.isEmpty()) return null

        val profile = TmdbPersonProfile(
            personId = resolvedId,
            name = detail.name?.trim().orEmpty().ifBlank { cleanName },
            profileUrl = TmdbImage.profile(detail.profilePath),
            department = detail.department.orEmpty(),
            twitterId = detail.externalIds?.twitterId?.trim().orEmpty(),
            instagramId = detail.externalIds?.instagramId?.trim().orEmpty(),
            works = works
        )
        personCache[key] = PersonEntry(SystemClock.elapsedRealtime(), profile)
        android.util.Log.d("MB-TMDB", "person ${profile.name} -> ${works.size} works")
        return profile
    }

    /** 时间轴页直达时先看缓存（详情点击那次已经填好了）。 */
    fun peekPerson(personId: Int): TmdbPersonProfile? =
        personCache["id:$personId"]?.profile

    /**
     * 按姓名找人：同名时优先「姓名完全一致 → 表演部门 → 热度」，避免搜出一个同名幕后。
     * 只取第一个，年表页不做选人 UI —— 用户点的是某部片里的这个人，不该再让他挑一次。
     */
    private suspend fun searchPerson(name: String): Int? {
        val body = TmdbTransport.request(
            "/3/search/person",
            mapOf("language" to LANGUAGE, "query" to name, "page" to "1")
        ) ?: return null
        val parsed = runCatching {
            gson.fromJson(body, TmdbPersonSearchResponse::class.java)
        }.getOrNull() ?: return null
        return parsed.results.orEmpty()
            .filter { it.id > 0 }
            .maxWithOrNull(
                compareBy<TmdbPersonSearchItem> {
                    if (it.name?.trim().equals(name, ignoreCase = true)) 1 else 0
                }
                    .thenBy { if (it.department == "Acting") 1 else 0 }
                    .thenBy { it.popularity ?: 0.0 }
            )?.id
    }

    /**
     * cast + 主要 crew 合成时间轴。
     *
     * 同一部片既演又导会在 combined_credits 里出现两条，按 `type:id` 合并成一条、
     * 身份并列（截图里的「导演 · Writer · 制作人」就是这个效果）。日期按 ISO 字符串倒序，
     * 无日期的排最后；票数很少的评分由 UI 决定是否显示，这里只原样保留。
     */
    private fun buildWorks(detail: TmdbPersonDetailResponse): List<TmdbPersonWork> {
        val cast = detail.combinedCredits?.cast.orEmpty()
        val crew = detail.combinedCredits?.crew.orEmpty()
            .filter { TmdbJobNames.of(it.job) != null }
        val buckets = LinkedHashMap<String, MutableList<TmdbCreditItem>>()
        (cast + crew).forEach { item ->
            val type = item.mediaType
            if (item.id <= 0 || (type != "movie" && type != "tv")) return@forEach
            if (item.displayTitle.isEmpty()) return@forEach
            buckets.getOrPut("$type:${item.id}") { mutableListOf() }.add(item)
        }
        return buckets.values.mapNotNull { items ->
            val first = items.first()
            val roles = LinkedHashSet<String>()
            items.forEach { item ->
                val job = item.job?.trim().orEmpty()
                if (job.isEmpty()) {
                    val character = item.character?.trim().orEmpty()
                    roles.add(if (character.isEmpty()) "演员" else "饰演 $character")
                } else {
                    TmdbJobNames.of(job)?.let { roles.add(it) }
                }
            }
            if (roles.isEmpty()) return@mapNotNull null
            TmdbPersonWork(
                tmdbId = first.id,
                mediaType = first.mediaType ?: "movie",
                title = first.displayTitle,
                posterPath = items.map { it.posterPath.orEmpty() }
                    .firstOrNull { it.isNotBlank() }.orEmpty(),
                dateText = items.map { it.dateText }
                    .firstOrNull { it.isNotBlank() }.orEmpty(),
                genres = TmdbGenreNames.of(first.genreIds),
                roles = roles.take(3),
                voteAverage = first.voteAverage ?: 0.0,
                voteCount = first.voteCount ?: 0,
                popularity = first.popularity ?: 0.0
            )
        }
            .sortedWith(
                compareByDescending<TmdbPersonWork> { it.dateText }
                    .thenByDescending { it.popularity }
            )
            .take(PERSON_WORK_LIMIT)
    }
}
