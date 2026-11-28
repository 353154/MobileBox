package com.damon.mobilebox.data.watch

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.damon.mobilebox.core.text.TitleNormalizer
import com.damon.mobilebox.core.model.VideoDetailData
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 追剧收藏与播放历史的本地持久化。
 *
 * 刻意独立于 TvBoxRepository 的 `tvbox_subscription_prefs` 和主题用的 `settings`：
 * 订阅数据是「换源后可丢弃的缓存」，观影记录是用户资产，两者不能混在同一份文件里，
 * 否则清订阅时会被一起 remove 掉。
 *
 * 全应用只维护一个共享 StateFlow（参照 ThemeManager 的教训）：DataStore 是冷流，
 * 每个订阅点各自 `collectAsState(initial = ...)` 会先渲染一帧空列表，切 Tab 时
 * 收藏数会自己跳一下。这里由 Application 初始化一次、写操作统一走 edit，
 * 落盘后的新值再推回 StateFlow，UI 永远只有一份最新值。
 */
private val Context.watchDataStore by preferencesDataStore(name = "watch_prefs")

/** 一条追剧收藏。只存展示所需的最小字段，详情仍从订阅源现取，避免数据过期。 */
@Immutable
data class FavoriteItem(
    val videoId: String = "",
    val title: String = "",
    val posterUrl: String = "",
    val addedAt: Long = 0L
)

/**
 * 一部影片某一集的观看记录。
 *
 * 一条记录 = 「影片 + 集数」，不是「一次播放会话」：同一集反复播放只更新这一条，
 * 否则历史列表会被同一个人为回退 / 拖动产生的短会话刷屏（用户 16:38 反馈）。
 *
 * watchedMs 是累计观看的墙上时间（含暂停 / 后台，上界近似值，仅供统计卡片）；
 * positionMs / durationMs 才是「看到了哪里」，由播放器进度回调在会话结束时回写。
 */
@Immutable
data class WatchRecord(
    val id: String = "",
    val videoId: String = "",
    val title: String = "",
    val posterUrl: String = "",
    /** 16:9 横版剧照或背景图（观看历史卡片优先展示 16:9 横版截图）。 */
    val backdropUrl: String = "",
    val episodeId: Int = 0,
    val episodeName: String = "",
    val sourceName: String = "",
    val isSeries: Boolean = false,
    val startedAt: Long = 0L,
    val watchedMs: Long = 0L,
    /** 最后一次离开时播放器所在位置（毫秒）。拖动进度条后以新位置为准。 */
    val positionMs: Long = 0L,
    /** 视频总时长（毫秒），用于算进度比例与显示「看到 x / 共 y」。 */
    val durationMs: Long = 0L,
    /** 电视直播频道。统计里单独算一类时长，且不参与「待看 / 在看」的影片派生。 */
    val isLive: Boolean = false
)

object WatchStore {
    private val KEY_FAVORITES = stringPreferencesKey("favorites_json")
    private val KEY_HISTORY = stringPreferencesKey("history_json")
    private val KEY_DETAIL_CACHE = stringPreferencesKey("detail_cache_json")
    private const val HISTORY_LIMIT = 50
    private const val FAVORITE_LIMIT = 200
    private const val DETAIL_CACHE_LIMIT = 40

    private val gson = Gson()
    private val favoriteType = object : TypeToken<List<FavoriteItem>>() {}.type
    private val historyType = object : TypeToken<List<WatchRecord>>() {}.type
    private val detailCacheType = object : TypeToken<List<VideoDetailData>>() {}.type
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 内存中的可播详情缓存（按 id、aliasId、归一化片名索引），保证从历史/追剧点击时 0ms 秒开。 */
    private val detailMemoryCache = ConcurrentHashMap<String, VideoDetailData>()

    @Volatile
    private var initialized = false
    private var store: DataStore<Preferences>? = null

    private val _favorites = MutableStateFlow<List<FavoriteItem>>(emptyList())
    val favorites: StateFlow<List<FavoriteItem>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow<List<WatchRecord>>(emptyList())
    val history: StateFlow<List<WatchRecord>> = _history.asStateFlow()

