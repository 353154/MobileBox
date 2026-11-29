package com.damon.mobilebox.data.tmdb

import android.os.SystemClock

/**
 * 首页横滑行、分类行与搜索筛选共用的「有过期 + 有上限」内存缓存。
 *
 * 此前这里只是一个裸 `ConcurrentHashMap`，注释写着「首页四行最多四个 key，不需要淘汰策略」。
 * 那句话在分类页接入 `discover` 之后就作废了：key 是「路径 + limit + 全部 query」，
 * 每换一个类型、地区、年份或票数门槛都是一串新 key，静态上界约 600 个（推导见 PROGRESS B46），
 * 而一条值是一行 14 张海报卡、每张带中文简介，并不便宜。更糟的是过期条目从来不会被清理，
 * 只在新请求撞上同一个 key 时被覆盖 —— 内存只增不减，直到进程结束。
 *
 * 两道闸门各管一件事：
 * - **过期即清**：[ttlMs] 之外的条目已不可能被当作新鲜值返回，留着纯粹占内存；写入时扫一遍
 *   （几百个 key，代价可忽略）。
 * - **硬上限**：`accessOrder` 的 `LinkedHashMap`，超过 [maxRows] 按最久未用淘汰。TTL 之内
 *   疯狂翻筛选也不该把内存推高；被淘汰最多让下一次进同一个筛选多打一次网络请求，
 *   而 [TmdbListFeed.list] 本来就有失败回退，功能不受影响。
 *
 * 时钟是构造参数，不是直接调 `SystemClock`：`SystemClock` 在 JVM 单测里是抛
 * "not mocked" 的桩，不注入就没法给过期与淘汰写用例（B27 在时间解析上踩过同一个坑）。
 * 生产路径走默认值，行为与原先一致。
 */
internal class TmdbRowCache(
    private val ttlMs: Long,
    private val maxRows: Int,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private class Entry(val at: Long, val items: List<TmdbMeta>)

    private val map = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > maxRows
    }

    /**
     * 新鲜值；过期返回 null，但**不在这里删除**。
     *
     * 删掉看似干净，实际会切断 [getLastKnown]：调用方是先 [get] 判新鲜、走网络、失败再兜底，
     * 若 [get] 顺手删了，兜底那一步就永远拿不到过期值，「失败时返回上一次的缓存」随之失效。
     * 规模化清理交给 [put] —— 那里本来就要为新值算一次时间。
     */
    @Synchronized
    fun get(key: String): List<TmdbMeta>? {
        val entry = map[key] ?: return null
        return if (clock() - entry.at < ttlMs) entry.items else null
    }

    /**
     * 网络失败时的兜底：过期值也比空列表强（上一次的榜单总好过一屏空白），所以这里不看 TTL。
     * 与 [get] 分开是刻意的 —— 合成一个「过期也能用」的函数，等于把「新鲜」这个语义取消掉。
     */
    @Synchronized
    fun getLastKnown(key: String): List<TmdbMeta>? = map[key]?.items

    @Synchronized
    fun put(key: String, items: List<TmdbMeta>) {
        val now = clock()
        map.entries.removeAll { now - it.value.at >= ttlMs }
        map[key] = Entry(now, items)
    }

    /** 当前存活 key 数。测试用来钉住淘汰与过期清理，排查时也可以看一眼。 */
    @Synchronized
    fun size(): Int = map.size
}
