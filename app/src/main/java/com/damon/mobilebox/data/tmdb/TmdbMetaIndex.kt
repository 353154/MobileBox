package com.damon.mobilebox.data.tmdb

/**
 * 进程内「条目索引」：`TmdbMeta.key` → 完整 meta。
 *
 * 为什么单独成文件：它是首页轮播、榜单行、搜索、详情四处共用的**唯一一份**进程状态，
 * 不属于其中任何一个业务动作。谁写了什么、谁能直接取到，只看这个文件就够了。
 *
 * 首页轮播点进详情只需要 tmdbId，但详情页要标题 / 简介 / 演职员 / 剧照一整套。
 * 轮播本身就来自本进程的请求，顺手把整份 meta 留在内存里，进详情时零请求、
 * 首帧就有内容；只有进程被杀后冷启动直达详情页才会走 [TmdbRepository.load] 重新拉。
 * 用 LRU 上限 60 条：一屏轮播最多 8 条，翻两次也到不了上限。
 *
 * 与 [TmdbMemoryCache] 的分工：这里是**有界但永不过期**的（条目内容不会随时间变坏），
 * 那边是**有 TTL** 的（榜单、附加块会过期）。两者不合并，因为「会不会过期」是语义差异，
 * 不是实现差异。键的定义在 [TmdbMeta.keyOf] 一处。
 */
internal object TmdbMetaIndex {
    private const val ID_INDEX_MAX = 60

    private val idIndex = object : java.util.LinkedHashMap<String, TmdbMeta>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TmdbMeta>?): Boolean =
            size > ID_INDEX_MAX
    }

    fun remember(meta: TmdbMeta): TmdbMeta {
        synchronized(idIndex) { idIndex[meta.key] = meta }
        return meta
    }

    /** 轮播点进详情时先用内存里的那份，命中就不必再等网络。 */
    fun peek(mediaType: String, tmdbId: Int): TmdbMeta? =
        synchronized(idIndex) { idIndex[TmdbMeta.keyOf(mediaType, tmdbId)] }
}