    /** 由 Application.onCreate 调用一次；重复调用直接忽略，避免重复 collect 同一份冷流。 */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val ds = context.applicationContext.watchDataStore
        store = ds
        scope.launch {
            ds.data.collect { prefs ->
                _favorites.value = decodeFavorites(prefs[KEY_FAVORITES])
                _history.value = decodeHistory(prefs[KEY_HISTORY])
                decodeDetailCache(prefs[KEY_DETAIL_CACHE]).forEach { detail ->
                    putDetailInMemory(detail)
                }
            }
        }
    }

    private fun putDetailInMemory(detail: VideoDetailData, vararg aliasIds: String) {
        if (detail.routes.isEmpty()) return
        val idKey = detail.id.trim()
        if (idKey.isNotEmpty()) {
            detailMemoryCache["id:$idKey"] = detail
        }
        aliasIds.forEach { alias ->
            val clean = alias.trim()
            if (clean.isNotEmpty()) {
                detailMemoryCache["id:$clean"] = detail
            }
        }
        val normTitle = TitleNormalizer.normalize(detail.title)
        if (normTitle.isNotEmpty()) {
            detailMemoryCache["title:$normTitle"] = detail
        }
        val rawTitle = detail.title.trim()
        if (rawTitle.isNotEmpty()) {
            detailMemoryCache["raw:$rawTitle"] = detail
        }
    }

    private fun decodeDetailCache(json: String?): List<VideoDetailData> =
        if (json.isNullOrBlank()) emptyList()
        else try {
            gson.fromJson<List<VideoDetailData>>(json, detailCacheType)
                .orEmpty()
                .filter { it.routes.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * 缓存影片的可播放详情（含线路 routes）：
     * 详情页拿到真实线路、开播或点追剧时调用，使「观看历史 / 追剧清单 / 在看剧集」点开时直接秒开，
     * 无需重新走全网搜索等待 8 秒，也不会因为源站接口波动而报「未找到该影片的可用播放源」。
     */
    fun cacheDetail(detail: VideoDetailData, vararg aliasIds: String) {
        if (detail.routes.isEmpty()) return
        putDetailInMemory(detail, *aliasIds)
        val ds = store ?: return
        scope.launch {
            ds.edit { prefs ->
                val list = decodeDetailCache(prefs[KEY_DETAIL_CACHE]).toMutableList()
                list.removeAll { existing ->
                    isSameWork(existing.id, existing.title, detail.id, detail.title)
                }
                list.add(0, detail)
                prefs[KEY_DETAIL_CACHE] = gson.toJson(list.take(DETAIL_CACHE_LIMIT))
            }
        }
    }

    /** 按 videoId 或片名从缓存中取出可播详情。 */
    fun getCachedDetail(videoId: String, title: String): VideoDetailData? {
        val cleanId = videoId.trim()
        if (cleanId.isNotEmpty()) {
            detailMemoryCache["id:$cleanId"]?.takeIf { it.routes.isNotEmpty() }?.let { return it }
        }
        val rawTitle = title.trim()
        if (rawTitle.isNotEmpty()) {
            detailMemoryCache["raw:$rawTitle"]?.takeIf { it.routes.isNotEmpty() }?.let { return it }
        }
        val normTitle = TitleNormalizer.normalize(title)
        if (normTitle.isNotEmpty()) {
            detailMemoryCache["title:$normTitle"]?.takeIf { it.routes.isNotEmpty() }?.let { return it }
            val noYear = TitleNormalizer.stripTrailingYear(normTitle)
            if (noYear != normTitle) {
                detailMemoryCache["title:$noYear"]?.takeIf { it.routes.isNotEmpty() }?.let { return it }
            }
        }
        // 模糊/同作品比对兜底：防止由于采集源带年份或画质后缀导致哈希键不命中
        detailMemoryCache.values.firstOrNull { cached ->
            cached.routes.isNotEmpty() && isSameWork(cached.id, cached.title, cleanId, rawTitle)
        }?.let { return it }

        return null
    }

    /**
     * 判断两条记录是否属于同一部影视作品：
     * 从 TMDB 首页/搜索进入时路由 id 为 `tmdb:movie:xxx`，而源站搜到线路后 `finalData.id` 是采集站 `vod_id`。
     * 因此除比对 `videoId` 外，还需比对归一化片名（`TitleNormalizer.normalize`），保证「追剧清单」与「观看历史」状态一致。
     */
    fun isSameWork(idA: String, titleA: String, idB: String, titleB: String): Boolean {
        val a = idA.trim()
        val b = idB.trim()
        if (a.isNotEmpty() && a == b) return true
        val tA = titleA.trim()
        val tB = titleB.trim()
        if (tA.isNotEmpty() && tA == tB) return true
        val normA = TitleNormalizer.normalize(tA)
        val normB = TitleNormalizer.normalize(tB)
        if (normA.isNotEmpty() && normA == normB) return true
        val noYearA = TitleNormalizer.stripTrailingYear(normA)
        val noYearB = TitleNormalizer.stripTrailingYear(normB)
        if (noYearA.isNotEmpty() && noYearA == noYearB) return true
        if (noYearA.isNotEmpty() && noYearB.isNotEmpty()) {
            val aIsLonger = noYearA.length >= noYearB.length
            val longer = if (aIsLonger) noYearA else noYearB
            val shorter = if (aIsLonger) noYearB else noYearA
            if (longer.startsWith(shorter)) {
                val tail = longer.removePrefix(shorter)
                if (tail.length <= MAX_VARIANT_TAIL && isEpisodeOrEditionTail(tail)) return true
            }
        }
        return false
    }

    /** 前缀之后允许的最大长度差；再长就不是「同一部的分集/版别写法」了。 */
    private const val MAX_VARIANT_TAIL = 6

    /** 分集/进度写法：「第1集」「12集全」「更新至08」「第3期」。 */
    private val EPISODE_TAIL = Regex("""\d+\s*[集话期回]|更新至""")

    /** 同片的不同版别写法：清晰度与「完整版/抢先版」这类已被归一化剥掉，这里只管剩下的版别与音轨词。 */
    private val EDITION_TAIL = listOf(
        "加长", "导演版", "导演剪辑", "重制", "重剪", "特别版",
        "国语", "粤语", "双语", "字幕"
    )

    /**
     * 前缀容差只用来吸收「同一部作品的分集与版别写法」，**不能把续集并进正传**：
     * 「流浪地球2」多出来的是续集编号，「雪中悍刀行」多出来的是另一个片名，
     * 两者都不是集数也不是版别，必须算作另一部作品。
     *
     * 这条判据直接影响观看历史、追剧清单与详情缓存的合并结果，改之前先改
     * `WatchStoreSameWorkTest` 并说明原因。
     */
    private fun isEpisodeOrEditionTail(tail: String): Boolean =
        EPISODE_TAIL.containsMatchIn(tail) || EDITION_TAIL.any { tail.contains(it) }

    /** 判断追剧清单中的某部影片是否已有观看历史（不含直播）。 */
    fun isFavoriteWatched(favorite: FavoriteItem, history: List<WatchRecord>): Boolean =
        history.any { record ->
            !record.isLive && isSameWork(favorite.videoId, favorite.title, record.videoId, record.title)
        }

    private fun decodeFavorites(json: String?): List<FavoriteItem> =
        if (json.isNullOrBlank()) emptyList()
        else try {
            gson.fromJson<List<FavoriteItem>>(json, favoriteType).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

    private fun decodeHistory(json: String?): List<WatchRecord> =
        if (json.isNullOrBlank()) emptyList()
        else try {
            val raw = gson.fromJson<List<WatchRecord>>(json, historyType).orEmpty()
            normalizeHistory(raw)
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * 旧版 id 带时间戳（videoId_episodeId_now），同一集会留下 N 条记录。
     * 每次读盘按 videoId + episodeId 归并：元信息取最近一次，时长累加，进度取最近一次。
     * 这样老数据不用用户手动清理就自动收敛，写回时列表也永远是「一集一条」。
     */
    private fun normalizeHistory(raw: List<WatchRecord>): List<WatchRecord> =
        raw.groupBy { "${it.videoId}_${it.episodeId}" }
            .map { (key, group) ->
                val latest = group.maxByOrNull { it.startedAt } ?: group.first()
                latest.copy(
                    id = key,
                    watchedMs = group.sumOf { it.watchedMs.coerceAtLeast(0L) },
                    durationMs = group.maxOfOrNull { it.durationMs.coerceAtLeast(0L) } ?: 0L
                )
            }
            .sortedByDescending { it.startedAt }
            .take(HISTORY_LIMIT)

    /** 点「追剧」：已收藏就移除，否则置顶加入。写操作串行化，不必额外加锁。 */
    fun toggleFavorite(item: FavoriteItem, aliasId: String = "") {
        if (item.videoId.isBlank() && item.title.isBlank()) return
        val ds = store ?: return
        scope.launch {
            ds.edit { prefs ->
                val list = decodeFavorites(prefs[KEY_FAVORITES]).toMutableList()
                val index = list.indexOfFirst { existing ->
                    isSameWork(existing.videoId, existing.title, item.videoId, item.title) ||
                        (aliasId.isNotBlank() && existing.videoId.trim() == aliasId.trim())
                }
                if (index >= 0) {
                    list.removeAt(index)
                } else {
                    list.add(0, item.copy(addedAt = System.currentTimeMillis()))
                }
                prefs[KEY_FAVORITES] = gson.toJson(list.take(FAVORITE_LIMIT))
            }
        }
    }

    /**
     * 播放器首帧落地时调用一次，返回本条记录的 id 供 [finishSession] 回写时长与进度。
     *
     * id 是稳定的「影片 + 集数」键：同一集反复播放只把这一条提到列表最前并刷新元信息，
     * 不会新增行。调用方仍用 recordId 门控同一会话内多次 onRenderedFirstFrame。
     */
    fun recordPlayback(
        videoId: String,
        title: String,
        posterUrl: String,
        episodeId: Int,
        episodeName: String,
        sourceName: String,
        isSeries: Boolean,
        isLive: Boolean = false,
        backdropUrl: String = ""
    ): String {
        val now = System.currentTimeMillis()
        val id = "${videoId}_${episodeId}"
        val ds = store ?: return id
        scope.launch {
            ds.edit { prefs ->
                val list = decodeHistory(prefs[KEY_HISTORY]).toMutableList()
                val existingIndex = list.indexOfFirst { it.id == id }
                val existing = if (existingIndex >= 0) list.removeAt(existingIndex) else null
                // 保留已累计的时长与上一次的进度：本次会话结束时 finishSession 再覆盖。
                val record = WatchRecord(
                    id = id,
                    videoId = videoId,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl.ifBlank { existing?.backdropUrl.orEmpty() },
                    episodeId = episodeId,
                    episodeName = episodeName,
                    sourceName = sourceName,
                    isSeries = isSeries,
                    isLive = isLive,
                    startedAt = now,
                    watchedMs = existing?.watchedMs ?: 0L,
                    positionMs = existing?.positionMs ?: 0L,
                    durationMs = existing?.durationMs ?: 0L
                )
                list.add(0, record)
                prefs[KEY_HISTORY] = gson.toJson(list.take(HISTORY_LIMIT))
            }
        }
        return id
    }

    /**
     * 会话结束（换集 / 换源 / 退出播放 / 页面销毁）时结算：累计本次时长，
     * 并写入播放器最后上报的位置与总时长。进度只取 >0 的值，避免异常回调把已记录的位置抹成 0。
     */
    fun finishSession(recordId: String, watchedMs: Long, positionMs: Long, durationMs: Long) {
        if (recordId.isBlank() || (watchedMs <= 0L && positionMs <= 0L)) return
        val ds = store ?: return
        scope.launch {
            ds.edit { prefs ->
                val list = decodeHistory(prefs[KEY_HISTORY]).toMutableList()
                val index = list.indexOfFirst { it.id == recordId }
                if (index < 0) return@edit
                val old = list[index]
                list[index] = old.copy(
                    watchedMs = old.watchedMs + watchedMs.coerceAtLeast(0L),
                    positionMs = if (positionMs > 0L) positionMs else old.positionMs,
                    durationMs = if (durationMs > 0L) durationMs else old.durationMs
                )
                prefs[KEY_HISTORY] = gson.toJson(list)
            }
        }
    }

    // ------------------------------------------------------------------
    // 删除 / 清空：四个列表页共用这一份持久化。
    // 待看与在看都是派生视图，没有自己的存储：
    //   · 待看 = 收藏里没有点播记录的影片 → 删除/清空只动收藏表
    //   · 在看 = 点播历史按 videoId 聚合   → 删除/清空只动历史表（直播记录不动）
    // ------------------------------------------------------------------
    private fun editFavorites(transform: (MutableList<FavoriteItem>) -> Unit) {
        val ds = store ?: return
        scope.launch {
            ds.edit { prefs ->
                val list = decodeFavorites(prefs[KEY_FAVORITES]).toMutableList()
                transform(list)
                prefs[KEY_FAVORITES] = gson.toJson(list.take(FAVORITE_LIMIT))
            }
        }
    }

    private fun editHistory(transform: (MutableList<WatchRecord>) -> Unit) {
        val ds = store ?: return
        scope.launch {
            ds.edit { prefs ->
                val list = decodeHistory(prefs[KEY_HISTORY]).toMutableList()
                transform(list)
                prefs[KEY_HISTORY] = gson.toJson(list.take(HISTORY_LIMIT))
            }
        }
    }

    /** 观看历史：删一条（id = 影片 + 集数）。 */
    fun removeHistoryRecord(id: String) {
        if (id.isBlank()) return
        editHistory { list -> list.removeAll { record -> record.id == id } }
    }

    /** 观看历史：全清（含直播记录）。 */
    fun clearHistory() {
        editHistory { list -> list.clear() }
    }

    /** 追剧清单：同一个 videoId 或同片名从收藏表移除。 */
    fun removeFavorite(videoId: String, title: String = "") {
        if (videoId.isBlank() && title.isBlank()) return
        editFavorites { list ->
            list.removeAll { item -> isSameWork(item.videoId, item.title, videoId, title) }
        }
    }

    /** 追剧清单：全清。 */
    fun clearFavorites() {
        editFavorites { list -> list.clear() }
    }

    /** 在看剧集：删掉这一部片的所有点播历史（收藏不动）。 */
    fun removeWatching(videoId: String, title: String = "") {
        if (videoId.isBlank() && title.isBlank()) return
        editHistory { list ->
            list.removeAll { record ->
                !record.isLive && isSameWork(record.videoId, record.title, videoId, title)
            }
        }
    }

    /** 在看剧集：清空所有点播历史，直播记录保留。 */
    fun clearWatching() {
        editHistory { list -> list.removeAll { record -> !record.isLive } }
    }

    // ------------------------------------------------------------------
    // WebDAV 云端同步：合并结果一次性写回。
    // 用 suspend 的 edit（而非 fire-and-forget）保证调用方拿到的是已落盘状态；
    // 两个 key 在同一次 edit 里写，避免收藏与历史只落地一半。
    // ------------------------------------------------------------------
    suspend fun importBackup(favorites: List<FavoriteItem>, history: List<WatchRecord>) {
        val ds = store ?: return
        ds.edit { prefs ->
            prefs[KEY_FAVORITES] = gson.toJson(favorites.take(FAVORITE_LIMIT))
            prefs[KEY_HISTORY] = gson.toJson(normalizeHistory(history).take(HISTORY_LIMIT))
        }
    }
}
